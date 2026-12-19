package com.netpulse.speedtest.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.netpulse.speedtest.data.SpeedTestResult
import com.netpulse.speedtest.data.TestStatus

@Entity(tableName = "speed_test_results")
data class SpeedTestEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val downloadMbps: Double?,
    val uploadMbps: Double?,
    val pingMs: Double?,
    val jitterMs: Double?,
    val timestampMillis: Long,
    val networkType: String,
    val status: String,
    val serverName: String,
    val bytesDownloaded: Long,
    val bytesUploaded: Long,
    val errorMessage: String?
)

fun SpeedTestEntity.toDomain(): SpeedTestResult = SpeedTestResult(
    id = id,
    downloadMbps = downloadMbps,
    uploadMbps = uploadMbps,
    pingMs = pingMs,
    jitterMs = jitterMs,
    timestampMillis = timestampMillis,
    networkType = networkType,
    status = TestStatus.fromStorage(status),
    serverName = serverName,
    bytesDownloaded = bytesDownloaded,
    bytesUploaded = bytesUploaded,
    errorMessage = errorMessage
)

fun SpeedTestResult.toEntity(): SpeedTestEntity = SpeedTestEntity(
    id = id,
    downloadMbps = downloadMbps,
    uploadMbps = uploadMbps,
    pingMs = pingMs,
    jitterMs = jitterMs,
    timestampMillis = timestampMillis,
    networkType = networkType,
    status = status.name,
    serverName = serverName,
    bytesDownloaded = bytesDownloaded,
    bytesUploaded = bytesUploaded,
    errorMessage = errorMessage
)
