package com.cinestream.app.data.plugin

import android.content.Context
import android.util.Base64
import com.cinestream.app.data.network.HttpClientProvider
import com.cinestream.app.data.network.StremioClient
import com.cinestream.app.model.ProviderEntry
import com.cinestream.app.model.ProviderManifestConfig
import com.cinestream.app.model.ResolvedStream
import com.cinestream.app.model.SubtitleTrack
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.function
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs

class QuickJsPluginRuntime(private val context: Context) {

    private val scriptCacheDir = File(context.cacheDir, "plugin_scripts").apply { mkdirs() }
    private val cacheTtlMs = 6L * 60L * 60L * 1000L // 6-hour script disk cache
    private val json = HttpClientProvider.json

    private val cryptoJsSource: String by lazy {
        runCatching {
            context.assets.open("crypto-js.min.js").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }

    suspend fun fetchProviderManifest(manifestUrl: String, existing: ProviderManifestConfig? = null): ProviderManifestConfig? =
        withContext(Dispatchers.IO) {
            val trimmed = manifestUrl.trim()
            if (trimmed.endsWith(".js", ignoreCase = true)) {
                val scriptName = trimmed.substringAfterLast("/").removeSuffix(".js").ifBlank { "Custom Script" }
                val entry = ProviderEntry(
                    id = "script_${abs(trimmed.hashCode())}",
                    name = scriptName,
                    filename = trimmed.substringAfterLast("/"),
                    scriptUrl = trimmed,
                    enabled = true,
                    supportedTypes = listOf("movie", "tv"),
                    formats = listOf("HLS", "MP4")
                )
                return@withContext ProviderManifestConfig(
                    id = existing?.id ?: "pack_${abs(trimmed.hashCode())}",
                    name = existing?.name ?: scriptName,
                    manifestUrl = trimmed,
                    enabled = existing?.enabled ?: true,
                    isDefault = existing?.isDefault ?: false,
                    isSingleScript = true,
                    providers = listOf(entry)
                )
            }

            val body = StremioClient.fetchText(trimmed) ?: return@withContext null
            val baseDir = trimmed.substringBeforeLast("/")
            val existingById = existing?.providers?.associateBy { it.id }.orEmpty()

            runCatching {
                val root = json.parseToJsonElement(body)
                val (packName, array) = when (root) {
                    is JsonArray -> (existing?.name ?: "JS Provider Pack") to root
                    is JsonObject -> {
                        val name = root["name"]?.jsonPrimitive?.contentOrNull
                            ?: existing?.name
                            ?: "Community-Providers"
                        val arr = root["scrapers"]?.jsonArray
                            ?: root["providers"]?.jsonArray
                            ?: root["plugins"]?.jsonArray
                            ?: JsonArray(emptyList())
                        name to arr
                    }
                    else -> return@withContext null
                }

                val entries = array.mapNotNull { elem ->
                    val obj = elem as? JsonObject ?: return@mapNotNull null
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull
                        ?: obj["name"]?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: id
                    val filename = obj["filename"]?.jsonPrimitive?.contentOrNull
                        ?: obj["file"]?.jsonPrimitive?.contentOrNull
                        ?: ""
                    val rawUrl = obj["url"]?.jsonPrimitive?.contentOrNull
                        ?: obj["scriptUrl"]?.jsonPrimitive?.contentOrNull
                        ?: if (filename.isNotBlank()) "$baseDir/$filename" else ""
                    if (rawUrl.isBlank()) return@mapNotNull null
                    val resolvedUrl = if (rawUrl.startsWith("http")) rawUrl else "$baseDir/${rawUrl.trimStart('/')}"
                    val types = obj["supportedTypes"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        ?.takeIf { it.isNotEmpty() }
                        ?: listOf("movie", "tv")
                    val formats = obj["formats"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        .orEmpty()
                    val defaultEnabled = obj["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
                    val version = obj["version"]?.jsonPrimitive?.contentOrNull ?: "1.0.0"

                    ProviderEntry(
                        id = id,
                        name = name,
                        filename = filename,
                        scriptUrl = resolvedUrl,
                        enabled = existingById[id]?.enabled ?: defaultEnabled,
                        supportedTypes = types,
                        formats = formats,
                        version = version
                    )
                }

                ProviderManifestConfig(
                    id = existing?.id ?: "pack_${abs(trimmed.hashCode())}",
                    name = packName,
                    manifestUrl = trimmed,
                    enabled = existing?.enabled ?: true,
                    isDefault = existing?.isDefault ?: false,
                    isSingleScript = false,
                    providers = entries
                )
            }.getOrNull()
        }

    suspend fun loadScriptCached(scriptUrl: String): String? = withContext(Dispatchers.IO) {
        val cacheFile = File(scriptCacheDir, sha256Hex(scriptUrl) + ".js")
        val now = System.currentTimeMillis()
        if (cacheFile.exists() && (now - cacheFile.lastModified()) < cacheTtlMs) {
            return@withContext runCatching { cacheFile.readText() }.getOrNull()
        }
        val fresh = StremioClient.fetchText(scriptUrl)
        if (!fresh.isNullOrBlank()) {
            runCatching { cacheFile.writeText(fresh) }
            return@withContext fresh
        }
        if (cacheFile.exists()) {
            return@withContext runCatching { cacheFile.readText() }.getOrNull()
        }
        null
    }

    suspend fun executeProvider(
        provider: ProviderEntry,
        tmdbId: String,
        mediaType: String,
        season: Int?,
        episode: Int?
    ): List<ResolvedStream> = withContext(Dispatchers.IO) {
        val script = loadScriptCached(provider.scriptUrl) ?: return@withContext emptyList()
        val jsType = if (mediaType.equals("series", ignoreCase = true)) "tv" else "movie"

        val resultJson = withTimeoutOrNull(18_000L) {
            runCatching {
                QuickJs.create(Dispatchers.IO).use { qjs ->
                    installNativeBridges(qjs)
                    qjs.evaluate<Any?>(buildPolyfillScript())
                    if (cryptoJsSource.isNotBlank()) {
                        qjs.evaluate<Any?>(cryptoJsSource)
                    }
                    // Wrap script in CommonJS-compatible module scope
                    val wrapped = """
                        var module = { exports: {} };
                        var exports = module.exports;
                        $script
                        if (typeof getStreams === 'function') {
                            globalThis.__getStreams = getStreams;
                        } else if (module.exports && typeof module.exports.getStreams === 'function') {
                            globalThis.__getStreams = module.exports.getStreams;
                        } else if (typeof module.exports === 'function') {
                            globalThis.__getStreams = module.exports;
                        }
                    """.trimIndent()
                    qjs.evaluate<Any?>(wrapped)

                    val sArg = season?.toString() ?: "null"
                    val eArg = episode?.toString() ?: "null"
                    val invokeJs = """
                        (async function() {
                            if (typeof globalThis.__getStreams !== 'function') return "[]";
                            var res = await globalThis.__getStreams(${quoteJs(tmdbId)}, ${quoteJs(jsType)}, $sArg, $eArg);
                            return JSON.stringify(res || []);
                        })()
                    """.trimIndent()
                    qjs.evaluate<String?>(invokeJs)
                }
            }.getOrNull()
        } ?: return@withContext emptyList()

        parseJsStreamArray(provider.name, resultJson)
    }

    private fun installNativeBridges(qjs: QuickJs) {
        qjs.function("__nativeFetch") { args ->
            val url = args.getOrNull(0)?.toString().orEmpty()
            val optionsJson = args.getOrNull(1)?.toString()
            performNativeFetch(url, optionsJson)
        }
        qjs.function("__nativeBase64Encode") { args ->
            val input = args.getOrNull(0)?.toString().orEmpty()
            Base64.encodeToString(input.toByteArray(Charsets.ISO_8859_1), Base64.NO_WRAP)
        }
        qjs.function("__nativeBase64Decode") { args ->
            val input = args.getOrNull(0)?.toString().orEmpty()
            runCatching {
                String(Base64.decode(input, Base64.DEFAULT), Charsets.ISO_8859_1)
            }.getOrDefault("")
        }
        qjs.function("__nativeLog") { _ -> Unit }
    }

    private fun performNativeFetch(url: String, optionsJson: String?): String {
        return runCatching {
            val opts = optionsJson?.takeIf { it.isNotBlank() }?.let {
                json.parseToJsonElement(it).jsonObject
            }
            val method = opts?.get("method")?.jsonPrimitive?.contentOrNull?.uppercase() ?: "GET"
            val redirectMode = opts?.get("redirect")?.jsonPrimitive?.contentOrNull ?: "follow"
            val bodyStr = opts?.get("body")?.jsonPrimitive?.contentOrNull
            val headersObj = opts?.get("headers") as? JsonObject

            val reqBuilder = Request.Builder().url(url)
            var contentType = "text/plain; charset=utf-8"
            headersObj?.forEach { (k, v) ->
                val value = v.jsonPrimitive.contentOrNull ?: return@forEach
                if (k.equals("Content-Type", ignoreCase = true)) contentType = value
                reqBuilder.header(k, value)
            }
            if (method in listOf("POST", "PUT", "PATCH")) {
                reqBuilder.method(method, (bodyStr ?: "").toRequestBody(contentType.toMediaTypeOrNull()))
            } else {
                reqBuilder.method(method, null)
            }

            val httpClient = if (redirectMode.equals("manual", ignoreCase = true)) {
                HttpClientProvider.noRedirectClient
            } else {
                HttpClientProvider.okHttpClient
            }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val respHeaders = buildString {
                    append("{")
                    val names = resp.headers.names().toList()
                    names.forEachIndexed { idx, name ->
                        if (idx > 0) append(",")
                        append(quoteJs(name.lowercase()))
                        append(":")
                        append(quoteJs(resp.headers(name).joinToString(", ")))
                    }
                    append("}")
                }
                """{"status":${resp.code},"ok":${resp.isSuccessful},"url":${quoteJs(resp.request.url.toString())},"headers":$respHeaders,"bodyBase64":${quoteJs(b64)}}"""
            }
        }.getOrElse { err ->
            """{"status":0,"ok":false,"url":${quoteJs(url)},"headers":{},"bodyBase64":"","error":${quoteJs(err.message ?: "Network error")}}"""
        }
    }

    private fun parseJsStreamArray(providerName: String, rawJson: String): List<ResolvedStream> {
        return runCatching {
            val arr = json.parseToJsonElement(rawJson).jsonArray
            arr.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val url = obj["url"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?: obj["streamUrl"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?: return@mapNotNull null
                if (url.isBlank() || StremioClient.isHtmlOrWrapperLink(url)) return@mapNotNull null

                val title = obj["name"]?.jsonPrimitive?.contentOrNull
                    ?: obj["title"]?.jsonPrimitive?.contentOrNull
                    ?: providerName
                val desc = obj["description"]?.jsonPrimitive?.contentOrNull
                    ?: obj["quality"]?.jsonPrimitive?.contentOrNull
                    ?: ""
                val qualityText = listOfNotNull(
                    obj["quality"]?.jsonPrimitive?.contentOrNull,
                    title,
                    desc,
                    url
                ).joinToString(" ")

                val headers = (obj["headers"] as? JsonObject)?.mapNotNull { (k, v) ->
                    v.jsonPrimitive.contentOrNull?.let { k to it }
                }?.toMap().orEmpty()

                val subtitles = (obj["subtitles"] as? JsonArray)?.mapNotNull { subElem ->
                    val subObj = subElem as? JsonObject ?: return@mapNotNull null
                    val subUrl = subObj["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    SubtitleTrack(
                        id = subObj["id"]?.jsonPrimitive?.contentOrNull ?: subUrl,
                        url = subUrl,
                        lang = subObj["lang"]?.jsonPrimitive?.contentOrNull ?: "English",
                        label = subObj["label"]?.jsonPrimitive?.contentOrNull ?: ""
                    )
                }.orEmpty()

                val sizeText = obj["size"]?.jsonPrimitive?.contentOrNull ?: desc
                val sizeBytes = StremioClient.parseSizeBytes(sizeText)

                ResolvedStream(
                    id = "${providerName}_${abs(url.hashCode())}",
                    providerName = providerName,
                    title = title,
                    description = desc,
                    url = url,
                    headers = headers,
                    quality = StremioClient.detectQuality(qualityText),
                    format = StremioClient.detectFormat(url, qualityText, isTorrent = false),
                    sizeBytes = sizeBytes,
                    sizeLabel = sizeBytes?.let { StremioClient.formatBytes(it) },
                    languageTag = StremioClient.detectLanguageTag("$title $desc"),
                    subtitles = subtitles
                )
            }
        }.getOrDefault(emptyList())
    }

    fun getScriptCacheSizeBytes(): Long =
        scriptCacheDir.listFiles()?.sumOf { it.length() } ?: 0L

    fun clearScriptCache() {
        scriptCacheDir.listFiles()?.forEach { it.delete() }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun quoteJs(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
        return "\"$escaped\""
    }

    private fun buildPolyfillScript(): String = """
        globalThis.console = {
            log: function() { __nativeLog(Array.prototype.slice.call(arguments).join(' ')); },
            warn: function() { __nativeLog(Array.prototype.slice.call(arguments).join(' ')); },
            error: function() { __nativeLog(Array.prototype.slice.call(arguments).join(' ')); },
            info: function() { __nativeLog(Array.prototype.slice.call(arguments).join(' ')); }
        };
        globalThis.btoa = function(str) { return __nativeBase64Encode(String(str)); };
        globalThis.atob = function(b64) { return __nativeBase64Decode(String(b64)); };
        globalThis.setTimeout = function(fn, ms) {
            if (typeof fn === 'function') { try { fn(); } catch (e) {} }
            return 1;
        };
        globalThis.clearTimeout = function() {};

        globalThis.TextEncoder = function() {};
        TextEncoder.prototype.encode = function(str) {
            var utf8 = unescape(encodeURIComponent(String(str || '')));
            var arr = new Uint8Array(utf8.length);
            for (var i = 0; i < utf8.length; i++) arr[i] = utf8.charCodeAt(i);
            return arr;
        };
        globalThis.TextDecoder = function() {};
        TextDecoder.prototype.decode = function(buf) {
            var bytes = buf instanceof Uint8Array ? buf : new Uint8Array(buf || []);
            var s = '';
            for (var i = 0; i < bytes.length; i++) s += String.fromCharCode(bytes[i]);
            try { return decodeURIComponent(escape(s)); } catch (e) { return s; }
        };

        globalThis.URLSearchParams = function(init) {
            this._entries = [];
            if (typeof init === 'string') {
                var q = init.replace(/^\?/, '');
                if (q) {
                    q.split('&').forEach(function(pair) {
                        var parts = pair.split('=');
                        this._entries.push([decodeURIComponent(parts[0] || ''), decodeURIComponent(parts[1] || '')]);
                    }, this);
                }
            } else if (init && typeof init === 'object') {
                Object.keys(init).forEach(function(k) { this._entries.push([k, String(init[k])]); }, this);
            }
        };
        URLSearchParams.prototype.get = function(k) {
            for (var i = 0; i < this._entries.length; i++) if (this._entries[i][0] === k) return this._entries[i][1];
            return null;
        };
        URLSearchParams.prototype.set = function(k, v) {
            this.delete(k);
            this._entries.push([String(k), String(v)]);
        };
        URLSearchParams.prototype.append = function(k, v) { this._entries.push([String(k), String(v)]); };
        URLSearchParams.prototype.delete = function(k) {
            this._entries = this._entries.filter(function(e) { return e[0] !== k; });
        };
        URLSearchParams.prototype.toString = function() {
            return this._entries.map(function(e) {
                return encodeURIComponent(e[0]) + '=' + encodeURIComponent(e[1]);
            }).join('&');
        };

        globalThis.URL = function(url, base) {
            var full = String(url);
            if (base && !/^https?:\/\//i.test(full)) {
                var b = String(base).replace(/\/+$/, '');
                full = full.startsWith('/') ? b.replace(/^(https?:\/\/[^\/]+).*$/, '$1') + full : b + '/' + full;
            }
            var m = full.match(/^(https?:)\/\/([^\/?#]+)([^?#]*)(\?[^#]*)?(#.*)?$/i) || [];
            this.href = full;
            this.protocol = m[1] || 'https:';
            this.host = m[2] || '';
            this.hostname = this.host.split(':')[0];
            this.origin = this.protocol + '//' + this.host;
            this.pathname = m[3] || '/';
            this.search = m[4] || '';
            this.hash = m[5] || '';
            this.searchParams = new URLSearchParams(this.search);
        };
        URL.prototype.toString = function() { return this.href; };

        globalThis.fetch = function(url, options) {
            return new Promise(function(resolve) {
                var raw = __nativeFetch(String(url), options ? JSON.stringify(options) : '');
                var parsed = JSON.parse(raw);
                var headerMap = parsed.headers || {};
                var decodedBinary = parsed.bodyBase64 ? atob(parsed.bodyBase64) : '';
                resolve({
                    status: parsed.status,
                    ok: parsed.ok,
                    url: parsed.url,
                    headers: {
                        get: function(k) { return headerMap[String(k).toLowerCase()] || null; },
                        has: function(k) { return Object.prototype.hasOwnProperty.call(headerMap, String(k).toLowerCase()); }
                    },
                    text: function() {
                        try { return Promise.resolve(decodeURIComponent(escape(decodedBinary))); }
                        catch (e) { return Promise.resolve(decodedBinary); }
                    },
                    json: function() {
                        return this.text().then(function(t) { return JSON.parse(t); });
                    },
                    arrayBuffer: function() {
                        var buf = new Uint8Array(decodedBinary.length);
                        for (var i = 0; i < decodedBinary.length; i++) buf[i] = decodedBinary.charCodeAt(i);
                        return Promise.resolve(buf.buffer);
                    }
                });
            });
        };
    """.trimIndent()
}
