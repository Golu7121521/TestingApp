package com.netpulse.speedtest.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.data.ThemeMode
import com.netpulse.speedtest.utils.MotionUtils

@Immutable
data class NetPulseSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 28.dp,
    val xxl: Dp = 36.dp
)

@Immutable
data class NetPulseRadii(
    val sm: Dp = 10.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 22.dp,
    val xl: Dp = 28.dp,
    val pill: Dp = 100.dp
)

@Immutable
data class NetPulseMotion(
    val reducedMotion: Boolean = false,
    val fastMs: Int = 160,
    val normalMs: Int = 280,
    val slowMs: Int = 450
) {
    fun duration(targetMs: Int): Int = if (reducedMotion) 1 else targetMs
}

val LocalNetPulseColors = staticCompositionLocalOf { DarkNetPulseColors }
val LocalNetPulseTypography = staticCompositionLocalOf { NetPulseTypography() }
val LocalNetPulseSpacing = staticCompositionLocalOf { NetPulseSpacing() }
val LocalNetPulseRadii = staticCompositionLocalOf { NetPulseRadii() }
val LocalNetPulseMotion = staticCompositionLocalOf { NetPulseMotion() }

object NetPulseTheme {
    val colors: NetPulseColors
        @Composable
        @ReadOnlyComposable
        get() = LocalNetPulseColors.current

    val typography: NetPulseTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalNetPulseTypography.current

    val spacing: NetPulseSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalNetPulseSpacing.current

    val radii: NetPulseRadii
        @Composable
        @ReadOnlyComposable
        get() = LocalNetPulseRadii.current

    val motion: NetPulseMotion
        @Composable
        @ReadOnlyComposable
        get() = LocalNetPulseMotion.current
}

@Composable
fun NetPulseThemeRoot(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val colors = if (useDark) DarkNetPulseColors else LightNetPulseColors
    val context = LocalContext.current
    val reducedMotion = remember(context) { MotionUtils.isReducedMotionEnabled(context) }
    val motion = remember(reducedMotion) { NetPulseMotion(reducedMotion = reducedMotion) }

    CompositionLocalProvider(
        LocalNetPulseColors provides colors,
        LocalNetPulseTypography provides NetPulseTypography(),
        LocalNetPulseSpacing provides NetPulseSpacing(),
        LocalNetPulseRadii provides NetPulseRadii(),
        LocalNetPulseMotion provides motion,
        content = content
    )
}
