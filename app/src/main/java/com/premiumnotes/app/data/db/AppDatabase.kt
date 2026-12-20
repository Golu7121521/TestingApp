package com.premiumnotes.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.premiumnotes.app.data.dao.CategoryDao
import com.premiumnotes.app.data.dao.NoteDao
import com.premiumnotes.app.data.dao.ReminderDao
import com.premiumnotes.app.data.entity.CategoryEntity
import com.premiumnotes.app.data.entity.NoteEntity
import com.premiumnotes.app.data.entity.ReminderEntity

@Database(
    entities = [NoteEntity::class, CategoryEntity::class, ReminderEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun categoryDao(): CategoryDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        const val NAME = "premium_notes.db"
    }
}
