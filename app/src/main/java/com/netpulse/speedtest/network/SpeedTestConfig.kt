package com.netpulse.speedtest.network

data class SpeedTestConfig(
    val serverDisplayName: String = "Cloudflare Edge (Global)",
    val pingUrl: String = "https://speed.cloudflare.com/__down?bytes=0",
    val downloadUrl: String = "https://speed.cloudflare.com/__down?bytes=15000000",
    val uploadUrl: String = "https://speed.cloudflare.com/__up",
    val pingSamples: Int = 8,
    val maxDownloadBytes: Long = 15_000_000L, // 15 MB hard cap
    val maxDownloadDurationMs: Long = 8_000L, // 8 seconds cap
    val maxUploadBytes: Long = 6_000_000L,    // 6 MB hard cap
    val maxUploadDurationMs: Long = 7_000L,   // 7 seconds cap
    val connectTimeoutSeconds: Long = 10L,
    val readTimeoutSeconds: Long = 15L,
    val writeTimeoutSeconds: Long = 15L
)
