package com.cineverse.movies.ui.screens.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineverse.movies.data.model.MediaType
import com.cineverse.movies.data.model.VideoItemDto
import com.cineverse.movies.data.repository.CineVerseRepository
import com.cineverse.movies.data.repository.ResultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TrailerPlayerViewModel(
    private val mediaType: MediaType,
    private val mediaId: Int,
    private val repository: CineVerseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ResultState<List<VideoItemDto>>>(ResultState.Loading)
    val uiState: StateFlow<ResultState<List<VideoItemDto>>> = _uiState.asStateFlow()

    private val _selectedVideo = MutableStateFlow<VideoItemDto?>(null)
    val selectedVideo: StateFlow<VideoItemDto?> = _selectedVideo.asStateFlow()

    init {
        loadTrailers()
    }

    fun loadTrailers() {
        viewModelScope.launch {
            _uiState.value = ResultState.Loading
            repository.getTrailers(mediaType, mediaId)
                .onSuccess { list ->
                    _uiState.value = ResultState.Success(list)
                    _selectedVideo.value = list.firstOrNull()
                }
                .onFailure { err ->
                    _uiState.value = ResultState.Error(
                        err.message ?: "Unable to fetch official trailers right now."
                    )
                }
        }
    }

    fun selectVideo(video: VideoItemDto) {
        _selectedVideo.value = video
    }

    companion object {
        fun factory(
            mediaType: MediaType,
            mediaId: Int,
            repository: CineVerseRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TrailerPlayerViewModel(mediaType, mediaId, repository) as T
            }
        }
    }
}
