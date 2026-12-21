package com.premiumnotes.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.premiumnotes.app.domain.model.ThemeMode

val BrandForest = Color(0xFF2F5D50)
val BrandForestLight = Color(0xFF8CC4B3)
val BrandTerracotta = Color(0xFFC97B63)
val SurfaceLight = Color(0xFFF7F5F0)
val SurfaceCardLight = Color(0xFFFFFFFF)
val SurfaceDark = Color(0xFF121514)
val SurfaceCardDark = Color(0xFF1C2120)

val NotePaletteLight = listOf(
    Color(0xFFFFFFFF), // Default
    Color(0xFFE7F0EB), // Sage
    Color(0xFFF6EFE2), // Sand
    Color(0xFFF7E6E4), // Blush
    Color(0xFFE5EFF6), // Sky
    Color(0xFFEFEAF6)  // Lavender
)

val NotePaletteDark = listOf(
    Color(0xFF1E2423), // Default
    Color(0xFF22332D), // Sage
    Color(0xFF332D23), // Sand
    Color(0xFF362525), // Blush
    Color(0xFF212E38), // Sky
    Color(0xFF2C2638)  // Lavender
)

fun noteCardColor(colorIndex: Int, isDark: Boolean): Color {
    val palette = if (isDark) NotePaletteDark else NotePaletteLight
    return palette[colorIndex.coerceIn(0, palette.lastIndex)]
}

private val LightColors = lightColorScheme(
    primary = BrandForest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2E8DF),
    onPrimaryContainer = Color(0xFF0E2921),
    secondary = BrandTerracotta,
    onSecondary = Color.White,
    background = SurfaceLight,
    onBackground = Color(0xFF191C1B),
    surface = SurfaceCardLight,
    onSurface = Color(0xFF191C1B),
    surfaceVariant = Color(0xFFEBE8E1),
    onSurfaceVariant = Color(0xFF494D4B),
    error = Color(0xFFBA1A1A)
)

private val DarkColors = darkColorScheme(
    primary = BrandForestLight,
    onPrimary = Color(0xFF0B2B22),
    primaryContainer = Color(0xFF1F4037),
    onPrimaryContainer = Color(0xFFD2E8DF),
    secondary = Color(0xFFE59B84),
    onSecondary = Color(0xFF3A160B),
    background = SurfaceDark,
    onBackground = Color(0xFFE3E7E5),
    surface = SurfaceCardDark,
    onSurface = Color(0xFFE3E7E5),
    surfaceVariant = Color(0xFF282F2D),
    onSurfaceVariant = Color(0xFFB5BDB9),
    error = Color(0xFFFFB4AB)
)

val AppTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun PremiumNotesTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (isDark) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
