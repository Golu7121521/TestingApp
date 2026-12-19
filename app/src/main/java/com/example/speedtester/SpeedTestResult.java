package com.example.speedtester;

/** Immutable value object holding one completed speed test. */
public class SpeedTestResult {

    private final long id;
    private final long timestamp;
    private final double pingMs;
    private final double jitterMs;
    private final double downloadMbps;
    private final double uploadMbps;
    private final String networkType;
    private final String serverHost;

    public SpeedTestResult(long id, long timestamp, double pingMs, double jitterMs,
                           double downloadMbps, double uploadMbps,
                           String networkType, String serverHost) {
        this.id = id;
        this.timestamp = timestamp;
        this.pingMs = pingMs;
        this.jitterMs = jitterMs;
        this.downloadMbps = downloadMbps;
        this.uploadMbps = uploadMbps;
        this.networkType = networkType;
        this.serverHost = serverHost;
    }

    public long getId() { return id; }
    public long getTimestamp() { return timestamp; }
    public double getPingMs() { return pingMs; }
    public double getJitterMs() { return jitterMs; }
    public double getDownloadMbps() { return downloadMbps; }
    public double getUploadMbps() { return uploadMbps; }
    public String getNetworkType() { return networkType; }
    public String getServerHost() { return serverHost; }
}
