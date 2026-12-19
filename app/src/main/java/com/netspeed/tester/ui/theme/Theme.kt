package com.netspeed.tester.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object NetColors {
    val Success = Color(0xFF22C55E)
    val ElectricBlue = Color(0xFF3D7BFF)
    val Cyan = Color(0xFF22D3EE)
    val BrightBlue = Color(0xFF60A5FA)
}

private val DarkColors = darkColorScheme(
    primary = NetColors.ElectricBlue,
    onPrimary = Color.White,
    secondary = NetColors.Cyan,
    onSecondary = Color(0xFF00363D),
    tertiary = NetColors.BrightBlue,
    background = Color(0xFF0A1226),
    onBackground = Color(0xFFE8EEFF),
    surface = Color(0xFF111C36),
    onSurface = Color(0xFFE8EEFF),
    surfaceVariant = Color(0xFF1B2A4A),
    onSurfaceVariant = Color(0xFF9FB0D3),
    outline = Color(0xFF3A4A70),
    error = Color(0xFFFF6B6B)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1D5BFF),
    onPrimary = Color.White,
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    tertiary = Color(0xFF3B82F6),
    background = Color(0xFFF3F6FD),
    onBackground = Color(0xFF0A1226),
    surface = Color.White,
    onSurface = Color(0xFF0A1226),
    surfaceVariant = Color(0xFFE3EAF8),
    onSurfaceVariant = Color(0xFF51608A),
    outline = Color(0xFFB4C0DC),
    error = Color(0xFFD32F2F)
)

@Composable
fun NetSpeedTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
