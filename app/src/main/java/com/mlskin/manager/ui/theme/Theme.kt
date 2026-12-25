package com.mlskin.manager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mlskin.manager.R

// Committed Collector Vault Palette (Warm Mineral Plum-Slate & Bronze-Jade)
val BgCanvas = Color(0xFF0E0C14)
val SurfaceShell = Color(0xFF171421)
val SurfaceContainer = Color(0xFF1F1B2D)
val SurfaceContainerHigh = Color(0xFF29233B)
val BorderHairline = Color(0xFF302945)

val AccentAmber = Color(0xFFECAE4D)
val AccentOnAmber = Color(0xFF1F1300)
val AccentJade = Color(0xFF34D399)
val AccentViolet = Color(0xFFA78BFA)
val AccentCoral = Color(0xFFFB7185)

val TextPrimary = Color(0xFFF6F4FB)
val TextSecondary = Color(0xFFA59FB8)

// Semantic aliases preserved across screens
val BgObsidian = BgCanvas
val SurfaceCard = SurfaceShell
val SurfaceElevated = SurfaceContainer
val GoldPrimary = AccentAmber
val GoldOnPrimary = AccentOnAmber
val IndigoSecondary = AccentViolet
val EmeraldSuccess = AccentJade
val CrimsonError = AccentCoral
val OutlineSubtle = BorderHairline
val PrimaryCyan = AccentAmber
val PrimaryBlue = Color(0xFF7C5DFA)

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_bold, FontWeight.ExtraBold)
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.05).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.05).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.1.sp
    )
)

private val DarkColorScheme = darkColorScheme(
    primary = AccentAmber,
    onPrimary = AccentOnAmber,
    primaryContainer = Color(0xFF3B2B10),
    onPrimaryContainer = Color(0xFFFFE2B3),
    secondary = AccentViolet,
    onSecondary = Color(0xFF180D33),
    secondaryContainer = SurfaceContainerHigh,
    onSecondaryContainer = Color(0xFFE5DEFF),
    tertiary = AccentJade,
    onTertiary = Color(0xFF002619),
    background = BgCanvas,
    onBackground = TextPrimary,
    surface = SurfaceShell,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceContainer,
    onSurfaceVariant = TextSecondary,
    outline = BorderHairline,
    error = AccentCoral,
    onError = Color(0xFF36000D)
)

@Composable
fun MLSkinManagerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = AppTypography,
        content = content
    )
}
