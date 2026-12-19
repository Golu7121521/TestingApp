package com.netspeed.tester.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "speed_test_history")
data class SpeedTestResultEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val downloadBytesPerSec: Double,
    val uploadBytesPerSec: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val selectedUnit: String,
    val timestampMillis: Long,
    val networkType: String,
    val serverName: String,
    val durationMs: Long
)
