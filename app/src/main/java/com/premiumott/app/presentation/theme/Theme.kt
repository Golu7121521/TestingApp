package com.premiumott.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private fun ottColorScheme(amoled: Boolean) = darkColorScheme(
    primary = OttPrimaryAccent,
    onPrimary = OttTextPrimary,
    secondary = OttSecondaryAccent,
    onSecondary = OttBackground,
    background = if (amoled) OttBackgroundAmoled else OttBackground,
    onBackground = OttTextPrimary,
    surface = OttSurface,
    onSurface = OttTextPrimary,
    surfaceVariant = OttSurfaceSecondary,
    onSurfaceVariant = OttTextSecondary,
    outline = OttDivider,
    error = OttError,
    onError = OttTextPrimary
)

@Composable
fun PremiumOttTheme(
    amoledTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ottColorScheme(amoledTheme),
        typography = OttTypography,
        content = content
    )
}
