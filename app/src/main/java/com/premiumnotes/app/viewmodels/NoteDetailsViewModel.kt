package com.premiumnotes.app.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.premiumnotes.app.PremiumNotesApplication
import com.premiumnotes.app.data.repository.NoteRepository
import com.premiumnotes.app.domain.model.Note
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Backs the read-only note details screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class NoteDetailsViewModel(application: Application) : AndroidViewModel(application) {

    private val noteRepo: NoteRepository = (application as PremiumNotesApplication).container.noteRepository
    private val noteId = MutableStateFlow<Long?>(null)

    val note: StateFlow<Note?> = noteId
        .flatMapLatest { id -> if (id == null) kotlinx.coroutines.flow.flowOf(null) else noteRepo.observeById(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun bind(id: Long) {
        noteId.value = id
    }

    fun togglePinned() {
        val current = note.value ?: return
        viewModelScope.launch { noteRepo.setPinned(current.id, !current.isPinned) }
    }

    fun archive() {
        val current = note.value ?: return
        viewModelScope.launch { noteRepo.setArchived(current.id, true) }
    }

    fun unarchive() {
        val current = note.value ?: return
        viewModelScope.launch { noteRepo.setArchived(current.id, false) }
    }

    fun moveToTrash() {
        val current = note.value ?: return
        viewModelScope.launch { noteRepo.moveToTrash(current.id) }
    }
}
