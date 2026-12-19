package com.netpulse.speedtest.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SpeedTestDao {

    @Query("SELECT * FROM speed_test_results ORDER BY timestampMillis DESC")
    fun observeAllResults(): Flow<List<SpeedTestEntity>>

    @Query("SELECT * FROM speed_test_results WHERE id = :id LIMIT 1")
    suspend fun getResultById(id: Long): SpeedTestEntity?

    @Query("SELECT * FROM speed_test_results ORDER BY timestampMillis DESC LIMIT 1")
    suspend fun getLatestResult(): SpeedTestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResult(entity: SpeedTestEntity): Long

    @Query("DELETE FROM speed_test_results WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM speed_test_results")
    suspend fun clearAll()
}
