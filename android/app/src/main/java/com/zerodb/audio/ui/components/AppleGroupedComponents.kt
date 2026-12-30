package com.zerodb.audio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.peq.PeqMath
import com.zerodb.audio.ui.theme.AppleColors
import com.zerodb.audio.ui.theme.TabularNumberStyle

/**
 * Bespoke Studio-Grade UI Primitives inspired by Apple iOS, Things 3, Sonos, and Linear.
 * Replaces generic Material 3 widgets with refined custom toggles, precision sliders,
 * tactile Bento cards, and icon badges.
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
    Column(
        modifier = modifier
            .then(
                if (isLight) {
                    Modifier.shadow(
                        elevation = 8.dp,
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
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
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
 * Custom Apple iOS / Things 3 tactile toggle — zero Material 3 boilerplate.
 */
@Composable
fun AppleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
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
            ) { onCheckedChange(!checked) },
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
 * Precision 4dp capsule track + shadowed 22dp circular white thumb (Apple iOS / Logic Pro feel).
 * Eliminates the chunky Material 3 vertical bar thumb and trailing stop-dot.
 */
@Composable
fun StudioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    activeColor: Color = AppleColors.SystemBlue,
    modifier: Modifier = Modifier,
) {
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentRange by rememberUpdatedState(valueRange)
    var widthPx by remember { mutableIntStateOf(1) }
    val density = LocalDensity.current
    val thumbDiameter = 22.dp
    val thumbPx = with(density) { thumbDiameter.toPx() }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val trackInactive = AppleColors.TertiaryFill
    val borderColor = AppleColors.CardBorder

    fun updateFromX(x: Float) {
        val usable = (widthPx - thumbPx).coerceAtLeast(1f)
        val norm = ((x - thumbPx / 2f) / usable).coerceIn(0f, 1f)
        val target = currentRange.start + norm * (currentRange.endInclusive - currentRange.start)
        currentOnChange(target.coerceIn(currentRange.start, currentRange.endInclusive))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures { offset -> updateFromX(offset.x) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    updateFromX(change.position.x)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Slim 4.5dp rounded capsule track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = thumbDiameter / 2)
                .height(4.5.dp)
                .clip(CircleShape)
                .background(trackInactive),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(4.5.dp)
                    .clip(CircleShape)
                    .background(activeColor),
            )
        }

        // Tactile pure-white circular knob with soft drop shadow
        val usableDp = with(density) { (widthPx - thumbPx).coerceAtLeast(0f).toDp() }
        Box(
            modifier = Modifier
                .offset(x = usableDp * fraction)
                .size(thumbDiameter)
                .shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.22f),
                    spotColor = Color.Black.copy(alpha = 0.25f),
                )
                .clip(CircleShape)
                .background(Color.White)
                .border(0.75.dp, borderColor, CircleShape),
        )
    }
}

@Composable
fun AppleSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(AppleColors.TertiaryFill)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val pillShape = RoundedCornerShape(8.5.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (selected) {
                            Modifier.shadow(2.dp, pillShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                        } else {
                            Modifier
                        },
                    )
                    .clip(pillShape)
                    .background(if (selected) AppleColors.ActiveSegment else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(vertical = 8.dp),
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
    val accent = if (enabled) AppleColors.SystemBlue else AppleColors.LabelTertiary
    val accentFill = if (enabled) AppleColors.SystemBlueFill else Color.Transparent
    val zeroLine = AppleColors.Separator

    Canvas(modifier = modifier.fillMaxWidth().height(38.dp)) {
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
