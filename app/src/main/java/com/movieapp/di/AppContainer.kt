package com.movieapp.di

import android.content.Context
import androidx.room.Room
import com.movieapp.data.local.AppDatabase
import com.movieapp.data.remote.TmdbApiService
import com.movieapp.data.remote.TmdbConstants
import com.movieapp.data.remote.TmdbInterceptor
import com.movieapp.data.repository.MediaRepositoryImpl
import com.movieapp.domain.repository.MediaRepository
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .addInterceptor(TmdbInterceptor())
            .addInterceptor(logging)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(TmdbConstants.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    private val apiService: TmdbApiService by lazy {
        retrofit.create(TmdbApiService::class.java)
    }

    private val database: AppDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "cinestream_db"
        ).fallbackToDestructiveMigration().build()
    }

    val mediaRepository: MediaRepository by lazy {
        MediaRepositoryImpl(
            api = apiService,
            watchlistDao = database.watchlistDao(),
            recentSearchDao = database.recentSearchDao()
        )
    }
}
