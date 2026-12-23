package com.stremio.client.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val CinemaBlack = Color(0xFF08080B)
val CinemaGold = Color(0xFFE8BC62)
val CinemaGoldLight = Color(0xFFF7DC9C)

private val DarkColorScheme = darkColorScheme(
    primary = CinemaGold,
    onPrimary = Color(0xFF1C1400),
    primaryContainer = Color(0xFF3A2D0E),
    onPrimaryContainer = CinemaGoldLight,
    secondary = CinemaGoldLight,
    onSecondary = Color(0xFF1C1400),
    secondaryContainer = Color(0xFF3A2D0E),
    onSecondaryContainer = CinemaGoldLight,
    background = CinemaBlack,
    onBackground = Color(0xFFF5F3EE),
    surface = CinemaBlack,
    onSurface = Color(0xFFF5F3EE),
    surfaceVariant = Color(0xFF17171D),
    onSurfaceVariant = Color(0xFFA5A3AD),
    surfaceContainerHigh = Color(0xFF17171D),
    outline = Color(0xFF3A3942),
    outlineVariant = Color(0xFF26252D),
    error = Color(0xFFFF6B6B)
)

private val Base = Typography()

private val CinemaTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
        fontSize = 32.sp, lineHeight = 38.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 30.sp
    ),
    titleLarge = Base.titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
    labelSmall = Base.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun StremioClientTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = CinemaTypography,
        shapes = Shapes(
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(20.dp)
        ),
        content = content
    )
}
