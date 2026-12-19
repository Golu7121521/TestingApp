package com.netspeed.tester.model

enum class TestPhase(val statusText: String) {
    IDLE("Tap GO to measure speed"),
    PING("Measuring Ping..."),
    DOWNLOAD("Testing Download Speed..."),
    UPLOAD("Testing Upload Speed..."),
    COMPLETED("TEST COMPLETED."),
    ERROR("Test failed")
}

data class SpeedTestConfig(
    val serverName: String = "Cloudflare Edge (speed.cloudflare.com)",
    val pingUrl: String = "https://speed.cloudflare.com/__down?bytes=0",
    val downloadUrl: String = "https://speed.cloudflare.com/__down?bytes=25000000",
    val uploadUrl: String = "https://speed.cloudflare.com/__up",
    val pingSamples: Int = 6,
    val maxDownloadDurationMs: Long = 8_000L,
    val maxUploadDurationMs: Long = 8_000L,
    val maxUploadBytes: Long = 10L * 1024L * 1024L
)

data class SpeedTestUiState(
    val phase: TestPhase = TestPhase.IDLE,
    val progress: Float = 0f,
    val currentLiveBytesPerSec: Double = 0.0,
    val liveSamplesBytesPerSec: List<Double> = emptyList(),
    val downloadBytesPerSec: Double = 0.0,
    val uploadBytesPerSec: Double = 0.0,
    val pingMs: Double = 0.0,
    val jitterMs: Double = 0.0,
    val testDurationMs: Long = 0L,
    val serverName: String = SpeedTestConfig().serverName,
    val lastTestTimestamp: Long? = null,
    val lastTestNetworkType: String? = null,
    val errorMessage: String? = null
) {
    val isRunning: Boolean
        get() = phase == TestPhase.PING || phase == TestPhase.DOWNLOAD || phase == TestPhase.UPLOAD
}
