package com.zerodb.audio.usb

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import com.zerodb.audio.audio.ZeroDbNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Unlocks USB-C DAC hardware volume to 0 dB (0x0000) cleanly via pure-Rust Linux `usbfs` ioctls:
 * 1. Auto-pauses active streaming playback & waits for AudioFlinger standby (`pcm_close`) so
 *    detaching `snd-usb-audio` never cuts an open ALSA stream or leaves Samsung/Android silent.
 * 2. Mandatory Anti-Blast Guard: caps Android STREAM_MUSIC volume <= 25% BEFORE writing 0 dB.
 * 3. Dynamically parses UAC 1.0 / 2.0 / 3.0 BADD descriptors to locate AudioControl IF & Feature Unit.
 * 4. Calls `ZeroDbNative.nativeUnlockUsbDacZeroDb()` which detaches ALL interfaces in reverse order
 *    (HID + Streaming -> Control), claims ONLY AudioControl, clears master mute, writes 0x0000 to
 *    Left/Right with GET_CUR readback, releases AudioControl, and re-attaches `snd-usb-audio` + `usbhid`.
 * 5. Waits for `snd-usb-audio` + `UsbAlsaManager` to settle, then seamlessly resumes playback.
 */
class UsbDacVolumeController(private val context: Context) {

    companion object {
        const val ACTION_USB_PERMISSION = "com.zerodb.audio.USB_PERMISSION"
        private const val SAFE_SYSTEM_VOLUME_FRACTION = 0.25f
        private const val MAX_PAUSE_WAIT_MS = 2500L
        private const val AUDIOFLINGER_STANDBY_DRAIN_MS = 3200L
        private const val DRIVER_SETTLE_MS = 900L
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

    suspend fun unlockToZeroDb(
        usbManager: UsbManager,
        device: UsbDevice,
        targetGainDb: Float = 0.0f,
        pauseExternalPlayback: () -> Unit = {},
        resumeExternalPlayback: () -> Unit = {},
        onStatusUpdate: (String) -> Unit = {},
    ): UnlockResult = withContext(Dispatchers.IO) {
        if (!ZeroDbNative.isLoaded) {
            return@withContext UnlockResult(false, null, false, "Native Rust USB module not loaded")
        }

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        var focusRequest: AudioFocusRequest? = null
        var autoPaused = false

        try {
            if (audioManager.isMusicActive) {
                onStatusUpdate("Pausing audio so USB driver can safely reset…")
                focusRequest = requestTransientAudioFocus(audioManager)
                pauseExternalPlayback()
                autoPaused = true

                var waited = 0L
                while (audioManager.isMusicActive && waited < MAX_PAUSE_WAIT_MS) {
                    delay(100L)
                    waited += 100L
                }

                if (audioManager.isMusicActive) {
                    return@withContext UnlockResult(
                        success = false,
                        appliedDb = null,
                        systemVolumeAttenuated = false,
                        message = "Pause Spotify/music for 3s first, then tap Unlock",
                    )
                }

                // Wait for Android AudioFlinger standby timeout to close /dev/snd/pcmC*D*p cleanly
                onStatusUpdate("Waiting for USB audio stream standby (3s)…")
                delay(AUDIOFLINGER_STANDBY_DRAIN_MS)
            }

            val targetLabel = "%.1f dB".format(targetGainDb.coerceIn(-30f, 0f))
            onStatusUpdate("Applying USB DAC hardware gain ($targetLabel)…")
            val connection = usbManager.openDevice(device)
                ?: return@withContext UnlockResult(false, null, false, "Failed to open USB device")

            val resultStr: String
            val attenuated: Boolean
            try {
                val raw = connection.rawDescriptors
                    ?: return@withContext UnlockResult(false, null, false, "Raw USB descriptors unavailable")

                val target = UacDescriptorParser.findPlaybackFeatureUnit(raw)
                    ?: return@withContext UnlockResult(false, null, false, "No playback UAC Feature Unit found")

                val allInterfaceIds = collectUniqueAllInterfaceIds(device)
                val nonAudioInterfaceIds = collectNonAudioInterfaceIds(device)

                // Mandatory Anti-Blast Guard BEFORE raising DAC hardware gain above -12 dB
                attenuated = if (targetGainDb > -12.0f) enforceSafeSystemVolume(audioManager) else false
                val targetQ88 = kotlin.math.round(targetGainDb.coerceIn(-30f, 0f) * 256f).toInt()

                resultStr = ZeroDbNative.nativeUnlockUsbDacZeroDb(
                    fd = connection.fileDescriptor,
                    acInterface = target.acInterfaceNumber,
                    featureUnitId = target.featureUnitId,
                    uacVersion = target.uacVersion.numeric,
                    targetQ88 = targetQ88,
                    allInterfaces = allInterfaceIds,
                    nonAudioInterfaces = nonAudioInterfaceIds,
                )
            } finally {
                connection.close()
            }

            val wasDirect = resultStr.contains("zero dropout", ignoreCase = true)
            if (resultStr.startsWith("OK:")) {
                if (!wasDirect) {
                    onStatusUpdate("Restoring USB audio driver…")
                    delay(DRIVER_SETTLE_MS)
                }
                UnlockResult(
                    success = true,
                    appliedDb = targetGainDb.coerceIn(-30f, 0f),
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
            abandonTransientAudioFocus(audioManager, focusRequest)
            if (autoPaused) {
                delay(250L)
                resumeExternalPlayback()
            }
        }
    }

    private fun requestTransientAudioFocus(audioManager: AudioManager): AudioFocusRequest? {
        return try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener {}
                .build()
            audioManager.requestAudioFocus(req)
            req
        } catch (_: Exception) {
            null
        }
    }

    private fun abandonTransientAudioFocus(audioManager: AudioManager, req: AudioFocusRequest?) {
        if (req == null) return
        try {
            audioManager.abandonAudioFocusRequest(req)
        } catch (_: Exception) {
        }
    }

    private fun collectUniqueAllInterfaceIds(device: UsbDevice): IntArray {
        val ids = LinkedHashSet<Int>()
        for (i in 0 until device.interfaceCount) {
            ids.add(device.getInterface(i).id)
        }
        return ids.toIntArray()
    }

    private fun collectNonAudioInterfaceIds(device: UsbDevice): IntArray {
        val audioIds = LinkedHashSet<Int>()
        val nonAudioIds = LinkedHashSet<Int>()
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_AUDIO) {
                audioIds.add(iface.id)
            } else {
                nonAudioIds.add(iface.id)
            }
        }
        nonAudioIds.removeAll(audioIds)
        return nonAudioIds.toIntArray()
    }

    private fun enforceSafeSystemVolume(audioManager: AudioManager): Boolean {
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
