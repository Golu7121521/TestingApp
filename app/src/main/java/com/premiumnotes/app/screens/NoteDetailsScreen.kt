package com.premiumnotes.app.screens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.premiumnotes.app.R
import com.premiumnotes.app.data.database.Converters
import com.premiumnotes.app.ui.components.ReminderScheduleDialog
import com.premiumnotes.app.ui.theme.noteCardColor
import com.premiumnotes.app.utilities.DateTimeUtils
import com.premiumnotes.app.utilities.ShareUtils
import com.premiumnotes.app.utilities.TextStatsUtils
import com.premiumnotes.app.viewmodels.NotesViewModel
import com.premiumnotes.app.viewmodels.RemindersViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDetailsScreen(
    noteId: Long,
    notesViewModel: NotesViewModel,
    remindersViewModel: RemindersViewModel,
    onNavigateBack: () -> Unit,
    onEditNote: (Long) -> Unit
) {
    val note by notesViewModel.observeNote(noteId).collectAsStateWithLifecycle(initialValue = null)
    val reminders by remindersViewModel.remindersForNote(noteId).collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val converters = remember { Converters() }
    var showReminderDialog by remember { mutableStateOf(false) }

    val currentNote = note
    if (currentNote == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Note not found", style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    val isDark = isSystemInDarkTheme()
    val bgColor = noteCardColor(currentNote.colorIndex, isDark)
    val checklist = remember(currentNote.checklistJson) { converters.toChecklist(currentNote.checklistJson) }
    val stats = remember(currentNote.title, currentNote.content) {
        TextStatsUtils.compute(currentNote.title, currentNote.content)
    }

    Scaffold(
        containerColor = bgColor,
        topBar = {
            TopAppBar(
                title = { Text("Note Details") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(painter = painterResource(R.drawable.ic_back), contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { notesViewModel.togglePin(currentNote) }) {
                        Icon(
                            painter = painterResource(if (currentNote.isPinned) R.drawable.ic_pin_filled else R.drawable.ic_pin),
                            contentDescription = "Pin or unpin note"
                        )
                    }
                    IconButton(onClick = { showReminderDialog = true }) {
                        Icon(painter = painterResource(R.drawable.ic_reminder), contentDescription = "Add reminder")
                    }
                    IconButton(onClick = {
                        ShareUtils.shareNote(context, currentNote.title, currentNote.content)
                    }) {
                        Icon(painter = painterResource(R.drawable.ic_share), contentDescription = "Share note")
                    }
                    IconButton(onClick = {
                        notesViewModel.archiveNote(currentNote.id, !currentNote.isArchived)
                        onNavigateBack()
                    }) {
                        Icon(
                            painter = painterResource(if (currentNote.isArchived) R.drawable.ic_unarchive else R.drawable.ic_archive),
                            contentDescription = "Archive note"
                        )
                    }
                    IconButton(onClick = {
                        notesViewModel.trashNote(currentNote.id, true)
                        onNavigateBack()
                    }) {
                        Icon(painter = painterResource(R.drawable.ic_delete), contentDescription = "Move to trash")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onEditNote(currentNote.id) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(painter = painterResource(R.drawable.ic_edit), contentDescription = "Edit note")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = currentNote.title.ifBlank { "Untitled Note" },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Updated ${DateTimeUtils.formatDateTime(currentNote.updatedAt)} • ${stats.words} words • ${stats.characters} chars",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (currentNote.content.isNotBlank()) {
                Text(
                    text = currentNote.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (checklist.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Checklist",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                checklist.forEachIndexed { idx, item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = item.isChecked,
                            onCheckedChange = { checked ->
                                val updated = checklist.toMutableList().also {
                                    it[idx] = item.copy(isChecked = checked)
                                }
                                scope.launch {
                                    notesViewModel.saveOrUpdateNote(
                                        currentNote.copy(checklistJson = converters.fromChecklist(updated))
                                    )
                                }
                            }
                        )
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                            )
                        )
                    }
                }
            }

            if (reminders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Scheduled Reminders",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                reminders.forEach { reminder ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = DateTimeUtils.formatDateTime(reminder.triggerAtMillis),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = if (reminder.isCompleted) "Completed" else "Active",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { remindersViewModel.deleteReminder(reminder) }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete),
                                    contentDescription = "Delete reminder"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReminderDialog) {
        ReminderScheduleDialog(
            onDismiss = { showReminderDialog = false },
            onConfirm = { triggerMillis ->
                remindersViewModel.addOrUpdateReminder(
                    noteId = currentNote.id,
                    title = currentNote.title,
                    preview = currentNote.content,
                    triggerAtMillis = triggerMillis
                )
                showReminderDialog = false
            }
        )
    }
}
