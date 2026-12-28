package com.premiumott.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.premiumott.app.core.AppResult
import com.premiumott.app.core.Constants
import com.premiumott.app.domain.model.HomeSection
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.model.WatchProgressItem
import com.premiumott.app.domain.repository.AddonRepository
import com.premiumott.app.domain.repository.CatalogRepository
import com.premiumott.app.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val featured: MediaItem? = null,
    val sections: List<HomeSection> = emptyList(),
    val continueWatching: List<WatchProgressItem> = emptyList(),
    val watchlist: List<MediaItem> = emptyList(),
    val genres: List<String> = Constants.POPULAR_GENRES,
    val errorMessage: String? = null
)

class HomeViewModel(
    private val addonRepository: AddonRepository,
    private val catalogRepository: CatalogRepository,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    private val catalogState = MutableStateFlow(HomeUiState())

    val uiState: StateFlow<HomeUiState> = combine(
        catalogState,
        libraryRepository.observeContinueWatching(),
        libraryRepository.observeWatchlist()
    ) { base, continueList, watchlist ->
        base.copy(
            continueWatching = continueList,
            watchlist = watchlist
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            catalogState.update { it.copy(isLoading = true, errorMessage = null) }
            addonRepository.ensureDefaultAddonsInstalled()
            when (val result = catalogRepository.loadHomeSections()) {
                is AppResult.Success -> {
                    val (featured, sections) = result.data
                    catalogState.update {
                        it.copy(
                            isLoading = false,
                            featured = featured,
                            sections = sections,
                            errorMessage = null
                        )
                    }
                }
                is AppResult.Error -> {
                    catalogState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }
}
