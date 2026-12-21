package com.premiumnotes.app

import android.app.Application
import com.premiumnotes.app.data.database.NotesDatabase
import com.premiumnotes.app.data.preferences.UserPreferencesRepository
import com.premiumnotes.app.notifications.AndroidReminderScheduler
import com.premiumnotes.app.notifications.ReminderNotificationHelper
import com.premiumnotes.app.notifications.ReminderScheduler
import com.premiumnotes.app.repository.DefaultNotesRepository
import com.premiumnotes.app.repository.NotesRepository

class PremiumNotesApplication : Application() {
    lateinit var database: NotesDatabase
        private set
    lateinit var repository: NotesRepository
        private set
    lateinit var preferencesRepository: UserPreferencesRepository
        private set
    lateinit var reminderScheduler: ReminderScheduler
        private set

    override fun onCreate() {
        super.onCreate()
        database = NotesDatabase.getInstance(this)
        repository = DefaultNotesRepository(
            noteDao = database.noteDao(),
            categoryDao = database.categoryDao(),
            reminderDao = database.reminderDao()
        )
        preferencesRepository = UserPreferencesRepository(this)
        reminderScheduler = AndroidReminderScheduler(this)
        ReminderNotificationHelper.createNotificationChannel(this)
    }
}
