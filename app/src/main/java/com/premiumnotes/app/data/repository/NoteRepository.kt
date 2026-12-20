package com.premiumnotes.app.data.repository

import com.premiumnotes.app.data.dao.NoteDao
import com.premiumnotes.app.data.entity.NoteEntity
import com.premiumnotes.app.domain.model.Note
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NoteRepository(private val noteDao: NoteDao) {

    fun observeActive(): Flow<List<Note>> = noteDao.observeActive().map { list -> list.map { it.toDomain() } }

    fun observeArchived(): Flow<List<Note>> = noteDao.observeArchived().map { list -> list.map { it.toDomain() } }

    fun observeTrashed(): Flow<List<Note>> = noteDao.observeTrashed().map { list -> list.map { it.toDomain() } }

    fun observeByCategory(categoryId: Long): Flow<List<Note>> =
        noteDao.observeByCategory(categoryId).map { list -> list.map { it.toDomain() } }

    fun search(query: String): Flow<List<Note>> = noteDao.search(query).map { list -> list.map { it.toDomain() } }

    fun observeById(id: Long): Flow<Note?> = noteDao.observeById(id).map { it?.toDomain() }

    suspend fun getById(id: Long): Note? = noteDao.getById(id)?.toDomain()

    suspend fun create(
        title: String,
        content: String,
        colorArgb: Long,
        categoryId: Long?
    ): Long {
        val now = System.currentTimeMillis()
        return noteDao.insert(
            NoteEntity(
                title = title,
                content = content,
                colorArgb = colorArgb,
                categoryId = categoryId,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun update(note: Note) {
        val existing = noteDao.getById(note.id) ?: return
        noteDao.update(
            existing.copy(
                title = note.title,
                content = note.content,
                colorArgb = note.colorArgb,
                categoryId = note.categoryId,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun setPinned(id: Long, pinned: Boolean) =
        noteDao.setPinned(id, pinned, System.currentTimeMillis())

    suspend fun setArchived(id: Long, archived: Boolean) =
        noteDao.setArchived(id, archived, System.currentTimeMillis())

    suspend fun moveToTrash(id: Long) = noteDao.moveToTrash(id, System.currentTimeMillis())

    suspend fun restore(id: Long) = noteDao.restore(id, System.currentTimeMillis())

    suspend fun deletePermanently(id: Long) = noteDao.deleteById(id)

    suspend fun purgeTrashedBefore(threshold: Long): Int = noteDao.deleteTrashedBefore(threshold)

    private fun NoteEntity.toDomain() = Note(
        id = id,
        title = title,
        content = content,
        colorArgb = colorArgb,
        categoryId = categoryId,
        isPinned = isPinned,
        isArchived = isArchived,
        isTrashed = isTrashed,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
