package com.movieapp.ui.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.movieapp.domain.model.MediaItem
import com.movieapp.domain.model.MediaType
import com.movieapp.domain.repository.MediaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class WatchlistFilterTab(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    WEB_SERIES("Web Series")
}

data class WatchlistUiState(
    val selectedFilter: WatchlistFilterTab = WatchlistFilterTab.ALL,
    val items: List<MediaItem> = emptyList()
)

class WatchlistViewModel(
    private val repository: MediaRepository
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(WatchlistFilterTab.ALL)

    val uiState: StateFlow<WatchlistUiState> = combine(
        repository.observeWatchlist(),
        selectedFilter
    ) { allItems, filter ->
        val filtered = when (filter) {
            WatchlistFilterTab.ALL -> allItems
            WatchlistFilterTab.MOVIES -> allItems.filter { it.mediaType == MediaType.MOVIE }
            WatchlistFilterTab.WEB_SERIES -> allItems.filter { it.mediaType == MediaType.WEB_SERIES }
        }
        WatchlistUiState(
            selectedFilter = filter,
            items = filtered
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WatchlistUiState()
    )

    fun selectFilter(filter: WatchlistFilterTab) {
        selectedFilter.value = filter
    }

    fun removeItem(item: MediaItem) {
        viewModelScope.launch {
            repository.removeFromWatchlist(item.id, item.mediaType)
        }
    }
}
