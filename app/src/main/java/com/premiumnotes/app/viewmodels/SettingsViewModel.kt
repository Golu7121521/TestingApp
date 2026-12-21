package com.premiumnotes.app.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.premiumnotes.app.data.preferences.UserPreferences
import com.premiumnotes.app.data.preferences.UserPreferencesRepository
import com.premiumnotes.app.domain.model.ThemeMode
import com.premiumnotes.app.workers.NotesBackupWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNotificationsEnabled(enabled)
        }
    }

    fun triggerLocalBackup(context: Context) {
        val workRequest = OneTimeWorkRequestBuilder<NotesBackupWorker>().build()
        WorkManager.getInstance(context).enqueue(workRequest)
        _backupStatus.value = "Local backup scheduled successfully."
    }

    fun clearBackupStatus() {
        _backupStatus.value = null
    }
}
