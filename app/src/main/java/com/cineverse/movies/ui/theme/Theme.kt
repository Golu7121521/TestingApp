package com.cineverse.movies.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CineVerseDarkScheme = darkColorScheme(
    primary = CineCrimson,
    onPrimary = CineTextPrimary,
    primaryContainer = CineCrimsonDark,
    onPrimaryContainer = CineTextPrimary,
    secondary = CineGold,
    onSecondary = CineBlack,
    background = CineBlack,
    onBackground = CineTextPrimary,
    surface = CineSurface,
    onSurface = CineTextPrimary,
    surfaceVariant = CineCard,
    onSurfaceVariant = CineTextSecondary,
    outline = CineBorder,
    error = CineError,
    onError = CineTextPrimary
)

@Composable
fun CineVerseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CineVerseDarkScheme,
        typography = CineVerseTypography,
        content = content
    )
}
