package com.premiumnotes.app.repository

import com.premiumnotes.app.data.database.CategoryDao
import com.premiumnotes.app.data.database.CategoryEntity
import com.premiumnotes.app.data.database.NoteDao
import com.premiumnotes.app.data.database.NoteEntity
import com.premiumnotes.app.data.database.ReminderDao
import com.premiumnotes.app.data.database.ReminderEntity
import kotlinx.coroutines.flow.Flow

interface NotesRepository {
    fun getActiveNotes(): Flow<List<NoteEntity>>
    fun getArchivedNotes(): Flow<List<NoteEntity>>
    fun getTrashedNotes(): Flow<List<NoteEntity>>
    fun observeNoteById(id: Long): Flow<NoteEntity?>
    suspend fun getNoteById(id: Long): NoteEntity?
    suspend fun getAllNotesSnapshot(): List<NoteEntity>
    suspend fun saveNote(note: NoteEntity): Long
    suspend fun updateNote(note: NoteEntity)
    suspend fun deleteNotePermanently(note: NoteEntity)
    suspend fun emptyTrash()
    suspend fun setPinned(id: Long, pinned: Boolean)
    suspend fun setArchived(id: Long, archived: Boolean)
    suspend fun setTrashed(id: Long, trashed: Boolean)

    fun getAllCategories(): Flow<List<CategoryEntity>>
    suspend fun addCategory(name: String, colorHex: Long): Long
    suspend fun deleteCategory(category: CategoryEntity)

    fun getAllReminders(): Flow<List<ReminderEntity>>
    fun getRemindersForNote(noteId: Long): Flow<List<ReminderEntity>>
    suspend fun getUpcomingRemindersSnapshot(): List<ReminderEntity>
    suspend fun getReminderById(id: Long): ReminderEntity?
    suspend fun saveReminder(reminder: ReminderEntity): Long
    suspend fun updateReminder(reminder: ReminderEntity)
    suspend fun deleteReminder(reminder: ReminderEntity)
    suspend fun setReminderCompleted(id: Long, completed: Boolean)
}

class DefaultNotesRepository(
    private val noteDao: NoteDao,
    private val categoryDao: CategoryDao,
    private val reminderDao: ReminderDao
) : NotesRepository {

    override fun getActiveNotes(): Flow<List<NoteEntity>> = noteDao.getActiveNotes()
    override fun getArchivedNotes(): Flow<List<NoteEntity>> = noteDao.getArchivedNotes()
    override fun getTrashedNotes(): Flow<List<NoteEntity>> = noteDao.getTrashedNotes()
    override fun observeNoteById(id: Long): Flow<NoteEntity?> = noteDao.observeNoteById(id)
    override suspend fun getNoteById(id: Long): NoteEntity? = noteDao.getNoteById(id)
    override suspend fun getAllNotesSnapshot(): List<NoteEntity> = noteDao.getAllNotesSnapshot()
    override suspend fun saveNote(note: NoteEntity): Long = noteDao.insertNote(note)
    override suspend fun updateNote(note: NoteEntity) = noteDao.updateNote(note)
    override suspend fun deleteNotePermanently(note: NoteEntity) = noteDao.deleteNote(note)
    override suspend fun emptyTrash() = noteDao.emptyTrash()
    override suspend fun setPinned(id: Long, pinned: Boolean) = noteDao.setPinned(id, pinned)
    override suspend fun setArchived(id: Long, archived: Boolean) = noteDao.setArchived(id, archived)
    override suspend fun setTrashed(id: Long, trashed: Boolean) = noteDao.setTrashed(id, trashed)

    override fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()
    override suspend fun addCategory(name: String, colorHex: Long): Long =
        categoryDao.insertCategory(CategoryEntity(name = name.trim(), colorHex = colorHex))
    override suspend fun deleteCategory(category: CategoryEntity) = categoryDao.deleteCategory(category)

    override fun getAllReminders(): Flow<List<ReminderEntity>> = reminderDao.getAllReminders()
    override fun getRemindersForNote(noteId: Long): Flow<List<ReminderEntity>> = reminderDao.getRemindersForNote(noteId)
    override suspend fun getUpcomingRemindersSnapshot(): List<ReminderEntity> = reminderDao.getUpcomingRemindersSnapshot()
    override suspend fun getReminderById(id: Long): ReminderEntity? = reminderDao.getReminderById(id)
    override suspend fun saveReminder(reminder: ReminderEntity): Long = reminderDao.insertReminder(reminder)
    override suspend fun updateReminder(reminder: ReminderEntity) = reminderDao.updateReminder(reminder)
    override suspend fun deleteReminder(reminder: ReminderEntity) = reminderDao.deleteReminder(reminder)
    override suspend fun setReminderCompleted(id: Long, completed: Boolean) = reminderDao.setCompleted(id, completed)
}
