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

    val CLOUDFLARE = TestServer(
        id = "cloudflare",
        name = "Cloudflare",
        location = "Nearest edge (anycast)",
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

    val all: List<TestServer> = listOf(
        CLOUDFLARE,
        vultr("bom", "Mumbai", "bom-in-ping.vultr.com"),
        vultr("del", "Delhi NCR", "del-in-ping.vultr.com"),
        vultr("blr", "Bangalore", "blr-in-ping.vultr.com"),
        vultr("sgp", "Singapore", "sgp-ping.vultr.com"),
        vultr("hnd", "Tokyo", "hnd-jp-ping.vultr.com"),
        vultr("fra", "Frankfurt", "fra-de-ping.vultr.com"),
        vultr("lon", "London", "lon-gb-ping.vultr.com"),
        vultr("nj", "New Jersey", "nj-us-ping.vultr.com"),
        vultr("syd", "Sydney", "syd-au-ping.vultr.com")
    )

    fun byId(id: String): TestServer = all.firstOrNull { it.id == id } ?: CLOUDFLARE
}
