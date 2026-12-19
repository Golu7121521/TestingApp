package com.example.speedtester;

import android.os.Handler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.MalformedURLException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Runs Ping -> Download -> Upload on a background thread.
 * Every Listener callback is delivered on the main thread through the Handler.
 */
public class SpeedTestEngine {

    public enum Phase { PING, DOWNLOAD, UPLOAD }

    public interface Listener {
        void onPhaseStarted(Phase phase);
        void onPingFinished(double pingMs, double jitterMs, double lossPercent);
        void onSpeedSample(Phase phase, double mbps);
        void onPhaseFinished(Phase phase, double mbps);
        void onCompleted(SpeedTestResult result);
        void onError(String message);
        void onCancelled();
    }

    /** Immutable snapshot of the settings used for one run. */
    public static class TestConfig {
        final String serverHost;
        final int pingPort;
        final String downloadUrl;
        final String uploadUrl;
        final int durationSec;
        final int parallel;
        final String networkType;

        public TestConfig(String serverHost, int pingPort, String downloadUrl, String uploadUrl,
                          int durationSec, int parallel, String networkType) {
            this.serverHost = serverHost;
            this.pingPort = pingPort;
            this.downloadUrl = downloadUrl;
            this.uploadUrl = uploadUrl;
            this.durationSec = durationSec;
            this.parallel = Math.max(AppConfig.MIN_PARALLEL,
                    Math.min(AppConfig.MAX_PARALLEL, parallel));
            this.networkType = networkType;
        }
    }

    /** Error that is shown to the user. */
    private static class TestException extends Exception {
        TestException(String message) {
            super(message);
        }
    }

    private static final String MSG_NOT_CONFIGURED = "Server not configured";

    private final Handler mainHandler;
    private final Listener listener;

    // Connections and sockets currently in use, so cancel() can close them at once.
    private final List<HttpURLConnection> activeConnections = new ArrayList<>();
    private volatile Socket activeSocket;
    private volatile ExecutorService workerPool;

    private final AtomicLong transferredBytes = new AtomicLong();
    private final AtomicReference<String> workerError = new AtomicReference<>();

    private volatile boolean running;
    private volatile boolean cancelled;
    private volatile boolean sampling;

    public SpeedTestEngine(Handler mainHandler, Listener listener) {
        this.mainHandler = mainHandler;
        this.listener = listener;
    }

    public boolean isRunning() {
        return running;
    }

    public synchronized void start(final TestConfig config) {
        if (running) return;
        running = true;
        cancelled = false;
        workerError.set(null);
        new Thread(() -> runTest(config), "SpeedTest-Main").start();
    }

    /** Cancels immediately: sets the flag and closes all open connections and sockets. */
    public void cancel() {
        cancelled = true;
        sampling = false;
        closeAll();
    }

    // ---------------------------------------------------------------------
    // Main flow
    // ---------------------------------------------------------------------

    private void runTest(TestConfig cfg) {
        SpeedTestResult result = null;
        String error = null;
        try {
            postPhaseStarted(Phase.PING);
            double[] ping = runPing(cfg);            // {avg, jitter, loss}
            checkCancelled();
            postPingFinished(ping[0], ping[1], ping[2]);

            double download = runTransferPhase(Phase.DOWNLOAD, cfg);
            double upload = runTransferPhase(Phase.UPLOAD, cfg);

            result = new SpeedTestResult(0, System.currentTimeMillis(),
                    ping[0], ping[1], download, upload, cfg.networkType, cfg.serverHost);
        } catch (TestException e) {
            error = e.getMessage();
        } catch (RuntimeException e) {
            error = "Unexpected error: " + e.getMessage();
        }

        closeAll();
        boolean wasCancelled = cancelled;
        // Set running=false BEFORE posting the final callback,
        // so the UI can start a new test right away.
        running = false;

        if (wasCancelled) {
            postCancelled();
        } else if (error != null) {
            postError(error);
        } else {
            postCompleted(result);
        }
    }

    // ---------------------------------------------------------------------
    // Ping (TCP connect time over a Socket)
    // ---------------------------------------------------------------------

    private double[] runPing(TestConfig cfg) throws TestException {
        if (cfg.serverHost.isEmpty()) throw new TestException(MSG_NOT_CONFIGURED);
        if (cfg.pingPort < 1 || cfg.pingPort > 65535) throw new TestException("Invalid ping port");

        List<Double> samples = new ArrayList<>();
        int lost = 0;

        for (int i = 0; i < AppConfig.PING_SAMPLES; i++) {
            checkCancelled();
            Socket socket = new Socket();
            activeSocket = socket;
            try {
                long start = System.nanoTime();
                socket.connect(new InetSocketAddress(cfg.serverHost, cfg.pingPort),
                        AppConfig.PING_TIMEOUT_MS);
                long end = System.nanoTime();
                samples.add((end - start) / 1_000_000.0);
            } catch (UnknownHostException e) {
                throw new TestException("Host not found: " + cfg.serverHost
                        + ". Check the address and your internet connection.");
            } catch (IOException e) {
                lost++; // timeout or refused connection counts as packet loss
            } finally {
                activeSocket = null;
                closeQuietly(socket);
            }
            if (i < AppConfig.PING_SAMPLES - 1) sleepQuietly(100);
        }

        checkCancelled();
        if (samples.isEmpty()) throw new TestException("Ping failed: server unreachable");

        double sum = 0;
        for (double s : samples) sum += s;
        double avg = sum / samples.size();

        // Jitter = average absolute difference between consecutive samples.
        double diffSum = 0;
        for (int i = 1; i < samples.size(); i++) {
            diffSum += Math.abs(samples.get(i) - samples.get(i - 1));
        }
        double jitter = samples.size() > 1 ? diffSum / (samples.size() - 1) : 0;
        double loss = lost * 100.0 / AppConfig.PING_SAMPLES;
        return new double[]{avg, jitter, loss};
    }

    // ---------------------------------------------------------------------
    // Download / Upload (HTTP, multiple workers, live sampler)
    // ---------------------------------------------------------------------

    private double runTransferPhase(Phase phase, TestConfig cfg) throws TestException {
        boolean download = phase == Phase.DOWNLOAD;
        String url = selectWorkingUrl(download, cfg);

        postPhaseStarted(phase);
        transferredBytes.set(0);
        workerError.set(null);

        long start = System.nanoTime();
        long deadline = start + cfg.durationSec * 1_000_000_000L;

        ExecutorService pool = Executors.newFixedThreadPool(cfg.parallel);
        workerPool = pool;
        sampling = true;
        Thread sampler = startSampler(phase);

        try {
            for (int i = 0; i < cfg.parallel; i++) {
                pool.execute(() -> transferWorker(phase, url, deadline));
            }
            pool.shutdown();
            awaitPool(pool, cfg.durationSec + 20L);
        } finally {
            sampling = false;
            pool.shutdownNow();
            joinQuietly(sampler);
            workerPool = null;
        }

        checkCancelled();
        String err = workerError.get();
        if (err != null) throw new TestException(err);

        double elapsed = (System.nanoTime() - start) / 1e9;
        double mbps = toMbps(transferredBytes.get(), elapsed);
        postPhaseFinished(phase, mbps);
        return mbps;
    }

    /** Every 200 ms, computes the speed of the last interval and sends it to the UI. */
    private Thread startSampler(final Phase phase) {
        Thread t = new Thread(() -> {
            long lastBytes = 0;
            long lastTime = System.nanoTime();
            while (sampling && !cancelled) {
                try {
                    Thread.sleep(AppConfig.SAMPLE_INTERVAL_MS);
                } catch (InterruptedException e) {
                    break;
                }
                long now = System.nanoTime();
                long bytes = transferredBytes.get();
                double mbps = toMbps(bytes - lastBytes, (now - lastTime) / 1e9);
                lastBytes = bytes;
                lastTime = now;
                postSpeedSample(phase, mbps);
            }
        }, "SpeedTest-Sampler");
        t.start();
        return t;
    }

    /** One worker thread: keeps opening connections until the deadline or an error. */
    private void transferWorker(Phase phase, String url, long deadline) {
        boolean download = phase == Phase.DOWNLOAD;
        byte[] buffer = download
                ? new byte[AppConfig.DOWNLOAD_BUFFER_SIZE]
                : randomBytes(AppConfig.UPLOAD_CHUNK_SIZE);

        while (!cancelled && workerError.get() == null && System.nanoTime() < deadline) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(AppConfig.HTTP_CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(AppConfig.HTTP_READ_TIMEOUT_MS);
                conn.setUseCaches(false);
                conn.setRequestProperty("User-Agent", AppConfig.USER_AGENT);
                conn.setRequestProperty("Accept", "*/*");
                conn.setRequestProperty("Cache-Control", "no-cache");
                if (!trackConnection(conn)) return;

                if (download) {
                    doDownload(conn, buffer, deadline);
                } else {
                    doUpload(conn, buffer, deadline);
                }
            } catch (IOException e) {
                // Errors caused by cancel() or by the deadline are not real failures.
                if (!cancelled && System.nanoTime() < deadline) {
                    workerError.compareAndSet(null, describeError(phase, e));
                }
                return;
            } finally {
                untrackConnection(conn);
            }
        }
    }

    private void doDownload(HttpURLConnection conn, byte[] buffer, long deadline) throws IOException {
        conn.setRequestMethod("GET");
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) throw new IOException(httpMessage(code));

        try (InputStream in = conn.getInputStream()) {
            int n;
            while (!cancelled && System.nanoTime() < deadline && (n = in.read(buffer)) != -1) {
                transferredBytes.addAndGet(n);
            }
        }
    }

    private void doUpload(HttpURLConnection conn, byte[] chunk, long deadline) throws IOException {
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setChunkedStreamingMode(AppConfig.UPLOAD_CHUNK_SIZE);
        conn.setRequestProperty("Content-Type", "application/octet-stream");

        try (OutputStream out = conn.getOutputStream()) {
            while (!cancelled && System.nanoTime() < deadline) {
                out.write(chunk);
                transferredBytes.addAndGet(chunk.length);
            }
            out.flush();
        }
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) throw new IOException(httpMessage(code));
    }

    private static String httpMessage(int code) {
        if (code == 403) return "HTTP 403 (access denied by server)";
        if (code == 404) return "HTTP 404 (URL not found)";
        return "HTTP error " + code;
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    /** Alternative Cloudflare measurement hosts (documented to serve the same paths). */
    private static final String[] FALLBACK_HOSTS = {
            "t0.speed.cloudflare.com", "t1.speed.cloudflare.com",
            "t2.speed.cloudflare.com", "t3.speed.cloudflare.com"};

    /**
     * Tries the configured URL first. If it is refused (403/404/network error),
     * tries the fallback hosts with a small probe. Returns the first URL that works.
     */
    private String selectWorkingUrl(boolean download, TestConfig cfg) throws TestException {
        String label = download ? "download" : "upload";
        String primary = validateUrl(download ? cfg.downloadUrl : cfg.uploadUrl, label);

        List<String> candidates = new ArrayList<>();
        candidates.add(primary);
        for (String host : FALLBACK_HOSTS) {
            String alt = primary.replace("//speed.cloudflare.com", "//" + host);
            if (!alt.equals(primary) && !candidates.contains(alt)) candidates.add(alt);
        }

        String lastError = null;
        for (String candidate : candidates) {
            checkCancelled();
            try {
                probe(candidate, download);
                return candidate;
            } catch (IOException e) {
                lastError = (download ? "Download" : "Upload") + " failed: "
                        + (e.getMessage() != null ? e.getMessage() : "network error");
            }
        }
        throw new TestException(lastError != null ? lastError : "Server unreachable");
    }

    /** Sends a tiny request (1 KB) to check that a URL accepts traffic. */
    private void probe(String url, boolean download) throws IOException {
        String probeUrl = download ? url
                : url + (url.contains("?") ? "&" : "?") + "bytes=1024";
        HttpURLConnection c = (HttpURLConnection) new URL(probeUrl).openConnection();
        c.setConnectTimeout(AppConfig.HTTP_CONNECT_TIMEOUT_MS);
        c.setReadTimeout(AppConfig.HTTP_READ_TIMEOUT_MS);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", AppConfig.USER_AGENT);
        c.setRequestProperty("Accept", "*/*");
        try {
            if (download) {
                c.setRequestMethod("GET");
                int code = c.getResponseCode();
                if (code < 200 || code >= 300) throw new IOException(httpMessage(code));
                try (InputStream in = c.getInputStream()) {
                    in.read(new byte[1024]);
                }
            } else {
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(1024);
                c.setRequestProperty("Content-Type", "application/octet-stream");
                try (OutputStream out = c.getOutputStream()) {
                    out.write(new byte[1024]);
                }
                int code = c.getResponseCode();
                if (code < 200 || code >= 300) throw new IOException(httpMessage(code));
            }
        } finally {
            c.disconnect();
        }
    }

    private static String validateUrl(String raw, String label) throws TestException {
        if (raw == null || raw.trim().isEmpty()) throw new TestException(MSG_NOT_CONFIGURED);
        String url = raw.trim();
        try {
            URL parsed = new URL(url);
            String protocol = parsed.getProtocol();
            if (!"http".equals(protocol) && !"https".equals(protocol)) {
                throw new TestException("Invalid " + label + " URL: use http:// or https://");
            }
            if (parsed.getHost() == null || parsed.getHost().isEmpty()) {
                throw new TestException("Invalid " + label + " URL: missing host");
            }
        } catch (MalformedURLException e) {
            throw new TestException("Invalid " + label + " URL");
        }
        return url;
    }

    private String describeError(Phase phase, IOException e) {
        String name = phase == Phase.DOWNLOAD ? "Download" : "Upload";
        if (e instanceof SocketTimeoutException) return name + " timed out";
        if (e instanceof UnknownHostException) return name + " failed: host not found (no internet?)";
        String msg = e.getMessage() != null ? e.getMessage() : "network error";
        return name + " failed: " + msg;
    }

    private boolean trackConnection(HttpURLConnection conn) {
        synchronized (activeConnections) {
            if (cancelled) {
                conn.disconnect();
                return false;
            }
            activeConnections.add(conn);
            return true;
        }
    }

    private void untrackConnection(HttpURLConnection conn) {
        if (conn == null) return;
        synchronized (activeConnections) {
            activeConnections.remove(conn);
        }
        conn.disconnect();
    }

    private void closeAll() {
        synchronized (activeConnections) {
            for (HttpURLConnection c : activeConnections) c.disconnect();
            activeConnections.clear();
        }
        Socket s = activeSocket;
        if (s != null) closeQuietly(s);
        ExecutorService pool = workerPool;
        if (pool != null) pool.shutdownNow();
    }

    private void checkCancelled() throws TestException {
        if (cancelled) throw new TestException("Test cancelled");
    }

    private void awaitPool(ExecutorService pool, long timeoutSec) throws TestException {
        try {
            if (!pool.awaitTermination(timeoutSec, TimeUnit.SECONDS)) pool.shutdownNow();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TestException("Test interrupted");
        }
    }

    private static byte[] randomBytes(int size) {
        byte[] b = new byte[size];
        new Random().nextBytes(b);
        return b;
    }

    private static double toMbps(long bytes, double seconds) {
        if (seconds <= 0) return 0;
        return (bytes * 8.0) / seconds / 1_000_000.0;
    }

    private static void closeQuietly(Socket s) {
        try {
            s.close();
        } catch (IOException ignored) {
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void joinQuietly(Thread t) {
        try {
            t.join(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Callbacks are posted to the main thread.
    private void postPhaseStarted(final Phase phase) {
        mainHandler.post(() -> listener.onPhaseStarted(phase));
    }

    private void postPingFinished(final double ping, final double jitter, final double loss) {
        mainHandler.post(() -> listener.onPingFinished(ping, jitter, loss));
    }

    private void postSpeedSample(final Phase phase, final double mbps) {
        mainHandler.post(() -> listener.onSpeedSample(phase, mbps));
    }

    private void postPhaseFinished(final Phase phase, final double mbps) {
        mainHandler.post(() -> listener.onPhaseFinished(phase, mbps));
    }

    private void postCompleted(final SpeedTestResult result) {
        mainHandler.post(() -> listener.onCompleted(result));
    }

    private void postError(final String message) {
        mainHandler.post(() -> listener.onError(message));
    }

    private void postCancelled() {
        mainHandler.post(listener::onCancelled);
    }
}
