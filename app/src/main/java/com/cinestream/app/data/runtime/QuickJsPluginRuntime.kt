package com.cinestream.app.data.runtime

import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.model.SubtitleTrack
import com.cinestream.app.data.network.NetworkClient
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.asyncFunction
import com.dokar.quickjs.binding.define
import com.dokar.quickjs.binding.function
import com.dokar.quickjs.binding.toJsObject
import com.dokar.quickjs.quickJs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

data class PluginCallArgs(
    val tmdbId: String,
    val mediaType: String, // "movie", "tv", "anime"
    val season: Int = 1,
    val episode: Int = 1,
    val title: String = "",
    val year: String = "",
    val releaseDate: String = "",
    val imdbId: String = "",
    val originalLanguage: String = "",
    val totalSeasons: Int? = null
)

data class PluginExecutionResult(
    val providerId: String,
    val providerName: String,
    val streams: List<StreamSource>,
    val error: String? = null,
    val elapsedMs: Long = 0L
)

class QuickJsPluginRuntime(
    private val cryptoJsProvider: () -> String = { "" },
    private val logger: (String) -> Unit = {}
) {
    @Serializable
    private data class FetchOptionsPayload(
        val method: String = "GET",
        val headers: Map<String, String> = emptyMap(),
        val body: String? = null,
        val redirect: String = "follow"
    )

    suspend fun executeProvider(
        providerId: String,
        providerName: String,
        scriptCode: String,
        args: PluginCallArgs,
        timeoutMs: Long = 24_000L
    ): PluginExecutionResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val timers = ConcurrentHashMap<Long, CompletableDeferred<Boolean>>()
        val timerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        try {
            val rawJson = withTimeout(timeoutMs) {
                quickJs(jobDispatcher = Dispatchers.IO) {
                    evaluationTimeoutMillis = timeoutMs

                    define("console") {
                        function("log") { params ->
                            logger("[$providerId] ${params.joinToString(" ")}")
                        }
                        function("info") { params ->
                            logger("[$providerId] ${params.joinToString(" ")}")
                        }
                        function("warn") { params ->
                            logger("[$providerId WARN] ${params.joinToString(" ")}")
                        }
                        function("error") { params ->
                            logger("[$providerId ERR] ${params.joinToString(" ")}")
                        }
                        function("debug") { params ->
                            logger("[$providerId DBG] ${params.joinToString(" ")}")
                        }
                    }

                    function("__nativeAtob") { params ->
                        decodeBase64Binary(params.firstOrNull()?.toString() ?: "")
                    }

                    function("__nativeBtoa") { params ->
                        encodeBase64Binary(params.firstOrNull()?.toString() ?: "")
                    }

                    asyncFunction("__nativeSleep") { params ->
                        val timerId = (params.getOrNull(0) as? Number)?.toLong() ?: -1L
                        val delayMs = ((params.getOrNull(1) as? Number)?.toLong() ?: 0L).coerceIn(0L, 60_000L)
                        val deferred = CompletableDeferred<Boolean>()
                        timers[timerId] = deferred
                        val job = timerScope.launch {
                            delay(delayMs)
                            deferred.complete(true)
                        }
                        try {
                            deferred.await()
                        } finally {
                            job.cancel()
                            timers.remove(timerId)
                        }
                    }

                    function("__nativeCancelSleep") { params ->
                        val timerId = (params.getOrNull(0) as? Number)?.toLong() ?: -1L
                        timers.remove(timerId)?.complete(false)
                        Unit
                    }

                    function("__nativeCancelAllSleeps") {
                        val snapshot = timers.keys.toList()
                        for (id in snapshot) {
                            timers.remove(id)?.complete(false)
                        }
                        Unit
                    }

                    asyncFunction("__nativeFetch") { params ->
                        val url = params.getOrNull(0)?.toString() ?: ""
                        val optJson = params.getOrNull(1)?.toString() ?: "{}"
                        performNativeFetch(url, optJson).toJsObject()
                    }

                    // 1. Evaluate JS runtime polyfills (fetch, atob/btoa, TextEncoder/Decoder, URL, setTimeout)
                    evaluate<Any?>(JS_POLYFILL_BOOTSTRAP, filename = "bootstrap.js")

                    // 2. Load CryptoJS if available (UMD attaches to module.exports when exports exists)
                    val cryptoScript = runCatching { cryptoJsProvider() }.getOrDefault("")
                    if (cryptoScript.isNotBlank()) {
                        evaluate<Any?>(cryptoScript, filename = "crypto-js.min.js")
                        evaluate<Any?>(
                            """
                            if (typeof globalThis.CryptoJS === 'undefined' && typeof module !== 'undefined' && module.exports && module.exports.MD5) {
                                globalThis.CryptoJS = module.exports;
                            }
                            globalThis.module = { exports: {} };
                            globalThis.exports = globalThis.module.exports;
                            """.trimIndent(),
                            filename = "cryptojs_bind.js"
                        )
                    }

                    // 3. Inject __CALL_ARGS__ contract
                    val callArgsJson = buildCallArgsJson(args)
                    evaluate<Any?>(
                        "globalThis.__CALL_ARGS__ = $callArgsJson;",
                        filename = "call_args.js"
                    )

                    // 4. Evaluate the provider script
                    evaluate<Any?>(scriptCode, filename = "$providerId.js")

                    // 5. Invoke getStreams(tmdbId, mediaType, season, episode)
                    val tmdbLiteral = NetworkClient.json.encodeToString(args.tmdbId)
                    val typeLiteral = NetworkClient.json.encodeToString(args.mediaType)
                    val invokeJs = """
                        await (async function() {
                            try {
                                var fn = (typeof getStreams === 'function') ? getStreams
                                    : (typeof module !== 'undefined' && module.exports && typeof module.exports.getStreams === 'function') ? module.exports.getStreams
                                    : (typeof globalThis !== 'undefined' && typeof globalThis.getStreams === 'function') ? globalThis.getStreams
                                    : null;
                                if (!fn) {
                                    return JSON.stringify({ error: 'getStreams is not exported', streams: [] });
                                }
                                var result = await fn($tmdbLiteral, $typeLiteral, ${args.season}, ${args.episode});
                                return JSON.stringify({
                                    error: null,
                                    streams: Array.isArray(result) ? result : []
                                });
                            } catch (e) {
                                return JSON.stringify({
                                    error: String(e && e.message ? e.message : e),
                                    streams: []
                                });
                            } finally {
                                if (typeof __clearAllTimers === 'function') {
                                    __clearAllTimers();
                                }
                            }
                        })();
                    """.trimIndent()

                    evaluate<String>(invokeJs, filename = "invoke_$providerId.js")
                }
            }

            val parsedStreams = parsePluginOutput(rawJson, providerId, providerName)
            PluginExecutionResult(
                providerId = providerId,
                providerName = providerName,
                streams = parsedStreams.first,
                error = parsedStreams.second,
                elapsedMs = System.currentTimeMillis() - startMs
            )
        } catch (t: Throwable) {
            PluginExecutionResult(
                providerId = providerId,
                providerName = providerName,
                streams = emptyList(),
                error = t.message ?: t::class.simpleName ?: "Execution error",
                elapsedMs = System.currentTimeMillis() - startMs
            )
        } finally {
            timers.values.forEach { it.complete(false) }
            timers.clear()
            timerScope.cancel()
        }
    }

    private fun performNativeFetch(url: String, optionsJson: String): Map<String, Any?> {
        val opts = runCatching {
            NetworkClient.json.decodeFromString<FetchOptionsPayload>(optionsJson)
        }.getOrElse { FetchOptionsPayload() }

        val method = opts.method.uppercase().ifBlank { "GET" }
        val headersBuilder = Headers.Builder()
        var hasUserAgent = false
        var contentTypeStr: String? = null
        for ((k, v) in opts.headers) {
            if (k.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
            if (k.equals("Content-Type", ignoreCase = true)) contentTypeStr = v
            runCatching { headersBuilder.add(k, v) }
        }
        if (!hasUserAgent) {
            headersBuilder.add("User-Agent", NetworkClient.CHROME_USER_AGENT)
        }

        val reqBody = when (method) {
            "GET", "HEAD" -> null
            else -> (opts.body ?: "").toRequestBody((contentTypeStr ?: "text/plain; charset=utf-8").toMediaTypeOrNull())
        }

        val client = if (opts.redirect.equals("manual", ignoreCase = true)) {
            NetworkClient.noRedirectOkHttpClient
        } else {
            NetworkClient.okHttpClient
        }

        return try {
            val request = Request.Builder()
                .url(url)
                .headers(headersBuilder.build())
                .method(method, reqBody)
                .build()

            client.newCall(request).execute().use { resp ->
                val respHeaders = mutableMapOf<String, String>()
                for (i in 0 until resp.headers.size) {
                    val name = resp.headers.name(i).lowercase()
                    val value = resp.headers.value(i)
                    respHeaders[name] = if (respHeaders.containsKey(name)) {
                        "${respHeaders[name]}, $value"
                    } else {
                        value
                    }
                }

                // Cap buffered body to 6 MB to prevent OOM if a plugin fetches a media stream without Range
                val bytes = resp.body?.byteStream()?.use { input ->
                    val maxBytes = 6 * 1024 * 1024
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var total = 0
                    while (total < maxBytes) {
                        val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        total += read
                    }
                    out.toByteArray()
                } ?: ByteArray(0)

                mapOf(
                    "status" to resp.code,
                    "ok" to resp.isSuccessful,
                    "url" to resp.request.url.toString(),
                    "redirected" to (resp.priorResponse != null),
                    "headers" to respHeaders.toJsObject(),
                    "bodyBytes" to bytes,
                    "fetchError" to null
                )
            }
        } catch (e: Throwable) {
            mapOf(
                "status" to 0,
                "ok" to false,
                "url" to url,
                "redirected" to false,
                "headers" to emptyMap<String, String>().toJsObject(),
                "bodyBytes" to ByteArray(0),
                "fetchError" to (e.message ?: "Network error")
            )
        }
    }

    private fun buildCallArgsJson(args: PluginCallArgs): String {
        val map = buildMap<String, JsonElement> {
            put("tmdbId", JsonPrimitive(args.tmdbId))
            put("mediaType", JsonPrimitive(args.mediaType))
            put("season", JsonPrimitive(args.season))
            put("episode", JsonPrimitive(args.episode))
            if (args.title.isNotBlank()) {
                put("title", JsonPrimitive(args.title))
                put("name", JsonPrimitive(args.title))
            }
            if (args.year.isNotBlank()) put("year", JsonPrimitive(args.year))
            if (args.releaseDate.isNotBlank()) put("releaseDate", JsonPrimitive(args.releaseDate))
            if (args.imdbId.isNotBlank()) {
                put("imdbId", JsonPrimitive(args.imdbId))
                put("imdb_id", JsonPrimitive(args.imdbId))
            }
            if (args.originalLanguage.isNotBlank()) {
                put("originalLanguage", JsonPrimitive(args.originalLanguage))
                put("original_language", JsonPrimitive(args.originalLanguage))
            }
            args.totalSeasons?.let {
                put("totalSeasons", JsonPrimitive(it))
                put("number_of_seasons", JsonPrimitive(it))
            }
        }
        return JsonObject(map).toString()
    }

    private fun parsePluginOutput(
        rawJson: String,
        providerId: String,
        providerName: String
    ): Pair<List<StreamSource>, String?> {
        val root = runCatching { NetworkClient.json.parseToJsonElement(rawJson).jsonObject }
            .getOrNull() ?: return emptyList<StreamSource>() to "Invalid plugin JSON output"

        val err = root["error"]?.let { if (it is JsonPrimitive) it.contentOrNull else null }
        val arr = root["streams"]?.let { if (it is JsonArray) it else null } ?: JsonArray(emptyList())

        val streams = arr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val url = obj["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (!url.startsWith("http://") && !url.startsWith("https://")) return@mapNotNull null

            val name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val quality = obj["quality"]?.jsonPrimitive?.contentOrNull ?: "Auto"
            val type = obj["type"]?.jsonPrimitive?.contentOrNull
                ?: if (".m3u8" in url.lowercase()) "m3u8" else "mp4"
            val provider = obj["provider"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: providerId
            val language = obj["language"]?.jsonPrimitive?.contentOrNull.orEmpty()

            val headersMap = (obj["headers"] as? JsonObject)?.entries?.mapNotNull { (k, v) ->
                val vStr = (v as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                k to vStr
            }?.toMap() ?: emptyMap()

            val subtitlesList = (obj["subtitles"] as? JsonArray)?.mapNotNull { subElem ->
                val subObj = subElem as? JsonObject ?: return@mapNotNull null
                val subUrl = subObj["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (subUrl.isBlank()) return@mapNotNull null
                val lang = subObj["lang"]?.jsonPrimitive?.contentOrNull
                    ?: subObj["language"]?.jsonPrimitive?.contentOrNull
                    ?: "en"
                val label = subObj["label"]?.jsonPrimitive?.contentOrNull
                    ?: subObj["name"]?.jsonPrimitive?.contentOrNull
                    ?: lang
                SubtitleTrack(url = subUrl, lang = lang, label = label)
            } ?: emptyList()

            StreamSource(
                name = name.ifBlank { "$providerName ($quality)" },
                title = title.ifBlank { name },
                url = url,
                quality = quality,
                type = type,
                provider = provider,
                providerName = providerName,
                language = language,
                headers = headersMap,
                subtitles = subtitlesList
            )
        }

        return streams to err
    }

    private fun decodeBase64Binary(input: String): String {
        val cleaned = input
            .replace("\\s".toRegex(), "")
            .replace('-', '+')
            .replace('_', '/')
        if (cleaned.isEmpty()) return ""
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return runCatching {
            val bytes = Base64.getDecoder().decode(padded)
            val chars = CharArray(bytes.size) { i -> (bytes[i].toInt() and 0xFF).toChar() }
            String(chars)
        }.getOrDefault("")
    }

    private fun encodeBase64Binary(input: String): String {
        if (input.isEmpty()) return ""
        val bytes = ByteArray(input.length) { i -> (input[i].code and 0xFF).toByte() }
        return Base64.getEncoder().encodeToString(bytes)
    }

    companion object {
        private val JS_POLYFILL_BOOTSTRAP = """
            (function(g) {
                g.global = g;
                g.window = g;
                g.self = g;
                if (typeof g.module === 'undefined') g.module = { exports: {} };
                if (typeof g.exports === 'undefined') g.exports = g.module.exports;

                g.atob = function(str) { return __nativeAtob(String(str || '')); };
                g.btoa = function(str) { return __nativeBtoa(String(str || '')); };

                var __timerSeq = 1;
                var __timers = new Map();
                g.setTimeout = function(fn, ms) {
                    var id = __timerSeq++;
                    var delayMs = Math.max(0, Number(ms) || 0);
                    var args = Array.prototype.slice.call(arguments, 2);
                    var entry = { cancelled: false };
                    __timers.set(id, entry);
                    __nativeSleep(id, delayMs).then(function(shouldRun) {
                        var cur = __timers.get(id);
                        if (cur && !cur.cancelled && shouldRun) {
                            __timers.delete(id);
                            try {
                                if (typeof fn === 'function') fn.apply(g, args);
                            } catch (e) {
                                console.error('Timer callback failed:', e && e.message ? e.message : e);
                            }
                        }
                    });
                    return id;
                };
                g.clearTimeout = function(id) {
                    var entry = __timers.get(id);
                    if (entry) {
                        entry.cancelled = true;
                        __timers.delete(id);
                    }
                    __nativeCancelSleep(Number(id) || -1);
                };
                g.__clearAllTimers = function() {
                    __timers.forEach(function(v) { v.cancelled = true; });
                    __timers.clear();
                    __nativeCancelAllSleeps();
                };

                function TextEncoder() {}
                TextEncoder.prototype.encode = function(str) {
                    str = String(str == null ? '' : str);
                    var utf8 = [];
                    for (var i = 0; i < str.length; i++) {
                        var charcode = str.charCodeAt(i);
                        if (charcode < 0x80) utf8.push(charcode);
                        else if (charcode < 0x800) {
                            utf8.push(0xc0 | (charcode >> 6), 0x80 | (charcode & 0x3f));
                        } else if (charcode < 0xd800 || charcode >= 0xe000) {
                            utf8.push(0xe0 | (charcode >> 12), 0x80 | ((charcode >> 6) & 0x3f), 0x80 | (charcode & 0x3f));
                        } else {
                            i++;
                            charcode = 0x10000 + (((charcode & 0x3ff) << 10) | (str.charCodeAt(i) & 0x3ff));
                            utf8.push(
                                0xf0 | (charcode >> 18),
                                0x80 | ((charcode >> 12) & 0x3f),
                                0x80 | ((charcode >> 6) & 0x3f),
                                0x80 | (charcode & 0x3f)
                            );
                        }
                    }
                    return new Uint8Array(utf8);
                };
                g.TextEncoder = TextEncoder;

                function TextDecoder(encoding) {
                    this.encoding = String(encoding || 'utf-8').toLowerCase();
                }
                TextDecoder.prototype.decode = function(input) {
                    if (!input) return '';
                    var bytes;
                    if (input instanceof Uint8Array) bytes = input;
                    else if (input instanceof ArrayBuffer) bytes = new Uint8Array(input);
                    else if (ArrayBuffer.isView(input)) bytes = new Uint8Array(input.buffer, input.byteOffset, input.byteLength);
                    else bytes = new Uint8Array(input);

                    if (this.encoding === 'latin1' || this.encoding === 'iso-8859-1') {
                        var s = '';
                        for (var k = 0; k < bytes.length; k++) s += String.fromCharCode(bytes[k]);
                        return s;
                    }

                    var out = '';
                    var i = 0;
                    while (i < bytes.length) {
                        var c = bytes[i++];
                        if (c < 0x80) {
                            out += String.fromCharCode(c);
                        } else if (c >= 0xc0 && c < 0xe0 && i < bytes.length) {
                            var c2 = bytes[i++];
                            out += String.fromCharCode(((c & 0x1f) << 6) | (c2 & 0x3f));
                        } else if (c >= 0xe0 && c < 0xf0 && i + 1 < bytes.length) {
                            var c2b = bytes[i++], c3b = bytes[i++];
                            out += String.fromCharCode(((c & 0x0f) << 12) | ((c2b & 0x3f) << 6) | (c3b & 0x3f));
                        } else if (c >= 0xf0 && i + 2 < bytes.length) {
                            var c2c = bytes[i++], c3c = bytes[i++], c4c = bytes[i++];
                            var cp = ((c & 0x07) << 18) | ((c2c & 0x3f) << 12) | ((c3c & 0x3f) << 6) | (c4c & 0x3f);
                            cp -= 0x10000;
                            out += String.fromCharCode(0xd800 + (cp >> 10), 0xdc00 + (cp & 0x3ff));
                        } else {
                            out += '\uFFFD';
                        }
                    }
                    return out;
                };
                g.TextDecoder = TextDecoder;

                function URLSearchParams(init) {
                    this._pairs = [];
                    if (typeof init === 'string') {
                        var q = init.charAt(0) === '?' ? init.slice(1) : init;
                        if (q) {
                            var parts = q.split('&');
                            for (var i = 0; i < parts.length; i++) {
                                if (!parts[i]) continue;
                                var eq = parts[i].indexOf('=');
                                var k = eq >= 0 ? parts[i].slice(0, eq) : parts[i];
                                var v = eq >= 0 ? parts[i].slice(eq + 1) : '';
                                this._pairs.push([
                                    decodeURIComponent(k.replace(/\+/g, ' ')),
                                    decodeURIComponent(v.replace(/\+/g, ' '))
                                ]);
                            }
                        }
                    } else if (init && typeof init === 'object') {
                        var keys = Object.keys(init);
                        for (var j = 0; j < keys.length; j++) {
                            this._pairs.push([String(keys[j]), String(init[keys[j]])]);
                        }
                    }
                }
                URLSearchParams.prototype.get = function(name) {
                    for (var i = 0; i < this._pairs.length; i++) {
                        if (this._pairs[i][0] === name) return this._pairs[i][1];
                    }
                    return null;
                };
                URLSearchParams.prototype.set = function(name, value) {
                    var replaced = false;
                    var next = [];
                    for (var i = 0; i < this._pairs.length; i++) {
                        if (this._pairs[i][0] === name) {
                            if (!replaced) {
                                next.push([String(name), String(value)]);
                                replaced = true;
                            }
                        } else {
                            next.push(this._pairs[i]);
                        }
                    }
                    if (!replaced) next.push([String(name), String(value)]);
                    this._pairs = next;
                };
                URLSearchParams.prototype.append = function(name, value) {
                    this._pairs.push([String(name), String(value)]);
                };
                URLSearchParams.prototype.toString = function() {
                    return this._pairs.map(function(p) {
                        return encodeURIComponent(p[0]) + '=' + encodeURIComponent(p[1]);
                    }).join('&');
                };
                g.URLSearchParams = URLSearchParams;

                function SimpleURL(input, base) {
                    var str = String(input || '').trim();
                    if (base && !/^[a-zA-Z][a-zA-Z0-9+.-]*:/.test(str)) {
                        var b = new SimpleURL(base);
                        if (str.indexOf('//') === 0) {
                            str = b.protocol + str;
                        } else if (str.charAt(0) === '/') {
                            str = b.origin + str;
                        } else if (str.charAt(0) === '?') {
                            str = b.origin + b.pathname + str;
                        } else if (str.charAt(0) === '#') {
                            str = b.origin + b.pathname + b.search + str;
                        } else {
                            var baseDir = b.pathname.replace(/[^/]*$/, '');
                            str = b.origin + baseDir + str;
                        }
                    }
                    var m = str.match(/^([a-zA-Z][a-zA-Z0-9+.-]*:)\/\/([^/?#]*)([^?#]*)(\?[^#]*)?(#.*)?$/);
                    if (!m) throw new Error('Invalid URL: ' + str);
                    this.protocol = m[1].toLowerCase();
                    this.host = m[2];
                    var hp = this.host.split(':');
                    this.hostname = hp[0];
                    this.port = hp[1] || '';
                    this.origin = this.protocol + '//' + this.host;
                    // Normalize dot segments in pathname
                    var rawPath = m[3] || '/';
                    var segs = rawPath.split('/');
                    var norm = [];
                    for (var i = 0; i < segs.length; i++) {
                        if (segs[i] === '..') { if (norm.length > 1) norm.pop(); }
                        else if (segs[i] !== '.') norm.push(segs[i]);
                    }
                    this.pathname = norm.join('/') || '/';
                    if (this.pathname.charAt(0) !== '/') this.pathname = '/' + this.pathname;
                    this.search = m[4] || '';
                    this.hash = m[5] || '';
                    this.searchParams = new URLSearchParams(this.search);
                    this.href = this.origin + this.pathname + this.search + this.hash;
                }
                SimpleURL.prototype.toString = function() { return this.href; };
                g.URL = SimpleURL;

                function FetchHeaders(rawMap) {
                    this._map = {};
                    if (rawMap && typeof rawMap === 'object') {
                        var keys = Object.keys(rawMap);
                        for (var i = 0; i < keys.length; i++) {
                            this._map[String(keys[i]).toLowerCase()] = String(rawMap[keys[i]]);
                        }
                    }
                }
                FetchHeaders.prototype.get = function(name) {
                    var k = String(name || '').toLowerCase();
                    return Object.prototype.hasOwnProperty.call(this._map, k) ? this._map[k] : null;
                };
                FetchHeaders.prototype.has = function(name) {
                    return Object.prototype.hasOwnProperty.call(this._map, String(name || '').toLowerCase());
                };
                FetchHeaders.prototype.forEach = function(cb) {
                    var keys = Object.keys(this._map);
                    for (var i = 0; i < keys.length; i++) cb(this._map[keys[i]], keys[i], this);
                };
                g.Headers = FetchHeaders;

                g.fetch = async function(url, options) {
                    options = options || {};
                    var hdrs = {};
                    if (options.headers && typeof options.headers === 'object') {
                        var hk = Object.keys(options.headers);
                        for (var i = 0; i < hk.length; i++) {
                            if (options.headers[hk[i]] != null) {
                                hdrs[String(hk[i])] = String(options.headers[hk[i]]);
                            }
                        }
                    }
                    var payload = {
                        method: options.method ? String(options.method) : 'GET',
                        headers: hdrs,
                        body: options.body != null ? String(options.body) : null,
                        redirect: options.redirect ? String(options.redirect) : 'follow'
                    };
                    var raw = await __nativeFetch(String(url), JSON.stringify(payload));
                    if (raw.fetchError) {
                        throw new Error(raw.fetchError);
                    }
                    var signedBytes = raw.bodyBytes;
                    var uint8 = signedBytes ? new Uint8Array(signedBytes.buffer, signedBytes.byteOffset, signedBytes.byteLength) : new Uint8Array(0);
                    return {
                        status: raw.status || 0,
                        ok: !!raw.ok,
                        url: raw.url || String(url),
                        redirected: !!raw.redirected,
                        headers: new FetchHeaders(raw.headers),
                        arrayBuffer: async function() {
                            return uint8.slice().buffer;
                        },
                        text: async function() {
                            return new TextDecoder('utf-8').decode(uint8);
                        },
                        json: async function() {
                            return JSON.parse(new TextDecoder('utf-8').decode(uint8));
                        }
                    };
                };
            })(typeof globalThis !== 'undefined' ? globalThis : this);
        """.trimIndent()
    }
}
