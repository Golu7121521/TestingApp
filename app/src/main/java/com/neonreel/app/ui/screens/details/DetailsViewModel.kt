package com.neonreel.app.ui.screens.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.neonreel.app.data.repository.MediaRepository
import com.neonreel.app.domain.model.AppResult
import com.neonreel.app.domain.model.MediaDetail
import com.neonreel.app.domain.model.MediaType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailsUiState(
    val isLoading: Boolean = true,
    val detail: MediaDetail? = null,
    val errorMessage: String? = null,
    val isOffline: Boolean = false
)

class DetailsViewModel(
    private val mediaId: Int,
    private val mediaType: MediaType,
    private val repository: MediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailsUiState())
    val uiState: StateFlow<DetailsUiState> = _uiState.asStateFlow()

    val libraryStatus: StateFlow<Pair<Boolean, Boolean>> = repository
        .observeLibraryStatus(mediaId, mediaType)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = Pair(false, false)
        )

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.getMediaDetail(mediaId, mediaType)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            detail = result.data,
                            errorMessage = null,
                            isOffline = false
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message,
                            isOffline = result.isOffline
                        )
                    }
                }
            }
        }
    }

    fun toggleWatchlist() {
        val item = _uiState.value.detail?.toMediaItem() ?: return
        viewModelScope.launch {
            repository.toggleWatchlist(item)
        }
    }

    fun toggleFavorite() {
        val item = _uiState.value.detail?.toMediaItem() ?: return
        viewModelScope.launch {
            repository.toggleFavorite(item)
        }
    }

    companion object {
        fun factory(
            mediaId: Int,
            mediaType: MediaType,
            repository: MediaRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                DetailsViewModel(mediaId, mediaType, repository) as T
        }
    }
}
