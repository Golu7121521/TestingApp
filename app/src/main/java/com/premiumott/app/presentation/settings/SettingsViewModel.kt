package com.premiumott.app.presentation.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.premiumott.app.domain.repository.LibraryRepository
import com.premiumott.app.settings.SettingsDataStore
import com.premiumott.app.settings.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsDataStore: SettingsDataStore,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsDataStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UserSettings()
    )

    fun setAmoledTheme(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setAmoledTheme(enabled) }
    }

    fun setDefaultSpeed(speed: Float) {
        viewModelScope.launch { settingsDataStore.setDefaultPlaybackSpeed(speed) }
    }

    fun setPreferredQuality(quality: String) {
        viewModelScope.launch { settingsDataStore.setPreferredQuality(quality) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { libraryRepository.clearSearchHistory() }
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearCache(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                context.imageLoader.memoryCache?.clear()
                context.imageLoader.diskCache?.clear()
                context.cacheDir.deleteRecursively()
            }
        }
    }
}
