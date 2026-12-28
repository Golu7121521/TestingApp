package com.premiumott.app.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.model.WatchProgressItem
import com.premiumott.app.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val watchlist: List<MediaItem> = emptyList(),
    val favorites: List<MediaItem> = emptyList(),
    val continueWatching: List<WatchProgressItem> = emptyList(),
    val watchHistory: List<WatchProgressItem> = emptyList()
)

class LibraryViewModel(
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    val uiState: StateFlow<LibraryUiState> = combine(
        libraryRepository.observeWatchlist(),
        libraryRepository.observeFavorites(),
        libraryRepository.observeContinueWatching(),
        libraryRepository.observeWatchHistory()
    ) { watchlist, favorites, continueWatching, history ->
        LibraryUiState(
            watchlist = watchlist,
            favorites = favorites,
            continueWatching = continueWatching,
            watchHistory = history
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState()
    )

    fun removeFromWatchlist(id: String) {
        viewModelScope.launch { libraryRepository.removeFromWatchlist(id) }
    }

    fun clearWatchHistory() {
        viewModelScope.launch { libraryRepository.clearWatchHistory() }
    }
}
