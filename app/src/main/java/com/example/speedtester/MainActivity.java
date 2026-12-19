package com.example.speedtester;

import android.app.Activity;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity implements SpeedTestEngine.Listener {

    private static final String NO_INTERNET = "No Internet";

    private static final String KEY_STATUS = "state_status";
    private static final String KEY_PING = "state_ping";
    private static final String KEY_JITTER = "state_jitter";
    private static final String KEY_DOWNLOAD = "state_download";
    private static final String KEY_UPLOAD = "state_upload";

    private TextView tvNetworkType;
    private TextView tvServerHost;
    private TextView tvStatus;
    private TextView valPing;
    private TextView valJitter;
    private TextView valDownload;
    private TextView valUpload;
    private SpeedGaugeView gaugeView;
    private SpeedGraphView graphView;
    private Button btnStart;
    private Button btnStop;
    private Button btnHistory;
    private Button btnSettings;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService dbExecutor = Executors.newSingleThreadExecutor();
    private SpeedTestEngine engine;
    private SettingsManager settings;
    private HistoryDbHelper dbHelper;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private String networkType = NO_INTERNET;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        bindViews();

        settings = new SettingsManager(this);
        dbHelper = new HistoryDbHelper(this);
        connectivityManager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        engine = new SpeedTestEngine(mainHandler, this);

        btnStart.setOnClickListener(v -> startTest());
        btnStop.setOnClickListener(v -> stopTest());
        btnHistory.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, HistoryActivity.class)));
        btnSettings.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, SettingsActivity.class)));

        if (savedInstanceState != null) restoreState(savedInstanceState);
        setRunningUi(false);
        refreshNetworkInfo();
        refreshServerInfo();
    }

    private void bindViews() {
        tvNetworkType = findViewById(R.id.tvNetworkType);
        tvServerHost = findViewById(R.id.tvServerHost);
        tvStatus = findViewById(R.id.tvStatus);
        valPing = findViewById(R.id.valPing);
        valJitter = findViewById(R.id.valJitter);
        valDownload = findViewById(R.id.valDownload);
        valUpload = findViewById(R.id.valUpload);
        gaugeView = findViewById(R.id.gaugeView);
        graphView = findViewById(R.id.graphView);
        btnStart = findViewById(R.id.btnStart);
        btnStop = findViewById(R.id.btnStop);
        btnHistory = findViewById(R.id.btnHistory);
        btnSettings = findViewById(R.id.btnSettings);
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerNetworkCallback();
    }

    @Override
    protected void onStop() {
        unregisterNetworkCallback();
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshServerInfo(); // settings may have changed on the Settings screen
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString(KEY_STATUS, tvStatus.getText().toString());
        out.putString(KEY_PING, valPing.getText().toString());
        out.putString(KEY_JITTER, valJitter.getText().toString());
        out.putString(KEY_DOWNLOAD, valDownload.getText().toString());
        out.putString(KEY_UPLOAD, valUpload.getText().toString());
    }

    private void restoreState(Bundle in) {
        // A test does not survive recreation (the screen is locked and configChanges
        // is set, so rotation does not recreate the Activity).
        tvStatus.setText(in.getString(KEY_STATUS, getString(R.string.status_ready)));
        valPing.setText(in.getString(KEY_PING, "--"));
        valJitter.setText(in.getString(KEY_JITTER, "--"));
        valDownload.setText(in.getString(KEY_DOWNLOAD, "--"));
        valUpload.setText(in.getString(KEY_UPLOAD, "--"));
    }

    @Override
    protected void onDestroy() {
        if (engine != null) engine.cancel();          // cancel and close sockets/connections
        mainHandler.removeCallbacksAndMessages(null); // drop pending UI callbacks
        dbExecutor.execute(dbHelper::close);          // close DB after pending writes
        dbExecutor.shutdown();
        super.onDestroy();
    }

    // ---------------------------------------------------------------------
    // Test control
    // ---------------------------------------------------------------------

    private void startTest() {
        if (engine.isRunning()) return;
        refreshNetworkInfo();

        if (NO_INTERNET.equals(networkType)) {
            showStatus(getString(R.string.status_no_internet));
            Toast.makeText(this, R.string.status_no_internet, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!settings.isServerConfigured()) {
            showStatus(getString(R.string.status_server_not_configured));
            Toast.makeText(this, R.string.status_server_not_configured, Toast.LENGTH_SHORT).show();
            return;
        }

        resetMetricsUi();
        setRunningUi(true);
        engine.start(new SpeedTestEngine.TestConfig(
                settings.getPingHost(),
                settings.getPingPort(),
                settings.getDownloadUrl(),
                settings.getUploadUrl(),
                settings.getDurationSec(),
                settings.getParallel(),
                networkType));
    }

    private void stopTest() {
        if (!engine.isRunning()) return;
        showStatus(getString(R.string.status_stopping));
        engine.cancel();
    }

    private void resetMetricsUi() {
        gaugeView.reset();
        gaugeView.setLabel(getString(R.string.label_ready));
        graphView.clear();
        valPing.setText("--");
        valJitter.setText("--");
        valDownload.setText("--");
        valUpload.setText("--");
    }

    private void setRunningUi(boolean running) {
        btnStart.setEnabled(!running);
        btnStart.setAlpha(running ? 0.5f : 1f);
        btnStop.setEnabled(running);
        btnStop.setAlpha(running ? 1f : 0.5f);
        btnHistory.setEnabled(!running);
        btnSettings.setEnabled(!running);
    }

    private void showStatus(String text) {
        tvStatus.setText(text);
    }

    // ---------------------------------------------------------------------
    // SpeedTestEngine.Listener (all calls arrive on the main thread)
    // ---------------------------------------------------------------------

    @Override
    public void onPhaseStarted(SpeedTestEngine.Phase phase) {
        graphView.clear();
        switch (phase) {
            case PING:
                gaugeView.setSpeed(0f);
                gaugeView.setLabel(getString(R.string.label_ping_phase));
                showStatus(getString(R.string.status_testing_ping));
                break;
            case DOWNLOAD:
                gaugeView.setSpeed(0f);
                gaugeView.setLabel(getString(R.string.label_download));
                showStatus(getString(R.string.status_testing_download));
                break;
            case UPLOAD:
                gaugeView.setSpeed(0f);
                gaugeView.setLabel(getString(R.string.label_upload));
                showStatus(getString(R.string.status_testing_upload));
                break;
            default:
                break;
        }
    }

    @Override
    public void onPingFinished(double pingMs, double jitterMs, double lossPercent) {
        valPing.setText(String.format(Locale.ENGLISH, "%.1f", pingMs));
        valJitter.setText(String.format(Locale.ENGLISH, "%.1f", jitterMs));
        showStatus(String.format(Locale.ENGLISH, "Ping done, packet loss %.0f%%", lossPercent));
    }

    @Override
    public void onSpeedSample(SpeedTestEngine.Phase phase, double mbps) {
        gaugeView.setSpeed((float) mbps);
        graphView.addSample((float) mbps);
    }

    @Override
    public void onPhaseFinished(SpeedTestEngine.Phase phase, double mbps) {
        String text = String.format(Locale.ENGLISH, "%.2f", mbps);
        if (phase == SpeedTestEngine.Phase.DOWNLOAD) {
            valDownload.setText(text);
        } else if (phase == SpeedTestEngine.Phase.UPLOAD) {
            valUpload.setText(text);
        }
        gaugeView.setSpeed((float) mbps);
    }

    @Override
    public void onCompleted(final SpeedTestResult result) {
        dbExecutor.execute(() -> dbHelper.insert(result));
        setRunningUi(false);
        gaugeView.setLabel(getString(R.string.label_done));
        showStatus(getString(R.string.status_completed));
    }

    @Override
    public void onError(String message) {
        setRunningUi(false);
        gaugeView.setSpeed(0f);
        gaugeView.setLabel(getString(R.string.label_error));
        showStatus("Error: " + message);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onCancelled() {
        setRunningUi(false);
        gaugeView.setSpeed(0f);
        gaugeView.setLabel(getString(R.string.label_ready));
        showStatus(getString(R.string.status_stopped));
    }

    // ---------------------------------------------------------------------
    // Network info (WiFi / Mobile / No Internet)
    // ---------------------------------------------------------------------

    private void registerNetworkCallback() {
        if (networkCallback != null || connectivityManager == null) return;
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network network) {
                mainHandler.post(MainActivity.this::refreshNetworkInfo);
            }

            @Override
            public void onLost(Network network) {
                mainHandler.post(MainActivity.this::refreshNetworkInfo);
            }

            @Override
            public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
                mainHandler.post(MainActivity.this::refreshNetworkInfo);
            }
        };
        connectivityManager.registerDefaultNetworkCallback(networkCallback);
    }

    private void unregisterNetworkCallback() {
        if (networkCallback == null) return;
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback);
        } catch (IllegalArgumentException ignored) {
            // already unregistered
        }
        networkCallback = null;
    }

    private void refreshNetworkInfo() {
        networkType = detectNetworkType();
        tvNetworkType.setText(getString(R.string.network_format, networkType));
    }

    private String detectNetworkType() {
        if (connectivityManager == null) return NO_INTERNET;
        Network active = connectivityManager.getActiveNetwork();
        if (active == null) return NO_INTERNET;
        NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(active);
        if (caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return NO_INTERNET;
        }
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "WiFi";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "Mobile";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet";
        return "Other";
    }

    private void refreshServerInfo() {
        String host = settings.getPingHost();
        String shown = host.isEmpty() ? getString(R.string.server_not_configured) : host;
        tvServerHost.setText(getString(R.string.server_format, shown));
    }
}
