package com.zerodb.audio.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val ObsidianSurface = Color(0xFF0E0F12)
private val BrandInk = Color(0xFFF7F7F9)
private val BrandMuted = Color(0xFF8E8E93)
private val AppleDecel = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

/**
 * Pixel-Locked 120Hz "Phase-Lock" Launch Choreography for 0dB:
 *
 * Matches Android 12–16 system splash screen geometry 1:1 on frame 0:
 * - System splash icon viewport = 288dp centered at exact screen center (50%, 50%),
 *   with `ic_launcher_foreground.xml` outer circle radius = 25.8 / 108 * 288 = 68.8dp.
 * - Frame 0 starts at exact 1:1 scale (1.0f), exact screen center, and exact phase (0 rad)
 *   for a ZERO-JUMP handoff from Android's system splash screen!
 * - 0–380ms: Smooth acoustic phase wave sweeps one full harmonic cycle (0 -> 2π) back to
 *   0 dB unity lock while the mark gracefully settles (1.0 -> 0.72) and emits one delicate
 *   precision calibration ring pulse.
 * - 110–360ms: Minimalist '0dB · REFERENCE AUDIO' lockup glides cleanly into place below.
 * - 440–700ms: Obsidian veil dissolves smoothly while the dashboard rises gently into focus.
 */
@Composable
fun ZeroDbLaunchOverlay(
    onBeginReveal: () -> Unit,
    onFinished: () -> Unit,
) {
    // Frame 0 matches system splash 1:1 (phase = 0, scale = 1.0, exact dead-center!)
    val wavePhase = remember { Animatable(0f) }
    val markScale = remember { Animatable(1.0f) }
    val pulseProgress = remember { Animatable(0f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkSlide = remember { Animatable(14f) }
    val veilAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Phase 1: Seamless pixel-locked morph — full 2π harmonic phase sweep + refined optical scale settle
        launch {
            wavePhase.animateTo(
                targetValue = (2.0 * PI).toFloat(),
                animationSpec = tween(durationMillis = 420, easing = AppleDecel),
            )
        }
        launch {
            markScale.animateTo(
                targetValue = 0.70f,
                animationSpec = tween(durationMillis = 360, easing = AppleDecel),
            )
        }
        launch {
            pulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 500, easing = AppleDecel),
            )
        }

        // Phase 2: Editorial brand lockup glides softly in beneath the exact centered mark
        delay(110L)
        launch {
            wordmarkAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            )
        }
        launch {
            wordmarkSlide.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 280, easing = AppleDecel),
            )
        }

        // Phase 3: Brief crisp equilibrium beat, then silk depth reveal into live Dashboard
        delay(340L)
        onBeginReveal()
        launch {
            markScale.animateTo(
                targetValue = 0.78f,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
            )
        }
        veilAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        )
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = veilAlpha.value }
            .background(ObsidianSurface),
        contentAlignment = Alignment.Center,
    ) {
        // Dead-center 288dp canvas matching Android 12+ system splash icon 1:1 on frame 0
        Box(
            modifier = Modifier
                .size(288.dp)
                .graphicsLayer {
                    scaleX = markScale.value
                    scaleY = markScale.value
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                // Exact ic_launcher_foreground.xml proportion: 25.8 / 108.0 = 0.238889
                val rOut = size.minDimension * (25.8f / 108.0f)
                val rIn = rOut * (14.8f / 25.8f)

                // Expanding precision acoustic calibration wavefront ring
                val p = pulseProgress.value
                if (p > 0.01f && p < 0.99f) {
                    val ringRadius = rOut * (1.0f + p * 0.65f)
                    val ringAlpha = (1f - p) * (1f - p) * 0.34f
                    drawCircle(
                        color = BrandInk.copy(alpha = ringAlpha),
                        radius = ringRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.4.dp.toPx()),
                    )
                }

                // Exact mathematical Phase-Inverted Zero with live harmonic phase sweep
                val clipCircle = Path().apply {
                    addOval(Rect(cx - rOut, cy - rOut, cx + rOut, cy + rOut))
                }

                clipPath(clipCircle) {
                    val xorPath = Path().apply {
                        fillType = PathFillType.EvenOdd
                        val rOuterPad = rOut * 1.04f
                        addOval(Rect(cx - rOuterPad, cy - rOuterPad, cx + rOuterPad, cy + rOuterPad))
                        addOval(Rect(cx - rIn, cy - rIn, cx + rIn, cy + rIn))

                        val amp = rOut * (6.2f / 25.8f)
                        val halfPeriod = rOut * (24.0f / 25.8f)
                        val halfThick = rOut * (2.65f / 25.8f)
                        val phase = wavePhase.value.toDouble()
                        val steps = 48
                        val xStart = cx - rOut * 1.15f
                        val xEnd = cx + rOut * 1.15f

                        val topX = FloatArray(steps + 1)
                        val topY = FloatArray(steps + 1)
                        val botX = FloatArray(steps + 1)
                        val botY = FloatArray(steps + 1)

                        for (i in 0..steps) {
                            val x = xStart + (xEnd - xStart) * i / steps
                            val arg = PI * (x - cx) / halfPeriod + phase
                            val y = cy + (amp * sin(arg)).toFloat()
                            val dydx = (amp * (PI / halfPeriod) * cos(arg))
                            val len = hypot(1.0, dydx)
                            val nx = (dydx / len).toFloat()
                            val ny = (-1.0 / len).toFloat()
                            topX[i] = x + nx * halfThick
                            topY[i] = y + ny * halfThick
                            botX[i] = x - nx * halfThick
                            botY[i] = y - ny * halfThick
                        }

                        moveTo(topX[0], topY[0])
                        for (i in 1..steps) lineTo(topX[i], topY[i])
                        for (i in steps downTo 0) lineTo(botX[i], botY[i])
                        close()
                    }
                    drawPath(path = xorPath, color = BrandInk)
                }
            }
        }

        // Independent editorial wordmark positioned below dead-center so the circle never shifts vertically
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset(y = 86.dp)
                .graphicsLayer {
                    alpha = wordmarkAlpha.value
                    translationY = wordmarkSlide.value.dp.toPx()
                },
        ) {
            Text(
                text = "0dB",
                color = BrandInk,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "REFERENCE AUDIO",
                color = BrandMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.4.sp,
            )
        }
    }
}
