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
    val ObsidianBg = Color(0xFF0B0D14)
    val SurfaceDark = Color(0xFF131722)
    val SurfaceElevated = Color(0xFF1B2030)
    val SurfaceHighlight = Color(0xFF242B3E)
    val CrimsonPrimary = Color(0xFFE50914)
    val CoralAccent = Color(0xFFFF3D5A)
    val SkyAccent = Color(0xFF38BDF8)
    val GoldBadge = Color(0xFFF59E0B)
    val EmeraldBadge = Color(0xFF10B981)
    val Purple4K = Color(0xFFA855F7)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val DividerSubtle = Color(0xFF232A3B)
}

private val CineDarkColorScheme = darkColorScheme(
    primary = CineColors.CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A0E17),
    onPrimaryContainer = Color(0xFFFFD9DE),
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
    MaterialTheme(
        colorScheme = CineDarkColorScheme,
        typography = CineTypography,
        content = content
    )
}
