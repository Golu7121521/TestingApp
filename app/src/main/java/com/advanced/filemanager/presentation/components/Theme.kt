package com.advanced.filemanager.presentation.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.advanced.filemanager.data.model.ThemeMode

val AppBarDark = Color(0xFF1F2933)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun appBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = AppBarDark,
    titleContentColor = Color.White,
    navigationIconContentColor = Color.White,
    actionIconContentColor = Color.White
)

@Composable
fun FileManagerTheme(mode: ThemeMode, fontScale: Float, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFF8AB8FF), onPrimary = Color(0xFF00315F),
            primaryContainer = Color(0xFF254B7A), onPrimaryContainer = Color(0xFFD6E6FF),
            background = Color(0xFF121417), surface = Color(0xFF121417),
            surfaceVariant = Color(0xFF262B31), onSurface = Color(0xFFE3E6EA)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF1F6FDB), onPrimary = Color.White,
            primaryContainer = Color(0xFFD6E6FF), onPrimaryContainer = Color(0xFF001B3F),
            background = Color(0xFFF7F8FA), surface = Color(0xFFF7F8FA),
            surfaceVariant = Color(0xFFE6E9EE), onSurface = Color(0xFF1B1F24)
        )
    }
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * fontScale)) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
