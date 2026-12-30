package com.zerodb.audio.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

enum class SweepChannel(val label: String) {
    BOTH("L + R"),
    LEFT("Left"),
    RIGHT("Right"),
}

/**
 * Click-free, phase-continuous 48 kHz Float32 sine oscillator for 60-second personal
 * ear-canal resonance peak calibration (2 kHz – 12 kHz).
 *
 * Uses smooth per-sample frequency & gain slewing plus conservative default amplitude (-26 dBFS)
 * so high-sensitivity IEMs (e.g. Monarch MKIV) never experience clicks or acoustic blasts.
 */
class EarCanalSweepEngine {

    companion object {
        private const val SAMPLE_RATE = 48_000
        private const val FRAMES_PER_CHUNK = 512
        private const val TWO_PI = 2.0 * PI
    }

    @Volatile
    private var running = false

    @Volatile
    private var targetFreqHz: Double = 6000.0

    @Volatile
    private var targetLevelDbfs: Double = -26.0

    @Volatile
    private var channel: SweepChannel = SweepChannel.BOTH

    private var worker: Thread? = null

    fun isPlaying(): Boolean = running

    fun setFrequencyHz(hz: Double) {
        targetFreqHz = hz.coerceIn(1500.0, 14_000.0)
    }

    fun setLevelDbfs(dbfs: Double) {
        // Hard safety ceiling at -14 dBFS so sine sweeps cannot damage hearing
        targetLevelDbfs = dbfs.coerceIn(-40.0, -14.0)
    }

    fun setChannel(ch: SweepChannel) {
        channel = ch
    }

    @Synchronized
    fun start() {
        if (running) return
        running = true
        worker = thread(name = "ZeroDbEarSweep", priority = Thread.MAX_PRIORITY) {
            renderLoop()
        }
    }

    @Synchronized
    fun stop() {
        running = false
        try {
            worker?.join(350L)
        } catch (_: InterruptedException) {
        }
        worker = null
    }

    private fun renderLoop() {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_FLOAT,
        ).coerceAtLeast(FRAMES_PER_CHUNK * 8)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            running = false
            return
        }

        val buffer = FloatArray(FRAMES_PER_CHUNK * 2)
        var phase = 0.0
        var smoothFreq = targetFreqHz
        var smoothAmp = 0.0

        try {
            track.play()
            while (running) {
                val goalFreq = targetFreqHz
                val goalAmp = 10.0.pow(targetLevelDbfs / 20.0)
                val ch = channel

                for (i in 0 until FRAMES_PER_CHUNK) {
                    smoothFreq += (goalFreq - smoothFreq) * 0.004
                    smoothAmp += (goalAmp - smoothAmp) * 0.003
                    phase += TWO_PI * smoothFreq / SAMPLE_RATE
                    if (phase >= TWO_PI) phase -= TWO_PI

                    val s = (sin(phase) * smoothAmp).toFloat()
                    buffer[i * 2] = if (ch == SweepChannel.RIGHT) 0f else s
                    buffer[i * 2 + 1] = if (ch == SweepChannel.LEFT) 0f else s
                }
                track.write(buffer, 0, buffer.size, AudioTrack.WRITE_BLOCKING)
            }

            // Smooth 10ms fade-out tail to guarantee zero click on stop
            for (i in 0 until FRAMES_PER_CHUNK) {
                val fade = 1.0 - (i.toDouble() / FRAMES_PER_CHUNK)
                phase += TWO_PI * smoothFreq / SAMPLE_RATE
                if (phase >= TWO_PI) phase -= TWO_PI
                val s = (sin(phase) * smoothAmp * fade).toFloat()
                buffer[i * 2] = if (channel == SweepChannel.RIGHT) 0f else s
                buffer[i * 2 + 1] = if (channel == SweepChannel.LEFT) 0f else s
            }
            track.write(buffer, 0, buffer.size, AudioTrack.WRITE_BLOCKING)
            track.stop()
        } catch (_: Exception) {
        } finally {
            try {
                track.release()
            } catch (_: Exception) {
            }
        }
    }
}
