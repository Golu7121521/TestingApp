package com.cinestream.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

object CineColors {
    // Deep theater obsidian backgrounds
    val ObsidianBg = Color(0xFF07090F)
    val SurfaceDark = Color(0xFF0E121D)
    val SurfaceElevated = Color(0xFF161C2C)
    val SurfaceHighlight = Color(0xFF20283E)
    val GlassBg = Color(0xCC111624)
    val GlassBorder = Color(0x1FFFFFFF)
    val DividerSubtle = Color(0xFF1E263B)

    // Signature cinema accents (matches CineStream launcher orb)
    val Accent = Color(0xFFE50914)
    val AccentBright = Color(0xFFFF3358)
    val AccentDeep = Color(0xFFA80710)
    val CoralAccent = Color(0xFFFF5A6E)
    val SkyAccent = Color(0xFF38BDF8)
    val GoldBadge = Color(0xFFF5B942)
    val EmeraldBadge = Color(0xFF10B981)
    val Purple4K = Color(0xFFC084FC)

    // Typography hierarchy
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFA8B3C9)
    val TextMuted = Color(0xFF6B7894)

    // Gradients
    val PrimaryGradient = Brush.horizontalGradient(
        colors = listOf(Accent, AccentBright)
    )
    val HeroBackdropGradient = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to ObsidianBg.copy(alpha = 0.72f),
            0.22f to Color.Transparent,
            0.55f to ObsidianBg.copy(alpha = 0.35f),
            0.82f to ObsidianBg.copy(alpha = 0.88f),
            1.00f to ObsidianBg
        )
    )
}

private val CineDarkColorScheme = darkColorScheme(
    primary = CineColors.Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF470912),
    onPrimaryContainer = Color(0xFFFFD9DE),
    secondary = CineColors.SkyAccent,
    onSecondary = Color(0xFF042230),
    secondaryContainer = Color(0xFF112C42),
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
    displaySmall = TextStyle(
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp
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
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(1.15f))
    CompositionLocalProvider(LocalDensity provides capped) {
        MaterialTheme(
            colorScheme = CineDarkColorScheme,
            typography = CineTypography,
            content = content
        )
    }
}
