package com.audiostudio.pro

import android.app.Application
import com.audiostudio.pro.audio.AudioDecoder
import com.audiostudio.pro.audio.MultitrackPlayer
import com.audiostudio.pro.audio.TimelineEditorEngine
import com.audiostudio.pro.audio.WaveformGenerator
import com.audiostudio.pro.data.local.AppDatabase
import com.audiostudio.pro.data.preferences.SettingsDataStore
import com.audiostudio.pro.data.repository.ProjectRepository
import com.audiostudio.pro.export.AudioExporter
import com.audiostudio.pro.recording.AudioRecorderEngine
import com.audiostudio.pro.utils.NotificationHelper

class AppContainer(app: Application) {
    val database = AppDatabase.getInstance(app)
    val settingsDataStore = SettingsDataStore(app)
    val waveformGenerator = WaveformGenerator()
    val projectRepository = ProjectRepository(database.audioStudioDao(), waveformGenerator)
    val audioDecoder = AudioDecoder(app)
    val timelineEngine = TimelineEditorEngine()
    val multitrackPlayer = MultitrackPlayer(app)
    val recorderEngine = AudioRecorderEngine(app)
    val audioExporter = AudioExporter(app, timelineEngine)
}

class AudioStudioApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        container = AppContainer(this)
    }
}
