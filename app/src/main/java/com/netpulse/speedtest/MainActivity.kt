package com.netpulse.speedtest

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.netpulse.speedtest.ui.NetPulseApp
import com.netpulse.speedtest.viewmodel.MainViewModel
import com.netpulse.speedtest.viewmodel.MainViewModelFactory

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val container = (application as NetPulseApplication).container
        val factory = MainViewModelFactory(
            repository = container.speedTestRepository,
            settingsRepository = container.settingsRepository,
            runSpeedTestUseCase = container.runSpeedTestUseCase
        )
        val viewModel = ViewModelProvider(this, factory)[MainViewModel::class.java]

        setContent {
            NetPulseApp(viewModel = viewModel)
        }
    }
}
