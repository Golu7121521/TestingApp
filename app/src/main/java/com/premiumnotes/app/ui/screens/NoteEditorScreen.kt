package com.premiumnotes.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.premiumnotes.app.R
import com.premiumnotes.app.ui.components.ColorDot
import com.premiumnotes.app.ui.components.ReminderSheet
import com.premiumnotes.app.ui.theme.AppColors
import com.premiumnotes.app.viewmodels.NoteEditorViewModel
import com.premiumnotes.app.viewmodels.ReminderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    nav: NavHostController,
    noteId: Long?,
    vm: NoteEditorViewModel = viewModel(),
    reminderVm: ReminderViewModel = viewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showReminder by remember { mutableStateOf(false) }

    LaunchedEffect(noteId) {
        vm.load(noteId)
        if (noteId != null) reminderVm.bind(noteId)
    }

    DisposableEffect(Unit) {
        onDispose { vm.flushOnExit() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (state.lastSavedAt == null) stringResource(R.string.label_title)
                        else stringResource(R.string.label_saved),
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        vm.flushOnExit()
                        nav.popBackStack()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showReminder = true }, enabled = state.noteId != null) {
                        Icon(Icons.Filled.Alarm, contentDescription = stringResource(R.string.action_add_reminder))
                    }
                    IconButton(onClick = {
                        val text = listOf(state.title, state.content).filter { it.isNotBlank() }.joinToString("\n\n")
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, state.title)
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(
                            Intent.createChooser(send, context.getString(R.string.share_chooser_title))
                        )
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.action_share))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(state.colorArgb.toInt()))
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .imePadding()
        ) {
            state.error?.let {
                Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            OutlinedTextField(
                value = state.title,
                onValueChange = vm::onTitleChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.label_title)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = state.content,
                onValueChange = vm::onContentChange,
                modifier = Modifier.fillMaxWidth().weight(1f),
                placeholder = { Text(stringResource(R.string.label_content)) },
                textStyle = MaterialTheme.typography.bodyLarge
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.label_word_count, state.wordCount) +
                        "  \u00B7  " + stringResource(R.string.label_char_count, state.charCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(AppColors.NoteColors) { color ->
                    ColorDot(
                        colorArgb = color,
                        selected = color == state.colorArgb,
                        modifier = Modifier
                            .clickable { vm.onColorChange(color) }
                            .semantics { contentDescription = "Note color" }
                    )
                }
            }
        }
    }

    if (showReminder) {
        ReminderSheet(
            reminderVm = reminderVm,
            onDismiss = { showReminder = false }
        )
    }
}
