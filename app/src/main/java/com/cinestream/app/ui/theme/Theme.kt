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
    val ObsidianBg = Color(0xFF07090F)
    val SurfaceDark = Color(0xFF0E121D)
    val SurfaceElevated = Color(0xFF161C2C)
    val SurfaceHighlight = Color(0xFF20283E)
    val GlassBg = Color(0xCC111624)
    val GlassBorder = Color(0x1FFFFFFF)
    val DividerSubtle = Color(0xFF1E263B)
    val BottomBarBg = Color(0xF70A0D16)

    val Accent = Color(0xFFE50914)
    val AccentBright = Color(0xFFFF3358)
    val AccentDeep = Color(0xFFA80710)
    val SkyAccent = Color(0xFF38BDF8)
    val GoldBadge = Color(0xFFF5B942)
    val EmeraldBadge = Color(0xFF10B981)
    val Purple4K = Color(0xFFC084FC)
    val CoralAccent = Color(0xFFFF5A6E)
    val ErrorRed = Color(0xFFEF4444)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB4BCD0)
    val TextMuted = Color(0xFF7B859E)
}

val PrimaryGradient = Brush.horizontalGradient(
    colors = listOf(CineColors.Accent, CineColors.AccentBright)
)

val HeroBackdropGradient = Brush.verticalGradient(
    colorStops = arrayOf(
        0.00f to Color(0x9907090F),
        0.25f to Color(0x2207090F),
        0.58f to Color(0x9907090F),
        0.82f to Color(0xE607090F),
        1.00f to CineColors.ObsidianBg
    )
)

val CineTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 30.sp,
        fontWeight = FontWeight.Black,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp,
        color = CineColors.TextPrimary
    ),
    headlineLarge = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.ExtraBold,
        lineHeight = 32.sp,
        color = CineColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 27.sp,
        color = CineColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = CineColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = CineColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        color = CineColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        color = CineColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        color = CineColors.TextPrimary
    )
)

private val CineDarkColorScheme = darkColorScheme(
    primary = CineColors.Accent,
    onPrimary = Color.White,
    secondary = CineColors.SkyAccent,
    onSecondary = Color.Black,
    tertiary = CineColors.Purple4K,
    background = CineColors.ObsidianBg,
    onBackground = CineColors.TextPrimary,
    surface = CineColors.SurfaceDark,
    onSurface = CineColors.TextPrimary,
    surfaceVariant = CineColors.SurfaceElevated,
    onSurfaceVariant = CineColors.TextSecondary,
    outline = CineColors.GlassBorder,
    error = CineColors.ErrorRed,
    onError = Color.White
)

@Composable
fun CineStreamTheme(content: @Composable () -> Unit) {
    val currentDensity = LocalDensity.current
    val cappedDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale.coerceAtMost(1.15f)
    )
    CompositionLocalProvider(LocalDensity provides cappedDensity) {
        MaterialTheme(
            colorScheme = CineDarkColorScheme,
            typography = CineTypography,
            content = content
        )
    }
}
