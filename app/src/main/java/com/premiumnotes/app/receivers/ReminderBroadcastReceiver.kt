package com.premiumnotes.app.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.premiumnotes.app.notifications.ReminderNotificationHelper

class ReminderBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(ReminderNotificationHelper.EXTRA_REMINDER_ID, -1L)
        val noteId = intent.getLongExtra(ReminderNotificationHelper.EXTRA_NOTE_ID, -1L)
        val title = intent.getStringExtra(ReminderNotificationHelper.EXTRA_TITLE) ?: "Note Reminder"
        val preview = intent.getStringExtra(ReminderNotificationHelper.EXTRA_PREVIEW) ?: ""

        if (reminderId != -1L && noteId != -1L) {
            ReminderNotificationHelper.showReminderNotification(
                context = context,
                reminderId = reminderId,
                noteId = noteId,
                title = title,
                preview = preview
            )
        }
    }
}
