package com.example.speedtester;

/**
 * Central place for constants and placeholder endpoints.
 * The PLACEHOLDER_* values are only hints shown in the Settings screen.
 * Real endpoints must be entered in Settings (or changed in DEFAULT_* below).
 */
public final class AppConfig {

    // ===== PLACEHOLDER ENDPOINTS (replace with your own speedtest servers) =====
    public static final String PLACEHOLDER_PING_HOST = "speedtest.example.com";
    public static final String PLACEHOLDER_DOWNLOAD_URL = "https://speedtest.example.com/download";
    public static final String PLACEHOLDER_UPLOAD_URL = "https://speedtest.example.com/upload";

    // ===== DEFAULTS. Empty means "Server not configured" =====
    // Working defaults: Cloudflare public speed test endpoints. No setup needed.
    public static final String DEFAULT_PING_HOST = "speed.cloudflare.com";
    public static final int DEFAULT_PING_PORT = 443;
    public static final String DEFAULT_DOWNLOAD_URL = "https://speed.cloudflare.com/__down?bytes=100000000";
    public static final String DEFAULT_UPLOAD_URL = "https://speed.cloudflare.com/__up";

    // Browser-like User-Agent. Java's default UA is often blocked (HTTP 403).
    public static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36";
    public static final int DEFAULT_DURATION_SEC = 10;
    public static final int DEFAULT_PARALLEL = 1;

    // ===== Test options =====
    public static final int[] DURATION_OPTIONS = {5, 10, 15};
    public static final int MIN_PARALLEL = 1;
    public static final int MAX_PARALLEL = 4;
    public static final int PING_SAMPLES = 5;
    public static final int PING_TIMEOUT_MS = 3000;
    public static final int HTTP_CONNECT_TIMEOUT_MS = 5000;
    public static final int HTTP_READ_TIMEOUT_MS = 5000;
    public static final int DOWNLOAD_BUFFER_SIZE = 16 * 1024;
    public static final int UPLOAD_CHUNK_SIZE = 64 * 1024;
    public static final int SAMPLE_INTERVAL_MS = 200;

    // ===== UI / storage =====
    public static final int HISTORY_LIMIT = 50;
    public static final int GRAPH_MAX_SAMPLES = 60;

    private AppConfig() {
    }
}
