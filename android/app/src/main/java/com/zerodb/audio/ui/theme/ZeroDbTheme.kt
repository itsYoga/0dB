package com.zerodb.audio.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.zerodb.audio.domain.model.AppThemeMode

@Immutable
data class ZeroDbPalette(
    val isLight: Boolean,
    val systemBackground: Color,
    val secondarySurface: Color,
    val tertiaryFill: Color,
    val activeSegment: Color,
    val cardBorder: Color,
    val separator: Color,
    val subtleGrid: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val accent: Color,
    val accentFill: Color,
    val onAccent: Color,
    val positive: Color,
    val warning: Color,
    val destructive: Color,
)

private val LightPalette = ZeroDbPalette(
    isLight = true,
    systemBackground = Color(0xFFF2F2F7),      // Apple HIG Grouped Light canvas
    secondarySurface = Color(0xFFFFFFFF),      // Crisp Pure White cards
    tertiaryFill = Color(0xFFE8E8EE),          // Subtle segmented tracks & switches
    activeSegment = Color(0xFFFFFFFF),         // Elevated pure white active pill
    cardBorder = Color(0x10000000),            // Ultra-subtle 6% hairline border
    separator = Color(0x1A000000),             // Crisp 10% inset divider
    subtleGrid = Color(0x12000000),            // Clean light graph grid
    labelPrimary = Color(0xFF111114),          // High-contrast ink black
    labelSecondary = Color(0xFF636366),        // Apple Secondary Label
    labelTertiary = Color(0xFF8E8E93),         // Apple Tertiary Label
    accent = Color(0xFF007AFF),                // Apple System Blue
    accentFill = Color(0x22007AFF),            // Translucent curve envelope fill
    onAccent = Color(0xFFFFFFFF),
    positive = Color(0xFF28A745),              // Clean emerald
    warning = Color(0xFFD97706),
    destructive = Color(0xFFE53935),
)

private val DarkPalette = ZeroDbPalette(
    isLight = false,
    systemBackground = Color(0xFF0E0F12),      // OLED-friendly deep charcoal (avoids #000000 halation)
    secondarySurface = Color(0xFF1C1D22),      // Elevated dark grouped card
    tertiaryFill = Color(0xFF2A2C34),          // Segmented track
    activeSegment = Color(0xFF3A3D48),         // Elevated dark active pill
    cardBorder = Color(0x10FFFFFF),
    separator = Color(0x1AFFFFFF),
    subtleGrid = Color(0x12FFFFFF),
    labelPrimary = Color(0xFFF5F5F7),
    labelSecondary = Color(0xFF98989D),
    labelTertiary = Color(0xFF636366),
    accent = Color(0xFF0A84FF),                // Apple Dark Mode Blue
    accentFill = Color(0x2A0A84FF),
    onAccent = Color(0xFFFFFFFF),
    positive = Color(0xFF30D158),
    warning = Color(0xFFFF9F0A),
    destructive = Color(0xFFFF453A),
)

fun paletteFor(mode: AppThemeMode, systemDark: Boolean): ZeroDbPalette = when (mode) {
    AppThemeMode.SYSTEM -> if (systemDark) DarkPalette else LightPalette
    AppThemeMode.LIGHT -> LightPalette
    AppThemeMode.DARK -> DarkPalette
}

val LocalZeroDbPalette = staticCompositionLocalOf { LightPalette }

/**
 * Semantic theme-aware color tokens read from `LocalZeroDbPalette`.
 */
object AppleColors {
    val IsLight: Boolean @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.isLight
    val SystemBackground: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.systemBackground
    val SecondarySurface: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.secondarySurface
    val TertiaryFill: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.tertiaryFill
    val ActiveSegment: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.activeSegment
    val CardBorder: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.cardBorder
    val Separator: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.separator
    val SubtleGrid: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.subtleGrid

    val LabelPrimary: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.labelPrimary
    val LabelSecondary: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.labelSecondary
    val LabelTertiary: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.labelTertiary

    val SystemBlue: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.accent
    val SystemBlueFill: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.accentFill
    val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.onAccent
    val SystemGreen: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.positive
    val SystemOrange: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.warning
    val SystemRed: Color @Composable @ReadOnlyComposable get() = LocalZeroDbPalette.current.destructive
}

val TabularNumberStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    fontFeatureSettings = "tnum",
)

@Composable
fun ZeroDbTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val target = paletteFor(themeMode, systemDark)
    val animSpec = tween<Color>(durationMillis = 220)

    val bg by animateColorAsState(target.systemBackground, animSpec, label = "bg")
    val surface by animateColorAsState(target.secondarySurface, animSpec, label = "surface")
    val tertiary by animateColorAsState(target.tertiaryFill, animSpec, label = "tertiary")
    val activeSeg by animateColorAsState(target.activeSegment, animSpec, label = "activeSeg")
    val border by animateColorAsState(target.cardBorder, animSpec, label = "border")
    val separator by animateColorAsState(target.separator, animSpec, label = "sep")
    val grid by animateColorAsState(target.subtleGrid, animSpec, label = "grid")
    val labelPri by animateColorAsState(target.labelPrimary, animSpec, label = "labelPri")
    val labelSec by animateColorAsState(target.labelSecondary, animSpec, label = "labelSec")
    val labelTer by animateColorAsState(target.labelTertiary, animSpec, label = "labelTer")
    val accent by animateColorAsState(target.accent, animSpec, label = "accent")
    val accentFill by animateColorAsState(target.accentFill, animSpec, label = "accentFill")
    val positive by animateColorAsState(target.positive, animSpec, label = "pos")
    val warning by animateColorAsState(target.warning, animSpec, label = "warn")
    val destructive by animateColorAsState(target.destructive, animSpec, label = "dest")

    val palette = ZeroDbPalette(
        isLight = target.isLight,
        systemBackground = bg,
        secondarySurface = surface,
        tertiaryFill = tertiary,
        activeSegment = activeSeg,
        cardBorder = border,
        separator = separator,
        subtleGrid = grid,
        labelPrimary = labelPri,
        labelSecondary = labelSec,
        labelTertiary = labelTer,
        accent = accent,
        accentFill = accentFill,
        onAccent = target.onAccent,
        positive = positive,
        warning = warning,
        destructive = destructive,
    )

    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.positive,
            onSecondary = Color.White,
            background = palette.systemBackground,
            onBackground = palette.labelPrimary,
            surface = palette.secondarySurface,
            onSurface = palette.labelPrimary,
            surfaceVariant = palette.tertiaryFill,
            onSurfaceVariant = palette.labelSecondary,
            outline = palette.separator,
            error = palette.destructive,
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.positive,
            onSecondary = Color.White,
            background = palette.systemBackground,
            onBackground = palette.labelPrimary,
            surface = palette.secondarySurface,
            onSurface = palette.labelPrimary,
            surfaceVariant = palette.tertiaryFill,
            onSurfaceVariant = palette.labelSecondary,
            outline = palette.separator,
            error = palette.destructive,
        )
    }

    val typography = Typography(
        displaySmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            letterSpacing = (-0.5).sp,
            color = palette.labelPrimary,
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            letterSpacing = (-0.2).sp,
            color = palette.labelPrimary,
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            color = palette.labelPrimary,
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            color = palette.labelSecondary,
        ),
        labelMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 0.4.sp,
            color = palette.labelSecondary,
        ),
    )

    CompositionLocalProvider(LocalZeroDbPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
