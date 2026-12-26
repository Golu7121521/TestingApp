package com.neonreel.app

import android.app.Application
import com.neonreel.app.data.local.NeonReelDatabase
import com.neonreel.app.data.local.UserPreferencesDataStore
import com.neonreel.app.data.remote.NetworkModule
import com.neonreel.app.data.repository.MediaRepository

class NeonReelApplication : Application() {
    lateinit var repository: MediaRepository
        private set
    lateinit var preferences: UserPreferencesDataStore
        private set

    override fun onCreate() {
        super.onCreate()
        val api = NetworkModule.createTmdbApi(this)
        val db = NeonReelDatabase.create(this)
        repository = MediaRepository(api, db.libraryDao())
        preferences = UserPreferencesDataStore(this)
    }
}
