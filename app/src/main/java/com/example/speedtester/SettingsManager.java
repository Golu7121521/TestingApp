package com.example.speedtester;

import android.content.Context;
import android.content.SharedPreferences;

/** Reads and writes server/test settings using SharedPreferences. */
public class SettingsManager {

    private static final String PREFS_NAME = "speed_tester_prefs_v2";
    private static final String KEY_PING_HOST = "ping_host";
    private static final String KEY_PING_PORT = "ping_port";
    private static final String KEY_DOWNLOAD_URL = "download_url";
    private static final String KEY_UPLOAD_URL = "upload_url";
    private static final String KEY_DURATION = "duration_sec";
    private static final String KEY_PARALLEL = "parallel";

    private final SharedPreferences prefs;

    public SettingsManager(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getPingHost() {
        return prefs.getString(KEY_PING_HOST, AppConfig.DEFAULT_PING_HOST).trim();
    }

    public int getPingPort() {
        return prefs.getInt(KEY_PING_PORT, AppConfig.DEFAULT_PING_PORT);
    }

    public String getDownloadUrl() {
        return prefs.getString(KEY_DOWNLOAD_URL, AppConfig.DEFAULT_DOWNLOAD_URL).trim();
    }

    public String getUploadUrl() {
        return prefs.getString(KEY_UPLOAD_URL, AppConfig.DEFAULT_UPLOAD_URL).trim();
    }

    public int getDurationSec() {
        return prefs.getInt(KEY_DURATION, AppConfig.DEFAULT_DURATION_SEC);
    }

    public int getParallel() {
        return prefs.getInt(KEY_PARALLEL, AppConfig.DEFAULT_PARALLEL);
    }

    /** True only when host and both URLs are filled in. */
    public boolean isServerConfigured() {
        return !getPingHost().isEmpty()
                && !getDownloadUrl().isEmpty()
                && !getUploadUrl().isEmpty();
    }

    public void save(String host, int port, String downloadUrl, String uploadUrl,
                     int durationSec, int parallel) {
        prefs.edit()
                .putString(KEY_PING_HOST, host)
                .putInt(KEY_PING_PORT, port)
                .putString(KEY_DOWNLOAD_URL, downloadUrl)
                .putString(KEY_UPLOAD_URL, uploadUrl)
                .putInt(KEY_DURATION, durationSec)
                .putInt(KEY_PARALLEL, parallel)
                .apply();
    }

    public void resetToDefaults() {
        prefs.edit().clear().apply();
    }
}
