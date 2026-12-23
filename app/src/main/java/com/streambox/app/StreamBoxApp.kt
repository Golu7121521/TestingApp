package com.streambox.app

import android.app.Application
import com.streambox.app.data.AddonClient
import com.streambox.app.data.Network
import com.streambox.app.data.Store
import com.streambox.app.data.TmdbApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import com.streambox.app.data.UserData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class StreamBoxApp : Application() {
    /** Lives as long as the process, so writes finish even after a screen closes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var store: Store
        private set
    lateinit var userData: StateFlow<UserData>
        private set
    lateinit var tmdb: TmdbApi
        private set
    val addons = AddonClient()

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        // One small preferences read so the first screen already knows the API key.
        val initial = runBlocking { store.data.first() }
        userData = store.data.stateIn(scope, SharingStarted.Eagerly, initial)
        tmdb = Network.tmdb(this) { apiKey() }
    }

    /** A key typed in Settings wins over the one built into the APK. */
    fun apiKey(): String = userData.value.apiKey.ifBlank { BuildConfig.TMDB_API_KEY }
}
