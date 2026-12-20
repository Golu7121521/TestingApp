package com.premiumnotes.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.premiumnotes.app.domain.model.ThemeMode
import com.premiumnotes.app.ui.theme.AppColors as C

private val LightColors = lightColorScheme(
    primary = C.Indigo700,
    onPrimary = C.White,
    primaryContainer = C.Indigo100,
    onPrimaryContainer = C.Indigo900,
    secondary = C.Teal700,
    onSecondary = C.White,
    secondaryContainer = C.Teal100,
    onSecondaryContainer = C.Teal900,
    background = C.Paper,
    onBackground = C.Ink,
    surface = C.Paper,
    onSurface = C.Ink,
    surfaceVariant = C.PaperVariant,
    onSurfaceVariant = C.InkMuted,
    outline = C.Outline
)

private val DarkColors = darkColorScheme(
    primary = C.Indigo200,
    onPrimary = C.Indigo900,
    primaryContainer = C.Indigo800,
    onPrimaryContainer = C.Indigo100,
    secondary = C.Teal200,
    onSecondary = C.Teal900,
    secondaryContainer = C.Teal800,
    onSecondaryContainer = C.Teal100,
    background = C.NightPaper,
    onBackground = C.NightInk,
    surface = C.NightPaper,
    onSurface = C.NightInk,
    surfaceVariant = C.NightPaperVariant,
    onSurfaceVariant = C.NightInkMuted,
    outline = C.NightOutline
)

@Composable
fun PremiumNotesTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
