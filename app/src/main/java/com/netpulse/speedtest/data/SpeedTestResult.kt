package com.netpulse.speedtest.data

data class SpeedTestResult(
    val id: Long = 0L,
    val downloadMbps: Double?,
    val uploadMbps: Double?,
    val pingMs: Double?,
    val jitterMs: Double?,
    val timestampMillis: Long,
    val networkType: String,
    val status: TestStatus,
    val serverName: String,
    val bytesDownloaded: Long = 0L,
    val bytesUploaded: Long = 0L,
    val errorMessage: String? = null
)
