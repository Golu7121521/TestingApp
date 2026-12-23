package com.streambox.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val colors = darkColorScheme(
    primary = Color(0xFFE5484D),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFF3A2226),
    onSecondaryContainer = Color.White,
    background = Color(0xFF0E0E12),
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF0E0E12),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF1C1C23),
    onSurfaceVariant = Color(0xFFB4B4BE),
    surfaceContainer = Color(0xFF15151B),
    surfaceContainerHighest = Color(0xFF22222A)
)

@Composable
fun StreamBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
