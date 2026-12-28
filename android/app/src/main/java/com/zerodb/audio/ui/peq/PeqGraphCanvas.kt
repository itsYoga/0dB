package com.zerodb.audio.ui.peq

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.zerodb.audio.ui.theme.MonoReadoutStyle
import com.zerodb.audio.ui.theme.ZeroDbColors
import kotlin.math.hypot

private val GRID_FREQS = doubleArrayOf(20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10000.0, 20000.0)
private val GRID_DBS = doubleArrayOf(12.0, 6.0, 0.0, -6.0, -12.0)
private const val DB_RANGE = 14.0 // +/- 14 dB full vertical span

/**
 * Interactive logarithmic 20 Hz - 20 kHz PEQ response canvas (FabFilter Pro-Q inspired).
 * Supports direct node tap-to-select and drag-to-adjust (X = log Frequency, Y = Gain dB).
 */
@Composable
fun PeqGraphCanvas(
    bands: List<PeqBandUi>,
    selectedBandId: Int?,
    bypassed: Boolean,
    onSelectBand: (Int) -> Unit,
    onUpdateBand: (Int, Double, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentBands by rememberUpdatedState(bands)
    val currentSelected by rememberUpdatedState(selectedBandId)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .background(ZeroDbColors.ChassisSurface, RoundedCornerShape(16.dp))
            .border(0.5.dp, ZeroDbColors.HairlineBorder, RoundedCornerShape(16.dp)),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp)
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

            // 1. Hairline logarithmic frequency grid
            for (f in GRID_FREQS) {
                val x = PeqMath.freqToNormX(f) * w
                drawLine(
                    color = ZeroDbColors.SubtleGrid,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1f,
                )
            }

            // 2. Horizontal dB reference lines (0 dB slightly brighter)
            for (db in GRID_DBS) {
                val y = dbToY(db, h)
                drawLine(
                    color = if (db == 0.0) ZeroDbColors.HairlineBorder else ZeroDbColors.SubtleGrid,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (db == 0.0) 1.5f else 1f,
                )
            }

            // 3. Composite PEQ response curve (240 horizontal sample points)
            val curvePath = Path()
            val fillPath = Path()
            val steps = 240
            for (i in 0..steps) {
                val nx = i.toFloat() / steps
                val freq = PeqMath.normXToFreq(nx)
                val mag = if (bypassed) 0.0 else PeqMath.compositeMagnitudeDb(currentBands, freq)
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

            val strokeColor = if (bypassed) ZeroDbColors.TextMuted else ZeroDbColors.SignalAmber
            if (!bypassed) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(ZeroDbColors.SignalAmberDim, Color.Transparent),
                        startY = 0f,
                        endY = h,
                    ),
                )
            }
            drawPath(
                path = curvePath,
                color = strokeColor,
                style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // 4. Band control nodes
            for (band in currentBands) {
                val x = PeqMath.freqToNormX(band.freqHz) * w
                val y = dbToY(band.gainDb, h).coerceIn(6f, h - 6f)
                val isSelected = band.id == currentSelected
                val nodeColor = when {
                    !band.enabled || bypassed -> ZeroDbColors.TextMuted
                    isSelected -> ZeroDbColors.SignalAmber
                    else -> ZeroDbColors.TextPrimary
                }

                if (isSelected) {
                    // Subtle crosshair for precision alignment
                    drawLine(
                        color = ZeroDbColors.SignalAmber.copy(alpha = 0.25f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1f,
                    )
                    drawCircle(
                        color = ZeroDbColors.SignalAmber.copy(alpha = 0.22f),
                        radius = 16f,
                        center = Offset(x, y),
                    )
                }

                drawCircle(
                    color = ZeroDbColors.ObsidianBg,
                    radius = if (isSelected) 8.5f else 6.5f,
                    center = Offset(x, y),
                )
                drawCircle(
                    color = nodeColor,
                    radius = if (isSelected) 8.5f else 6.5f,
                    center = Offset(x, y),
                    style = Stroke(width = if (isSelected) 2.5f else 1.8f),
                )
            }
        }

        // Minimal corner scale labels
        Text(
            text = "+12 dB",
            style = MonoReadoutStyle.copy(fontSize = 9.sp, color = ZeroDbColors.TextMuted),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 8.dp, top = 4.dp),
        )
        Text(
            text = "-12 dB",
            style = MonoReadoutStyle.copy(fontSize = 9.sp, color = ZeroDbColors.TextMuted),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 8.dp, bottom = 4.dp),
        )
        Text(
            text = "20 Hz — 20 kHz",
            style = MonoReadoutStyle.copy(fontSize = 9.sp, color = ZeroDbColors.TextMuted),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = 4.dp),
        )
    }
}

private fun dbToY(db: Double, height: Float): Float {
    val norm = ((DB_RANGE - db) / (2.0 * DB_RANGE)).toFloat()
    return norm * height
}

private fun yToDb(y: Float, height: Float): Double {
    val norm = (y / height).coerceIn(0f, 1f)
    return DB_RANGE - (norm * 2.0 * DB_RANGE)
}
