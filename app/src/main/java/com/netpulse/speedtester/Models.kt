package com.netpulse.speedtester

enum class TestPhase(val label: String) {
    IDLE("READY"),
    PING("MEASURING PING"),
    DOWNLOAD("TESTING DOWNLOAD"),
    UPLOAD("TESTING UPLOAD"),
    COMPLETED("TEST COMPLETE"),
    ERROR("CONNECTION ERROR")
}

data class SpeedTestResult(
    val id: Long = System.currentTimeMillis(),
    val timestamp: Long = System.currentTimeMillis(),
    val networkType: String,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val serverName: String = "Cloudflare Edge"
)

data class SpeedTestUiState(
    val phase: TestPhase = TestPhase.IDLE,
    val liveSpeedMbps: Double = 0.0,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val pingMs: Double = 0.0,
    val jitterMs: Double = 0.0,
    val progress: Float = 0f,
    val networkType: String = "Checking...",
    val serverName: String = "Cloudflare Edge",
    val downloadSamples: List<Float> = emptyList(),
    val uploadSamples: List<Float> = emptyList(),
    val errorMessage: String? = null
)
