package com.neonreel.app.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import com.neonreel.app.data.local.UserPreferencesRepository
import com.neonreel.app.domain.model.AppThemeMode
import com.neonreel.app.domain.model.TrailerPlaybackMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
    private val prefs: UserPreferencesRepository
) : ViewModel() {

    val themeMode: StateFlow<AppThemeMode> = prefs.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppThemeMode.NEON_DARK
    )

    val trailerPlaybackMode: StateFlow<TrailerPlaybackMode> = prefs.trailerPlaybackMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrailerPlaybackMode.AUTO_START
    )

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setTrailerPlaybackMode(mode: TrailerPlaybackMode) {
        viewModelScope.launch { prefs.setTrailerPlaybackMode(mode) }
    }

    fun clearRecentSearches(onDone: () -> Unit) {
        viewModelScope.launch {
            prefs.clearRecentSearches()
            onDone()
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearImageCache(context: Context, onDone: () -> Unit) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val loader = Coil.imageLoader(context.applicationContext)
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
            onDone()
        }
    }

    companion object {
        fun factory(prefs: UserPreferencesRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SettingsViewModel(prefs) as T
            }
    }
}
