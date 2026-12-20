package com.premiumnotes.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.premiumnotes.app.navigation.AppNavHost
import com.premiumnotes.app.ui.theme.PremiumNotesTheme
import com.premiumnotes.app.viewmodels.NotesViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val notesVm: NotesViewModel = viewModel()
            val themeMode by notesVm.themeMode.collectAsStateWithLifecycle()
            PremiumNotesTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavHost(initialNoteId = intentNoteId())
                }
            }
        }
    }

    /** Extracts a note id from a notification tap (premiumnotes://note/{id} or extra). */
    private fun intentNoteId(): Long? {
        intent?.data?.lastPathSegment?.toLongOrNull()?.let { return it }
        val extra = intent?.getLongExtra("note_id", -1L) ?: -1L
        return extra.takeIf { it > 0 }
    }
}
