package com.cineverse.movies.data.remote

import com.cineverse.movies.BuildConfig
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

class MissingApiKeyException : IOException(
    "TMDB API key is missing. Configure TMDB_API_KEY in local.properties or GitHub Secrets."
)

class ApiKeyInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val apiKey = BuildConfig.TMDB_API_KEY.trim()
        if (apiKey.isEmpty()) {
            throw MissingApiKeyException()
        }

        val original = chain.request()
        val urlBuilder = original.url.newBuilder()
            .addQueryParameter("api_key", apiKey)

        if (original.url.queryParameter("language") == null) {
            urlBuilder.addQueryParameter("language", "en-US")
        }

        val updatedRequest = original.newBuilder()
            .url(urlBuilder.build())
            .header("Accept", "application/json")
            .build()

        return chain.proceed(updatedRequest)
    }
}
