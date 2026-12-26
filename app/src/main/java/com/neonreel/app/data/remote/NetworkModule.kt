package com.neonreel.app.data.remote

import android.content.Context
import com.neonreel.app.BuildConfig
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

object NetworkModule {

    fun createTmdbApi(context: Context): TmdbApiService {
        val apiKey = BuildConfig.TMDB_API_KEY
        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            // Support either TMDB v4 Read Access Token (JWT) or v3 API Key seamlessly
            val requestBuilder = if (apiKey.length > 40 && apiKey.contains(".")) {
                original.newBuilder()
                    .header("Authorization", "Bearer $apiKey")
                    .header("Accept", "application/json")
            } else {
                val url = original.url.newBuilder()
                    .addQueryParameter("api_key", apiKey)
                    .build()
                original.newBuilder()
                    .url(url)
                    .header("Accept", "application/json")
            }
            chain.proceed(requestBuilder.build())
        }

        val cacheDir = File(context.cacheDir, "tmdb_http_cache")
        val client = OkHttpClient.Builder()
            .cache(Cache(cacheDir, 15L * 1024L * 1024L))
            .addInterceptor(authInterceptor)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        return Retrofit.Builder()
            .baseUrl(BuildConfig.TMDB_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TmdbApiService::class.java)
    }

    fun posterUrl(path: String?, size: String = "w342"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${BuildConfig.TMDB_IMAGE_BASE_URL}$size$it" }

    fun backdropUrl(path: String?, size: String = "w780"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${BuildConfig.TMDB_IMAGE_BASE_URL}$size$it" }

    fun profileUrl(path: String?, size: String = "w185"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${BuildConfig.TMDB_IMAGE_BASE_URL}$size$it" }
}
