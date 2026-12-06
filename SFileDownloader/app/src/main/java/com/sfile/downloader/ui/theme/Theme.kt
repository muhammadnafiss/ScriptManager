package com.sfile.downloader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0F111A)
val SurfaceDark = Color(0xFF181C2A)
val SurfaceElevated = Color(0xFF21263A)
val PrimaryCyan = Color(0xFF38BDF8)
val PrimaryBlue = Color(0xFF0C76D0)
val AccentEmerald = Color(0xFF10B981)
val AccentAmber = Color(0xFFF59E0B)
val DangerRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val BorderSubtle = Color(0xFF2A3147)

private val AppColorScheme = darkColorScheme(
    primary = PrimaryCyan,
    onPrimary = Color(0xFF061523),
    secondary = PrimaryBlue,
    onSecondary = Color.White,
    tertiary = AccentEmerald,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = DangerRed,
    onError = Color.White
)

@Composable
fun SFileDownloaderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        content = content
    )
}
