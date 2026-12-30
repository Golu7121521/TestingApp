package com.cinestream.app

import com.cinestream.app.data.model.AppSettings
import com.cinestream.app.data.model.InstalledCatalogAddon
import com.cinestream.app.data.model.PreferredAudio
import com.cinestream.app.data.model.PreferredQuality
import com.cinestream.app.data.model.StremioCatalogResponse
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.network.NetworkClient
import com.cinestream.app.data.network.PluginRepository
import com.cinestream.app.data.network.StremioCatalogClient
import com.cinestream.app.data.runtime.PluginCallArgs
import com.cinestream.app.data.runtime.QuickJsPluginRuntime
import com.cinestream.app.data.runtime.StreamManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class PluginRuntimeTest {

    @Test
    fun quickJsPolyfillsFetchAndGetStreamsContractWork() = runTest {
        val cryptoJsFile = listOf(
            File("src/main/assets/crypto-js.min.js"),
            File("app/src/main/assets/crypto-js.min.js")
        ).firstOrNull { it.exists() }
        val cryptoJs = cryptoJsFile?.readText().orEmpty()
        assertTrue("crypto-js.min.js should exist in assets", cryptoJs.isNotEmpty())

        // Tiny pure-Java ServerSocket HTTP server to verify fetch(), headers, arrayBuffer(), and redirect: 'manual'
        val serverSocket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            while (!serverSocket.isClosed) {
                val sock = runCatching { serverSocket.accept() }.getOrNull() ?: break
                runCatching {
                    sock.use { s ->
                        val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                        val requestLine = reader.readLine() ?: return@use
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        val out = s.getOutputStream()
                        when {
                            requestLine.startsWith("GET /api/info") -> {
                                val body = """{"ok":true,"streamPath":"/video.mp4"}""".toByteArray()
                                val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nX-Custom-Header: CineVerify\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                                out.write(hdr.toByteArray())
                                out.write(body)
                            }
                            requestLine.startsWith("GET /redir") -> {
                                val hdr = "HTTP/1.1 302 Found\r\nLocation: https://cdn.example.com/final.mp4\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                                out.write(hdr.toByteArray())
                            }
                            requestLine.startsWith("GET /bytes") -> {
                                val bin = byteArrayOf(0x6D, 0x76, 0x6D, 0x31) // "mvm1"
                                val hdr = "HTTP/1.1 206 Partial Content\r\nContent-Type: application/octet-stream\r\nContent-Length: ${bin.size}\r\nConnection: close\r\n\r\n"
                                out.write(hdr.toByteArray())
                                out.write(bin)
                            }
                            else -> {
                                out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                            }
                        }
                        out.flush()
                    }
                }
            }
        }

        try {
            val baseUrl = "http://127.0.0.1:${serverSocket.localPort}"
            val logs = mutableListOf<String>()
            val runtime = QuickJsPluginRuntime(
                cryptoJsProvider = { cryptoJs },
                logger = { logs.add(it) }
            )

            val script = """
                async function getStreams(tmdbId, mediaType, season, episode) {
                    var callArgs = (typeof globalThis !== 'undefined' && globalThis.__CALL_ARGS__) || {};
                    var encoded = btoa('hello:' + tmdbId);
                    var decoded = atob(encoded);
                    var bytes = new TextEncoder().encode(decoded);
                    var roundTrip = new TextDecoder('utf-8').decode(bytes);
                    var parsedUrl = new URL('/watch?v=42', 'https://cdn.example.com');
                    var md5 = CryptoJS.MD5(roundTrip).toString();

                    var infoRes = await fetch('$baseUrl/api/info');
                    var infoJson = await infoRes.json();
                    var hdr = infoRes.headers.get('X-Custom-Header');

                    var redirRes = await fetch('$baseUrl/redir', { redirect: 'manual' });
                    var loc = redirRes.headers.get('location');

                    var byteRes = await fetch('$baseUrl/bytes');
                    var ab = await byteRes.arrayBuffer();
                    var u8 = new Uint8Array(ab);
                    var magicOk = u8.length === 4 && u8[0] === 109 && u8[3] === 49;

                    var t1 = setTimeout(function() {}, 10000);
                    clearTimeout(t1);
                    var timerRan = await new Promise(function(resolve) {
                        setTimeout(function() { resolve(true); }, 15);
                    });

                    if (!timerRan || !infoJson.ok || hdr !== 'CineVerify' || !magicOk || callArgs.title !== 'Fight Club') {
                        return [];
                    }

                    return [{
                        name: 'TestProvider | Main (' + md5.slice(0, 6) + ')',
                        title: callArgs.title + ' (' + callArgs.year + ') [ENG] [1080p]',
                        url: loc || (parsedUrl.href + '&m=' + mediaType),
                        quality: '1080p',
                        type: 'mp4',
                        provider: 'testprov',
                        language: 'eng',
                        headers: { 'Referer': 'https://cdn.example.com/' },
                        subtitles: [{ url: 'https://cdn.example.com/en.vtt', lang: 'en', name: 'English' }]
                    }];
                }
                if (typeof module !== 'undefined' && module.exports) {
                    module.exports = { getStreams: getStreams };
                }
            """.trimIndent()

            val result = runtime.executeProvider(
                providerId = "testprov",
                providerName = "TestProvider",
                scriptCode = script,
                args = PluginCallArgs(
                    tmdbId = "550",
                    mediaType = "movie",
                    title = "Fight Club",
                    year = "1999",
                    imdbId = "tt0137523"
                )
            )

            assertEquals(null, result.error)
            assertEquals(1, result.streams.size)
            val s = result.streams.first()
            assertEquals("https://cdn.example.com/final.mp4", s.url)
            assertEquals("1080p", s.normalizedQuality)
            assertEquals("https://cdn.example.com/", s.headers["Referer"])
            assertEquals(1, s.subtitles.size)
            assertEquals("English", s.subtitles.first().displayLang)
        } finally {
            serverSocket.close()
            serverThread.interrupt()
        }
    }

    @Test
    fun stremioUrlNormalizationAndCatalogDecodingWork() {
        val client = StremioCatalogClient()
        assertEquals(
            "https://v3-cinemeta.strem.io/manifest.json",
            client.normalizeManifestUrl("stremio://v3-cinemeta.strem.io/manifest.json")
        )
        assertEquals(
            "https://example.org/addon/manifest.json",
            client.normalizeManifestUrl("example.org/addon/")
        )

        val addon = InstalledCatalogAddon(
            manifestUrl = "https://v3-cinemeta.strem.io/manifest.json",
            id = "com.linvo.cinemeta",
            name = "Cinemeta",
            version = "3.0.14"
        )
        assertEquals("https://v3-cinemeta.strem.io", addon.baseUrl)

        val sampleJson = """
            {"metas":[{"id":"tt0137523","moviedb_id":550,"type":"movie","name":"Fight Club","year":"1999","imdbRating":"8.8"}]}
        """.trimIndent()
        val decoded = NetworkClient.json.decodeFromString<StremioCatalogResponse>(sampleJson)
        assertEquals(1, decoded.metas.size)
        assertEquals(550, decoded.metas.first().moviedbId)
        assertEquals("tt0137523", decoded.metas.first().effectiveImdbId)
    }

    @Test
    fun streamScorerRespectsQualityAudioAndEpisodeTokens() {
        val tmpDir = File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        val manager = StreamManager(
            pluginRepository = PluginRepository(tmpDir),
            catalogClient = StremioCatalogClient(),
            runtime = QuickJsPluginRuntime()
        )
        val settings = AppSettings(
            preferredQuality = PreferredQuality.FHD_1080,
            preferredAudio = PreferredAudio.HINDI
        )

        val s4kEng = StreamSource(
            name = "Provider A | 4K",
            title = "Show S01E02 [ENG] [2160p]",
            url = "https://cdn.test/a.mp4",
            quality = "4K 2160p",
            language = "eng"
        )
        val s1080Hin = StreamSource(
            name = "Provider B | 1080p",
            title = "Show S01E02 [HIN] [1080p]",
            url = "https://cdn.test/b.m3u8",
            quality = "1080p",
            type = "m3u8",
            language = "hin"
        )
        val sWrongEp = StreamSource(
            name = "Provider C | 1080p",
            title = "Show S01E05 [ENG] [1080p]",
            url = "https://cdn.test/c.mp4",
            quality = "1080p",
            language = "eng"
        )

        val score1080Hin = manager.scoreStream(s1080Hin, isMovie = false, season = 1, episode = 2, settings = settings)
        val score4kEng = manager.scoreStream(s4kEng, isMovie = false, season = 1, episode = 2, settings = settings)
        val scoreWrong = manager.scoreStream(sWrongEp, isMovie = false, season = 1, episode = 2, settings = settings)

        assertTrue(score1080Hin > score4kEng)
        assertTrue(score4kEng > scoreWrong)
        assertFalse(s1080Hin.isDash)
        assertTrue(s1080Hin.isHls)
    }

    @Test
    fun liveIntegrationWithCinemetaAndCommunityPlugins() = runTest {
        if (System.getProperty("runLivePluginTest") != "true") return@runTest

        val catalogClient = StremioCatalogClient()
        val addon = catalogClient.fetchAddonManifest("https://v3-cinemeta.strem.io/manifest.json", true)
        assertTrue(addon.catalogs.isNotEmpty())

        val detail = catalogClient.fetchMeta(addon, "movie", "tt0137523")!!
        val tmdbId = catalogClient.resolveTmdbId(detail)
        assertEquals("550", tmdbId)

        val tmpDir = File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        val pluginRepo = PluginRepository(tmpDir)
        val manifest = pluginRepo.fetchProviderManifest(
            "https://raw.githubusercontent.com/TheARCreactorGUY/Plugins/main/manifest.json",
            true
        )
        assertTrue(manifest.scrapers.size >= 10)

        val cryptoJsFile = listOf(
            File("src/main/assets/crypto-js.min.js"),
            File("app/src/main/assets/crypto-js.min.js")
        ).first { it.exists() }
        val runtime = QuickJsPluginRuntime(
            cryptoJsProvider = { cryptoJsFile.readText() },
            logger = { println(it) }
        )

        val testIds = listOf("movy", "bingr", "freekz")
        var totalStreams = 0
        for (pid in testIds) {
            val scraper = manifest.scrapers.firstOrNull { it.id == pid } ?: continue
            val script = pluginRepo.getPluginScript(manifest, scraper, forceRefresh = true)
            val res = runtime.executeProvider(
                providerId = scraper.id,
                providerName = scraper.name,
                scriptCode = script,
                args = PluginCallArgs(
                    tmdbId = tmdbId,
                    mediaType = "movie",
                    title = detail.name,
                    year = detail.firstYear,
                    imdbId = detail.effectiveImdbId
                )
            )
            println("LIVE [$pid] streams=${res.streams.size} err=${res.error} ms=${res.elapsedMs}")
            totalStreams += res.streams.size
        }
        assertTrue("Expected at least 1 real stream from live providers", totalStreams > 0)
    }
}
