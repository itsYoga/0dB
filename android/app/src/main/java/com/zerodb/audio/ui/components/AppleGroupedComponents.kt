package com.zerodb.audio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.peq.PeqMath
import com.zerodb.audio.ui.theme.AppleColors
import com.zerodb.audio.ui.theme.TabularNumberStyle
import kotlin.math.abs

/**
 * HCI-Driven Studio UI Primitives for 0dB:
 * - Spring press-scale physics on tactile cards and hero buttons
 * - Native X-axis haptic detents on switches, segments, and zero-crossings
 * - Sliding spring thumb inside `AppleSegmentedControl`
 * - Bipolar center-origin fill & magnetic 0.0 snap in `StudioSlider`
 * - Pre-attentive `LiveSplBar` safety meter for immediate cognitive clarity
 */

@Composable
fun AppleSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        color = AppleColors.LabelTertiary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = modifier.padding(start = 16.dp, bottom = 8.dp),
    )
}

@Composable
fun AppleSectionFooter(text: String) {
    Text(
        text = text,
        color = AppleColors.LabelTertiary,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
    )
}

@Composable
fun AppleGroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isLight = AppleColors.IsLight
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isLight) {
                    Modifier.shadow(
                        elevation = 6.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.04f),
                        spotColor = Color.Black.copy(alpha = 0.06f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(AppleColors.SecondarySurface)
            .border(0.5.dp, AppleColors.CardBorder, shape),
        content = content,
    )
}

@Composable
fun StudioBentoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isLight = AppleColors.IsLight
    val shape = RoundedCornerShape(20.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.75f),
        label = "bentoScale",
    )
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (isLight) {
                    Modifier.shadow(
                        elevation = if (pressed) 3.dp else 8.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.05f),
                        spotColor = Color.Black.copy(alpha = 0.07f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(AppleColors.SecondarySurface)
            .border(0.5.dp, AppleColors.CardBorder, shape)
            .let {
                if (onClick != null) {
                    it.clickable(interactionSource = interactionSource, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                } else {
                    it
                }
            }
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun StudioIconBadge(
    icon: ImageVector,
    tint: Color = AppleColors.SystemBlue,
    containerColor: Color = tint.copy(alpha = 0.12f),
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun StudioPrimaryButton(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = AppleColors.SystemBlue,
    contentColor: Color = AppleColors.OnAccent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.72f),
        label = "btnScale",
    )
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .clickable(interactionSource = interactionSource, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = contentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun AppleInsetDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = AppleColors.Separator,
        modifier = Modifier.padding(start = 16.dp),
    )
}

@Composable
fun AppleRow(
    title: String,
    subtitle: String? = null,
    valueText: String? = null,
    valueColor: Color = AppleColors.LabelSecondary,
    titleColor: Color = AppleColors.LabelPrimary,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = AppleColors.SystemBlue,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .let {
                if (onClick != null) {
                    it.clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                } else {
                    it
                }
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (leadingIcon != null) {
            StudioIconBadge(icon = leadingIcon, tint = leadingTint)
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = titleColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = AppleColors.LabelSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (valueText != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = valueText,
                style = TabularNumberStyle.copy(color = valueColor, fontSize = 14.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

/**
 * Custom Apple iOS tactile toggle with spring physics and native haptic confirmation.
 */
@Composable
fun AppleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) AppleColors.SystemGreen else AppleColors.TertiaryFill,
        label = "switchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f),
        label = "switchThumb",
    )

    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.16f))
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/**
 * Precision 4.5dp capsule track + shadowed circular thumb with:
 * - Optional bipolar center-origin fill (`centerZero = true` for -12..+12 dB, Tilt, Bass Shelf)
 * - Soft magnetic 0.0 detent + native haptic tick when crossing 0.0
 * - Tactile thumb lift (1.14x spring scale) while actively dragging
 * - 40dp vertical touch target for effortless one-handed thumb control
 */
@Composable
fun StudioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    activeColor: Color = AppleColors.SystemBlue,
    centerZero: Boolean = (valueRange.start < 0f && valueRange.endInclusive > 0f),
    modifier: Modifier = Modifier,
) {
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentRange by rememberUpdatedState(valueRange)
    val haptic = LocalHapticFeedback.current

    var widthPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var wasAtZero by remember { mutableStateOf(abs(value) < 0.05f) }

    val density = LocalDensity.current
    val thumbDiameter = 22.dp
    val thumbPx = with(density) { thumbDiameter.toPx() }

    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.15f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.72f),
        label = "sliderThumbScale",
    )

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val zeroFraction = if (centerZero) ((0f - valueRange.start) / span).coerceIn(0f, 1f) else 0f

    val trackInactive = AppleColors.TertiaryFill
    val borderColor = AppleColors.CardBorder
    val tickColor = AppleColors.LabelTertiary.copy(alpha = 0.55f)

    fun updateFromX(x: Float) {
        val usable = (widthPx - thumbPx).coerceAtLeast(1f)
        val norm = ((x - thumbPx / 2f) / usable).coerceIn(0f, 1f)
        var target = currentRange.start + norm * (currentRange.endInclusive - currentRange.start)

        // Magnetic soft-detent at 0.0 for bipolar sliders (e.g. Gain, Spectral Tilt, Bass Shelf)
        if (centerZero) {
            val snapRadius = span * 0.022f
            if (abs(target) <= snapRadius) {
                target = 0f
                if (!wasAtZero) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    wasAtZero = true
                }
            } else {
                wasAtZero = false
            }
        }
        currentOnChange(target.coerceIn(currentRange.start, currentRange.endInclusive))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    updateFromX(offset.x)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                ) { change, _ ->
                    change.consume()
                    updateFromX(change.position.x)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Slim 4.5dp rounded track + optional center-zero detent tick & bipolar fill
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = thumbDiameter / 2)
                .height(14.dp),
        ) {
            val cy = size.height / 2f
            val trackH = 4.5.dp.toPx()
            // Inactive base track
            drawLine(
                color = trackInactive,
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round,
            )
            // Center 0 dB hairline detent mark for bipolar controls
            if (centerZero) {
                val zx = size.width * zeroFraction
                drawLine(
                    color = tickColor,
                    start = Offset(zx, cy - 6.dp.toPx()),
                    end = Offset(zx, cy + 6.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            // Active fill (grows from 0.0 for bipolar, or from left for unipolar)
            val startX = if (centerZero) size.width * zeroFraction else 0f
            val endX = size.width * fraction
            if (abs(endX - startX) > 1f) {
                drawLine(
                    color = activeColor,
                    start = Offset(startX, cy),
                    end = Offset(endX, cy),
                    strokeWidth = trackH,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Tactile pure-white circular knob with spring lift on drag
        val usableDp = with(density) { (widthPx - thumbPx).coerceAtLeast(0f).toDp() }
        Box(
            modifier = Modifier
                .offset(x = usableDp * fraction)
                .size(thumbDiameter)
                .graphicsLayer {
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .shadow(
                    elevation = if (isDragging) 7.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.22f),
                    spotColor = Color.Black.copy(alpha = 0.25f),
                )
                .clip(CircleShape)
                .background(Color.White)
                .border(0.75.dp, if (isDragging) activeColor.copy(alpha = 0.55f) else borderColor, CircleShape),
        )
    }
}

/**
 * True iOS-style Segmented Control with a spring-animated sliding pill indicator and haptic tap.
 */
@Composable
fun AppleSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(AppleColors.TertiaryFill)
            .padding(3.dp),
    ) {
        val segmentWidth = maxWidth / options.size
        val pillOffset by animateDpAsState(
            targetValue = segmentWidth * safeIndex,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.82f),
            label = "segmentPill",
        )
        val pillShape = RoundedCornerShape(8.5.dp)

        // Sliding elevated active pill
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(2.dp, pillShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                .clip(pillShape)
                .background(AppleColors.ActiveSegment),
        )

        // Foreground option labels
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { idx, label ->
                val selected = idx == safeIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(idx)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (selected) AppleColors.LabelPrimary else AppleColors.LabelSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Calibrated 40–100 dB SPL visual bar gauge for instant pre-attentive hearing-safety reading.
 */
@Composable
fun LiveSplBar(
    splDb: Double?,
    tierColor: Color,
    modifier: Modifier = Modifier,
) {
    val normTarget = splDb?.let { ((it - 40.0) / 60.0).toFloat().coerceIn(0.05f, 1f) } ?: 0f
    val animNorm by animateFloatAsState(
        targetValue = normTarget,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.85f),
        label = "splBar",
    )
    val trackColor = AppleColors.TertiaryFill
    val markerColor = AppleColors.LabelTertiary.copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp),
    ) {
        val cy = size.height / 2f
        val stroke = 5.dp.toPx()
        drawLine(trackColor, Offset(0f, cy), Offset(size.width, cy), strokeWidth = stroke, cap = StrokeCap.Round)
        if (animNorm > 0.01f) {
            drawLine(
                color = tierColor,
                start = Offset(0f, cy),
                end = Offset(size.width * animNorm, cy),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
        // Subtle 80 dB WHO reference tick mark (at (80-40)/60 = 66.7%)
        val whoX = size.width * 0.667f
        drawLine(markerColor, Offset(whoX, 0f), Offset(whoX, size.height), strokeWidth = 1.5.dp.toPx())
    }
}

/**
 * Miniature real-time PEQ curve preview embedded cleanly inside the Home Bento EQ tile.
 */
@Composable
fun MiniPeqSparkline(
    bands: List<PeqBandUi>,
    enabled: Boolean,
    macroTiltDbPerOct: Double,
    macroBassShelfDb: Double,
    modifier: Modifier = Modifier,
) {
    val alphaFactor by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.35f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "sparkAlpha",
    )
    val accent = AppleColors.SystemBlue.copy(alpha = alphaFactor)
    val accentFill = AppleColors.SystemBlueFill.copy(alpha = 0.14f * alphaFactor)
    val zeroLine = AppleColors.Separator

    Canvas(modifier = modifier.fillMaxWidth().height(36.dp)) {
        val w = size.width
        val h = size.height
        val zeroY = h * 0.5f

        drawLine(zeroLine, Offset(0f, zeroY), Offset(w, zeroY), strokeWidth = 1f)

        val curve = Path()
        val fill = Path()
        val steps = 72
        val maxRangeDb = 9.0
        for (i in 0..steps) {
            val nx = i.toFloat() / steps
            val f = PeqMath.normXToFreq(nx)
            val mag = if (!enabled) 0.0 else PeqMath.compositeMagnitudeDb(
                bands = bands,
                evalFreqHz = f,
                macroTiltDbPerOct = macroTiltDbPerOct,
                macroBassShelfDb = macroBassShelfDb,
            )
            val x = nx * w
            val y = (((maxRangeDb - mag) / (2.0 * maxRangeDb)).toFloat() * h).coerceIn(2f, h - 2f)
            if (i == 0) {
                curve.moveTo(x, y)
                fill.moveTo(x, zeroY)
                fill.lineTo(x, y)
            } else {
                curve.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(w, zeroY)
        fill.close()

        if (enabled) {
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(listOf(accentFill, Color.Transparent), startY = 0f, endY = h),
            )
        }
        drawPath(
            path = curve,
            color = accent,
            style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
