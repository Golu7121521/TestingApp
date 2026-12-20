package com.premiumnotes.app.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.premiumnotes.app.PremiumNotesApplication
import com.premiumnotes.app.data.repository.NoteRepository
import com.premiumnotes.app.data.repository.ReminderRepository
import com.premiumnotes.app.domain.model.Note
import com.premiumnotes.app.domain.model.Reminder
import com.premiumnotes.app.utilities.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A reminder joined with its note so screens can show the title and preview. */
data class ReminderItem(
    val reminder: Reminder,
    val noteTitle: String,
    val notePreview: String,
    val isOverdue: Boolean
)

/** Groups reminders into upcoming, overdue and completed for the Reminders and Calendar screens. */
class RemindersViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as PremiumNotesApplication).container
    private val reminderRepo: ReminderRepository = container.reminderRepository
    private val noteRepo: NoteRepository = container.noteRepository

    /** Emits once a minute so overdue status updates even when no database change happens. */
    private val minuteTicker: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000)
        }
    }

    private val allPending: StateFlow<List<ReminderItem>> = combine(
        reminderRepo.observePending(),
        noteRepo.observeActive(),
        minuteTicker
    ) { pending, notes, now -> join(pending, notes, now) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val upcoming: StateFlow<List<ReminderItem>> = allPending
        .map { items -> items.filter { !it.isOverdue } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val overdue: StateFlow<List<ReminderItem>> = allPending
        .map { items -> items.filter { it.isOverdue } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completed: StateFlow<List<ReminderItem>> = reminderRepo.observeCompleted()
        .combine(noteRepo.observeActive()) { completed, notes ->
            join(completed, notes, System.currentTimeMillis())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun markCompleted(item: ReminderItem, completed: Boolean) = viewModelScope.launch {
        reminderRepo.setCompleted(item.reminder.id, completed)
        if (completed) ReminderScheduler.cancel(getApplication(), item.reminder.id)
    }

    fun reschedule(item: ReminderItem, triggerAtMillis: Long) = viewModelScope.launch {
        reminderRepo.reschedule(item.reminder.id, triggerAtMillis)
        ReminderScheduler.schedule(getApplication(), item.reminder.id, triggerAtMillis)
    }

    fun delete(item: ReminderItem) = viewModelScope.launch {
        ReminderScheduler.cancel(getApplication(), item.reminder.id)
        reminderRepo.delete(item.reminder.id)
    }

    private fun join(reminders: List<Reminder>, notes: List<Note>, now: Long): List<ReminderItem> {
        val byId = notes.associateBy { it.id }
        return reminders.mapNotNull { r ->
            val note = byId[r.noteId] ?: return@mapNotNull null
            ReminderItem(
                reminder = r,
                noteTitle = note.title,
                notePreview = note.content.take(120),
                isOverdue = !r.isCompleted && r.triggerAtMillis < now
            )
        }
    }
}
