package com.netspeed.tester

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.netspeed.tester.data.ThemeMode
import com.netspeed.tester.ui.NetSpeedRoot
import com.netspeed.tester.ui.theme.NetSpeedTheme
import com.netspeed.tester.ui.viewmodel.HistoryViewModel
import com.netspeed.tester.ui.viewmodel.HomeViewModel
import com.netspeed.tester.ui.viewmodel.SettingsViewModel
import com.netspeed.tester.ui.viewmodel.VmFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val factory = VmFactory((application as NetSpeedApp).container)
        setContent {
            val home: HomeViewModel = viewModel(factory = factory)
            val history: HistoryViewModel = viewModel(factory = factory)
            val settings: SettingsViewModel = viewModel(factory = factory)
            val appSettings by settings.settings.collectAsStateWithLifecycle()
            val dark = when (appSettings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            NetSpeedTheme(dark) { NetSpeedRoot(home, history, settings) }
        }
    }
}
