package com.movieapp.data.remote

import com.movieapp.BuildConfig
import okhttp3.Interceptor
import okhttp3.Response

class TmdbInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val originalUrl = original.url

        val newUrl = originalUrl.newBuilder()
            .addQueryParameter("api_key", BuildConfig.TMDB_API_KEY)
            .addQueryParameter("language", "en-US")
            .build()

        val newRequest = original.newBuilder()
            .url(newUrl)
            .header("Accept", "application/json")
            .build()

        return chain.proceed(newRequest)
    }
}
