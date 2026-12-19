package com.example.speedtester;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import java.net.MalformedURLException;
import java.net.URL;

public class SettingsActivity extends Activity {

    private EditText etPingHost;
    private EditText etPingPort;
    private EditText etDownloadUrl;
    private EditText etUploadUrl;
    private Spinner spDuration;
    private Spinner spParallel;
    private SettingsManager settings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        settings = new SettingsManager(this);

        etPingHost = findViewById(R.id.etPingHost);
        etPingPort = findViewById(R.id.etPingPort);
        etDownloadUrl = findViewById(R.id.etDownloadUrl);
        etUploadUrl = findViewById(R.id.etUploadUrl);
        spDuration = findViewById(R.id.spDuration);
        spParallel = findViewById(R.id.spParallel);

        etPingHost.setHint(AppConfig.PLACEHOLDER_PING_HOST);
        etDownloadUrl.setHint(AppConfig.PLACEHOLDER_DOWNLOAD_URL);
        etUploadUrl.setHint(AppConfig.PLACEHOLDER_UPLOAD_URL);

        String[] durations = new String[AppConfig.DURATION_OPTIONS.length];
        for (int i = 0; i < durations.length; i++) {
            durations[i] = AppConfig.DURATION_OPTIONS[i] + " seconds";
        }
        spDuration.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, durations));

        String[] parallel = new String[AppConfig.MAX_PARALLEL];
        for (int i = 0; i < parallel.length; i++) {
            parallel[i] = (i + 1) + (i == 0 ? " connection" : " connections");
        }
        spParallel.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, parallel));

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnSave).setOnClickListener(v -> saveSettings());
        findViewById(R.id.btnReset).setOnClickListener(v -> resetDefaults());

        loadValues();
    }

    private void loadValues() {
        etPingHost.setText(settings.getPingHost());
        etPingPort.setText(String.valueOf(settings.getPingPort()));
        etDownloadUrl.setText(settings.getDownloadUrl());
        etUploadUrl.setText(settings.getUploadUrl());
        spDuration.setSelection(indexOfDuration(settings.getDurationSec()));
        spParallel.setSelection(settings.getParallel() - 1);
    }

    private static int indexOfDuration(int seconds) {
        for (int i = 0; i < AppConfig.DURATION_OPTIONS.length; i++) {
            if (AppConfig.DURATION_OPTIONS[i] == seconds) return i;
        }
        return 1; // fall back to 10 seconds
    }

    private void saveSettings() {
        String host = etPingHost.getText().toString().trim();
        String portText = etPingPort.getText().toString().trim();
        String downloadUrl = etDownloadUrl.getText().toString().trim();
        String uploadUrl = etUploadUrl.getText().toString().trim();

        if (host.contains("/") || host.contains(" ") || host.contains("://")) {
            toast("Ping host must be a host name or IP address only");
            return;
        }

        int port = -1;
        try {
            port = Integer.parseInt(portText);
        } catch (NumberFormatException ignored) {
            // handled by range check below
        }
        if (port < 1 || port > 65535) {
            toast("Ping port must be between 1 and 65535");
            return;
        }
        if (!downloadUrl.isEmpty() && !isValidHttpUrl(downloadUrl)) {
            toast("Download URL must start with http:// or https://");
            return;
        }
        if (!uploadUrl.isEmpty() && !isValidHttpUrl(uploadUrl)) {
            toast("Upload URL must start with http:// or https://");
            return;
        }

        int duration = AppConfig.DURATION_OPTIONS[spDuration.getSelectedItemPosition()];
        int parallel = spParallel.getSelectedItemPosition() + 1;

        settings.save(host, port, downloadUrl, uploadUrl, duration, parallel);
        toast("Settings saved");
        finish();
    }

    private void resetDefaults() {
        settings.resetToDefaults();
        loadValues();
        toast("Defaults restored");
    }

    private static boolean isValidHttpUrl(String s) {
        try {
            URL u = new URL(s);
            String p = u.getProtocol();
            return ("http".equals(p) || "https".equals(p))
                    && u.getHost() != null && !u.getHost().isEmpty();
        } catch (MalformedURLException e) {
            return false;
        }
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }
}
