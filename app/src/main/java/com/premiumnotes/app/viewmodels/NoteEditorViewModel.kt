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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class EditorState(
    val noteId: Long? = null,
    val title: String = "",
    val content: String = "",
    val colorArgb: Long = 0xFFFFFFFF,
    val categoryId: Long? = null,
    val isLoading: Boolean = true,
    val lastSavedAt: Long? = null,
    val error: String? = null
) {
    val wordCount: Int get() = content.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    val charCount: Int get() = content.length
}

/** Handles creating and editing a note, with debounced auto-save. */
class NoteEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as PremiumNotesApplication).container
    private val noteRepo: NoteRepository = container.noteRepository
    private val reminderRepo: ReminderRepository = container.reminderRepository

    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state

    private var autoSaveJob: Job? = null

    fun load(noteId: Long?) {
        if (noteId == null || noteId <= 0) {
            _state.value = EditorState(isLoading = false)
            return
        }
        viewModelScope.launch {
            val note = noteRepo.getById(noteId)
            _state.value = if (note != null) {
                EditorState(
                    noteId = note.id,
                    title = note.title,
                    content = note.content,
                    colorArgb = note.colorArgb,
                    categoryId = note.categoryId,
                    isLoading = false,
                    lastSavedAt = note.updatedAt
                )
            } else {
                EditorState(isLoading = false, error = "This note no longer exists.")
            }
        }
    }

    fun onTitleChange(value: String) = update { it.copy(title = value) }

    fun onContentChange(value: String) = update { it.copy(content = value) }

    fun onColorChange(colorArgb: Long) = update { it.copy(colorArgb = colorArgb) }

    fun onCategoryChange(categoryId: Long?) = update { it.copy(categoryId = categoryId) }

    /** Debounced auto-save: writes 800 ms after the last change. */
    private fun update(transform: (EditorState) -> EditorState) {
        _state.value = transform(_state.value)
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(800)
            save()
        }
    }

    /** Saves immediately; creates the note on first save and keeps its id afterwards. */
    private val saveMutex = Mutex()

    suspend fun save(): Long? = saveMutex.withLock { saveLocked() }

    private suspend fun saveLocked(): Long? {
        val current = _state.value
        if (current.isLoading) return current.noteId
        if (current.title.isBlank() && current.content.isBlank()) return current.noteId
        return try {
            val id = if (current.noteId == null) {
                noteRepo.create(current.title, current.content, current.colorArgb, current.categoryId)
            } else {
                noteRepo.update(
                    Note(
                        id = current.noteId,
                        title = current.title,
                        content = current.content,
                        colorArgb = current.colorArgb,
                        categoryId = current.categoryId,
                        isPinned = false,
                        isArchived = false,
                        isTrashed = false,
                        createdAt = 0,
                        updatedAt = 0
                    )
                )
                current.noteId
            }
            _state.value = _state.value.copy(
                noteId = id,
                lastSavedAt = System.currentTimeMillis(),
                error = null
            )
            id
        } catch (e: Exception) {
            _state.value = _state.value.copy(error = "Could not save note: ${e.message ?: "unknown error"}")
            null
        }
    }

    /** Flushes any pending auto-save, e.g. when leaving the screen. */
    fun flushOnExit() {
        autoSaveJob?.cancel()
        viewModelScope.launch { save() }
    }
}

/** Reminder management for a single note. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReminderViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as PremiumNotesApplication).container
    private val reminderRepo: ReminderRepository = container.reminderRepository
    private val noteRepo: NoteRepository = container.noteRepository

    val noteId = MutableStateFlow<Long?>(null)

    val reminders: StateFlow<List<Reminder>> = noteId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else reminderRepo.observeForNote(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun bind(noteId: Long) {
        this.noteId.value = noteId
    }

    fun add(triggerAtMillis: Long, onResult: (String?) -> Unit = {}) {
        val id = noteId.value ?: return onResult("Save the note first.")
        viewModelScope.launch {
            runCatching {
                val reminderId = reminderRepo.create(id, triggerAtMillis)
                ReminderScheduler.schedule(getApplication(), reminderId, triggerAtMillis)
            }.onSuccess { onResult(null) }.onFailure { onResult(it.message ?: "Could not add reminder") }
        }
    }

    fun reschedule(reminder: Reminder, triggerAtMillis: Long) = viewModelScope.launch {
        reminderRepo.reschedule(reminder.id, triggerAtMillis)
        ReminderScheduler.schedule(getApplication(), reminder.id, triggerAtMillis)
    }

    fun markCompleted(reminder: Reminder, completed: Boolean) = viewModelScope.launch {
        reminderRepo.setCompleted(reminder.id, completed)
        if (completed) ReminderScheduler.cancel(getApplication(), reminder.id)
    }

    fun delete(reminder: Reminder) = viewModelScope.launch {
        ReminderScheduler.cancel(getApplication(), reminder.id)
        reminderRepo.delete(reminder.id)
    }
}
