package com.cinestream.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.cinestream.app.data.download.DownloadVaultManager
import com.cinestream.app.data.download.MediaDownloadService
import com.cinestream.app.data.network.HttpClientProvider
import com.cinestream.app.data.plugin.QuickJsPluginRuntime
import com.cinestream.app.data.repository.CineStreamRepository
import com.cinestream.app.data.storage.AppStorage
import com.cinestream.app.data.stream.StreamManager

class CineStreamApp : Application(), SingletonImageLoader.Factory {

    lateinit var appStorage: AppStorage
        private set
    lateinit var pluginRuntime: QuickJsPluginRuntime
        private set
    lateinit var streamManager: StreamManager
        private set
    lateinit var downloadVaultManager: DownloadVaultManager
        private set
    lateinit var repository: CineStreamRepository
        private set

    override fun onCreate() {
        super.onCreate()
        createDownloadNotificationChannel()

        appStorage = AppStorage(this)
        pluginRuntime = QuickJsPluginRuntime(this)
        streamManager = StreamManager(pluginRuntime)
        downloadVaultManager = DownloadVaultManager(this, appStorage)
        repository = CineStreamRepository(
            storage = appStorage,
            pluginRuntime = pluginRuntime,
            streamManager = streamManager,
            downloadVault = downloadVaultManager
        )
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { HttpClientProvider.okHttpClient }))
            }
            .crossfade(true)
            .build()
    }

    private fun createDownloadNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                MediaDownloadService.CHANNEL_ID,
                getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.download_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }
}
