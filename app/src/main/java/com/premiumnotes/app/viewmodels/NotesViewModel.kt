package com.premiumnotes.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.premiumnotes.app.data.database.CategoryEntity
import com.premiumnotes.app.data.database.NoteEntity
import com.premiumnotes.app.data.preferences.UserPreferencesRepository
import com.premiumnotes.app.domain.model.SortOrder
import com.premiumnotes.app.repository.NotesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotesUiState(
    val pinnedNotes: List<NoteEntity> = emptyList(),
    val otherNotes: List<NoteEntity> = emptyList(),
    val archivedNotes: List<NoteEntity> = emptyList(),
    val trashedNotes: List<NoteEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val searchQuery: String = "",
    val selectedCategoryId: Long? = null,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val isGridLayout: Boolean = true,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class NotesViewModel(
    private val repository: NotesRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")
    private val selectedCategoryFlow = MutableStateFlow<Long?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    private val filtersFlow = combine(
        searchQueryFlow,
        selectedCategoryFlow,
        preferencesRepository.preferencesFlow
    ) { query, catId, prefs ->
        Triple(query, catId, prefs)
    }

    val uiState: StateFlow<NotesUiState> = combine(
        repository.getActiveNotes(),
        repository.getArchivedNotes(),
        repository.getTrashedNotes(),
        repository.getAllCategories(),
        filtersFlow
    ) { active, archived, trashed, categories, (query, catId, prefs) ->
        val filtered = active.filter { note ->
            val matchesQuery = query.isBlank() ||
                note.title.contains(query, ignoreCase = true) ||
                note.content.contains(query, ignoreCase = true)
            val matchesCategory = catId == null || note.categoryId == catId
            matchesQuery && matchesCategory
        }

        val sorted = when (prefs.sortOrder) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.updatedAt }
            SortOrder.OLDEST -> filtered.sortedBy { it.updatedAt }
            SortOrder.ALPHABETICAL -> filtered.sortedBy { it.title.lowercase() }
        }

        NotesUiState(
            pinnedNotes = sorted.filter { it.isPinned },
            otherNotes = sorted.filter { !it.isPinned },
            archivedNotes = archived,
            trashedNotes = trashed,
            categories = categories,
            searchQuery = query,
            selectedCategoryId = catId,
            sortOrder = prefs.sortOrder,
            isGridLayout = prefs.isGridLayout,
            isLoading = false,
            errorMessage = errorFlow.value
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NotesUiState(isLoading = true)
    )

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun selectCategory(categoryId: Long?) {
        selectedCategoryFlow.value = categoryId
    }

    fun toggleLayout() {
        viewModelScope.launch {
            preferencesRepository.setGridLayout(!uiState.value.isGridLayout)
        }
    }

    fun setSortOrder(order: SortOrder) {
        viewModelScope.launch {
            preferencesRepository.setSortOrder(order)
        }
    }

    fun observeNote(noteId: Long) = repository.observeNoteById(noteId)

    suspend fun getNoteById(noteId: Long): NoteEntity? = repository.getNoteById(noteId)

    suspend fun saveOrUpdateNote(note: NoteEntity): Long {
        return if (note.id == 0L) {
            repository.saveNote(note.copy(createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()))
        } else {
            repository.updateNote(note.copy(updatedAt = System.currentTimeMillis()))
            note.id
        }
    }

    fun togglePin(note: NoteEntity) {
        viewModelScope.launch {
            repository.setPinned(note.id, !note.isPinned)
        }
    }

    fun archiveNote(noteId: Long, archived: Boolean) {
        viewModelScope.launch {
            repository.setArchived(noteId, archived)
        }
    }

    fun trashNote(noteId: Long, trashed: Boolean) {
        viewModelScope.launch {
            repository.setTrashed(noteId, trashed)
        }
    }

    fun deletePermanently(note: NoteEntity) {
        viewModelScope.launch {
            repository.deleteNotePermanently(note)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
        }
    }

    fun addCategory(name: String, colorHex: Long) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCategory(name.trim(), colorHex)
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            if (selectedCategoryFlow.value == category.id) {
                selectedCategoryFlow.value = null
            }
            repository.deleteCategory(category)
        }
    }
}
