package com.zerodb.audio.ui.peq

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.ui.theme.AppleColors
import com.zerodb.audio.ui.theme.TabularNumberStyle
import kotlin.math.abs
import kotlin.math.hypot

private val GRID_FREQS = doubleArrayOf(20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10000.0, 20000.0)
private val GRID_DBS = doubleArrayOf(12.0, 6.0, 0.0, -6.0, -12.0)
private const val DB_RANGE = 14.0

/**
 * Direct-Manipulation Audiophile 20 Hz – 20 kHz Logarithmic PEQ Graph (inspired by FabFilter Pro-Q):
 * - 1-motion grab & drag (auto-selects nearest node within 76px on drag start)
 * - Double-tap any node to reset its gain cleanly to 0.0 dB with haptic confirmation
 * - Soft magnetic 0.0 dB detent snap + haptic tick while dragging
 * - Projected precision crosshairs + floating top-center Drag HUD pill (zero thumb occlusion)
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
    val haptic = LocalHapticFeedback.current

    var draggingBandId by remember { mutableStateOf<Int?>(null) }
    var snappedAtZero by remember { mutableStateOf(false) }

    val gridColor = AppleColors.SubtleGrid
    val zeroLineColor = AppleColors.Separator
    val accentColor = AppleColors.SystemBlue
    val accentFillColor = AppleColors.SystemBlueFill
    val surfaceColor = AppleColors.SecondarySurface
    val labelPrimaryColor = AppleColors.LabelPrimary
    val labelTertiaryColor = AppleColors.LabelTertiary

    val draggedBand = draggingBandId?.let { id -> bands.firstOrNull { it.id == id } }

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
                    detectTapGestures(
                        onTap = { offset ->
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
                                if (hypot(offset.x - bx, offset.y - by) < 72f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectBand(hit.id)
                                }
                            }
                        },
                        onDoubleTap = { offset ->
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
                                if (hypot(offset.x - bx, offset.y - by) < 72f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSelectBand(hit.id)
                                    onUpdateBand(hit.id, hit.freqHz, 0.0)
                                }
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val hit = currentBands.minByOrNull { b ->
                                val bx = PeqMath.freqToNormX(b.freqHz) * w
                                val by = dbToY(b.gainDb, h)
                                hypot(startOffset.x - bx, startOffset.y - by)
                            }
                            val targetId = if (hit != null) {
                                val bx = PeqMath.freqToNormX(hit.freqHz) * w
                                val by = dbToY(hit.gainDb, h)
                                if (hypot(startOffset.x - bx, startOffset.y - by) < 84f) hit.id else currentSelected
                            } else {
                                currentSelected
                            }
                            if (targetId != null) {
                                draggingBandId = targetId
                                snappedAtZero = false
                                onSelectBand(targetId)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = { draggingBandId = null },
                        onDragCancel = { draggingBandId = null },
                    ) { change, _ ->
                        val activeId = draggingBandId ?: currentSelected ?: return@detectDragGestures
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val newFreq = PeqMath.normXToFreq((change.position.x / w).coerceIn(0f, 1f))
                        var newGain = yToDb(change.position.y, h).coerceIn(-12.0, 12.0)

                        // Soft magnetic 0.0 dB snap detent
                        if (abs(newGain) < 0.30) {
                            newGain = 0.0
                            if (!snappedAtZero) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                snappedAtZero = true
                            }
                        } else {
                            snappedAtZero = false
                        }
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

            // Precision dashed crosshairs when dragging a band node
            val activeDrag = draggingBandId?.let { id -> currentBands.firstOrNull { it.id == id } }
            if (activeDrag != null && enabled) {
                val dx = PeqMath.freqToNormX(activeDrag.freqHz) * w
                val dy = dbToY(activeDrag.gainDb, h).coerceIn(6f, h - 6f)
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                drawLine(
                    color = accentColor.copy(alpha = 0.45f),
                    start = Offset(dx, 0f),
                    end = Offset(dx, h),
                    strokeWidth = 1.25f,
                    pathEffect = dash,
                )
                drawLine(
                    color = accentColor.copy(alpha = 0.45f),
                    start = Offset(0f, dy),
                    end = Offset(w, dy),
                    strokeWidth = 1.25f,
                    pathEffect = dash,
                )
            }

            for (band in currentBands) {
                val x = PeqMath.freqToNormX(band.freqHz) * w
                val y = dbToY(band.gainDb, h).coerceIn(6f, h - 6f)
                val isSelected = band.id == currentSelected
                val isDraggingThis = band.id == draggingBandId

                if (isSelected && enabled) {
                    drawCircle(
                        color = accentColor.copy(alpha = if (isDraggingThis) 0.28f else 0.18f),
                        radius = if (isDraggingThis) 20f else 15f,
                        center = Offset(x, y),
                    )
                }

                drawCircle(
                    color = surfaceColor,
                    radius = if (isDraggingThis) 9f else if (isSelected) 7.5f else 5.5f,
                    center = Offset(x, y),
                )
                drawCircle(
                    color = when {
                        !enabled || !band.enabled -> labelTertiaryColor
                        isSelected -> accentColor
                        else -> labelPrimaryColor
                    },
                    radius = if (isDraggingThis) 9f else if (isSelected) 7.5f else 5.5f,
                    center = Offset(x, y),
                    style = Stroke(width = if (isSelected) 2.5f else 1.8f),
                )
            }
        }

        // Top-left & bottom-left dB range indicators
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

        // Subtle direct-manipulation hint (visible when idle) or live Drag HUD Pill (zero thumb occlusion!)
        if (draggedBand == null) {
            Text(
                text = "Drag node · Double-tap = 0 dB",
                color = labelTertiaryColor.copy(alpha = 0.78f),
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 14.dp, top = 7.dp),
            )
        }

        AnimatedVisibility(
            visible = draggedBand != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp),
        ) {
            val b = draggedBand ?: return@AnimatedVisibility
            val freqLabel = if (b.freqHz >= 1000.0) "${"%.2f".format(b.freqHz / 1000.0)} kHz" else "${b.freqHz.toInt()} Hz"
            Box(
                modifier = Modifier
                    .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.12f))
                    .clip(CircleShape)
                    .background(AppleColors.LabelPrimary)
                    .border(0.5.dp, AppleColors.CardBorder, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "$freqLabel  ·  ${"%+.1f".format(b.gainDb)} dB  ·  Q ${"%.2f".format(b.q)}",
                    style = TabularNumberStyle.copy(
                        color = AppleColors.SecondarySurface,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }

        // Pro-Q style crisp logarithmic frequency axis labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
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
