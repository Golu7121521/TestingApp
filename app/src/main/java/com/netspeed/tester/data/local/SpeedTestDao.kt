package com.netspeed.tester.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SpeedTestDao {
    @Query("SELECT * FROM speed_test_history ORDER BY timestampMillis DESC")
    fun getAllResults(): Flow<List<SpeedTestResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResult(result: SpeedTestResultEntity)

    @Query("DELETE FROM speed_test_history")
    suspend fun clearAll()
}
