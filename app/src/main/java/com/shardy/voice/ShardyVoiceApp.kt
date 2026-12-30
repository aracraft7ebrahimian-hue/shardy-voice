package com.shardy.voice

import android.app.Application
import com.shardy.voice.core.VoiceHistoryDatabase
import com.shardy.voice.core.VoiceHistoryRepository
import com.shardy.voice.core.VoicePreferencesRepository
import com.shardy.voice.engine.VoiceAsrEngine
import com.shardy.voice.engine.VoiceAudioRecorder
import com.shardy.voice.model.VoiceModelManager
import kotlinx.coroutines.flow.MutableStateFlow

class VoiceContainer(application: Application) {
    val preferences = VoicePreferencesRepository(application)
    val modelManager = VoiceModelManager(application)
    private val db = VoiceHistoryDatabase.build(application)
    val history = VoiceHistoryRepository(db.dao())
    val audioRecorder = VoiceAudioRecorder()
    val asrEngine = VoiceAsrEngine(application, modelManager)
    val pendingNavTarget = MutableStateFlow<String?>(null)
}

class ShardyVoiceApp : Application() {
    lateinit var container: VoiceContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = VoiceContainer(this)
    }
}
