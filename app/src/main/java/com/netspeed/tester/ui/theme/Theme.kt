package com.netspeed.tester.ui.theme

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

object NetColors {
    val Success = Color(0xFF22C55E)
    val ElectricBlue = Color(0xFF3D7BFF)
    val Cyan = Color(0xFF22D3EE)
    val BrightBlue = Color(0xFF60A5FA)
    val Violet = Color(0xFF8B5CF6)
    val Amber = Color(0xFFFFB020)
}

private val DarkColors = darkColorScheme(
    primary = NetColors.ElectricBlue,
    onPrimary = Color.White,
    secondary = NetColors.Cyan,
    onSecondary = Color(0xFF00363D),
    tertiary = NetColors.BrightBlue,
    background = Color(0xFF060B1B),
    onBackground = Color(0xFFEAF0FF),
    surface = Color(0xFF0F1A35),
    onSurface = Color(0xFFEAF0FF),
    surfaceVariant = Color(0xFF1A2849),
    onSurfaceVariant = Color(0xFF93A5CB),
    outline = Color(0xFF3B4D7A),
    error = Color(0xFFFF6B6B)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1D5BFF),
    onPrimary = Color.White,
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    tertiary = Color(0xFF3B82F6),
    background = Color(0xFFEDF2FD),
    onBackground = Color(0xFF0A1226),
    surface = Color.White,
    onSurface = Color(0xFF0A1226),
    surfaceVariant = Color(0xFFDCE5F7),
    onSurfaceVariant = Color(0xFF51608A),
    outline = Color(0xFFB4C0DC),
    error = Color(0xFFD32F2F)
)

@Composable
fun NetSpeedTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) DarkColors else LightColors
    MaterialTheme(colorScheme = scheme) {
        // Surface provides LocalContentColor, so Text/Icon default to onBackground
        // instead of black (this was the cause of dark text in dark mode).
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Transparent,
            contentColor = scheme.onBackground,
            content = content
        )
    }
}
