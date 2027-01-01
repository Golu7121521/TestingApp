package com.cinestream.app

import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object HttpClientProvider {
    const val CHROME_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val urlHeadersRegistry = ConcurrentHashMap<String, Map<String, String>>()

    fun registerHeaders(url: String, headers: Map<String, String>) {
        if (url.isNotBlank() && headers.isNotEmpty()) {
            urlHeadersRegistry[url] = headers
        }
    }

    fun headersFor(url: String): Map<String, String> = urlHeadersRegistry[url].orEmpty()

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(16, 2, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request()
                val reqUrl = req.url.toString()
                val extra = headersFor(reqUrl)
                val builder = req.newBuilder()
                if (req.header("User-Agent") == null) {
                    builder.header("User-Agent", extra["User-Agent"] ?: CHROME_USER_AGENT)
                }
                extra.forEach { (k, v) ->
                    if (req.header(k) == null) {
                        builder.header(k, v)
                    }
                }
                chain.proceed(builder.build())
            }
            .build()
    }

    val noRedirectClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}
