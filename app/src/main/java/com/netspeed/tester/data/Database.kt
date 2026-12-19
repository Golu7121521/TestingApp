package com.netspeed.tester.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val downloadBps: Double?,      // average download (null if not tested)
    val downloadPeakBps: Double?,
    val uploadBps: Double?,        // average upload (null if not tested)
    val uploadPeakBps: Double?,
    val pingMs: Double?,           // average HTTP latency
    val jitterMs: Double?,
    val downloadBytes: Long,
    val uploadBytes: Long,
    val mode: String,
    val unit: String,
    val timestamp: Long,
    val networkType: String,
    val server: String,
    val durationMs: Long
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Insert
    suspend fun insert(entity: HistoryEntity): Long

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM history")
    suspend fun clear()
}

@Database(entities = [HistoryEntity::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
}
