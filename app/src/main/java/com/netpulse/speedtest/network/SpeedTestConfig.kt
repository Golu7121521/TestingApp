package com.netpulse.speedtest.network

data class SpeedTestEndpoint(
    val displayName: String,
    val pingUrl: String,
    val downloadUrl: String,
    val uploadUrl: String,
    val referer: String,
    val origin: String
)

data class SpeedTestConfig(
    val userAgent: String = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
    val endpoints: List<SpeedTestEndpoint> = listOf(
        SpeedTestEndpoint(
            displayName = "Cloudflare Edge (Global)",
            pingUrl = "https://speed.cloudflare.com/__down?bytes=0",
            downloadUrl = "https://speed.cloudflare.com/__down?bytes=10000000",
            uploadUrl = "https://speed.cloudflare.com/__up",
            referer = "https://speed.cloudflare.com/",
            origin = "https://speed.cloudflare.com"
        ),
        SpeedTestEndpoint(
            displayName = "Cloudflare Edge (Node T0)",
            pingUrl = "https://t0.speed.cloudflare.com/__down?bytes=0",
            downloadUrl = "https://t0.speed.cloudflare.com/__down?bytes=10000000",
            uploadUrl = "https://t0.speed.cloudflare.com/__up",
            referer = "https://speed.cloudflare.com/",
            origin = "https://speed.cloudflare.com"
        ),
        SpeedTestEndpoint(
            displayName = "Hetzner / HTTPBin Fallback",
            pingUrl = "https://fsn1-speed.hetzner.com/",
            downloadUrl = "https://fsn1-speed.hetzner.com/100MB.bin",
            uploadUrl = "https://httpbin.org/post",
            referer = "https://fsn1-speed.hetzner.com/",
            origin = "https://fsn1-speed.hetzner.com"
        )
    ),
    val fallbackUploadUrls: List<String> = listOf(
        "https://t0.speed.cloudflare.com/__up",
        "https://httpbin.org/post"
    ),
    val pingSamples: Int = 8,
    val maxDownloadBytes: Long = 15_000_000L, // 15 MB hard cap
    val maxDownloadDurationMs: Long = 8_000L, // 8 seconds cap
    val maxUploadBytes: Long = 5_000_000L,    // 5 MB hard cap
    val maxUploadDurationMs: Long = 7_000L,   // 7 seconds cap
    val connectTimeoutSeconds: Long = 10L,
    val readTimeoutSeconds: Long = 15L,
    val writeTimeoutSeconds: Long = 15L
)
