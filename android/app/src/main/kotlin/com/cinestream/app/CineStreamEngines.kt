package com.cinestream.app

import android.content.Context

class CineStreamEngines private constructor(context: Context) {
    val appContext: Context = context.applicationContext
    val quickJsRuntime: QuickJsPluginRuntime by lazy { QuickJsPluginRuntime(appContext) }
    val downloadVaultManager: DownloadVaultManager by lazy { DownloadVaultManager(appContext) }
    val torrentEngine: TorrentStreamEngine by lazy { TorrentStreamEngine(appContext) }

    companion object {
        @Volatile
        private var instance: CineStreamEngines? = null

        fun get(context: Context): CineStreamEngines {
            return instance ?: synchronized(this) {
                instance ?: CineStreamEngines(context).also { instance = it }
            }
        }
    }
}
