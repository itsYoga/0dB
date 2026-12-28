package com.zerodb.audio.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import com.zerodb.audio.audio.ZeroDbNative
import com.zerodb.audio.domain.model.LiveAudioTelemetry
import com.zerodb.audio.domain.model.PlaybackPathState
import com.zerodb.audio.domain.port.AudioEnginePort
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Android platform adapter implementing `AudioEnginePort`.
 * Features:
 * - Opportunistic Android 14+ `MIXER_BEHAVIOR_BIT_PERFECT` probing + graceful Float32/Rubato fallback
 * - True click-free Pause / Resume (triggers 400ms cosine soft fade-in on resume)
 * - Automatic AudioFocus handling (pauses cleanly on phone calls / competing media)
 * - Seamless EOF callback for automatic queue advancement
 */
class AndroidAudioTrackAdapter(private val appContext: Context) : AudioEnginePort {

    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val isRunning = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)

    private var renderThread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private var nativeHandle: Long = 0L
    private var focusRequest: AudioFocusRequest? = null

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> pausePlayback()
        }
    }

    private fun findUsbAudioOutput(): AudioDeviceInfo? {
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }
    }

    private fun requestFocus(attrs: AudioAttributes) {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(audioFocusListener)
            .build()
        focusRequest = req
        audioManager.requestAudioFocus(req)
    }

    private fun abandonFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    override fun startPlayback(
        filePath: String,
        digitalCeilingDb: Double,
        initialAutoEqTxt: String?,
        onCompleted: () -> Unit,
        onError: (String) -> Unit,
    ): PlaybackPathState? {
        stopPlayback()

        if (!ZeroDbNative.isLoaded) {
            onError("Rust native library (libzerodb_ffi.so) not loaded.")
            return null
        }

        val usbDev = findUsbAudioOutput()
        val nativeOutRate = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48_000

        val tempHandle = ZeroDbNative.nativeOpenPlayer(filePath, 0, digitalCeilingDb)
        if (tempHandle == 0L) {
            onError("Failed to decode audio file: $filePath")
            return null
        }
        val trackSr = ZeroDbNative.nativeGetTrackSampleRate(tempHandle)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        var bitPerfectActive = false
        var chosenOutRate = nativeOutRate

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && usbDev != null) {
            val supported = audioManager.getSupportedMixerAttributes(usbDev)
            val bpAttr = supported.firstOrNull { attr ->
                attr.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT &&
                    attr.format.sampleRate == trackSr
            }
            if (bpAttr != null) {
                bitPerfectActive = audioManager.setPreferredMixerAttributes(audioAttributes, usbDev, bpAttr)
                if (bitPerfectActive) chosenOutRate = trackSr
            }
        }

        nativeHandle = if (chosenOutRate != trackSr) {
            ZeroDbNative.nativeClosePlayer(tempHandle)
            ZeroDbNative.nativeOpenPlayer(filePath, chosenOutRate, digitalCeilingDb)
        } else {
            tempHandle
        }

        if (nativeHandle == 0L) {
            onError("Failed to initialize Rust playback pipeline at ${chosenOutRate}Hz")
            return null
        }

        if (!initialAutoEqTxt.isNullOrBlank()) {
            ZeroDbNative.nativeApplyAutoEqTxt(nativeHandle, initialAutoEqTxt)
        }

        val minBufBytes = AudioTrack.getMinBufferSize(
            chosenOutRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_FLOAT,
        ).coerceAtLeast(4096 * 4)

        val track = AudioTrack.Builder()
            .setAudioAttributes(audioAttributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(chosenOutRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            )
            .setBufferSizeInBytes(minBufBytes * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        if (usbDev != null) {
            track.setPreferredDevice(usbDev)
        }

        requestFocus(audioAttributes)
        audioTrack = track
        isPaused.set(false)
        isRunning.set(true)
        track.play()

        renderThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val pcmBuf = FloatArray(1024 * 2)
            var reachedEof = false

            while (isRunning.get()) {
                if (isPaused.get()) {
                    try {
                        Thread.sleep(25)
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }

                val handle = nativeHandle
                if (handle == 0L) break

                val frames = ZeroDbNative.nativeRenderF32(handle, pcmBuf)
                if (frames <= 0) {
                    reachedEof = true
                    isRunning.set(false)
                    break
                }
                track.write(pcmBuf, 0, frames * 2, AudioTrack.WRITE_BLOCKING)
            }

            if (reachedEof) {
                onCompleted()
            }
        }, "0dB-AudioRender").apply { start() }

        return PlaybackPathState(
            deviceName = usbDev?.productName?.toString() ?: "Phone Speaker / Default Output",
            trackSampleRate = trackSr,
            outputSampleRate = chosenOutRate,
            isBitPerfectActive = bitPerfectActive,
            isUsbDevice = usbDev != null,
        )
    }

    override fun pausePlayback() {
        if (!isRunning.get()) return
        isPaused.set(true)
        try {
            audioTrack?.pause()
        } catch (_: IllegalStateException) {
        }
    }

    override fun resumePlayback() {
        if (!isRunning.get()) return
        val h = nativeHandle
        if (h != 0L) ZeroDbNative.nativeTriggerSoftFadeIn(h)
        isPaused.set(false)
        try {
            audioTrack?.play()
        } catch (_: IllegalStateException) {
        }
    }

    override fun stopPlayback() {
        isRunning.set(false)
        isPaused.set(false)
        renderThread?.interrupt()
        renderThread?.join(500)
        renderThread = null

        audioTrack?.let {
            try {
                it.pause()
                it.flush()
                it.release()
            } catch (_: IllegalStateException) {
            }
        }
        audioTrack = null
        abandonFocus()

        if (nativeHandle != 0L) {
            ZeroDbNative.nativeClosePlayer(nativeHandle)
            nativeHandle = 0L
        }
    }

    override fun seekSeconds(seconds: Double) {
        val h = nativeHandle
        if (h != 0L) ZeroDbNative.nativeSeekSeconds(h, seconds)
    }

    override fun applyAutoEqTxt(eqTxt: String): Double {
        val h = nativeHandle
        return if (h != 0L) ZeroDbNative.nativeApplyAutoEqTxt(h, eqTxt) else 0.0
    }

    override fun setPeqBypass(bypass: Boolean) {
        val h = nativeHandle
        if (h != 0L) ZeroDbNative.nativeSetPeqBypass(h, bypass)
    }

    override fun triggerSoftFadeIn() {
        val h = nativeHandle
        if (h != 0L) ZeroDbNative.nativeTriggerSoftFadeIn(h)
    }

    override fun pollTelemetry(): LiveAudioTelemetry {
        val h = nativeHandle
        if (h == 0L || !isRunning.get()) return LiveAudioTelemetry()
        val paused = isPaused.get()
        return LiveAudioTelemetry(
            positionSec = ZeroDbNative.nativeGetPositionSeconds(h),
            durationSec = ZeroDbNative.nativeGetDurationSeconds(h),
            peakLDb = if (paused) -96.0 else ZeroDbNative.nativeGetPeakDbL(h),
            peakRDb = if (paused) -96.0 else ZeroDbNative.nativeGetPeakDbR(h),
            clippedSamples = ZeroDbNative.nativeGetClippedSamples(h),
        )
    }
}
