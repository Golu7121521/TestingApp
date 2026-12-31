package com.cinestream.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object CineColors {
    val ObsidianBg = Color(0xFF0B1020)
    val SurfaceDark = Color(0xFF121A2F)
    val SurfaceElevated = Color(0xFF1B2540)
    val SurfaceHighlight = Color(0xFF283456)
    val Accent = Color(0xFF1F80E0)
    val CoralAccent = Color(0xFFFF6B5E)
    val SkyAccent = Color(0xFF6CB6FF)
    val GoldBadge = Color(0xFFFFD166)
    val EmeraldBadge = Color(0xFF4ADE9A)
    val Purple4K = Color(0xFFC79BFF)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB3BCD6)
    val TextMuted = Color(0xFF7C87A6)
    val DividerSubtle = Color(0xFF263150)
}

private val CineDarkColorScheme = darkColorScheme(
    primary = CineColors.Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0F3A6B),
    onPrimaryContainer = Color(0xFFD6EAFF),
    secondary = CineColors.SkyAccent,
    onSecondary = Color(0xFF042230),
    secondaryContainer = Color(0xFF16324A),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = CineColors.GoldBadge,
    background = CineColors.ObsidianBg,
    onBackground = CineColors.TextPrimary,
    surface = CineColors.SurfaceDark,
    onSurface = CineColors.TextPrimary,
    surfaceVariant = CineColors.SurfaceElevated,
    onSurfaceVariant = CineColors.TextSecondary,
    outline = CineColors.DividerSubtle,
    error = Color(0xFFEF4444)
)

private val CineTypography = Typography(
    headlineLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun CineStreamTheme(content: @Composable () -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val capped = androidx.compose.ui.unit.Density(density.density, density.fontScale.coerceAtMost(1.15f))
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides capped
    ) {
        MaterialTheme(colorScheme = CineDarkColorScheme, typography = CineTypography, content = content)
    }
}
