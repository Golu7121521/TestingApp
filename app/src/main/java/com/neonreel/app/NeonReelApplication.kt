package com.neonreel.app

import android.app.Application
import com.neonreel.app.di.AppContainer

class NeonReelApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
