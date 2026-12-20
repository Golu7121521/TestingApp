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

    // Ookla ("speedtest.net") servers and many LibreSpeed servers are NOT plain HTTP file servers, so they
    // cannot be used by this app. Only hosts that serve a public static test file are listed below.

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

        // Hetzner: static 100 MB file over HTTPS (download + ping).
        file("fsn-hetzner", "Falkenstein, Germany", "Hetzner", "https://fsn1-speed.hetzner.com/100MB.bin"),
        file("nbg-hetzner", "Nuremberg, Germany", "Hetzner", "https://nbg1-speed.hetzner.com/100MB.bin"),
        file("hel-hetzner", "Helsinki, Finland", "Hetzner", "https://hel1-speed.hetzner.com/100MB.bin"),
        file("ash-hetzner", "Ashburn, United States", "Hetzner", "https://ash-speed.hetzner.com/100MB.bin"),
        file("hil-hetzner", "Hillsboro, United States", "Hetzner", "https://hil-speed.hetzner.com/100MB.bin"),
        file("sin-hetzner", "Singapore", "Hetzner", "https://sin-speed.hetzner.com/100MB.bin"),

        // Leaseweb: static 100 MB file over HTTPS (download + ping).
        file("ams-leaseweb", "Amsterdam, Netherlands", "Leaseweb", "https://mirror.nl.leaseweb.net/speedtest/100mb.bin"),
        file("fra-leaseweb", "Frankfurt, Germany", "Leaseweb", "https://mirror.de.leaseweb.net/speedtest/100mb.bin"),
        file("wdc-leaseweb", "Washington DC, United States", "Leaseweb", "https://mirror.wdc1.us.leaseweb.net/speedtest/100mb.bin"),
        file("sfo-leaseweb", "San Francisco, United States", "Leaseweb", "https://mirror.sfo12.us.leaseweb.net/speedtest/100mb.bin"),
        file("sin-leaseweb", "Singapore", "Leaseweb", "https://mirror.sin1.sg.leaseweb.net/speedtest/100mb.bin"),

        // Linode (Akamai): static 100 MB file over plain HTTP (download + ping).
        file("bom-linode", "Mumbai, India", "Linode", "http://speedtest.mumbai1.linode.com/100MB-mumbai1.bin"),
        file("lon-linode", "London, England", "Linode", "http://speedtest.london.linode.com/100MB-london.bin"),
        file("fra-linode", "Frankfurt, Germany", "Linode", "http://speedtest.frankfurt.linode.com/100MB-frankfurt.bin"),
        file("atl-linode", "Atlanta, United States", "Linode", "http://speedtest.atlanta.linode.com/100MB-atlanta.bin"),
        file("nwk-linode", "New York (Newark), United States", "Linode", "http://speedtest.newark.linode.com/100MB-newark.bin"),
        file("dal-linode", "Dallas, United States", "Linode", "http://speedtest.dallas.linode.com/100MB-dallas.bin"),
        file("fmt-linode", "Los Angeles area (Fremont), United States", "Linode", "http://speedtest.fremont.linode.com/100MB-fremont.bin"),
        file("tyo-linode", "Tokyo, Japan", "Linode", "http://speedtest.tokyo2.linode.com/100MB-tokyo2.bin"),

        // DigitalOcean: static 100 MB file over plain HTTP (download + ping).
        file("blr-do", "Bangalore, India", "DigitalOcean", "http://speedtest-blr1.digitalocean.com/100mb.test"),
        file("ams-do", "Amsterdam, Netherlands", "DigitalOcean", "http://speedtest-ams3.digitalocean.com/100mb.test"),
        file("lon-do", "London, England", "DigitalOcean", "http://speedtest-lon1.digitalocean.com/100mb.test"),
        file("nyc-do", "New York, United States", "DigitalOcean", "http://speedtest-nyc1.digitalocean.com/100mb.test")

        // REMOVED (cannot work in this app): Clouvider, Sharktech, SOX, GARR, FS IT-Systeme (Ookla protocol, not HTTP),
        // INEA, CESNET, Turris, A573, active-servers (LibreSpeed, paths unverifiable), Cosmote, RackGenius.
    )

    fun byId(id: String): TestServer = all.firstOrNull { it.id == id } ?: CLOUDFLARE
    fun labelFor(id: String): String = if (id == AUTO) AUTO_LABEL else byId(id).name
}
