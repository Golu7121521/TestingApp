package com.premiumnotes.app.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.premiumnotes.app.data.database.NotesDatabase
import com.premiumnotes.app.notifications.AndroidReminderScheduler

class RescheduleRemindersWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val db = NotesDatabase.getInstance(applicationContext)
            val upcoming = db.reminderDao().getUpcomingRemindersSnapshot()
            val scheduler = AndroidReminderScheduler(applicationContext)
            upcoming.forEach { reminder ->
                scheduler.schedule(reminder)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
