package com.zerodb.audio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 0dB Refined Studio-Minimal Dark System:
 * Combines the calm Obsidian/Charcoal + Warm Studio Amber + Crisp White palette
 * with strict Apple HIG uniform 16dp grouped geometry and typography hierarchy.
 */
object AppleColors {
    val SystemBackground = Color(0xFF0C0D10)         // Deep matte obsidian (calm, warm-neutral)
    val SecondarySurface = Color(0xFF16181D)         // Uniform elevated charcoal card
    val TertiaryFill = Color(0xFF22252D)             // Segmented tracks & subtle pill fills
    val ActiveSegment = Color(0xFF343844)            // Selected segmented thumb
    val Separator = Color(0x18FFFFFF)                // Soft 9% translucent inset hairline
    val SubtleGrid = Color(0x12FFFFFF)               // Graph logarithmic grid

    val LabelPrimary = Color(0xFFF5F6F8)
    val LabelSecondary = Color(0xFF9CA3AF)
    val LabelTertiary = Color(0xFF646B78)

    // Bespoke Studio Signal Accents (replacing harsh generic iOS blue)
    val SystemBlue = Color(0xFFF0B429)               // Warm Studio Amber for active controls & PEQ curve
    val SystemBlueFill = Color(0x2AF0B429)           // Soft warm translucent curve fill
    val SystemGreen = Color(0xFF22C55E)              // Active switch & verified 0 dB status
    val SystemOrange = Color(0xFFF59E0B)             // Standby / notice
    val SystemRed = Color(0xFFEF4444)                // Destructive action
}

private val StudioMinimalDarkScheme = darkColorScheme(
    primary = AppleColors.SystemBlue,
    onPrimary = AppleColors.SystemBackground,
    secondary = AppleColors.SystemGreen,
    onSecondary = AppleColors.SystemBackground,
    background = AppleColors.SystemBackground,
    onBackground = AppleColors.LabelPrimary,
    surface = AppleColors.SecondarySurface,
    onSurface = AppleColors.LabelPrimary,
    surfaceVariant = AppleColors.TertiaryFill,
    onSurfaceVariant = AppleColors.LabelSecondary,
    outline = AppleColors.Separator,
    error = AppleColors.SystemRed,
)

val AppleTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        letterSpacing = (-0.5).sp,
        color = AppleColors.LabelPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = (-0.2).sp,
        color = AppleColors.LabelPrimary,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        color = AppleColors.LabelPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = AppleColors.LabelSecondary,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp,
        color = AppleColors.LabelSecondary,
    ),
)

val TabularNumberStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    fontFeatureSettings = "tnum",
    color = AppleColors.LabelSecondary,
)

@Composable
fun ZeroDbTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioMinimalDarkScheme,
        typography = AppleTypography,
        content = content,
    )
}
