package com.neonreel.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val NeonCyan = Color(0xFF00F5FF)
val NeonViolet = Color(0xFFB026FF)
val NeonMagenta = Color(0xFFFF2BD6)
val DeepCharcoal = Color(0xFF080A0F)
val DarkGraphite = Color(0xFF121620)
val ElevatedGraphite = Color(0xFF1A202E)
val TextPrimaryDark = Color(0xFFF4F7FA)
val TextSecondaryDark = Color(0xFF9BA7B8)

private val NeonDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF002022),
    secondary = NeonViolet,
    onSecondary = Color.White,
    tertiary = NeonMagenta,
    onTertiary = Color.White,
    background = DeepCharcoal,
    onBackground = TextPrimaryDark,
    surface = DarkGraphite,
    onSurface = TextPrimaryDark,
    surfaceVariant = ElevatedGraphite,
    onSurfaceVariant = TextSecondaryDark,
    outline = Color(0xFF2B3447),
    error = Color(0xFFFF5C77),
    onError = Color.White
)

private val NeonLightColorScheme = lightColorScheme(
    primary = Color(0xFF008B99),
    onPrimary = Color.White,
    secondary = Color(0xFF7B1FA2),
    onSecondary = Color.White,
    tertiary = Color(0xFFC2185B),
    onTertiary = Color.White,
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF11151E),
    surface = Color.White,
    onSurface = Color(0xFF11151E),
    surfaceVariant = Color(0xFFE7ECF4),
    onSurfaceVariant = Color(0xFF4B5568),
    outline = Color(0xFFCBD4E1)
)

private val NeonTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

@Composable
fun NeonReelTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) NeonDarkColorScheme else NeonLightColorScheme,
        typography = NeonTypography,
        content = content
    )
}
