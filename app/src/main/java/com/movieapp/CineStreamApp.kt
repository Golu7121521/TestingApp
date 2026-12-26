package com.movieapp

import android.app.Application
import com.movieapp.di.AppContainer

class CineStreamApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
