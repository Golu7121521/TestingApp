package com.premiumnotes.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.premiumnotes.app.data.database.ReminderEntity
import com.premiumnotes.app.receivers.ReminderBroadcastReceiver

interface ReminderScheduler {
    fun schedule(reminder: ReminderEntity): Boolean
    fun cancel(reminderId: Long)
    fun canScheduleExactAlarms(): Boolean
}

class AndroidReminderScheduler(private val context: Context) : ReminderScheduler {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    override fun schedule(reminder: ReminderEntity): Boolean {
        if (reminder.isCompleted || reminder.triggerAtMillis <= System.currentTimeMillis()) {
            return false
        }

        val intent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
            putExtra(ReminderNotificationHelper.EXTRA_REMINDER_ID, reminder.id)
            putExtra(ReminderNotificationHelper.EXTRA_NOTE_ID, reminder.noteId)
            putExtra(ReminderNotificationHelper.EXTRA_TITLE, reminder.title)
            putExtra(ReminderNotificationHelper.EXTRA_PREVIEW, reminder.contentPreview)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminder.triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminder.triggerAtMillis,
                    pendingIntent
                )
            }
            true
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminder.triggerAtMillis,
                pendingIntent
            )
            true
        }
    }

    override fun cancel(reminderId: Long) {
        val intent = Intent(context, ReminderBroadcastReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }
}
