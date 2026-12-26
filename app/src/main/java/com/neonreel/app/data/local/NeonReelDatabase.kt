package com.neonreel.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [LibraryItemEntity::class],
    version = 1,
    exportSchema = false
)
abstract class NeonReelDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        fun create(context: Context): NeonReelDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                NeonReelDatabase::class.java,
                "neonreel_library.db"
            ).fallbackToDestructiveMigration().build()
    }
}
