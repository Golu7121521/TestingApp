package com.movieapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CineStreamDarkColorScheme = darkColorScheme(
    primary = CinemaRed,
    onPrimary = TextWhite,
    secondary = RatingGold,
    onSecondary = DeepDark,
    background = DeepDark,
    onBackground = TextWhite,
    surface = SurfaceCharcoal,
    onSurface = TextWhite,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextGray,
    outline = DividerDark
)

@Composable
fun CineStreamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CineStreamDarkColorScheme,
        typography = CineStreamTypography,
        content = content
    )
}
