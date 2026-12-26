package com.neonreel.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neonreel.app.domain.model.AppThemeMode
import com.neonreel.app.ui.navigation.NeonReelApp
import com.neonreel.app.ui.theme.NeonReelTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as NeonReelApplication).container

        setContent {
            val themeMode by container.userPreferencesRepository.themeMode
                .collectAsStateWithLifecycle(initialValue = AppThemeMode.NEON_DARK)

            NeonReelTheme(themeMode = themeMode) {
                NeonReelApp(container = container)
            }
        }
    }
}
