package com.netspeed.tester.network

/** A speed-test endpoint. If [uploadUrl] is null the server is download/ping only and uploads go to Cloudflare. */
data class TestServer(
    val id: String,
    val name: String,
    val location: String,
    val pingUrl: String,
    val pingMethod: String,
    val downloadUrls: List<String>, // tried in order; later entries are smaller fallbacks
    val uploadUrl: String?
)

object Servers {
    const val AUTO = "auto"
    const val AUTO_LABEL = "Automatic (fastest)"
    const val MLAB_ID = "mlab"

    // ---------------------------------------------------------------------------------------------
    // Helpers. Each one builds a TestServer for one kind of endpoint.
    // ---------------------------------------------------------------------------------------------

    /** Static file over HTTPS (download + ping only; uploads go to Cloudflare). */
    private fun vultr(id: String, city: String, host: String): TestServer {
        val file = "https://$host/vultr.com.100MB.bin"
        return TestServer("vultr-$id", "Vultr $city", city, file, "HEAD", listOf(file), null)
    }

    /** Plain static file over HTTPS (download + ping only; uploads go to Cloudflare). */
    private fun file(id: String, place: String, operator: String, url: String): TestServer =
        TestServer(id, "$place ($operator)", place, url, "HEAD", listOf(url), null)

    /** Speedtest-mini / Ookla-compatible host: /speedtest/{latency.txt, random*.jpg, upload.php} on port 8080. */
    private fun ookla(id: String, place: String, operator: String, host: String, port: Int = 8080): TestServer {
        val base = "http://$host:$port/speedtest"
        return TestServer(
            id, "$place ($operator)", place,
            "$base/latency.txt", "GET",
            listOf("$base/random4000x4000.jpg", "$base/random3000x3000.jpg", "$base/random2000x2000.jpg", "$base/random1000x1000.jpg"),
            "$base/upload.php"
        )
    }

    /**
     * LibreSpeed backend: ping = empty.php (GET), download = garbage.php?ckSize=<MB>, upload = empty.php (POST).
     * The backend folder differs per installation (some use "/backend/"), and that could not be verified, so by
     * default upload is NOT used ([upload] = false) and uploads fall back to Cloudflare. Set [upload] = true and
     * [path] (e.g. "/backend") once a server's exact paths are confirmed.
     */
    private fun librespeed(
        id: String, place: String, operator: String, host: String,
        path: String = "", upload: Boolean = false
    ): TestServer {
        val base = "http://$host$path"
        return TestServer(
            id, "$place ($operator)", place,
            "$base/empty.php", "GET",
            listOf("$base/garbage.php?ckSize=100", "$base/garbage.php?ckSize=50", "$base/garbage.php?ckSize=20"),
            if (upload) "$base/empty.php" else null
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Servers
    // ---------------------------------------------------------------------------------------------

    // Cloudflare: HTTPS, download + upload + ping.
    val CLOUDFLARE = TestServer(
        id = "cloudflare",
        name = "Cloudflare",
        location = "Nearest location",
        pingUrl = "https://speed.cloudflare.com/__down?bytes=0",
        pingMethod = "GET",
        downloadUrls = listOf(
            "https://speed.cloudflare.com/__down?bytes=25000000",
            "https://speed.cloudflare.com/__down?bytes=10000000",
            "https://speed.cloudflare.com/__down?bytes=1000000"
        ),
        uploadUrl = "https://speed.cloudflare.com/__up"
    )

    // M-Lab (NDT7 over WebSocket). This is only a placeholder entry: the real nearest machine is looked up
    // from the M-Lab Locate API at test time (see MLab.kt) and the URLs below are never used for the test itself.
    val MLAB = TestServer(
        id = MLAB_ID,
        name = "M-Lab",
        location = "Nearest location",
        pingUrl = "https://locate.measurementlab.net/v2/nearest/ndt/ndt7",
        pingMethod = "GET",
        downloadUrls = listOf("https://locate.measurementlab.net/v2/nearest/ndt/ndt7"),
        uploadUrl = null
    )

    val all: List<TestServer> = listOf(
        CLOUDFLARE,
        MLAB,

        // Vultr: static 100 MB file over HTTPS (download + ping).
        vultr("bom", "Mumbai", "bom-in-ping.vultr.com"),
        vultr("del", "Delhi NCR", "del-in-ping.vultr.com"),
        vultr("blr", "Bangalore", "blr-in-ping.vultr.com"),
        vultr("sgp", "Singapore", "sgp-ping.vultr.com"),

        // Clouvider: Ookla-compatible.
        ookla("ams-clouvider", "Amsterdam, Netherlands", "Clouvider", "ams.speedtest.clouvider.net"),
        ookla("atl-clouvider", "Atlanta, United States", "Clouvider", "atl.speedtest.clouvider.net"),
        ookla("fra-clouvider", "Frankfurt, Germany", "Clouvider", "fra.speedtest.clouvider.net"),
        ookla("lon-clouvider", "London, England", "Clouvider", "lon.speedtest.clouvider.net"),
        ookla("lax-clouvider", "Los Angeles, United States (1)", "Clouvider", "la.speedtest.clouvider.net"),
        ookla("nyc-clouvider", "New York, United States (2)", "Clouvider", "nyc.speedtest.clouvider.net"),

        // Sharktech: Ookla-compatible (host order is speedtest.<city>.sharktech.net).
        ookla("ams-sharktech", "Amsterdam, Netherlands", "Sharktech", "speedtest.ams.sharktech.net"),
        ookla("chi-sharktech", "Chicago, United States", "Sharktech", "speedtest.chi.sharktech.net"),
        ookla("den-sharktech", "Denver, United States", "Sharktech", "speedtest.den.sharktech.net"),
        ookla("las-sharktech", "Las Vegas, United States", "Sharktech", "speedtest.las.sharktech.net"),

        // SOX Belgrade: Ookla-compatible.
        ookla("beg-sox", "Belgrade, Serbia", "SOX", "speedtest1.sox.rs"),

        // GARR Roma: Ookla-compatible.
        ookla("rom-garr", "Roma, Italy", "GARR", "speedtest.garr.it"),

        // FS IT-Systeme Frankfurt: Ookla-compatible.
        ookla("fra-fs", "Frankfurt, Germany", "FS IT-Systeme GmbH", "speedtest.fs-it.systems"),

        // Hetzner Falkenstein: static 100 MB file over HTTPS (download + ping).
        file("fsn-hetzner", "Falkenstein, Germany", "Hetzner", "https://fsn1-speed.hetzner.com/100MB.bin"),

        // LibreSpeed servers (NOT Ookla). Download/ping only until their upload path is verified. UNVERIFIED paths.
        librespeed("poz-inea", "Poznan, Poland", "INEA", "speedtest.inea.pl"),
        librespeed("prg-cesnet", "Prague, Czech Republic", "CESNET", "speedtest.cesnet.cz"),
        librespeed("prg-turris", "Prague, Czech Republic", "Turris", "librespeed.turris.cz"),
        librespeed("tyo-a573", "Tokyo, Japan", "A573", "librespeed.a573.net"),
        // active-servers: "likely LibreSpeed" (UNVERIFIED).
        librespeed("fra-active", "Frankfurt, Germany", "active-servers", "speedtest.active-servers.com")

        // REMOVED (no verifiable working endpoint):
        //  - Argalasti, Greece (Cosmote): speedtest.argalasti.cosmote.gr is not a valid Ookla host.
        //  - Grand Rapids, United States (RackGenius): no public speedtest hostname could be verified.
    )

    fun byId(id: String): TestServer = all.firstOrNull { it.id == id } ?: CLOUDFLARE
    fun labelFor(id: String): String = if (id == AUTO) AUTO_LABEL else byId(id).name
}
