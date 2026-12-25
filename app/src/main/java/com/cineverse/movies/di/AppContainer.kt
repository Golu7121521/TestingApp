package com.cineverse.movies.di

import android.content.Context
import androidx.room.Room
import com.cineverse.movies.BuildConfig
import com.cineverse.movies.data.local.CineVerseDatabase
import com.cineverse.movies.data.remote.ApiKeyInterceptor
import com.cineverse.movies.data.remote.TmdbApiService
import com.cineverse.movies.data.repository.CineVerseRepository
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

class AppContainer(private val appContext: Context) {

    val httpCacheDir: File = File(appContext.cacheDir, "cineverse_http_cache")

    val httpCache: Cache = Cache(httpCacheDir, 25L * 1024L * 1024L)

    private val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .cache(httpCache)
            .addInterceptor(ApiKeyInterceptor())
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            val safeLogger = HttpLoggingInterceptor { message ->
                // Redact any api_key query parameter so secrets are never printed in logs
                val redacted = message.replace(Regex("api_key=[^&\\s]+"), "api_key=REDACTED")
                android.util.Log.d("CineVerseHTTP", redacted)
            }.apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(safeLogger)
        }
        builder.build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.TMDB_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val tmdbApiService: TmdbApiService by lazy {
        retrofit.create(TmdbApiService::class.java)
    }

    val database: CineVerseDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            CineVerseDatabase::class.java,
            "cineverse_db"
        ).fallbackToDestructiveMigration().build()
    }

    val repository: CineVerseRepository by lazy {
        CineVerseRepository(
            api = tmdbApiService,
            favoriteDao = database.favoriteDao(),
            searchHistoryDao = database.searchHistoryDao()
        )
    }
}
