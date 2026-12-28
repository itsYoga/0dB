package com.zerodb.audio.usb

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.AudioManager
import android.os.Build
import com.zerodb.audio.audio.ZeroDbNative

/**
 * Unlocks USB-C DAC hardware volume to 0 dB (0x0000) cleanly via pure-Rust Linux `usbfs` ioctls:
 * 1. Mandatory Anti-Blast Guard: caps Android STREAM_MUSIC volume <= 25% BEFORE writing 0 dB.
 * 2. Dynamically parses UAC 1.0/2.0 descriptors to find AudioControl IF & playback Feature Unit ID.
 * 3. Collects all unique USB_CLASS_AUDIO interface IDs (e.g., 0, 1, 2).
 * 4. Calls `ZeroDbNative.nativeUnlockUsbDacZeroDb()` which detaches ALL audio interfaces cleanly,
 *    claims ONLY AudioControl, writes 0x0000 to Left (0x0201) & Right (0x0202), releases AudioControl,
 *    and invokes `USBDEVFS_CONNECT` on AudioControl so `snd-usb-audio` rebuilds the complete ALSA card.
 */
class UsbDacVolumeController(private val context: Context) {

    companion object {
        const val ACTION_USB_PERMISSION = "com.zerodb.audio.USB_PERMISSION"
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
        if (!ZeroDbNative.isLoaded) {
            return UnlockResult(false, null, false, "Native Rust USB module not loaded")
        }

        val connection = usbManager.openDevice(device)
            ?: return UnlockResult(false, null, false, "Failed to open USB device")

        return try {
            val raw = connection.rawDescriptors
                ?: return UnlockResult(false, null, false, "Raw USB descriptors unavailable")

            val target = UacDescriptorParser.findPlaybackFeatureUnit(raw)
                ?: return UnlockResult(false, null, false, "No playback UAC Feature Unit found")

            val audioInterfaceIds = collectUniqueAudioInterfaceIds(device)

            // Mandatory Anti-Blast Guard BEFORE unlocking DAC hardware gain
            val attenuated = enforceSafeSystemVolume()

            val resultStr = ZeroDbNative.nativeUnlockUsbDacZeroDb(
                fd = connection.fileDescriptor,
                acInterface = target.acInterfaceNumber,
                featureUnitId = target.featureUnitId,
                audioInterfaces = audioInterfaceIds,
            )

            if (resultStr.startsWith("OK:")) {
                UnlockResult(
                    success = true,
                    appliedDb = 0.0f,
                    systemVolumeAttenuated = attenuated,
                    message = resultStr.removePrefix("OK:"),
                )
            } else {
                UnlockResult(
                    success = false,
                    appliedDb = null,
                    systemVolumeAttenuated = attenuated,
                    message = resultStr.removePrefix("ERR:"),
                )
            }
        } finally {
            connection.close()
        }
    }

    private fun collectUniqueAudioInterfaceIds(device: UsbDevice): IntArray {
        val ids = LinkedHashSet<Int>()
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_AUDIO) {
                ids.add(iface.id)
            }
        }
        return ids.toIntArray()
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
}
