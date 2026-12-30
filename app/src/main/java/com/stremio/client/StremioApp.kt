package com.stremio.client

import android.app.Application
import com.stremio.client.data.download.VideoDownloader

class StremioApp : Application() {
    override fun onCreate() {
        super.onCreate()
        VideoDownloader.init(this)
    }
}
