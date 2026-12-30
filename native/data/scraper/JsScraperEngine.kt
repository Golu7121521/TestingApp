package com.stremio.client.data.scraper

import android.annotation.SuppressLint
import android.content.Context
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.stremio.client.data.model.RepoPluginItem
import com.stremio.client.data.model.StreamBehaviorHints
import com.stremio.client.data.model.StreamItem
import com.stremio.client.data.model.StreamProxyHeaders
import com.stremio.client.data.model.StreamSource
import com.stremio.client.data.network.NetworkModule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class JsScraperEngine(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = NetworkModule.json
    private val scriptCache = ConcurrentHashMap<String, String>()
    private val pendingExecutions = ConcurrentHashMap<String, CompletableDeferred<String>>()

    @Volatile
    private var webView: WebView? = null

    @Volatile
    private var initialized = false

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun ensureWebView(): WebView = withContext(Dispatchers.Main) {
        val existing = webView
        if (existing != null && initialized) return@withContext existing

        val wv = WebView(appContext).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            addJavascriptInterface(JsBridge(), "AndroidBridge")
        }

        val ready = CompletableDeferred<Unit>()
        val bootstrapHtml = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"></head>
            <body>
            <script>
            (function() {
                const pendingFetches = {};

                window.__onNativeFetch = function(reqId, b64Payload) {
                    const cb = pendingFetches[reqId];
                    if (!cb) return;
                    delete pendingFetches[reqId];
                    try {
                        const raw = atob(b64Payload);
                        const bytes = new Uint8Array(raw.length);
                        for (let i = 0; i < raw.length; i++) bytes[i] = raw.charCodeAt(i);
                        const decoded = new TextDecoder('utf-8').decode(bytes);
                        const data = JSON.parse(decoded);
                        if (data.error) {
                            cb.reject(new Error(data.error));
                            return;
                        }
                        const hdrs = data.headers || {};
                        const response = {
                            ok: data.status >= 200 && data.status < 300,
                            status: data.status,
                            statusText: data.statusText || '',
                            url: data.url || '',
                            headers: {
                                get: function(name) {
                                    const lower = String(name).toLowerCase();
                                    for (const k in hdrs) {
                                        if (k.toLowerCase() === lower) return hdrs[k];
                                    }
                                    return null;
                                },
                                has: function(name) { return this.get(name) !== null; },
                                forEach: function(fn) {
                                    for (const k in hdrs) fn(hdrs[k], k);
                                }
                            },
                            text: async function() { return data.body || ''; },
                            json: async function() { return JSON.parse(data.body || '{}'); },
                            arrayBuffer: async function() {
                                const enc = new TextEncoder();
                                return enc.encode(data.body || '').buffer;
                            }
                        };
                        cb.resolve(response);
                    } catch (err) {
                        cb.reject(err);
                    }
                };

                window.fetch = function(input, init) {
                    return new Promise(function(resolve, reject) {
                        const reqId = 'f_' + Math.random().toString(36).slice(2) + '_' + Date.now();
                        pendingFetches[reqId] = { resolve: resolve, reject: reject };
                        const url = typeof input === 'string' ? input : (input && input.url ? input.url : String(input));
                        const method = (init && init.method) ? init.method : 'GET';
                        const headersObj = {};
                        if (init && init.headers) {
                            if (typeof init.headers.forEach === 'function') {
                                init.headers.forEach(function(v, k) { headersObj[k] = String(v); });
                            } else if (Array.isArray(init.headers)) {
                                init.headers.forEach(function(pair) { headersObj[pair[0]] = String(pair[1]); });
                            } else {
                                for (const k in init.headers) headersObj[k] = String(init.headers[k]);
                            }
                        }
                        const body = (init && init.body != null) ? String(init.body) : '';
                        AndroidBridge.nativeFetch(reqId, url, method, JSON.stringify(headersObj), body);
                    });
                };

                window.__runScraper = async function(execId, b64Code, tmdbId, mediaType, season, episode) {
                    try {
                        const raw = atob(b64Code);
                        const bytes = new Uint8Array(raw.length);
                        for (let i = 0; i < raw.length; i++) bytes[i] = raw.charCodeAt(i);
                        const code = new TextDecoder('utf-8').decode(bytes);

                        const module = { exports: {} };
                        const exports = module.exports;
                        const fn = new Function('module', 'exports', 'fetch', 'console', code + '\n; return module.exports;');
                        const exported = fn(module, exports, window.fetch, console) || module.exports;

                        let getStreamsFn = null;
                        if (typeof exported === 'function') {
                            getStreamsFn = exported;
                        } else if (exported && typeof exported.getStreams === 'function') {
                            getStreamsFn = exported.getStreams;
                        } else if (exported && exported.default && typeof exported.default.getStreams === 'function') {
                            getStreamsFn = exported.default.getStreams;
                        } else if (typeof window.getStreams === 'function') {
                            getStreamsFn = window.getStreams;
                        }

                        if (!getStreamsFn) {
                            AndroidBridge.resolveExecution(execId, '[]');
                            return;
                        }

                        const sArg = season > 0 ? season : undefined;
                        const eArg = episode > 0 ? episode : undefined;
                        const result = await getStreamsFn(String(tmdbId), String(mediaType), sArg, eArg);
                        AndroidBridge.resolveExecution(execId, JSON.stringify(result || []));
                    } catch (err) {
                        AndroidBridge.rejectExecution(execId, String(err && err.message ? err.message : err));
                    }
                };
            })();
            </script>
            </body>
            </html>
        """.trimIndent()

        wv.loadDataWithBaseURL("https://localhost/", bootstrapHtml, "text/html", "UTF-8", null)
        webView = wv
        initialized = true
        ready.complete(Unit)
        ready.await()
        wv
    }

    private inner class JsBridge {
        @JavascriptInterface
        fun nativeFetch(reqId: String, url: String, method: String, headersJson: String, body: String) {
            scope.launch {
                val payloadJson = try {
                    val reqBuilder = Request.Builder().url(url)
                    val parsedHeaders = runCatching {
                        json.parseToJsonElement(headersJson) as? JsonObject
                    }.getOrNull()

                    parsedHeaders?.forEach { (k, v) ->
                        val value = (v as? JsonPrimitive)?.contentOrNull
                        if (!value.isNullOrBlank()) {
                            reqBuilder.header(k, value)
                        }
                    }

                    val upperMethod = method.uppercase()
                    if (upperMethod == "POST" || upperMethod == "PUT" || upperMethod == "PATCH") {
                        val contentType = parsedHeaders?.entries
                            ?.firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
                            ?.value?.let { (it as? JsonPrimitive)?.contentOrNull }
                            ?: "application/json; charset=utf-8"
                        reqBuilder.method(upperMethod, body.toRequestBody(contentType.toMediaTypeOrNull()))
                    } else {
                        reqBuilder.method(upperMethod, null)
                    }

                    NetworkModule.okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                        val respBody = resp.body?.string().orEmpty()
                        val respHeaders = buildJsonObject {
                            for (name in resp.headers.names()) {
                                put(name, resp.headers[name].orEmpty())
                            }
                        }
                        buildJsonObject {
                            put("status", resp.code)
                            put("statusText", resp.message)
                            put("url", resp.request.url.toString())
                            put("headers", respHeaders)
                            put("body", respBody)
                        }.toString()
                    }
                } catch (e: Exception) {
                    buildJsonObject {
                        put("error", e.message ?: "Network error")
                    }.toString()
                }

                val b64 = Base64.encodeToString(payloadJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                withContext(Dispatchers.Main) {
                    webView?.evaluateJavascript("window.__onNativeFetch('$reqId', '$b64');", null)
                }
            }
        }

        @JavascriptInterface
        fun resolveExecution(execId: String, jsonResult: String) {
            pendingExecutions.remove(execId)?.complete(jsonResult)
        }

        @JavascriptInterface
        fun rejectExecution(execId: String, errorMsg: String) {
            pendingExecutions.remove(execId)?.complete("[]")
        }
    }

    suspend fun fetchStreamsFromScrapers(
        scrapers: List<RepoPluginItem>,
        tmdbId: Int,
        mediaType: String,
        season: Int? = null,
        episode: Int? = null
    ): List<StreamSource> = coroutineScope {
        val normalizedType = if (mediaType == "series" || mediaType == "tv") "tv" else "movie"
        val eligible = scrapers.filter { plugin ->
            plugin.isJsScraper &&
                plugin.enabled &&
                plugin.url.isNotBlank() &&
                (plugin.tvTypes.isEmpty() || plugin.tvTypes.any {
                    it.equals(normalizedType, ignoreCase = true) ||
                        (normalizedType == "tv" && it.equals("series", ignoreCase = true))
                })
        }

        if (eligible.isEmpty()) return@coroutineScope emptyList()

        ensureWebView()

        eligible.map { plugin ->
            async(Dispatchers.IO) {
                runSingleScraper(plugin, tmdbId, normalizedType, season, episode)
            }
        }.awaitAll().flatten()
    }

    private suspend fun runSingleScraper(
        plugin: RepoPluginItem,
        tmdbId: Int,
        mediaType: String,
        season: Int?,
        episode: Int?
    ): List<StreamSource> {
        val code = scriptCache[plugin.url] ?: run {
            val fetched = runCatching {
                NetworkModule.stremioApi.getRawText(plugin.url).use { it.string() }
            }.getOrNull() ?: return emptyList()
            scriptCache[plugin.url] = fetched
            fetched
        }

        val execId = "exec_${UUID.randomUUID().toString().replace("-", "")}"
        val deferred = CompletableDeferred<String>()
        pendingExecutions[execId] = deferred

        val b64Code = Base64.encodeToString(code.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val sVal = season ?: -1
        val eVal = episode ?: -1

        withContext(Dispatchers.Main) {
            webView?.evaluateJavascript(
                "window.__runScraper('$execId', '$b64Code', $tmdbId, '$mediaType', $sVal, $eVal);",
                null
            )
        }

        val rawJson = withTimeoutOrNull(18_000L) {
            deferred.await()
        } ?: run {
            pendingExecutions.remove(execId)
            return emptyList()
        }

        return parseStreamsJson(plugin.name, rawJson)
    }

    private fun parseStreamsJson(providerName: String, rawJson: String): List<StreamSource> {
        val element = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return emptyList()
        val arr = when (element) {
            is JsonArray -> element
            is JsonObject -> element["streams"] as? JsonArray ?: return emptyList()
            else -> return emptyList()
        }

        return arr.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val url = (obj["url"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val name = (obj["name"] as? JsonPrimitive)?.contentOrNull
                ?: (obj["quality"] as? JsonPrimitive)?.contentOrNull
                ?: providerName
            val title = (obj["title"] as? JsonPrimitive)?.contentOrNull
                ?: (obj["description"] as? JsonPrimitive)?.contentOrNull
                ?: (obj["quality"] as? JsonPrimitive)?.contentOrNull
                ?: url

            val headersMap = mutableMapOf<String, String>()
            (obj["headers"] as? JsonObject)?.forEach { (k, v) ->
                val value = (v as? JsonPrimitive)?.contentOrNull
                if (!value.isNullOrBlank()) headersMap[k] = value
            }

            StreamSource(
                addonName = providerName,
                stream = StreamItem(
                    name = name,
                    title = title,
                    url = url,
                    behaviorHints = if (headersMap.isNotEmpty()) {
                        StreamBehaviorHints(proxyHeaders = StreamProxyHeaders(request = headersMap))
                    } else null
                )
            )
        }
    }
}
