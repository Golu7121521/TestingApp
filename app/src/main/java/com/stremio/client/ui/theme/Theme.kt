package com.stremio.client.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object OttColors {
    val BackgroundPrimary = Color(0xFF090A0F)
    val BackgroundSecondary = Color(0xFF12141C)
    val CardSurface = Color(0xFF1A1D27)
    val CardSurfaceElevated = Color(0xFF222634)
    val AccentPrimary = Color(0xFF7C5CFF)
    val AccentSecondary = Color(0xFFA78BFA)
    val AccentContainer = Color(0xFF241D44)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)
    val Divider = Color(0xFF292B36)
    val BorderSubtle = Color(0xFF2E3140)
    val RatingGold = Color(0xFFF5C518)
    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF59E0B)
    val Error = Color(0xFFEF4444)
}

private val DarkColorScheme = darkColorScheme(
    primary = OttColors.AccentPrimary,
    onPrimary = Color.White,
    primaryContainer = OttColors.AccentContainer,
    onPrimaryContainer = OttColors.AccentSecondary,
    secondary = OttColors.AccentSecondary,
    onSecondary = Color(0xFF160F33),
    secondaryContainer = OttColors.AccentContainer,
    onSecondaryContainer = OttColors.AccentSecondary,
    tertiary = OttColors.RatingGold,
    onTertiary = Color(0xFF1F1600),
    background = OttColors.BackgroundPrimary,
    onBackground = OttColors.TextPrimary,
    surface = OttColors.BackgroundSecondary,
    onSurface = OttColors.TextPrimary,
    surfaceVariant = OttColors.CardSurface,
    onSurfaceVariant = OttColors.TextSecondary,
    surfaceContainerLowest = OttColors.BackgroundPrimary,
    surfaceContainerLow = OttColors.BackgroundSecondary,
    surfaceContainer = OttColors.CardSurface,
    surfaceContainerHigh = OttColors.CardSurfaceElevated,
    surfaceContainerHighest = Color(0xFF2A2E3F),
    outline = OttColors.BorderSubtle,
    outlineVariant = OttColors.Divider,
    error = OttColors.Error,
    onError = Color.White
)

private val OttTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.1).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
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
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp
    )
)

private val OttShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun StremioClientTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = OttTypography,
        shapes = OttShapes,
        content = content
    )
}
