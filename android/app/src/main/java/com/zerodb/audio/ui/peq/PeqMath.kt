package com.zerodb.audio.ui.peq

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tan

enum class PeqFilterKind(val code: String, val label: String) {
    PEAK("PK", "Peak"),
    LOW_SHELF("LSC", "Low Shelf"),
    HIGH_SHELF("HSC", "High Shelf"),
    LOW_PASS("LP", "Low Pass"),
    HIGH_PASS("HP", "High Pass"),
}

data class PeqBandUi(
    val id: Int,
    val enabled: Boolean = true,
    val type: PeqFilterKind = PeqFilterKind.PEAK,
    val freqHz: Double = 1000.0,
    val gainDb: Double = 0.0,
    val q: Double = 1.41,
)

/**
 * Exact bilinear-warped TPT SVF magnitude response evaluator matching `crates/zerodb-dsp/src/svf.rs`.
 * Used for real-time 60/120fps frequency response plotting in Compose Canvas.
 */
object PeqMath {
    const val MIN_FREQ = 20.0
    const val MAX_FREQ = 20_000.0

    fun bandMagnitudeDb(band: PeqBandUi, evalFreqHz: Double, sampleRate: Double = 48_000.0): Double {
        if (!band.enabled) return 0.0
        val sr = sampleRate.coerceAtLeast(8_000.0)
        val nyquist = sr * 0.495
        val fc = band.freqHz.coerceIn(5.0, nyquist)
        val q = band.q.coerceIn(0.05, 40.0)
        val a = 10.0.pow(band.gainDb / 40.0)

        val w = tan(PI * evalFreqHz.coerceIn(1.0, nyquist) / sr)
        val g = tan(PI * fc / sr)

        val numRe: Double
        val numIm: Double
        val denRe: Double
        val denIm: Double

        when (band.type) {
            PeqFilterKind.PEAK -> {
                val k = 1.0 / (q * a)
                val common = g * g - w * w
                numRe = common
                numIm = g * k * a * a * w
                denRe = common
                denIm = g * k * w
            }
            PeqFilterKind.LOW_SHELF -> {
                val gs = g / sqrt(a)
                val k = 1.0 / q
                numRe = gs * gs * a * a - w * w
                numIm = gs * k * a * w
                denRe = gs * gs - w * w
                denIm = gs * k * w
            }
            PeqFilterKind.HIGH_SHELF -> {
                val gs = g * sqrt(a)
                val k = 1.0 / q
                numRe = gs * gs - a * a * w * w
                numIm = gs * k * a * w
                denRe = gs * gs - w * w
                denIm = gs * k * w
            }
            PeqFilterKind.LOW_PASS -> {
                val k = 1.0 / q
                numRe = g * g
                numIm = 0.0
                denRe = g * g - w * w
                denIm = g * k * w
            }
            PeqFilterKind.HIGH_PASS -> {
                val k = 1.0 / q
                numRe = -w * w
                numIm = 0.0
                denRe = g * g - w * w
                denIm = g * k * w
            }
        }

        val numSq = numRe * numRe + numIm * numIm
        val denSq = max(denRe * denRe + denIm * denIm, 1e-30)
        return 10.0 * log10(max(numSq / denSq, 1e-30))
    }

    fun compositeMagnitudeDb(
        bands: List<PeqBandUi>,
        evalFreqHz: Double,
        sampleRate: Double = 48_000.0,
        macroTiltDbPerOct: Double = 0.0,
        macroBassShelfDb: Double = 0.0,
    ): Double {
        var sum = 0.0
        for (b in bands) {
            sum += bandMagnitudeDb(b, evalFreqHz, sampleRate)
        }
        // B&K 5128 / JM-1 style non-destructive Spectral Tilt pivoted at 1,000 Hz
        if (kotlin.math.abs(macroTiltDbPerOct) > 0.01) {
            val fClamped = evalFreqHz.coerceIn(60.0, 14_000.0)
            val octavesFrom1k = ln(fClamped / 1000.0) / ln(2.0)
            sum += macroTiltDbPerOct * octavesFrom1k
        }
        // Non-destructive 105 Hz Q=0.71 Sub-Bass Shelf overlay
        if (kotlin.math.abs(macroBassShelfDb) > 0.01) {
            val shelf = PeqBandUi(
                id = -1,
                enabled = true,
                type = PeqFilterKind.LOW_SHELF,
                freqHz = 105.0,
                gainDb = macroBassShelfDb,
                q = 0.71,
            )
            sum += bandMagnitudeDb(shelf, evalFreqHz, sampleRate)
        }
        return sum
    }

    fun freqToNormX(freqHz: Double): Float {
        val logMin = ln(MIN_FREQ)
        val logMax = ln(MAX_FREQ)
        return ((ln(freqHz.coerceIn(MIN_FREQ, MAX_FREQ)) - logMin) / (logMax - logMin)).toFloat()
    }

    fun normXToFreq(normX: Float): Double {
        val logMin = ln(MIN_FREQ)
        val logMax = ln(MAX_FREQ)
        return exp(logMin + normX.coerceIn(0f, 1f) * (logMax - logMin))
    }

    fun toParametricEqTxt(bands: List<PeqBandUi>): String {
        val sb = StringBuilder()
        bands.forEachIndexed { index, b ->
            val state = if (b.enabled) "ON" else "OFF"
            sb.append("Filter ${index + 1}: $state ${b.type.code} Fc ${"%.1f".format(b.freqHz)} Hz Gain ${"%.2f".format(b.gainDb)} dB Q ${"%.2f".format(b.q)}\n")
        }
        return sb.toString()
    }

    fun parseParametricEqTxt(input: String): List<PeqBandUi> {
        val out = mutableListOf<PeqBandUi>()
        var nextId = 1
        input.lines().forEach { raw ->
            val line = raw.trim()
            if (!line.startsWith("Filter")) return@forEach
            val body = line.substringAfter(':', "").trim()
            val tokens = body.split(Regex("\\s+"))
            if (tokens.size < 4) return@forEach

            val enabled = tokens[0].equals("ON", ignoreCase = true)
            val kind = when (tokens[1].uppercase()) {
                "PK", "PEQ" -> PeqFilterKind.PEAK
                "LSC", "LS", "LSQ" -> PeqFilterKind.LOW_SHELF
                "HSC", "HS", "HSQ" -> PeqFilterKind.HIGH_SHELF
                "LP", "LPQ" -> PeqFilterKind.LOW_PASS
                "HP", "HPQ" -> PeqFilterKind.HIGH_PASS
                else -> return@forEach
            }
            var fc: Double? = null
            var gain = 0.0
            var q = 0.71
            var i = 2
            while (i + 1 < tokens.size) {
                when (tokens[i]) {
                    "Fc" -> { fc = tokens[i + 1].toDoubleOrNull(); i += 2 }
                    "Gain" -> { gain = tokens[i + 1].toDoubleOrNull() ?: gain; i += 2 }
                    "Q" -> { q = tokens[i + 1].toDoubleOrNull() ?: q; i += 2 }
                    else -> i++
                }
            }
            if (fc != null) {
                out += PeqBandUi(nextId++, enabled, kind, fc, gain, q)
            }
        }
        return out
    }

    fun monarchMk4Standard(): List<PeqBandUi> = listOf(
        PeqBandUi(1, true, PeqFilterKind.LOW_SHELF, 85.0, 1.0, 0.71),
        PeqBandUi(2, true, PeqFilterKind.PEAK, 220.0, -0.6, 1.40),
        PeqBandUi(3, true, PeqFilterKind.PEAK, 2800.0, -1.0, 2.20),
        PeqBandUi(4, true, PeqFilterKind.PEAK, 5600.0, -0.8, 3.50),
        PeqBandUi(5, true, PeqFilterKind.HIGH_SHELF, 11000.0, 0.6, 0.71),
    )

    fun monarchMk4Rumble(): List<PeqBandUi> = listOf(
        PeqBandUi(1, true, PeqFilterKind.LOW_SHELF, 65.0, 0.5, 0.71),
        PeqBandUi(2, true, PeqFilterKind.PEAK, 250.0, -1.5, 1.20),
        PeqBandUi(3, true, PeqFilterKind.PEAK, 3200.0, 0.8, 2.00),
        PeqBandUi(4, true, PeqFilterKind.HIGH_SHELF, 12000.0, 0.5, 0.71),
    )
}
