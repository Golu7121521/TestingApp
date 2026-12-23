package com.streambox.app.data

import android.content.Context
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.File
import java.util.concurrent.TimeUnit

/** Central TMDB and network configuration. */
object ApiConfig {
    const val BASE_URL = "https://api.themoviedb.org/3/"
    private const val IMAGE_URL = "https://image.tmdb.org/t/p/"
    const val CACHE_SECONDS = 60 * 60

    fun poster(path: String?): String? = path?.let { "${IMAGE_URL}w342$it" }
    fun backdrop(path: String?): String? = path?.let { "${IMAGE_URL}w780$it" }
    fun still(path: String?): String? = path?.let { "${IMAGE_URL}w300$it" }
}

interface TmdbApi {
    @GET("trending/{type}/week")
    suspend fun trending(@Path("type") type: String): PageDto

    @GET("{type}/popular")
    suspend fun popular(@Path("type") type: String): PageDto

    @GET("search/multi")
    suspend fun search(@Query("query") query: String, @Query("include_adult") adult: Boolean = false): PageDto

    @GET("genre/{type}/list")
    suspend fun genres(@Path("type") type: String): GenreList

    @GET("discover/{type}")
    suspend fun discover(
        @Path("type") type: String,
        @Query("with_genres") genre: Int,
        @Query("page") page: Int,
        @Query("include_adult") adult: Boolean = false
    ): PageDto

    @GET("{type}/{id}")
    suspend fun details(
        @Path("type") type: String,
        @Path("id") id: Int,
        @Query("append_to_response") append: String = "external_ids"
    ): Details

    @GET("tv/{id}/season/{season}")
    suspend fun season(@Path("id") id: Int, @Path("season") season: Int): SeasonDetails
}

object Network {
    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    /** Plain client for addons: no cache, so stream links stay fresh. */
    val plainClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    fun tmdb(context: Context, apiKey: () -> String): TmdbApi {
        val client = plainClient.newBuilder()
            .cache(Cache(File(context.cacheDir, "tmdb"), 20L * 1024 * 1024))
            .addInterceptor { chain ->
                val key = apiKey()
                val request = chain.request()
                val builder = request.newBuilder()
                // A v4 "read access token" is a long JWT; a v3 key goes in the query string.
                if (key.startsWith("eyJ")) {
                    builder.header("Authorization", "Bearer $key")
                } else {
                    builder.url(request.url.newBuilder().addQueryParameter("api_key", key).build())
                }
                chain.proceed(builder.build())
            }
            .addNetworkInterceptor { chain ->
                val response = chain.proceed(chain.request())
                if (response.isSuccessful) {
                    response.newBuilder()
                        .removeHeader("Pragma")
                        .header("Cache-Control", "public, max-age=${ApiConfig.CACHE_SECONDS}")
                        .build()
                } else {
                    response
                }
            }
            .build()
        return Retrofit.Builder()
            .baseUrl(ApiConfig.BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TmdbApi::class.java)
    }
}
