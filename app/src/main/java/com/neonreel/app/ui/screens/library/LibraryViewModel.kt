package com.neonreel.app.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.neonreel.app.data.repository.MediaRepository
import com.neonreel.app.domain.model.LibrarySection
import com.neonreel.app.domain.model.MediaItem
import com.neonreel.app.domain.model.MediaType
import com.neonreel.app.domain.model.SearchFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class LibraryUiState(
    val section: LibrarySection = LibrarySection.WATCHLIST,
    val filter: SearchFilter = SearchFilter.ALL,
    val items: List<MediaItem> = emptyList(),
    val watchlistCount: Int = 0,
    val favoritesCount: Int = 0
)

class LibraryViewModel(
    repository: MediaRepository
) : ViewModel() {

    private val selectedSection = MutableStateFlow(LibrarySection.WATCHLIST)
    private val selectedFilter = MutableStateFlow(SearchFilter.ALL)

    val uiState: StateFlow<LibraryUiState> = combine(
        selectedSection,
        selectedFilter,
        repository.observeWatchlist(),
        repository.observeFavorites()
    ) { section, filter, watchlist, favorites ->
        val source = when (section) {
            LibrarySection.WATCHLIST -> watchlist
            LibrarySection.FAVORITES -> favorites
        }
        val filtered = when (filter) {
            SearchFilter.ALL -> source
            SearchFilter.MOVIES -> source.filter { it.mediaType == MediaType.MOVIE }
            SearchFilter.WEB_SERIES -> source.filter { it.mediaType == MediaType.WEB_SERIES }
        }
        LibraryUiState(
            section = section,
            filter = filter,
            items = filtered,
            watchlistCount = watchlist.size,
            favoritesCount = favorites.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun selectSection(section: LibrarySection) {
        selectedSection.value = section
    }

    fun selectFilter(filter: SearchFilter) {
        selectedFilter.value = filter
    }

    companion object {
        fun factory(repository: MediaRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    LibraryViewModel(repository) as T
            }
    }
}
