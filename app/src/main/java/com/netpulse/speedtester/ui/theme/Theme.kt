package com.netpulse.speedtester.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDeep = Color(0xFF080C16)
val SurfaceCard = Color(0xFF111827)
val SurfaceCardAlt = Color(0xFF161F33)
val BorderSubtle = Color(0xFF1F2D46)

val CyanAccent = Color(0xFF00E5FF)
val CyanGlow = Color(0xFF0891B2)
val PurpleAccent = Color(0xFFA855F7)
val PurpleGlow = Color(0xFF7E22CE)
val EmeraldAccent = Color(0xFF10B981)
val AmberAccent = Color(0xFFF59E0B)
val RoseAccent = Color(0xFFF43F5E)

val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

private val DarkColors = darkColorScheme(
    primary = CyanAccent,
    secondary = PurpleAccent,
    background = BgDeep,
    surface = SurfaceCard,
    onPrimary = Color(0xFF03131A),
    onSecondary = Color.White,
    onBackground = TextPrimary,
    onSurface = TextPrimary
)

@Composable
fun NetPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
