package com.premiumnotes.app

import android.app.Application
import com.premiumnotes.app.notifications.ReminderNotifier

class PremiumNotesApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderNotifier.ensureChannel(this)
    }
}
