package com.netspeed.tester

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.netspeed.tester.data.AppDatabase
import com.netspeed.tester.data.HistoryRepository
import com.netspeed.tester.data.SettingsRepository
import com.netspeed.tester.network.NetworkInfoProvider
import com.netspeed.tester.network.SpeedTestEngine

class AppContainer(context: Context) {
    private val db = Room.databaseBuilder(context, AppDatabase::class.java, "netspeed.db").fallbackToDestructiveMigration().build()
    val settings = SettingsRepository(context)
    val history = HistoryRepository(db.historyDao())
    val network = NetworkInfoProvider(context)
    val engine = SpeedTestEngine()
}

class NetSpeedApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
