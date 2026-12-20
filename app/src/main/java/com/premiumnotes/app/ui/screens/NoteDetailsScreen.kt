package com.premiumnotes.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.premiumnotes.app.R
import com.premiumnotes.app.domain.model.Note
import com.premiumnotes.app.navigation.Route
import com.premiumnotes.app.viewmodels.NoteDetailsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDetailsScreen(nav: NavHostController, noteId: Long, vm: NoteDetailsViewModel = viewModel()) {
    LaunchedEffect(noteId) { vm.bind(noteId) }
    val note by vm.note.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(note?.title?.ifBlank { stringResource(R.string.label_untitled) } ?: "") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    note?.let { n ->
                        IconButton(onClick = { vm.togglePinned() }) {
                            Icon(
                                Icons.Filled.PushPin,
                                contentDescription = stringResource(if (n.isPinned) R.string.action_unpin else R.string.action_pin)
                            )
                        }
                        IconButton(onClick = { nav.navigate(Route.editor(n.id)) }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        IconButton(onClick = {
                            val text = listOf(n.title, n.content).filter { it.isNotBlank() }.joinToString("\n\n")
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(
                                Intent.createChooser(send, context.getString(R.string.share_chooser_title))
                            )
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.action_share))
                        }
                        IconButton(onClick = {
                            if (n.isArchived) vm.unarchive() else vm.archive()
                            nav.popBackStack()
                        }) {
                            Icon(
                                if (n.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                contentDescription = stringResource(
                                    if (n.isArchived) R.string.action_unarchive else R.string.action_archive
                                )
                            )
                        }
                        IconButton(onClick = {
                            vm.moveToTrash()
                            nav.popBackStack()
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                }
            )
        }
    ) { padding ->
        val current = note
        if (current == null) {
            Column(modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp)) {
                Text(
                    text = stringResource(R.string.error_note_missing),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(Color(current.colorArgb.toInt()))
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = current.title.ifBlank { stringResource(R.string.label_untitled) },
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFF1C1B1F)
                )
                Text(
                    text = current.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF1C1B1F)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.label_word_count, current.wordCount) +
                        "  \u00B7  " + stringResource(R.string.label_char_count, current.charCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF5B5862)
                )
            }
        }
    }
}

