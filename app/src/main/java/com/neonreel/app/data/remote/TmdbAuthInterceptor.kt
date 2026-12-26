package com.neonreel.app.data.remote

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * Supports both TMDB v4 Read Access Token (JWT Bearer header) and TMDB v3 API Key (query param).
 * Never logs credentials or headers.
 */
class TmdbAuthInterceptor(
    private val apiKey: String
) : Interceptor {

    private val isBearerToken: Boolean = apiKey.startsWith("eyJ")

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val requestBuilder = original.newBuilder()
            .header("Accept", "application/json")

        if (isBearerToken) {
            requestBuilder.header("Authorization", "Bearer $apiKey")
        } else {
            val updatedUrl = original.url.newBuilder()
                .addQueryParameter("api_key", apiKey)
                .build()
            requestBuilder.url(updatedUrl)
        }

        val request = requestBuilder.build()

        var lastException: IOException? = null
        var attempt = 0
        val maxAttempts = 2

        while (attempt < maxAttempts) {
            try {
                val response = chain.proceed(request)
                if (response.code in 500..599 && attempt < maxAttempts - 1) {
                    response.close()
                    attempt++
                    continue
                }
                return response
            } catch (e: IOException) {
                lastException = e
                attempt++
            }
        }

        throw lastException ?: IOException("Unable to reach TMDB service")
    }
}
