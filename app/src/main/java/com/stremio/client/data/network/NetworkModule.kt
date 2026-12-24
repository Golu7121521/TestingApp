package com.stremio.client.data.network

import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {
    const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val headersInterceptor = Interceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", DEFAULT_USER_AGENT)
                .header("Accept", "application/json, */*")
                .build()
            chain.proceed(request)
        }
        val bootstrap = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).callTimeout(8, TimeUnit.SECONDS).build()
        val resolvers = listOf(
            "https://cloudflare-dns.com/dns-query" to "1.1.1.1",
            "https://dns.google/dns-query" to "8.8.8.8",
            "https://unfiltered.adguard-dns.com/dns-query" to "94.140.14.140"
        ).map { (url, ip) ->
            okhttp3.dnsoverhttps.DnsOverHttps.Builder().client(bootstrap).url(url.toHttpUrl())
                .bootstrapDnsHosts(java.net.InetAddress.getByName(ip)).includeIPv6(true).build()
        }
        val secureDns = object : okhttp3.Dns {
            override fun lookup(hostname: String): List<java.net.InetAddress> {
                // Home network names stay with the system resolver
                if (hostname == "localhost" || '.' !in hostname || hostname.endsWith(".local")) return okhttp3.Dns.SYSTEM.lookup(hostname)
                for (resolver in resolvers) runCatching { return resolver.lookup(hostname) }
                return okhttp3.Dns.SYSTEM.lookup(hostname)
            }
        }
        OkHttpClient.Builder()
            .dns(secureDns)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor(headersInterceptor)
            .addInterceptor(logging)
            .build()
    }

    private val contentType = "application/json".toMediaType()

    val stremioApi: StremioApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://v3-cinemeta.strem.io/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
            .create(StremioApi::class.java)
    }

    val tmdbApi: TmdbApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.themoviedb.org/3/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
            .create(TmdbApi::class.java)
    }
}
