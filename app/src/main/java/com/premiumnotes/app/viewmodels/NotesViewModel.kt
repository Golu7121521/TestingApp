package com.premiumnotes.app.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.premiumnotes.app.PremiumNotesApplication
import com.premiumnotes.app.data.repository.CategoryRepository
import com.premiumnotes.app.data.repository.NoteRepository
import com.premiumnotes.app.data.repository.ReminderRepository
import com.premiumnotes.app.data.repository.SettingsRepository
import com.premiumnotes.app.domain.model.Category
import com.premiumnotes.app.domain.model.LayoutMode
import com.premiumnotes.app.domain.model.Note
import com.premiumnotes.app.domain.model.SortOrder
import com.premiumnotes.app.domain.model.ThemeMode
import com.premiumnotes.app.utilities.ReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Shared view model that backs the note list screens (home, archive, trash, category). */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as PremiumNotesApplication).container
    private val noteRepo: NoteRepository = container.noteRepository
    private val categoryRepo: CategoryRepository = container.categoryRepository
    private val reminderRepo: ReminderRepository = container.reminderRepository
    private val settings: SettingsRepository = container.settingsRepository

    val searchQuery = MutableStateFlow("")
    private val sortOrder: Flow<SortOrder> = settings.sortOrder
    val layoutMode: StateFlow<LayoutMode> = settings.layoutMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LayoutMode.GRID)
    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)
    val notificationsEnabled: StateFlow<Boolean> = settings.notificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val categories: StateFlow<List<Category>> = categoryRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Active notes: pinned notes first, filtered by search and sorted by the chosen order. */
    val activeNotes: StateFlow<List<Note>> = searchQuery
        .flatMapLatest { q -> if (q.isBlank()) noteRepo.observeActive() else noteRepo.search(q.trim()) }
        .combine(sortOrder) { notes, order -> applySort(notes, order) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val archivedNotes: StateFlow<List<Note>> = noteRepo.observeArchived()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trashedNotes: StateFlow<List<Note>> = noteRepo.observeTrashed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun notesForCategory(categoryId: Long): StateFlow<List<Note>> =
        noteRepo.observeByCategory(categoryId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onSearchChange(query: String) {
        searchQuery.value = query
    }

    /** Builds a plain-text export of every note (active and archived), excluding trash. */
    fun exportNotes(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val all = noteRepo.observeActive().first() + noteRepo.observeArchived().first()
            val text = all.joinToString("\n\n--------------------\n\n") { note ->
                listOf(note.title.ifBlank { "Untitled" }, note.content).joinToString("\n")
            }
            onReady(text)
        }
    }

    fun setSortOrder(order: SortOrder) = launchIo { settings.setSortOrder(order) }

    fun setLayoutMode(mode: LayoutMode) = launchIo { settings.setLayoutMode(mode) }

    fun setThemeMode(mode: ThemeMode) = launchIo { settings.setThemeMode(mode) }

    fun setNotificationsEnabled(enabled: Boolean) = launchIo { settings.setNotificationsEnabled(enabled) }

    fun togglePinned(note: Note) = launchIo { noteRepo.setPinned(note.id, !note.isPinned) }

    fun archive(note: Note) = launchIo { noteRepo.setArchived(note.id, true) }

    fun unarchive(note: Note) = launchIo { noteRepo.setArchived(note.id, false) }

    fun moveToTrash(note: Note) = launchIo {
        noteRepo.moveToTrash(note.id)
        // Cancel pending alarms so trashed notes don't notify.
        reminderRepo.idsForNote(note.id).forEach { ReminderScheduler.cancel(getApplication(), it) }
    }

    fun restore(note: Note) = launchIo { noteRepo.restore(note.id) }

    fun deletePermanently(note: Note) = launchIo {
        reminderRepo.idsForNote(note.id).forEach { ReminderScheduler.cancel(getApplication(), it) }
        noteRepo.deletePermanently(note.id)
    }

    fun createCategory(name: String, colorArgb: Long) = launchIo { categoryRepo.create(name, colorArgb) }

    fun deleteCategory(id: Long) = launchIo { categoryRepo.delete(id) }

    private fun launchIo(block: suspend () -> Unit) {
        viewModelScope.launch { runCatching { block() } }
    }

    private fun applySort(notes: List<Note>, order: SortOrder): List<Note> {
        val pinned = notes.filter { it.isPinned }
        val others = notes.filterNot { it.isPinned }
        val sorter: Comparator<Note> = when (order) {
            SortOrder.NEWEST -> compareByDescending { it.updatedAt }
            SortOrder.OLDEST -> compareBy { it.createdAt }
            SortOrder.ALPHABETICAL -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title.ifBlank { it.content } }
        }
        return pinned.sortedWith(sorter) + others.sortedWith(sorter)
    }
}
