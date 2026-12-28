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
 * 0dB Modern Dark Design System:
 * Combines Spotify Encore luminance stepping (#0C0D10 -> #16181D -> #22252D),
 * Discord/GitHub Primer subtle alpha borders, Apple Music typography hierarchy,
 * and FabFilter Pro-Q precision signal accents.
 */
object ZeroDbColors {
    // Luminance-stepped dark surfaces (Spotify / Netflix / Discord Onyx)
    val ObsidianBg = Color(0xFF0C0D10)           // Base canvas
    val ChassisSurface = Color(0xFF16181D)       // Elevated cards / sheets
    val InteractiveSurface = Color(0xFF22252D)   // Pills / chips / secondary controls
    val RecessedWell = Color(0xFF101216)         // Graph & meter recessed surface
    val HairlineBorder = Color(0x14FFFFFF)       // 8% white subtle hairline (GitHub/Discord style)
    val SubtleGrid = Color(0x0DFFFFFF)           // 5% white graph grid

    val TextPrimary = Color(0xFFF5F6F8)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF646B78)

    // Restrained Accents
    val PureWhite = Color(0xFFFFFFFF)            // Primary Play/Pause & active tab (Spotify/Apple Music)
    val SignalAmber = Color(0xFFF0B429)          // Active 0 dB hardware unlock & PEQ curve
    val SignalAmberDim = Color(0x29F0B429)       // Translucent curve fill
    val SignalEmerald = Color(0xFF22C55E)        // Bit-Perfect / Anti-Blast verified
    val PeakCrimson = Color(0xFFEF4444)          // Clipping warning only
}

private val ZeroDbDarkScheme = darkColorScheme(
    primary = ZeroDbColors.PureWhite,
    onPrimary = ZeroDbColors.ObsidianBg,
    secondary = ZeroDbColors.SignalAmber,
    onSecondary = ZeroDbColors.ObsidianBg,
    background = ZeroDbColors.ObsidianBg,
    onBackground = ZeroDbColors.TextPrimary,
    surface = ZeroDbColors.ChassisSurface,
    onSurface = ZeroDbColors.TextPrimary,
    surfaceVariant = ZeroDbColors.InteractiveSurface,
    onSurfaceVariant = ZeroDbColors.TextSecondary,
    outline = ZeroDbColors.HairlineBorder,
    error = ZeroDbColors.PeakCrimson,
)

val ZeroDbTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = (-0.4).sp,
        color = ZeroDbColors.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = (-0.3).sp,
        color = ZeroDbColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        color = ZeroDbColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = ZeroDbColors.TextSecondary,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        color = ZeroDbColors.TextSecondary,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        color = ZeroDbColors.TextMuted,
    ),
)

/** Strictly reserved for live numeric telemetry (Hz, dB, timestamps, sample rate). */
val MonoReadoutStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    fontFeatureSettings = "tnum",
    color = ZeroDbColors.TextPrimary,
)

@Composable
fun ZeroDbTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZeroDbDarkScheme,
        typography = ZeroDbTypography,
        content = content,
    )
}
