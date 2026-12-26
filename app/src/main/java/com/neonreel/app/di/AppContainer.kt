package com.neonreel.app.di

import android.content.Context
import com.neonreel.app.BuildConfig
import com.neonreel.app.data.local.NeonReelDatabase
import com.neonreel.app.data.local.UserPreferencesRepository
import com.neonreel.app.data.remote.TmdbApiService
import com.neonreel.app.data.remote.TmdbAuthInterceptor
import com.neonreel.app.data.repository.MediaRepository
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val okHttpClient: OkHttpClient by lazy {
        val cacheDir = File(appContext.cacheDir, "tmdb_http_cache")
        val cache = Cache(cacheDir, 15L * 1024L * 1024L)
        OkHttpClient.Builder()
            .cache(cache)
            .addInterceptor(TmdbAuthInterceptor(BuildConfig.TMDB_API_KEY))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val tmdbApiService: TmdbApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.TMDB_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TmdbApiService::class.java)
    }

    private val database: NeonReelDatabase by lazy {
        NeonReelDatabase.create(appContext)
    }

    val mediaRepository: MediaRepository by lazy {
        MediaRepository(
            api = tmdbApiService,
            libraryDao = database.libraryDao()
        )
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }
}
