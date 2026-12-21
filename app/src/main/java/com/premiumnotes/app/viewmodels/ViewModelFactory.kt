package com.premiumnotes.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.premiumnotes.app.PremiumNotesApplication

class AppViewModelFactory(private val app: PremiumNotesApplication) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(NotesViewModel::class.java) ->
                NotesViewModel(app.repository, app.preferencesRepository) as T
            modelClass.isAssignableFrom(RemindersViewModel::class.java) ->
                RemindersViewModel(app.repository, app.reminderScheduler) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(app.preferencesRepository) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
