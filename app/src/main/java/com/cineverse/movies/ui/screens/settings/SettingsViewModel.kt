package com.cineverse.movies.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.cineverse.movies.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
    private val appContainer: AppContainer
) : ViewModel() {

    private val _cacheStatus = MutableStateFlow<String?>(null)
    val cacheStatus: StateFlow<String?> = _cacheStatus.asStateFlow()

    @OptIn(ExperimentalCoilApi::class)
    fun clearCache(context: Context) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.imageLoader.memoryCache?.clear()
                    context.imageLoader.diskCache?.clear()
                }
                runCatching {
                    appContainer.httpCache.evictAll()
                }
            }
            _cacheStatus.value = "Image and network cache cleared successfully."
        }
    }

    fun dismissCacheStatus() {
        _cacheStatus.value = null
    }

    companion object {
        fun factory(appContainer: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(appContainer) as T
                }
            }
    }
}
