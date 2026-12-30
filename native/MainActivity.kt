package com.stremio.stremio_client

import com.stremio.client.data.model.*
import com.stremio.client.data.network.NetworkModule
import com.stremio.client.data.repository.*
import com.stremio.client.data.scraper.JsScraperEngine
import com.stremio.client.data.torrent.TorrentStreamEngine
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import kotlinx.coroutines.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString

class MainActivity : FlutterActivity() {
    private val scope = MainScope()
    private val scraper by lazy { JsScraperEngine(applicationContext) }
    private val parser by lazy { PluginRepoParser(NetworkModule.stremioApi, StremioRepository(NetworkModule.stremioApi)) }
    private var downloadStatus = ""

    override fun configureFlutterEngine(engine: FlutterEngine) {
        super.configureFlutterEngine(engine)
        MethodChannel(engine.dartExecutor.binaryMessenger, "native").setMethodCallHandler { call, result ->
            scope.launch {
                try {
                    val json = NetworkModule.json
                    result.success(when (call.method) {
                        "start" -> { TorrentStreamEngine.startStreaming(applicationContext, call.argument<String>("magnet")!!, call.argument<Int>("idx")); null }
                        "stop" -> { TorrentStreamEngine.stopStreaming(); null }
                        "status" -> TorrentStreamEngine.playbackState.value.let {
                            mapOf("url" to it.localStreamUrl, "error" to it.errorMessage,
                                "text" to "${it.statusText}\n${it.progressPercent}% • ${it.downloadSpeedKbps} KB/s • ${it.peers} peers")
                        }
                        "download" -> { TorrentStreamEngine.startBackgroundDownload(applicationContext, call.argument<String>("magnet")!!, call.argument<Int>("idx")) { downloadStatus = it }; null }
                        "downloadStatus" -> downloadStatus
                        "import" -> when (val r = parser.importFromUrl(call.argument<String>("url")!!).getOrThrow()) {
                            is AddonImportResult.SingleStremioAddon -> mapOf("addons" to listOf(r.addon.manifestUrl), "repos" to "[]")
                            is AddonImportResult.BulkImport -> mapOf("addons" to r.stremioAddons.map { it.manifestUrl },
                                "repos" to json.encodeToString(ListSerializer(InstalledPluginRepo.serializer()), r.pluginRepos))
                        }
                        "scrape" -> {
                            val repos = json.decodeFromString(ListSerializer(InstalledPluginRepo.serializer()), call.argument<String>("repos")!!)
                            val found = scraper.fetchStreamsFromScrapers(repos.flatMap { it.plugins }.filter { it.isJsScraper && it.enabled },
                                call.argument<Int>("tmdb")!!, call.argument<String>("type")!!, call.argument<Int>("season"), call.argument<Int>("episode"))
                            found.map { mapOf("addon" to it.addonName, "json" to json.encodeToString(StreamItem.serializer(), it.stream)) }
                        }
                        else -> null
                    })
                } catch (e: Exception) {
                    result.error("native", e.message, null)
                }
            }
        }
    }
}
