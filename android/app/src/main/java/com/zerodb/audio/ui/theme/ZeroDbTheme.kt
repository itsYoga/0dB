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
 * Apple HIG (iOS 18) Semantic Dark Mode Color System.
 * Pure OLED black canvas + uniform #1C1C1E inset grouped cards + #38383A hairline separators.
 */
object AppleColors {
    val SystemBackground = Color(0xFF000000)         // systemGroupedBackground
    val SecondarySurface = Color(0xFF1C1C1E)         // secondarySystemGroupedBackground
    val TertiaryFill = Color(0xFF2C2C2E)             // tertiarySystemFill
    val ActiveSegment = Color(0xFF48484A)            // segmented control selected thumb
    val Separator = Color(0xFF38383A)                // separator hairline
    val SubtleGrid = Color(0x18FFFFFF)               // graph grid lines

    val LabelPrimary = Color(0xFFFFFFFF)             // primaryLabel
    val LabelSecondary = Color(0xFF98989F)           // secondaryLabel (~60% #EBEBF5)
    val LabelTertiary = Color(0xFF5A5A60)            // tertiaryLabel (~30% #EBEBF5)

    val SystemBlue = Color(0xFF0A84FF)               // Apple primary interactive accent
    val SystemBlueFill = Color(0x290A84FF)           // Soft translucent curve fill
    val SystemGreen = Color(0xFF30D158)              // Active switch & verified status
    val SystemOrange = Color(0xFFFF9F0A)             // Standby / notice
    val SystemRed = Color(0xFFFF453A)                // Destructive action / clip
}

private val AppleDarkScheme = darkColorScheme(
    primary = AppleColors.SystemBlue,
    onPrimary = Color.White,
    secondary = AppleColors.SystemGreen,
    onSecondary = Color.Black,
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
        fontSize = 32.sp,
        letterSpacing = (-0.6).sp,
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
        colorScheme = AppleDarkScheme,
        typography = AppleTypography,
        content = content,
    )
}
