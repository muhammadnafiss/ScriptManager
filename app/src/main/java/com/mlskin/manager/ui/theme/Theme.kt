package com.mlskin.manager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgObsidian = Color(0xFF0B0E17)
val SurfaceCard = Color(0xFF141927)
val SurfaceElevated = Color(0xFF1C2336)
val GoldPrimary = Color(0xFFF5B942)
val GoldOnPrimary = Color(0xFF1A1200)
val IndigoSecondary = Color(0xFF6C8CFF)
val EmeraldSuccess = Color(0xFF2BD47D)
val CrimsonError = Color(0xFFFF5A6E)
val TextPrimary = Color(0xFFF3F6FC)
val TextSecondary = Color(0xFF8E9AB5)
val OutlineSubtle = Color(0xFF222B42)

// Unified accent aliases for SFile Catalog components
val PrimaryCyan = Color(0xFF38BDF8)
val PrimaryBlue = Color(0xFF1D74E8)
val AccentAmber = Color(0xFFF59E0B)

private val DarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = GoldOnPrimary,
    primaryContainer = Color(0xFF3A2C0E),
    onPrimaryContainer = Color(0xFFFFE09E),
    secondary = IndigoSecondary,
    onSecondary = Color(0xFF071330),
    secondaryContainer = Color(0xFF1D2A4D),
    onSecondaryContainer = Color(0xFFD6E0FF),
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    error = CrimsonError,
    onError = Color(0xFF330007)
)

@Composable
fun MLSkinManagerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
