package com.example.di

import android.content.Context
import com.example.data.ai.FirebaseAiService
import com.example.data.audio.RetroSynthEngine
import com.example.data.local.PixelDeckDatabase
import com.example.data.local.StudioRepository
import com.example.data.prefs.SettingsRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: PixelDeckDatabase = PixelDeckDatabase.getInstance(appContext)
    val repository: StudioRepository = StudioRepository(appContext, database.studioDao())
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val aiService: FirebaseAiService = FirebaseAiService()
    val synthEngine: RetroSynthEngine = RetroSynthEngine()

    fun release() {
        synthEngine.release()
    }
}
