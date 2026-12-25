package com.cineverse.movies.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineverse.movies.data.repository.CineVerseRepository
import com.cineverse.movies.data.repository.HomeFeedData
import com.cineverse.movies.data.repository.ResultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel(
    private val repository: CineVerseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ResultState<HomeFeedData>>(ResultState.Loading)
    val uiState: StateFlow<ResultState<HomeFeedData>> = _uiState.asStateFlow()

    init {
        loadHomeFeed()
    }

    fun loadHomeFeed() {
        viewModelScope.launch {
            _uiState.value = ResultState.Loading
            repository.getHomeFeed()
                .onSuccess { data -> _uiState.value = ResultState.Success(data) }
                .onFailure { err ->
                    _uiState.value = ResultState.Error(
                        err.message ?: "Failed to load featured movies and TV shows."
                    )
                }
        }
    }

    companion object {
        fun factory(repository: CineVerseRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(repository) as T
                }
            }
    }
}
