package com.neonreel.app.ui.screens.trailer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.neonreel.app.data.local.UserPreferencesRepository
import com.neonreel.app.data.repository.MediaRepository
import com.neonreel.app.domain.model.AppResult
import com.neonreel.app.domain.model.MediaType
import com.neonreel.app.domain.model.TrailerPlaybackMode
import com.neonreel.app.domain.model.TrailerVideo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TrailerUiState(
    val isLoading: Boolean = true,
    val trailer: TrailerVideo? = null,
    val errorMessage: String? = null,
    val isOffline: Boolean = false,
    val embedBlocked: Boolean = false
)

class TrailerViewModel(
    private val mediaId: Int,
    private val mediaType: MediaType,
    private val repository: MediaRepository,
    prefs: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrailerUiState())
    val uiState: StateFlow<TrailerUiState> = _uiState.asStateFlow()

    val playbackMode: StateFlow<TrailerPlaybackMode> = prefs.trailerPlaybackMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrailerPlaybackMode.AUTO_START
    )

    init {
        loadTrailer()
    }

    fun loadTrailer() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    embedBlocked = false
                )
            }
            when (val result = repository.getBestTrailer(mediaId, mediaType)) {
                is AppResult.Success -> {
                    val video = result.data
                    if (video == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                trailer = null,
                                errorMessage = "Trailer unavailable for this title on YouTube."
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                trailer = video,
                                errorMessage = null,
                                isOffline = false,
                                embedBlocked = false
                            )
                        }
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

    fun onEmbedError(reason: String) {
        _uiState.update {
            it.copy(
                embedBlocked = true,
                errorMessage = reason
            )
        }
    }

    companion object {
        fun factory(
            mediaId: Int,
            mediaType: MediaType,
            repository: MediaRepository,
            prefs: UserPreferencesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                TrailerViewModel(mediaId, mediaType, repository, prefs) as T
        }
    }
}
