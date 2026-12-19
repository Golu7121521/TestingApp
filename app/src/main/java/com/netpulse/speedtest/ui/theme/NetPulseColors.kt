package com.netpulse.speedtest.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Immutable
data class NetPulseColors(
    val isDark: Boolean,
    val background: Color,
    val backgroundSecondary: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceTranslucent: Color,
    val border: Color,
    val borderAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentBlue: Color,
    val accentCyan: Color,
    val accentPurple: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val scrim: Color,
    val gaugeTrack: Color,
    val gaugeTick: Color,
    val onAccent: Color
) {
    val backgroundGradient: Brush
        get() = Brush.verticalGradient(
            colors = listOf(background, backgroundSecondary, background)
        )

    val primaryButtonGradient: Brush
        get() = Brush.horizontalGradient(
            colors = listOf(accentCyan, accentBlue, accentPurple)
        )

    val cardBorderGradient: Brush
        get() = Brush.linearGradient(
            colors = listOf(
                borderAccent.copy(alpha = if (isDark) 0.45f else 0.35f),
                border.copy(alpha = if (isDark) 0.25f else 0.5f),
                accentPurple.copy(alpha = if (isDark) 0.35f else 0.25f)
            )
        )
}

val DarkNetPulseColors = NetPulseColors(
    isDark = true,
    background = Color(0xFF060914),
    backgroundSecondary = Color(0xFF0B1124),
    surface = Color(0xFF0F172E),
    surfaceElevated = Color(0xFF15203E),
    surfaceTranslucent = Color(0xE6101933),
    border = Color(0xFF1E2D52),
    borderAccent = Color(0xFF2979FF),
    textPrimary = Color(0xFFF3F7FF),
    textSecondary = Color(0xFFA7B5D6),
    textMuted = Color(0xFF6B7BA3),
    accentBlue = Color(0xFF2979FF),
    accentCyan = Color(0xFF00E5FF),
    accentPurple = Color(0xFF8B5CF6),
    success = Color(0xFF10E5A0),
    warning = Color(0xFFFFB84D),
    error = Color(0xFFFF4D6D),
    scrim = Color(0xB803050C),
    gaugeTrack = Color(0xFF192647),
    gaugeTick = Color(0xFF3A4D7A),
    onAccent = Color(0xFFFFFFFF)
)

val LightNetPulseColors = NetPulseColors(
    isDark = false,
    background = Color(0xFFF2F6FC),
    backgroundSecondary = Color(0xFFE7EFFA),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF8FAFF),
    surfaceTranslucent = Color(0xF5FFFFFF),
    border = Color(0xFFD5E1F2),
    borderAccent = Color(0xFF1D4ED8),
    textPrimary = Color(0xFF0B132B),
    textSecondary = Color(0xFF425270),
    textMuted = Color(0xFF7484A3),
    accentBlue = Color(0xFF1D4ED8),
    accentCyan = Color(0xFF0284C7),
    accentPurple = Color(0xFF7C3AED),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    error = Color(0xFFE11D48),
    scrim = Color(0x880B132B),
    gaugeTrack = Color(0xFFDCE6F5),
    gaugeTick = Color(0xFF94A7C7),
    onAccent = Color(0xFFFFFFFF)
)
