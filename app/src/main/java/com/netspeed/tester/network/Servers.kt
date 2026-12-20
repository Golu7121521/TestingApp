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

    private fun vultr(id: String, city: String, host: String): TestServer {
        val file = "https://$host/vultr.com.100MB.bin"
        return TestServer("vultr-$id", "Vultr $city", city, file, "HEAD", listOf(file), null)
    }

    /** Plain static file over HTTPS (download + ping only). */
    private fun file(id: String, place: String, operator: String, url: String): TestServer =
        TestServer(id, "$place ($operator)", place, url, "HEAD", listOf(url), null)

    /** Speedtest-mini / Ookla-compatible host: /speedtest/{latency.txt, random*.jpg, upload.php}. */
    private fun ookla(id: String, place: String, operator: String, host: String, port: Int = 8080): TestServer {
        val base = "http://$host:$port/speedtest"
        return TestServer(
            id, "$place ($operator)", place,
            "$base/latency.txt", "GET",
            listOf("$base/random4000x4000.jpg", "$base/random3000x3000.jpg", "$base/random2000x2000.jpg", "$base/random1000x1000.jpg"),
            "$base/upload.php"
        )
    }

    // NOTE: host names below could not be verified from the build environment. Unreachable servers are
    // skipped by "Automatic (fastest)", and a manually chosen server that is down falls back to Automatic.
    val all: List<TestServer> = listOf(
        CLOUDFLARE,
        vultr("bom", "Mumbai", "bom-in-ping.vultr.com"),
        vultr("del", "Delhi NCR", "del-in-ping.vultr.com"),
        vultr("blr", "Bangalore", "blr-in-ping.vultr.com"),
        vultr("sgp", "Singapore", "sgp-ping.vultr.com"),
        ookla("ams-clouvider", "Amsterdam, Netherlands", "Clouvider", "ams.speedtest.clouvider.net"),
        ookla("ams-sharktech", "Amsterdam, Netherlands", "Sharktech", "ams.speedtest.sharktech.net"),
        ookla("argalasti-cosmote", "Argalasti, Magnesia, Greece", "Cosmote", "speedtest.argalasti.cosmote.gr"),
        ookla("atl-clouvider", "Atlanta, United States", "Clouvider", "atl.speedtest.clouvider.net"),
        ookla("beg-sox", "Belgrade, Serbia", "SOX", "speedtest.sox.rs"),
        ookla("chi-sharktech", "Chicago, United States", "Sharktech", "chi.speedtest.sharktech.net"),
        ookla("den-sharktech", "Denver, United States", "Sharktech", "den.speedtest.sharktech.net"),
        file("fsn-hetzner", "Falkenstein, Germany", "Hetzner", "https://fsn1-speed.hetzner.com/100MB.bin"),
        ookla("fra-clouvider", "Frankfurt, Germany", "Clouvider", "fra.speedtest.clouvider.net"),
        ookla("fra-fs", "Frankfurt, Germany", "FS IT-Systeme GmbH", "speedtest.fs-it-systeme.de"),
        ookla("fra-active", "Frankfurt, Germany", "active-servers", "speedtest.active-servers.com"),
        ookla("grr-rackgenius", "Grand Rapids, United States", "RackGenius", "speedtest.rackgenius.com"),
        ookla("las-sharktech", "Las Vegas, United States", "Sharktech", "las.speedtest.sharktech.net"),
        ookla("lon-clouvider", "London, England", "Clouvider", "lon.speedtest.clouvider.net"),
        ookla("lax-clouvider", "Los Angeles, United States (1)", "Clouvider", "la.speedtest.clouvider.net"),
        ookla("nyc-clouvider", "New York, United States (2)", "Clouvider", "nyc.speedtest.clouvider.net"),
        ookla("poz-inea", "Poznan, Poland", "INEA", "speedtest.inea.pl"),
        ookla("prg-cesnet", "Prague, Czech Republic", "CESNET", "speedtest.cesnet.cz"),
        ookla("prg-turris", "Prague, Czech Republic", "Turris", "speedtest.turris.cz"),
        ookla("rom-garr", "Roma, Italy", "GARR", "speedtest.garr.net"),
        ookla("tyo-a573", "Tokyo, Japan", "A573", "speedtest.a573.net")
    )

    fun byId(id: String): TestServer = all.firstOrNull { it.id == id } ?: CLOUDFLARE
    fun labelFor(id: String): String = if (id == AUTO) AUTO_LABEL else byId(id).let { "${it.name}" }
}
