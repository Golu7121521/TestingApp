package com.stremio.client.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8A6BFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF2E1F66),
    onPrimaryContainer = Color(0xFFE7DEFF),
    secondary = Color(0xFF00D4AA),
    onSecondary = Color(0xFF00382C),
    background = Color(0xFF0E0B1A),
    onBackground = Color(0xFFF2EFFA),
    surface = Color(0xFF17132A),
    onSurface = Color(0xFFF2EFFA),
    surfaceVariant = Color(0xFF231D3D),
    onSurfaceVariant = Color(0xFFB8B0D0),
    error = Color(0xFFFF6B6B)
)

@Composable
fun StremioClientTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
