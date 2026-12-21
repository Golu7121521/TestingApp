package com.premiumnotes.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.premiumnotes.app.data.database.ReminderEntity
import com.premiumnotes.app.notifications.ReminderScheduler
import com.premiumnotes.app.repository.NotesRepository
import com.premiumnotes.app.utilities.DateTimeUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RemindersUiState(
    val upcoming: List<ReminderEntity> = emptyList(),
    val overdue: List<ReminderEntity> = emptyList(),
    val completed: List<ReminderEntity> = emptyList(),
    val allReminders: List<ReminderEntity> = emptyList()
)

class RemindersViewModel(
    private val repository: NotesRepository,
    private val scheduler: ReminderScheduler
) : ViewModel() {

    val uiState: StateFlow<RemindersUiState> = repository.getAllReminders()
        .map { list ->
            val now = System.currentTimeMillis()
            RemindersUiState(
                upcoming = list.filter { !it.isCompleted && it.triggerAtMillis >= now },
                overdue = list.filter { DateTimeUtils.isOverdue(it.triggerAtMillis, it.isCompleted, now) },
                completed = list.filter { it.isCompleted },
                allReminders = list
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = RemindersUiState()
        )

    fun remindersForNote(noteId: Long) = repository.getRemindersForNote(noteId)

    fun canScheduleExactAlarms(): Boolean = scheduler.canScheduleExactAlarms()

    fun addOrUpdateReminder(
        id: Long = 0L,
        noteId: Long,
        title: String,
        preview: String,
        triggerAtMillis: Long
    ) {
        viewModelScope.launch {
            val entity = ReminderEntity(
                id = id,
                noteId = noteId,
                title = title.ifBlank { "Untitled Note" },
                contentPreview = preview.take(140),
                triggerAtMillis = triggerAtMillis,
                isCompleted = false
            )
            val savedId = if (id == 0L) {
                repository.saveReminder(entity)
            } else {
                repository.updateReminder(entity)
                id
            }
            scheduler.schedule(entity.copy(id = savedId))
        }
    }

    fun toggleCompleted(reminder: ReminderEntity) {
        viewModelScope.launch {
            val newState = !reminder.isCompleted
            repository.setReminderCompleted(reminder.id, newState)
            if (newState) {
                scheduler.cancel(reminder.id)
            } else if (reminder.triggerAtMillis > System.currentTimeMillis()) {
                scheduler.schedule(reminder.copy(isCompleted = false))
            }
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            scheduler.cancel(reminder.id)
            repository.deleteReminder(reminder)
        }
    }
}
