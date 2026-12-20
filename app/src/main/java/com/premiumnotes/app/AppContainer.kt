package com.premiumnotes.app

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.premiumnotes.app.data.db.AppDatabase
import com.premiumnotes.app.data.repository.CategoryRepository
import com.premiumnotes.app.data.repository.NoteRepository
import com.premiumnotes.app.data.repository.ReminderRepository
import com.premiumnotes.app.data.repository.SettingsRepository

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Manual dependency container; created once per process by [PremiumNotesApplication]. */
class AppContainer(context: Context) {

    private val database: AppDatabase = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        AppDatabase.NAME
    ).build()

    val noteRepository = NoteRepository(database.noteDao())
    val categoryRepository = CategoryRepository(database.categoryDao())
    val reminderRepository = ReminderRepository(database.reminderDao())
    val settingsRepository = SettingsRepository(context.applicationContext.settingsDataStore)
}
