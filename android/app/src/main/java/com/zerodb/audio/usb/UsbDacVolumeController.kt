package com.zerodb.audio.usb

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.media.AudioManager
import android.os.Build
import com.zerodb.audio.audio.ZeroDbNative
import kotlin.math.min

/**
 * Unlocks USB-C DAC hardware volume to 0 dB (0x0000) via a 4-tier non-destructive strategy:
 *
 * - Tier 1: Class Interface controlTransfer (0x21) WITHOUT claiming any interface (zero dropout).
 * - Tier 2: Class Device controlTransfer (0x20) WITHOUT claiming any interface (usbfs never blocks 0x20).
 * - Tier 3: Non-force claimInterface(acIface, false) -> SET_CUR -> releaseInterface.
 * - Tier 4 (Strict Apple USB-C Dongle path):
 *     Detach & claim ALL USB_CLASS_AUDIO interfaces (Control + Playback + Mic) so `snd-usb-audio`
 *     releases cleanly -> unmute + write 0 dB to discrete Left (0x0201) & Right (0x0202) channels ->
 *     release ALL claimed interfaces -> call Linux `USBDEVFS_CONNECT` on AudioControl (IF#0)
 *     so `snd-usb-audio` cleanly re-binds ALL 3 interfaces and restores Spotify/TIDAL audio!
 */
class UsbDacVolumeController(private val context: Context) {

    companion object {
        const val ACTION_USB_PERMISSION = "com.zerodb.audio.USB_PERMISSION"

        private const val REQ_TYPE_GET_CLASS_IFACE = 0xA1
        private const val REQ_TYPE_SET_CLASS_IFACE = 0x21
        private const val REQ_TYPE_SET_CLASS_DEVICE = 0x20

        private const val UAC1_SET_CUR = 0x01
        private const val UAC1_GET_CUR = 0x81
        private const val UAC1_GET_MAX = 0x83

        private const val UAC2_CUR = 0x01
        private const val UAC2_RANGE = 0x02

        private const val FU_MUTE_CONTROL = 0x01
        private const val FU_VOLUME_CONTROL = 0x02
        private const val TIMEOUT_MS = 1000
        private const val SAFE_SYSTEM_VOLUME_FRACTION = 0.25f
    }

    data class UnlockResult(
        val success: Boolean,
        val appliedDb: Float?,
        val systemVolumeAttenuated: Boolean,
        val message: String,
    )

    fun requestPermission(usbManager: UsbManager, device: UsbDevice) {
        val intent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(context.packageName)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getBroadcast(context, 0, intent, flags)
        usbManager.requestPermission(device, pi)
    }

    fun unlockToZeroDb(usbManager: UsbManager, device: UsbDevice): UnlockResult {
        val connection = usbManager.openDevice(device)
            ?: return UnlockResult(false, null, false, "Failed to open USB device")

        val claimedInterfaces = mutableListOf<UsbInterface>()
        var acInterfaceId = 0

        return try {
            val raw = connection.rawDescriptors
                ?: return UnlockResult(false, null, false, "Raw USB descriptors unavailable")

            val target = UacDescriptorParser.findPlaybackFeatureUnit(raw)
                ?: return UnlockResult(false, null, false, "No playback UAC Feature Unit found")

            acInterfaceId = target.acInterfaceNumber

            // Mandatory Anti-Blast Guard BEFORE unlocking DAC hardware gain
            val attenuated = enforceSafeSystemVolume()

            // Tier 1: Try 0x21 (Interface recipient) with NO claim (zero interruption)
            if (attemptWriteZeroDb(connection, target, REQ_TYPE_SET_CLASS_IFACE)) {
                return UnlockResult(true, 0.0f, attenuated, "0.0 dB unlocked (Tier 1 · zero dropout)")
            }

            // Tier 2: Try 0x20 (Device recipient) with NO claim (usbfs does not block 0x20)
            if (attemptWriteZeroDb(connection, target, REQ_TYPE_SET_CLASS_DEVICE)) {
                return UnlockResult(true, 0.0f, attenuated, "0.0 dB unlocked (Tier 2 · zero dropout)")
            }

            // Tier 3: Try non-force claim on AudioControl interface
            val acIface = findInterfaceById(device, target.acInterfaceNumber)
            if (acIface != null && connection.claimInterface(acIface, false)) {
                claimedInterfaces += acIface
                if (attemptWriteZeroDb(connection, target, REQ_TYPE_SET_CLASS_IFACE)) {
                    connection.releaseInterface(acIface)
                    claimedInterfaces.clear()
                    return UnlockResult(true, 0.0f, attenuated, "0.0 dB unlocked (Tier 3 · clean release)")
                }
                connection.releaseInterface(acIface)
                claimedInterfaces.clear()
            }

            // Tier 4 (Strict Apple USB-C Dongle path):
            // Detach & claim ALL USB_CLASS_AUDIO interfaces (0: Control, 1: Out, 2: In)
            // so `snd-usb-audio` tears down cleanly and can cleanly re-bind ALL interfaces!
            val audioIfaces = collectUniqueAudioInterfaces(device)
            for (iface in audioIfaces) {
                if (connection.claimInterface(iface, true)) {
                    claimedInterfaces += iface
                }
            }

            val maxVolRaw = queryMaxVolumeRaw(connection, target) ?: 0
            val targetRaw = min(0, maxVolRaw)

            writeUnmute(connection, target, REQ_TYPE_SET_CLASS_IFACE)
            val wrote = writeVolumeRaw(connection, target, targetRaw, REQ_TYPE_SET_CLASS_IFACE)
            val verifiedRaw = if (wrote) queryCurrentVolumeRaw(connection, target) else null

            // Release ALL claimed audio interfaces BEFORE re-attaching kernel driver
            for (iface in claimedInterfaces) {
                connection.releaseInterface(iface)
            }
            claimedInterfaces.clear()

            // Re-attach Linux `snd-usb-audio` driver to AudioControl IF#0;
            // if USBDEVFS_CONNECT fails on strict OEM kernels, fall back to USBDEVFS_RESET (ioctl 21780)
            var driverStatus = "native unavailable"
            if (ZeroDbNative.isLoaded) {
                val fd = connection.fileDescriptor
                val connectRc = ZeroDbNative.nativeReattachKernelDriver(fd, acInterfaceId)
                if (connectRc >= 0) {
                    driverStatus = "audio driver restored"
                } else {
                    val resetRc = ZeroDbNative.nativeResetUsbDevice(fd)
                    driverStatus = if (resetRc >= 0) {
                        "audio driver restored via USB reset (connect err=$connectRc)"
                    } else {
                        "rebind err=$connectRc, reset err=$resetRc"
                    }
                }
            }

            if (wrote) {
                val finalDb = (verifiedRaw ?: targetRaw) / 256.0f
                UnlockResult(
                    success = true,
                    appliedDb = finalDb,
                    systemVolumeAttenuated = attenuated,
                    message = "${"%.1f".format(finalDb)} dB unlocked (Tier 4 · $driverStatus)",
                )
            } else {
                UnlockResult(
                    false,
                    null,
                    attenuated,
                    "UAC SET_CUR failed (${target.uacVersion} IF#${target.acInterfaceNumber} FU#${target.featureUnitId})",
                )
            }
        } finally {
            if (claimedInterfaces.isNotEmpty()) {
                for (iface in claimedInterfaces) {
                    connection.releaseInterface(iface)
                }
                claimedInterfaces.clear()
                if (ZeroDbNative.isLoaded) {
                    ZeroDbNative.nativeReattachKernelDriver(connection.fileDescriptor, acInterfaceId)
                }
            }
            connection.close()
        }
    }

    private fun attemptWriteZeroDb(
        conn: UsbDeviceConnection,
        target: UacDescriptorParser.PlaybackFeatureUnit,
        requestType: Int,
    ): Boolean {
        writeUnmute(conn, target, requestType)
        return writeVolumeRaw(conn, target, 0, requestType)
    }

    private fun findInterfaceById(device: UsbDevice, id: Int): UsbInterface? {
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.id == id) return iface
        }
        return null
    }

    private fun collectUniqueAudioInterfaces(device: UsbDevice): List<UsbInterface> {
        val seenIds = mutableSetOf<Int>()
        val result = mutableListOf<UsbInterface>()
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_AUDIO && seenIds.add(iface.id)) {
                result += iface
            }
        }
        return result
    }

    private fun enforceSafeSystemVolume(): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val safeMax = (maxVol * SAFE_SYSTEM_VOLUME_FRACTION).toInt().coerceAtLeast(1)
        return if (curVol > safeMax) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, safeMax, 0)
            true
        } else {
            false
        }
    }

    private fun queryMaxVolumeRaw(
        conn: UsbDeviceConnection,
        target: UacDescriptorParser.PlaybackFeatureUnit,
    ): Int? {
        val wIndex = (target.featureUnitId shl 8) or target.acInterfaceNumber
        // Try Left (1) first (Apple Dongle stalls Master channel 0!), then Master (0)
        for (ch in intArrayOf(1, 0)) {
            val wValue = (FU_VOLUME_CONTROL shl 8) or ch
            if (target.uacVersion == UacDescriptorParser.UacVersion.UAC_2_0) {
                val buf = ByteArray(14)
                val n = conn.controlTransfer(REQ_TYPE_GET_CLASS_IFACE, UAC2_RANGE, wValue, wIndex, buf, buf.size, TIMEOUT_MS)
                if (n >= 8) return readS16Le(buf, 4)
            } else {
                val buf = ByteArray(2)
                val n = conn.controlTransfer(REQ_TYPE_GET_CLASS_IFACE, UAC1_GET_MAX, wValue, wIndex, buf, buf.size, TIMEOUT_MS)
                if (n == 2) return readS16Le(buf, 0)
            }
        }
        return null
    }

    private fun writeVolumeRaw(
        conn: UsbDeviceConnection,
        target: UacDescriptorParser.PlaybackFeatureUnit,
        rawS16: Int,
        requestType: Int,
    ): Boolean {
        val wIndex = (target.featureUnitId shl 8) or target.acInterfaceNumber
        val req = if (target.uacVersion == UacDescriptorParser.UacVersion.UAC_2_0) UAC2_CUR else UAC1_SET_CUR
        val payload = byteArrayOf((rawS16 and 0xFF).toByte(), ((rawS16 shr 8) and 0xFF).toByte())

        // Prefer discrete stereo channels Left (0x0201) + Right (0x0202) first (Apple Dongle requires this!)
        val leftOk = conn.controlTransfer(requestType, req, (FU_VOLUME_CONTROL shl 8) or 1, wIndex, payload, payload.size, TIMEOUT_MS) >= 0
        val rightOk = conn.controlTransfer(requestType, req, (FU_VOLUME_CONTROL shl 8) or 2, wIndex, payload, payload.size, TIMEOUT_MS) >= 0
        if (leftOk && rightOk) return true

        // Fallback to Master channel (0x0200) for DACs with unified master control
        return conn.controlTransfer(requestType, req, (FU_VOLUME_CONTROL shl 8) or 0, wIndex, payload, payload.size, TIMEOUT_MS) >= 0
    }

    private fun writeUnmute(
        conn: UsbDeviceConnection,
        target: UacDescriptorParser.PlaybackFeatureUnit,
        requestType: Int,
    ) {
        val wIndex = (target.featureUnitId shl 8) or target.acInterfaceNumber
        val req = if (target.uacVersion == UacDescriptorParser.UacVersion.UAC_2_0) UAC2_CUR else UAC1_SET_CUR
        val unmute = byteArrayOf(0x00)
        for (ch in intArrayOf(0, 1, 2)) {
            conn.controlTransfer(requestType, req, (FU_MUTE_CONTROL shl 8) or ch, wIndex, unmute, unmute.size, TIMEOUT_MS)
        }
    }

    private fun queryCurrentVolumeRaw(
        conn: UsbDeviceConnection,
        target: UacDescriptorParser.PlaybackFeatureUnit,
    ): Int? {
        val wIndex = (target.featureUnitId shl 8) or target.acInterfaceNumber
        val req = if (target.uacVersion == UacDescriptorParser.UacVersion.UAC_2_0) UAC2_CUR else UAC1_GET_CUR
        val buf = ByteArray(2)
        for (ch in intArrayOf(1, 0)) {
            val n = conn.controlTransfer(REQ_TYPE_GET_CLASS_IFACE, req, (FU_VOLUME_CONTROL shl 8) or ch, wIndex, buf, buf.size, TIMEOUT_MS)
            if (n == 2) return readS16Le(buf, 0)
        }
        return null
    }

    private fun readS16Le(buf: ByteArray, offset: Int): Int {
        val lo = buf[offset].toInt() and 0xFF
        val hi = buf[offset + 1].toInt()
        return (hi shl 8) or lo
    }
}
