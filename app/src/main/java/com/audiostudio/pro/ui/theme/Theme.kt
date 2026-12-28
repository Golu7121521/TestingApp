package com.audiostudio.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import com.audiostudio.pro.domain.model.StudioTheme

@Composable
fun AudioStudioTheme(
    studioTheme: StudioTheme = StudioTheme.OBSIDIAN_DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (studioTheme) {
        StudioTheme.OBSIDIAN_DARK -> darkColorScheme(
            primary = StudioCyan,
            onPrimary = ObsidianBackground,
            secondary = StudioAmber,
            onSecondary = ObsidianBackground,
            tertiary = StudioEmerald,
            background = ObsidianBackground,
            onBackground = TextPrimary,
            surface = ObsidianSurface,
            onSurface = TextPrimary,
            surfaceVariant = ObsidianSurfaceVariant,
            onSurfaceVariant = TextSecondary,
            outline = ObsidianOutline,
            error = StudioCoral
        )
        StudioTheme.MIDNIGHT_SLATE -> darkColorScheme(
            primary = StudioCyan,
            onPrimary = MidnightBackground,
            secondary = StudioViolet,
            onSecondary = MidnightBackground,
            tertiary = StudioEmerald,
            background = MidnightBackground,
            onBackground = TextPrimary,
            surface = MidnightSurface,
            onSurface = TextPrimary,
            surfaceVariant = MidnightSurfaceVariant,
            onSurfaceVariant = TextSecondary,
            outline = ObsidianOutline,
            error = StudioCoral
        )
        StudioTheme.HIGH_CONTRAST -> darkColorScheme(
            primary = StudioCyan,
            onPrimary = HighContrastBackground,
            secondary = StudioAmber,
            onSecondary = HighContrastBackground,
            tertiary = StudioEmerald,
            background = HighContrastBackground,
            onBackground = TextPrimary,
            surface = HighContrastSurface,
            onSurface = TextPrimary,
            surfaceVariant = HighContrastSurfaceVariant,
            onSurfaceVariant = TextPrimary,
            outline = StudioCyan,
            error = StudioCoral
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        content = content
    )
}
