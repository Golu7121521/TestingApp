package com.premiumott.app.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.premiumott.app.database.dao.AddonDao
import com.premiumott.app.database.dao.LibraryDao
import com.premiumott.app.database.dao.SearchHistoryDao
import com.premiumott.app.database.dao.WatchHistoryDao
import com.premiumott.app.database.entity.AddonEntity
import com.premiumott.app.database.entity.LibraryItemEntity
import com.premiumott.app.database.entity.SearchHistoryEntity
import com.premiumott.app.database.entity.WatchHistoryEntity

@Database(
    entities = [
        AddonEntity::class,
        LibraryItemEntity::class,
        WatchHistoryEntity::class,
        SearchHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun addonDao(): AddonDao
    abstract fun libraryDao(): LibraryDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        fun build(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "premium_ott.db"
        ).fallbackToDestructiveMigration().build()
    }
}
