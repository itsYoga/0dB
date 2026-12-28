package com.zerodb.audio.usb

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbManager
import android.media.AudioManager
import android.os.Build
import com.zerodb.audio.audio.ZeroDbNative
import kotlin.math.min

/**
 * Unlocks USB-C DAC hardware volume to 0 dB (0x0000) via UAC 1.0/2.0 Control Transfers
 * without claiming the audio interface (preserving Android AudioTrack playback).
 *
 * Includes mandatory Anti-Blast protection: attenuates Android STREAM_MUSIC volume to <= 25%
 * BEFORE writing 0 dB to the DAC so sensitive IEMs (e.g., Thieaudio Monarch MKIV) are never blasted.
 */
class UsbDacVolumeController(private val context: Context) {

    companion object {
        const val ACTION_USB_PERMISSION = "com.zerodb.audio.USB_PERMISSION"

        private const val REQ_TYPE_GET_CLASS_IFACE = 0xA1
        private const val REQ_TYPE_SET_CLASS_IFACE = 0x21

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

    /**
     * Requests USB permission using an Android 14+ compliant explicit Intent + FLAG_MUTABLE.
     */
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
            ?: return UnlockResult(false, null, false, "Failed to open UsbDeviceConnection")

        var claimedInterface: android.hardware.usb.UsbInterface? = null
        return try {
            val raw = connection.rawDescriptors
                ?: return UnlockResult(false, null, false, "Raw USB descriptors unavailable")

            val target = UacDescriptorParser.findPlaybackFeatureUnit(raw)
                ?: return UnlockResult(false, null, false, "No playback UAC Feature Unit found")

            // Mandatory Anti-Blast Guard BEFORE unlocking DAC hardware gain
            val attenuated = enforceSafeSystemVolume()

            // Claim AudioControl interface (required by Linux usbfs on Android 14/15 for 0x21 SET_CUR)
            for (i in 0 until device.interfaceCount) {
                val iface = device.getInterface(i)
                if (iface.id == target.acInterfaceNumber) {
                    if (connection.claimInterface(iface, true)) {
                        claimedInterface = iface
                    }
                    break
                }
            }

            val maxVolRaw = queryMaxVolumeRaw(connection, target) ?: 0
            // Never exceed 0 dB (0x0000) to avoid positive hardware clipping
            val targetRaw = min(0, maxVolRaw)

            // Ensure Feature Unit is unmuted before setting volume (some USB dongles boot muted)
            writeUnmute(connection, target)

            val wrote = writeVolumeRaw(connection, target, targetRaw)
            val verifiedRaw = if (wrote) queryCurrentVolumeRaw(connection, target) else null

            // Release userspace claim and IMMEDIATELY re-attach Linux `snd-usb-audio` driver
            // via USBDEVFS_CONNECT so Spotify / Tidal / system audio does NOT go silent!
            var reattached = false
            claimedInterface?.let { iface ->
                connection.releaseInterface(iface)
                claimedInterface = null
                if (ZeroDbNative.isLoaded) {
                    val rc = ZeroDbNative.nativeReattachKernelDriver(connection.fileDescriptor, iface.id)
                    reattached = (rc >= 0)
                }
            }

            if (wrote) {
                val finalDb = (verifiedRaw ?: targetRaw) / 256.0f
                val driverNote = if (reattached) "audio driver restored" else "replug if silent"
                UnlockResult(
                    success = true,
                    appliedDb = finalDb,
                    systemVolumeAttenuated = attenuated,
                    message = "Hardware gain ${"%.1f".format(finalDb)} dB · $driverNote",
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
            claimedInterface?.let { iface ->
                connection.releaseInterface(iface)
                if (ZeroDbNative.isLoaded) {
                    ZeroDbNative.nativeReattachKernelDriver(connection.fileDescriptor, iface.id)
                }
            }
            connection.close()
        }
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
        val channelsToTry = intArrayOf(0, 1)

        for (ch in channelsToTry) {
            val wValue = (FU_VOLUME_CONTROL shl 8) or ch
            if (target.uacVersion == UacDescriptorParser.UacVersion.UAC_2_0) {
                val buf = ByteArray(14)
                val n = conn.controlTransfer(
                    REQ_TYPE_GET_CLASS_IFACE,
                    UAC2_RANGE,
                    wValue,
                    wIndex,
                    buf,
                    buf.size,
                    TIMEOUT_MS,
                )
                // UAC2 RANGE: wNumSubRanges (2B), wMIN (2B), wMAX (2B), wRES (2B)
                if (n >= 8) {
                    return readS16Le(buf, 4)
                }
            } else {
                val buf = ByteArray(2)
                val n = conn.controlTransfer(
                    REQ_TYPE_GET_CLASS_IFACE,
                    UAC1_GET_MAX,
                    wValue,
                    wIndex,
                    buf,
                    buf.size,
                    TIMEOUT_MS,
                )
                if (n == 2) {
                    return readS16Le(buf, 0)
                }
            }
        }
        return null
    }

    private fun writeVolumeRaw(
        conn: UsbDeviceConnection,
        target: UacDescriptorParser.PlaybackFeatureUnit,
        rawS16: Int,
    ): Boolean {
        val wIndex = (target.featureUnitId shl 8) or target.acInterfaceNumber
        val req = if (target.uacVersion == UacDescriptorParser.UacVersion.UAC_2_0) {
            UAC2_CUR
        } else {
            UAC1_SET_CUR
        }
        val payload = byteArrayOf((rawS16 and 0xFF).toByte(), ((rawS16 shr 8) and 0xFF).toByte())

        // Try Master channel (0) first; fall back to L (1) + R (2)
        val masterOk = conn.controlTransfer(
            REQ_TYPE_SET_CLASS_IFACE,
            req,
            (FU_VOLUME_CONTROL shl 8) or 0,
            wIndex,
            payload,
            payload.size,
            TIMEOUT_MS,
        ) >= 0

        if (masterOk) return true

        val leftOk = conn.controlTransfer(
            REQ_TYPE_SET_CLASS_IFACE,
            req,
            (FU_VOLUME_CONTROL shl 8) or 1,
            wIndex,
            payload,
            payload.size,
            TIMEOUT_MS,
        ) >= 0
        val rightOk = conn.controlTransfer(
            REQ_TYPE_SET_CLASS_IFACE,
            req,
            (FU_VOLUME_CONTROL shl 8) or 2,
            wIndex,
            payload,
            payload.size,
            TIMEOUT_MS,
        ) >= 0
        return leftOk && rightOk
    }

    private fun writeUnmute(
        conn: UsbDeviceConnection,
        target: UacDescriptorParser.PlaybackFeatureUnit,
    ) {
        val wIndex = (target.featureUnitId shl 8) or target.acInterfaceNumber
        val req = if (target.uacVersion == UacDescriptorParser.UacVersion.UAC_2_0) UAC2_CUR else UAC1_SET_CUR
        val unmute = byteArrayOf(0x00)
        for (ch in intArrayOf(0, 1, 2)) {
            conn.controlTransfer(
                REQ_TYPE_SET_CLASS_IFACE,
                req,
                (FU_MUTE_CONTROL shl 8) or ch,
                wIndex,
                unmute,
                unmute.size,
                TIMEOUT_MS,
            )
        }
    }

    private fun queryCurrentVolumeRaw(
        conn: UsbDeviceConnection,
        target: UacDescriptorParser.PlaybackFeatureUnit,
    ): Int? {
        val wIndex = (target.featureUnitId shl 8) or target.acInterfaceNumber
        val req = if (target.uacVersion == UacDescriptorParser.UacVersion.UAC_2_0) UAC2_CUR else UAC1_GET_CUR
        val buf = ByteArray(2)
        for (ch in intArrayOf(0, 1)) {
            val n = conn.controlTransfer(
                REQ_TYPE_GET_CLASS_IFACE,
                req,
                (FU_VOLUME_CONTROL shl 8) or ch,
                wIndex,
                buf,
                buf.size,
                TIMEOUT_MS,
            )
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
