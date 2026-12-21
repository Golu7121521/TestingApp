package com.premiumnotes.app.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.premiumnotes.app.data.database.NotesDatabase
import java.io.File

class NotesBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val db = NotesDatabase.getInstance(applicationContext)
            val notes = db.noteDao().getAllNotesSnapshot()
            val backupFile = File(applicationContext.filesDir, "lumina_notes_backup.txt")
            val content = buildString {
                append("Lumina Notes Local Backup\n")
                append("Total Notes: ${notes.size}\n")
                append("====================================\n\n")
                notes.forEach { note ->
                    append("Title: ${note.title}\n")
                    append("Pinned: ${note.isPinned} | Archived: ${note.isArchived} | Trashed: ${note.isTrashed}\n")
                    append("Content:\n${note.content}\n")
                    append("------------------------------------\n\n")
                }
            }
            backupFile.writeText(content)
            Result.success()
        } catch (_: Exception) {
            Result.failure()
        }
    }
}
