package com.premiumnotes.app.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.premiumnotes.app.PremiumNotesApplication
import com.premiumnotes.app.notifications.ReminderNotifier
import com.premiumnotes.app.utilities.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0) return

        val pendingResult = goAsync()
        val app = context.applicationContext as PremiumNotesApplication
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val enabled = app.container.settingsRepository.notificationsEnabled.first()
                val reminder = app.container.reminderRepository.getById(reminderId)
                val note = reminder?.let { app.container.noteRepository.getById(it.noteId) }
                if (enabled && reminder != null && !reminder.isCompleted && note != null && !note.isTrashed) {
                    ReminderNotifier.show(
                        context = context,
                        reminderId = reminderId,
                        noteId = note.id,
                        title = note.title,
                        preview = note.content.take(140)
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.premiumnotes.app.action.REMINDER_FIRE"
    }
}
