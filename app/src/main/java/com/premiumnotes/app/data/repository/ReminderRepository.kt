package com.premiumnotes.app.data.repository

import com.premiumnotes.app.data.dao.ReminderDao
import com.premiumnotes.app.data.entity.ReminderEntity
import com.premiumnotes.app.domain.model.Reminder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ReminderRepository(private val reminderDao: ReminderDao) {

    fun observePending(): Flow<List<Reminder>> = reminderDao.observePending().map { l -> l.map { it.toDomain() } }

    fun observeCompleted(): Flow<List<Reminder>> = reminderDao.observeCompleted().map { l -> l.map { it.toDomain() } }

    fun observeForNote(noteId: Long): Flow<List<Reminder>> =
        reminderDao.observeForNote(noteId).map { l -> l.map { it.toDomain() } }

    suspend fun getById(id: Long): Reminder? = reminderDao.getById(id)?.toDomain()

    suspend fun getUpcoming(now: Long): List<Reminder> = reminderDao.getUpcoming(now).map { it.toDomain() }

    suspend fun create(noteId: Long, triggerAtMillis: Long): Long {
        require(triggerAtMillis > 0) { "Reminder time must be set" }
        return reminderDao.insert(ReminderEntity(noteId = noteId, triggerAtMillis = triggerAtMillis))
    }

    suspend fun reschedule(id: Long, triggerAtMillis: Long) {
        val existing = reminderDao.getById(id) ?: return
        reminderDao.update(existing.copy(triggerAtMillis = triggerAtMillis, isCompleted = false))
    }

    suspend fun setCompleted(id: Long, completed: Boolean) = reminderDao.setCompleted(id, completed)

    suspend fun delete(id: Long) = reminderDao.deleteById(id)

    suspend fun idsForNote(noteId: Long): List<Long> = reminderDao.getAllForNote(noteId).map { it.id }

    private fun ReminderEntity.toDomain() = Reminder(id, noteId, triggerAtMillis, isCompleted)
}
