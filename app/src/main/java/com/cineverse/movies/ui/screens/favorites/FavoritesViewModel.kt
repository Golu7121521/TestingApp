package com.cineverse.movies.ui.screens.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineverse.movies.data.local.FavoriteEntity
import com.cineverse.movies.data.model.MediaType
import com.cineverse.movies.data.repository.CineVerseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FavoritesFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    TV("TV Shows")
}

class FavoritesViewModel(
    private val repository: CineVerseRepository
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(FavoritesFilter.ALL)
    val selectedFilter: StateFlow<FavoritesFilter> = _selectedFilter.asStateFlow()

    val favorites: StateFlow<List<FavoriteEntity>> = repository
        .observeAllFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectFilter(filter: FavoritesFilter) {
        _selectedFilter.value = filter
    }

    fun removeFavorite(mediaType: MediaType, mediaId: Int) {
        viewModelScope.launch {
            repository.removeFavorite(mediaType, mediaId)
        }
    }

    companion object {
        fun factory(repository: CineVerseRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FavoritesViewModel(repository) as T
                }
            }
    }
}
