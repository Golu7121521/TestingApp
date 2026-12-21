package com.premiumnotes.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import com.premiumnotes.app.navigation.PremiumNotesAppRoot
import com.premiumnotes.app.notifications.ReminderNotificationHelper
import com.premiumnotes.app.ui.theme.PremiumNotesTheme
import com.premiumnotes.app.viewmodels.AppViewModelFactory
import com.premiumnotes.app.viewmodels.NotesViewModel
import com.premiumnotes.app.viewmodels.RemindersViewModel
import com.premiumnotes.app.viewmodels.SettingsViewModel

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        val app = application as PremiumNotesApplication
        val factory = AppViewModelFactory(app)
        val notesViewModel = ViewModelProvider(this, factory)[NotesViewModel::class.java]
        val remindersViewModel = ViewModelProvider(this, factory)[RemindersViewModel::class.java]
        val settingsViewModel = ViewModelProvider(this, factory)[SettingsViewModel::class.java]

        val launchedNoteId = intent?.getLongExtra(ReminderNotificationHelper.EXTRA_NOTE_ID, -1L)
            ?.takeIf { it > 0L }

        setContent {
            val prefs by settingsViewModel.preferences.collectAsStateWithLifecycle()
            PremiumNotesTheme(themeMode = prefs.themeMode) {
                PremiumNotesAppRoot(
                    notesViewModel = notesViewModel,
                    remindersViewModel = remindersViewModel,
                    settingsViewModel = settingsViewModel,
                    initialNoteId = launchedNoteId
                )
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
