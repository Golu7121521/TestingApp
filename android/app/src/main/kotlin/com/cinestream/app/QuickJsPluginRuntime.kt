package com.cinestream.app

import android.content.Context
import android.util.Base64
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.function
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

class QuickJsPluginRuntime(private val context: Context) {

    private val scriptCacheDir = File(context.cacheDir, "plugin_scripts").apply { mkdirs() }
    private val cacheTtlMs = 6L * 60L * 60L * 1000L // 6-hour script disk cache

    private val cryptoJsSource: String by lazy {
        runCatching {
            context.assets.open("crypto-js.min.js").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }

    suspend fun loadScriptCached(scriptUrl: String): String? = withContext(Dispatchers.IO) {
        val cacheFile = File(scriptCacheDir, sha256Hex(scriptUrl) + ".js")
        val now = System.currentTimeMillis()
        if (cacheFile.exists() && (now - cacheFile.lastModified()) < cacheTtlMs) {
            return@withContext runCatching { cacheFile.readText() }.getOrNull()
        }
        val fresh = runCatching {
            val req = Request.Builder().url(scriptUrl).build()
            HttpClientProvider.okHttpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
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
        scriptUrl: String,
        tmdbId: String,
        mediaType: String,
        season: Int?,
        episode: Int?,
        extraArgsJson: String?
    ): String = withContext(Dispatchers.IO) {
        val script = loadScriptCached(scriptUrl) ?: return@withContext "[]"
        val jsType = if (mediaType.equals("series", ignoreCase = true) || mediaType.equals("tv", ignoreCase = true)) {
            "tv"
        } else {
            "movie"
        }

        val resultJson = withTimeoutOrNull(20_000L) {
            runCatching {
                QuickJs.create(Dispatchers.IO).use { qjs ->
                    installNativeBridges(qjs)
                    qjs.evaluate<Any?>(buildPolyfillScript())
                    if (cryptoJsSource.isNotBlank()) {
                        qjs.evaluate<Any?>(cryptoJsSource)
                    }
                    val safeExtraArgs = extraArgsJson?.takeIf { it.isNotBlank() } ?: "{}"
                    val wrapped = """
                        globalThis.__CALL_ARGS__ = $safeExtraArgs;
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
                            var res = await globalThis.__getStreams(${JSONObject.quote(tmdbId)}, ${JSONObject.quote(jsType)}, $sArg, $eArg, globalThis.__CALL_ARGS__);
                            return JSON.stringify(res || []);
                        })()
                    """.trimIndent()
                    qjs.evaluate<String?>(invokeJs)
                }
            }.getOrNull()
        }
        resultJson ?: "[]"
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
            val opts = optionsJson?.takeIf { it.isNotBlank() }?.let { JSONObject(it) }
            val method = opts?.optString("method", "GET")?.uppercase()?.ifBlank { "GET" } ?: "GET"
            val redirectMode = opts?.optString("redirect", "follow") ?: "follow"
            val bodyStr = if (opts != null && opts.has("body") && !opts.isNull("body")) {
                opts.optString("body", "")
            } else {
                null
            }
            val headersObj = opts?.optJSONObject("headers")

            val reqBuilder = Request.Builder().url(url)
            var contentType = "text/plain; charset=utf-8"
            if (headersObj != null) {
                val keys = headersObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = headersObj.optString(k, "")
                    if (k.equals("Content-Type", ignoreCase = true) && v.isNotBlank()) {
                        contentType = v
                    }
                    reqBuilder.header(k, v)
                }
            }
            if (method in listOf("POST", "PUT", "PATCH")) {
                reqBuilder.method(method, (bodyStr ?: "").toRequestBody(contentType.toMediaTypeOrNull()))
            } else {
                reqBuilder.method(method, null)
            }

            val client = if (redirectMode.equals("manual", ignoreCase = true)) {
                HttpClientProvider.noRedirectClient
            } else {
                HttpClientProvider.okHttpClient
            }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val respHeadersJson = JSONObject()
                resp.headers.names().forEach { name ->
                    respHeadersJson.put(name.lowercase(), resp.headers(name).joinToString(", "))
                }
                val result = JSONObject()
                result.put("status", resp.code)
                result.put("ok", resp.isSuccessful)
                result.put("url", resp.request.url.toString())
                result.put("headers", respHeadersJson)
                result.put("bodyBase64", b64)
                result.toString()
            }
        }.getOrElse { err ->
            val errObj = JSONObject()
            errObj.put("status", 0)
            errObj.put("ok", false)
            errObj.put("url", url)
            errObj.put("headers", JSONObject())
            errObj.put("bodyBase64", "")
            errObj.put("error", err.message ?: "Network error")
            errObj.toString()
        }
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
                        var idx = pair.indexOf('=');
                        var k = idx >= 0 ? pair.slice(0, idx) : pair;
                        var v = idx >= 0 ? pair.slice(idx + 1) : '';
                        this._entries.push([decodeURIComponent(k.replace(/\+/g, ' ')), decodeURIComponent(v.replace(/\+/g, ' '))]);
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
