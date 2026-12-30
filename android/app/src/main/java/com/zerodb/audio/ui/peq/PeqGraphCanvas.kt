package com.zerodb.audio.ui.peq

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.ui.theme.AppleColors
import com.zerodb.audio.ui.theme.TabularNumberStyle
import kotlin.math.hypot

private val GRID_FREQS = doubleArrayOf(20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10000.0, 20000.0)
private val GRID_DBS = doubleArrayOf(12.0, 6.0, 0.0, -6.0, -12.0)
private const val DB_RANGE = 14.0

/**
 * Clean Apple-minimal interactive 20 Hz - 20 kHz logarithmic PEQ response graph.
 * Designed to sit cleanly inside an `AppleGroupedCard` with zero double-borders.
 */
@Composable
fun PeqGraphCanvas(
    bands: List<PeqBandUi>,
    selectedBandId: Int?,
    enabled: Boolean,
    macroTiltDbPerOct: Double = 0.0,
    macroBassShelfDb: Double = 0.0,
    onSelectBand: (Int) -> Unit,
    onUpdateBand: (Int, Double, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentBands by rememberUpdatedState(bands)
    val currentSelected by rememberUpdatedState(selectedBandId)
    val currentTilt by rememberUpdatedState(macroTiltDbPerOct)
    val currentBass by rememberUpdatedState(macroBassShelfDb)

    // Hoist Composable theme colors before non-Composable Canvas draw block
    val gridColor = AppleColors.SubtleGrid
    val zeroLineColor = AppleColors.Separator
    val accentColor = AppleColors.SystemBlue
    val accentFillColor = AppleColors.SystemBlueFill
    val surfaceColor = AppleColors.SecondarySurface
    val labelPrimaryColor = AppleColors.LabelPrimary
    val labelTertiaryColor = AppleColors.LabelTertiary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(225.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 26.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val hit = currentBands.minByOrNull { b ->
                            val bx = PeqMath.freqToNormX(b.freqHz) * w
                            val by = dbToY(b.gainDb, h)
                            hypot(offset.x - bx, offset.y - by)
                        }
                        if (hit != null) {
                            val bx = PeqMath.freqToNormX(hit.freqHz) * w
                            val by = dbToY(hit.gainDb, h)
                            if (hypot(offset.x - bx, offset.y - by) < 56f) {
                                onSelectBand(hit.id)
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        val activeId = currentSelected ?: return@detectDragGestures
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val newFreq = PeqMath.normXToFreq((change.position.x / w).coerceIn(0f, 1f))
                        val newGain = yToDb(change.position.y, h).coerceIn(-12.0, 12.0)
                        onUpdateBand(activeId, newFreq, newGain)
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val zeroY = dbToY(0.0, h)

            for (f in GRID_FREQS) {
                val x = PeqMath.freqToNormX(f) * w
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            }

            for (db in GRID_DBS) {
                val y = dbToY(db, h)
                drawLine(
                    color = if (db == 0.0) zeroLineColor else gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (db == 0.0) 1.5f else 1f,
                )
            }

            val curvePath = Path()
            val fillPath = Path()
            val steps = 220
            for (i in 0..steps) {
                val nx = i.toFloat() / steps
                val freq = PeqMath.normXToFreq(nx)
                val mag = if (!enabled) {
                    0.0
                } else {
                    PeqMath.compositeMagnitudeDb(
                        bands = currentBands,
                        evalFreqHz = freq,
                        macroTiltDbPerOct = currentTilt,
                        macroBassShelfDb = currentBass,
                    )
                }
                val x = nx * w
                val y = dbToY(mag, h).coerceIn(0f, h)
                if (i == 0) {
                    curvePath.moveTo(x, y)
                    fillPath.moveTo(x, zeroY)
                    fillPath.lineTo(x, y)
                } else {
                    curvePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, zeroY)
            fillPath.close()

            val strokeColor = if (enabled) accentColor else labelTertiaryColor
            if (enabled) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(accentFillColor, Color.Transparent),
                        startY = 0f,
                        endY = h,
                    ),
                )
            }
            drawPath(
                path = curvePath,
                color = strokeColor,
                style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            for (band in currentBands) {
                val x = PeqMath.freqToNormX(band.freqHz) * w
                val y = dbToY(band.gainDb, h).coerceIn(6f, h - 6f)
                val isSelected = band.id == currentSelected

                if (isSelected && enabled) {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.22f),
                        radius = 15f,
                        center = Offset(x, y),
                    )
                }

                drawCircle(
                    color = surfaceColor,
                    radius = if (isSelected) 7.5f else 5.5f,
                    center = Offset(x, y),
                )
                drawCircle(
                    color = when {
                        !enabled || !band.enabled -> labelTertiaryColor
                        isSelected -> accentColor
                        else -> labelPrimaryColor
                    },
                    radius = if (isSelected) 7.5f else 5.5f,
                    center = Offset(x, y),
                    style = Stroke(width = if (isSelected) 2.5f else 1.8f),
                )
            }
        }

        Text(
            text = "+12 dB",
            style = TabularNumberStyle.copy(fontSize = 10.sp, color = labelTertiaryColor),
            modifier = Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 7.dp),
        )
        Text(
            text = "-12 dB",
            style = TabularNumberStyle.copy(fontSize = 10.sp, color = labelTertiaryColor),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 24.dp),
        )

        // Pro-Q style crisp logarithmic frequency axis labels
        androidx.compose.foundation.layout.Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
        ) {
            listOf("20 Hz", "100", "500", "1 kHz", "5k", "20 kHz").forEach { lbl ->
                Text(
                    text = lbl,
                    style = TabularNumberStyle.copy(fontSize = 10.sp, color = labelTertiaryColor),
                )
            }
        }
    }
}

private fun dbToY(db: Double, height: Float): Float = ((DB_RANGE - db) / (2.0 * DB_RANGE)).toFloat() * height
private fun yToDb(y: Float, height: Float): Double = DB_RANGE - ((y / height).coerceIn(0f, 1f) * 2.0 * DB_RANGE)
