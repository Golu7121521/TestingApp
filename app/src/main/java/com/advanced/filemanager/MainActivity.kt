package com.advanced.filemanager

import android.content.ActivityNotFoundException
import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.advanced.filemanager.permissions.StoragePermissions
import com.advanced.filemanager.presentation.AppRoot
import com.advanced.filemanager.presentation.MainViewModel
import com.advanced.filemanager.presentation.components.FileManagerTheme

class MainActivity : ComponentActivity() {
    private var access by mutableStateOf(false)
    private val vm: MainViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { checkAccess() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT))
        access = StoragePermissions.hasAccess(this)
        setContent {
            val s by vm.settings.collectAsStateWithLifecycle()
            FileManagerTheme(s.theme, s.fontScale) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot(vm, access, ::requestAccess)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkAccess()
    }

    private fun checkAccess() {
        val now = StoragePermissions.hasAccess(this)
        if (now != access) {
            access = now
            if (now) vm.refreshAll()
        }
    }

    private fun requestAccess() {
        if (StoragePermissions.usesSettingsScreen()) {
            try {
                startActivity(StoragePermissions.settingsIntent(this))
            } catch (e: ActivityNotFoundException) {
                try {
                    startActivity(StoragePermissions.fallbackSettingsIntent())
                } catch (e2: Exception) {
                    vm.event("Open Android Settings and allow \"All files access\" for this app.")
                }
            }
        } else {
            permissionLauncher.launch(StoragePermissions.legacyPermissions)
        }
    }
}
