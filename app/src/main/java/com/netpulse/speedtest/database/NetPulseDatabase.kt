package com.netpulse.speedtest.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SpeedTestEntity::class],
    version = 1,
    exportSchema = false
)
abstract class NetPulseDatabase : RoomDatabase() {

    abstract fun speedTestDao(): SpeedTestDao

    companion object {
        private const val DB_NAME = "netpulse_speedtest.db"

        fun create(context: Context): NetPulseDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                NetPulseDatabase::class.java,
                DB_NAME
            ).fallbackToDestructiveMigration().build()
        }
    }
}
