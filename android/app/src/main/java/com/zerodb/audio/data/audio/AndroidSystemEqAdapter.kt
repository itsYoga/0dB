package com.zerodb.audio.data.audio

import android.media.audiofx.DynamicsProcessing
import com.zerodb.audio.domain.model.SystemEqStatus
import com.zerodb.audio.domain.port.SystemEqPort

/**
 * System-wide Parametric EQ adapter for Spotify, Tidal, Apple Music, and YouTube Music
 * powered by Android's native `DynamicsProcessing` API (31-band ISO 1/3-octave PostEQ +
 * Auto Preamp input gain + Anti-Blast Output Limiter).
 *
 * Dual-hook strategy:
 * 1. Automatically binds to broadcast audio sessions (`ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION`),
 *    which Spotify & YouTube Music emit natively.
 * 2. Optional Global Mix fallback (`audioSessionId = 0`, Legacy Mode) for Tidal / other players.
 */
class AndroidSystemEqAdapter : SystemEqPort {

    companion object {
        val ISO_31_FREQS = floatArrayOf(
            20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f,
            200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f,
            2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f,
            20000f,
        )
    }

    private var dp: DynamicsProcessing? = null
    private var activeSessionId: Int? = null
    private var activeAppName: String? = null
    private var globalMixFallback: Boolean = true

    private var lastEnabled: Boolean = false
    private var lastPreampDb: Double = 0.0
    private var lastCeilingDb: Double = 0.0
    private var lastGains31: FloatArray = FloatArray(ISO_31_FREQS.size)

    override fun onExternalAudioSessionOpened(sessionId: Int, packageName: String?) {
        if (sessionId <= 0) return
        activeSessionId = sessionId
        activeAppName = friendlyAppName(packageName)
        rebindAndApply()
    }

    override fun onExternalAudioSessionClosed(sessionId: Int) {
        if (activeSessionId == sessionId) {
            activeSessionId = null
            activeAppName = null
            rebindAndApply()
        }
    }

    override fun setGlobalMixFallback(enabled: Boolean) {
        globalMixFallback = enabled
        rebindAndApply()
    }

    override fun applyParametricCurve(
        enabled: Boolean,
        preampDb: Double,
        ceilingDb: Double,
        bandGains31Db: FloatArray,
    ): SystemEqStatus {
        lastEnabled = enabled
        lastPreampDb = preampDb
        lastCeilingDb = ceilingDb
        lastGains31 = bandGains31Db.copyOf(ISO_31_FREQS.size)

        if (!enabled) {
            // Release DynamicsProcessing completely when EQ is disabled so streaming audio is 100% untouched
            releaseEffectOnly()
            return currentStatus()
        }

        if (dp == null) {
            rebindAndApply()
        } else {
            pushParametersToEffect()
        }
        return currentStatus()
    }

    private fun rebindAndApply() {
        releaseEffectOnly()
        if (!lastEnabled) return

        val targetSession = activeSessionId ?: if (globalMixFallback) 0 else null
        if (targetSession == null) return

        try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,       // Stereo
                false,   // PreEQ unused
                0,
                false,   // MBC unused
                0,
                true,    // PostEQ enabled (31 ISO bands)
                ISO_31_FREQS.size,
                true,    // Output Limiter enabled (Anti-Blast ceiling)
            ).build()

            val instance = DynamicsProcessing(0, targetSession, config)
            dp = instance
            pushParametersToEffect()
        } catch (_: Exception) {
            releaseEffectOnly()
        }
    }

    private fun pushParametersToEffect() {
        val effect = dp ?: return
        try {
            effect.enabled = lastEnabled
            effect.setInputGainAllChannelsTo(lastPreampDb.toFloat().coerceIn(-24f, 6f))

            val eq = DynamicsProcessing.Eq(true, lastEnabled, ISO_31_FREQS.size)
            for (i in ISO_31_FREQS.indices) {
                eq.setBand(i, DynamicsProcessing.EqBand(true, ISO_31_FREQS[i], lastGains31[i].coerceIn(-18f, 18f)))
            }
            effect.setPostEqAllChannelsTo(eq)

            val ceilingEnabled = lastCeilingDb < -0.1
            val limiter = DynamicsProcessing.Limiter(
                true,
                ceilingEnabled,
                0,
                1.0f,   // 1 ms attack
                60.0f,  // 60 ms release
                10.0f,  // 10:1 protective ratio
                lastCeilingDb.toFloat().coerceIn(-24f, 0f),
                0.0f,
            )
            effect.setLimiterAllChannelsTo(limiter)
        } catch (_: Exception) {
        }
    }

    override fun currentStatus(): SystemEqStatus {
        val hasEffect = dp != null
        val sid = activeSessionId
        return when {
            sid != null && hasEffect -> SystemEqStatus(
                attachedAppName = activeAppName ?: "Streaming App",
                activeSessionId = sid,
                isGlobalMixFallback = false,
                isActive = lastEnabled,
                detailText = "Attached to ${activeAppName ?: "Audio Session"} (#$sid)",
            )
            globalMixFallback && hasEffect -> SystemEqStatus(
                attachedAppName = "System Audio (Global)",
                activeSessionId = 0,
                isGlobalMixFallback = true,
                isActive = lastEnabled,
                detailText = "Active on Global Output Mix (Spotify / Tidal)",
            )
            else -> SystemEqStatus(
                attachedAppName = null,
                activeSessionId = null,
                isGlobalMixFallback = globalMixFallback,
                isActive = false,
                detailText = "Play Spotify, Tidal, or Apple Music to attach EQ",
            )
        }
    }

    private fun releaseEffectOnly() {
        try {
            dp?.enabled = false
            dp?.release()
        } catch (_: Exception) {
        }
        dp = null
    }

    override fun release() {
        releaseEffectOnly()
        activeSessionId = null
        activeAppName = null
    }

    private fun friendlyAppName(pkg: String?): String {
        if (pkg.isNullOrBlank()) return "Streaming App"
        return when {
            pkg.contains("spotify", true) -> "Spotify"
            pkg.contains("tidal", true) -> "TIDAL"
            pkg.contains("apple.android.music", true) -> "Apple Music"
            pkg.contains("youtube.music", true) -> "YouTube Music"
            pkg.contains("youtube", true) -> "YouTube"
            pkg.contains("qobuz", true) -> "Qobuz"
            pkg.contains("amazon.mp3", true) -> "Amazon Music"
            else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }
}
