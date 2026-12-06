package com.mlskin.manager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgObsidian = Color(0xFF0F111A)
val SurfaceCard = Color(0xFF171B29)
val SurfaceElevated = Color(0xFF21273A)
val GoldPrimary = Color(0xFFF5B942)
val GoldOnPrimary = Color(0xFF1A1200)
val IndigoSecondary = Color(0xFF6C8CFF)
val EmeraldSuccess = Color(0xFF2BD47D)
val CrimsonError = Color(0xFFFF5A6E)
val TextPrimary = Color(0xFFF2F4FA)
val TextSecondary = Color(0xFF9AA4BF)
val OutlineSubtle = Color(0xFF2D354D)

// Unified accent aliases for SFile Catalog components
val PrimaryCyan = Color(0xFF38BDF8)
val PrimaryBlue = Color(0xFF0C76D0)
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
