package com.premiumnotes.app.receivers

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.premiumnotes.app.PremiumNotesApplication
import com.premiumnotes.app.utilities.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Re-registers pending alarms after reboot, app update, or when exact-alarm permission changes. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val validAction = intent.action in setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
        if (!validAction) return

        val pendingResult = goAsync()
        val app = context.applicationContext as PremiumNotesApplication
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                app.container.reminderRepository.getUpcoming(now).forEach { reminder ->
                    ReminderScheduler.schedule(context, reminder.id, reminder.triggerAtMillis)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
