package com.premiumnotes.app.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.premiumnotes.app.R
import com.premiumnotes.app.data.database.ReminderEntity
import com.premiumnotes.app.ui.components.EmptyStateIllustration
import com.premiumnotes.app.ui.components.ReminderProgressRing
import com.premiumnotes.app.ui.components.ReminderScheduleDialog
import com.premiumnotes.app.utilities.DateTimeUtils
import com.premiumnotes.app.viewmodels.RemindersViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    viewModel: RemindersViewModel,
    onOpenNote: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var reschedulingReminder by remember { mutableStateOf<ReminderEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Reminders", style = MaterialTheme.typography.headlineSmall) })
        }
    ) { innerPadding ->
        if (state.allReminders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateIllustration(
                    title = stringResource(R.string.empty_reminders_title),
                    subtitle = stringResource(R.string.empty_reminders_subtitle)
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ReminderProgressRing(
                                completed = state.completed.size,
                                total = state.allReminders.size
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = "Reminder Overview",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${state.upcoming.size} upcoming • ${state.overdue.size} overdue • ${state.completed.size} done",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (state.overdue.isNotEmpty()) {
                    item {
                        Text(
                            text = "Overdue",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    items(state.overdue, key = { "ov_${it.id}" }) { reminder ->
                        ReminderItemCard(
                            reminder = reminder,
                            isOverdue = true,
                            onOpenNote = { onOpenNote(reminder.noteId) },
                            onToggleComplete = { viewModel.toggleCompleted(reminder) },
                            onReschedule = { reschedulingReminder = reminder },
                            onDelete = { viewModel.deleteReminder(reminder) }
                        )
                    }
                }

                if (state.upcoming.isNotEmpty()) {
                    item {
                        Text(
                            text = "Upcoming",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(state.upcoming, key = { "up_${it.id}" }) { reminder ->
                        ReminderItemCard(
                            reminder = reminder,
                            isOverdue = false,
                            onOpenNote = { onOpenNote(reminder.noteId) },
                            onToggleComplete = { viewModel.toggleCompleted(reminder) },
                            onReschedule = { reschedulingReminder = reminder },
                            onDelete = { viewModel.deleteReminder(reminder) }
                        )
                    }
                }

                if (state.completed.isNotEmpty()) {
                    item {
                        Text(
                            text = "Completed",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(state.completed, key = { "done_${it.id}" }) { reminder ->
                        ReminderItemCard(
                            reminder = reminder,
                            isOverdue = false,
                            onOpenNote = { onOpenNote(reminder.noteId) },
                            onToggleComplete = { viewModel.toggleCompleted(reminder) },
                            onReschedule = { reschedulingReminder = reminder },
                            onDelete = { viewModel.deleteReminder(reminder) }
                        )
                    }
                }
            }
        }
    }

    reschedulingReminder?.let { target ->
        ReminderScheduleDialog(
            initialTimeMillis = target.triggerAtMillis,
            onDismiss = { reschedulingReminder = null },
            onConfirm = { newTime ->
                viewModel.addOrUpdateReminder(
                    id = target.id,
                    noteId = target.noteId,
                    title = target.title,
                    preview = target.contentPreview,
                    triggerAtMillis = newTime
                )
                reschedulingReminder = null
            }
        )
    }
}

@Composable
private fun ReminderItemCard(
    reminder: ReminderEntity,
    isOverdue: Boolean,
    onOpenNote: () -> Unit,
    onToggleComplete: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenNote)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = reminder.isCompleted,
                onCheckedChange = { onToggleComplete() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = DateTimeUtils.formatDateTime(reminder.triggerAtMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onReschedule) {
                Icon(painter = painterResource(R.drawable.ic_edit), contentDescription = "Reschedule reminder")
            }
            IconButton(onClick = onDelete) {
                Icon(painter = painterResource(R.drawable.ic_delete), contentDescription = "Delete reminder")
            }
        }
    }
}
