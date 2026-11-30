package com.dualpane.filemanager

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

data class MtColors(
    val dark: Boolean, val bar: Color, val onBar: Color, val bg: Color, val text: Color, val sub: Color,
    val iconBg: Color, val bottom: Color, val bottomIcon: Color, val sel: Color, val accent: Color, val divider: Color,
    val editorBg: Color, val gutterBg: Color,
    val cComment: Color, val cString: Color, val cNumber: Color, val cKeyword: Color
)

val MtLight = MtColors(
    false, Color(0xFF2B2B2B), Color.White, Color(0xFFC4C4C4), Color(0xFF1C1C1C), Color(0xFF454545),
    Color(0xFF1E1E1E), Color(0xFFD2D2D2), Color(0xFF5A5A5A), Color(0xFF9CC3F0), Color(0xFF1E88E5), Color(0xFF8A8A8A),
    Color(0xFFF4F4F4), Color(0xFFE0E0E0),
    Color(0xFF6B8E6B), Color(0xFF2E7D32), Color(0xFFE65100), Color(0xFF6A1B9A)
)
val MtDark = MtColors(
    true, Color(0xFF1B1B1B), Color.White, Color(0xFF2A2A2A), Color(0xFFE6E6E6), Color(0xFF9E9E9E),
    Color(0xFF3C3C3C), Color(0xFF1B1B1B), Color(0xFFBDBDBD), Color(0xFF2F4B6E), Color(0xFF64B5F6), Color(0xFF3A3A3A),
    Color(0xFF1E1E1E), Color(0xFF252525),
    Color(0xFF7C9F7C), Color(0xFF81C784), Color(0xFFFFB74D), Color(0xFFCE93D8)
)

val LocalMt = staticCompositionLocalOf { MtLight }

@Composable
fun AppTheme(theme: Int, content: @Composable () -> Unit) {
    val dark = theme == 1 || (theme == 2 && isSystemInDarkTheme())
    val c = if (dark) MtDark else MtLight
    val scheme = if (dark) darkColorScheme(primary = c.accent, surface = Color(0xFF303030), background = c.bg)
    else lightColorScheme(primary = Color(0xFF1E88E5))
    val view = LocalView.current
    SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        w.statusBarColor = c.bar.toArgb()
        w.navigationBarColor = c.bottom.toArgb()
        val ctl = WindowCompat.getInsetsController(w, view)
        ctl.isAppearanceLightStatusBars = false
        ctl.isAppearanceLightNavigationBars = !dark
    }
    CompositionLocalProvider(LocalMt provides c) { MaterialTheme(colorScheme = scheme, content = content) }
}
