package com.audiostudio.pro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import com.audiostudio.pro.navigation.AudioStudioRoot
import com.audiostudio.pro.presentation.MainViewModel
import com.audiostudio.pro.ui.theme.AudioStudioTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as AudioStudioApp
        viewModel = ViewModelProvider(
            this,
            MainViewModel.Factory(app, app.container)
        )[MainViewModel::class.java]

        setContent {
            val settings by viewModel.settings.collectAsState()
            AudioStudioTheme(studioTheme = settings.theme) {
                AudioStudioRoot(viewModel = viewModel)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.saveActiveProjectNow()
    }
}
