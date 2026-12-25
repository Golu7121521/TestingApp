package com.stremio.client

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.stremio.client.ui.navigation.AppNavigation
import com.stremio.client.ui.theme.StremioClientTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        coil.Coil.setImageLoader(
            coil.ImageLoader.Builder(applicationContext)
                .okHttpClient(com.stremio.client.data.network.NetworkModule.okHttpClient)
                .build()
        )
        setContent {
            StremioClientTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    com.stremio.client.ui.components.NoPressEffect { AppNavigation() }
                }
            }
        }
    }
}
