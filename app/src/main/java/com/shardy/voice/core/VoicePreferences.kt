package com.shardy.voice.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.voiceDataStore: DataStore<Preferences> by preferencesDataStore(name = "shardy_voice_prefs")

enum class VoiceLanguage(val code: String, val labelFa: String) {
    PERSIAN("fa", "فارسی"),
    ENGLISH("en", "انگلیسی");

    companion object {
        fun fromCode(code: String?): VoiceLanguage =
            entries.find { it.code == code } ?: PERSIAN
    }
}

data class VoiceSettings(
    val iconSizeDp: Int = 60,
    val iconOpacity: Float = 0.95f,
    val language: VoiceLanguage = VoiceLanguage.PERSIAN,
    val silenceTimeoutSec: Int = 3,
    val autoCopyEnabled: Boolean = true,
    val bubbleFontSizeSp: Float = 15f,
    val onboardingDone: Boolean = false
) {
    val silenceTimeoutMs: Long get() = silenceTimeoutSec.coerceIn(1, 10) * 1000L
}

class VoicePreferencesRepository(private val context: Context) {

    private object Keys {
        val ICON_SIZE_DP = intPreferencesKey("icon_size_dp")
        val ICON_OPACITY = floatPreferencesKey("icon_opacity")
        val LANGUAGE = stringPreferencesKey("voice_language")
        val SILENCE_SEC = intPreferencesKey("silence_timeout_sec")
        val AUTO_COPY = booleanPreferencesKey("auto_copy_enabled")
        val BUBBLE_FONT_SP = floatPreferencesKey("bubble_font_sp")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }

    val settingsFlow: Flow<VoiceSettings> = context.voiceDataStore.data.map { p ->
        VoiceSettings(
            iconSizeDp = (p[Keys.ICON_SIZE_DP] ?: 60).coerceIn(48, 76),
            iconOpacity = (p[Keys.ICON_OPACITY] ?: 0.95f).coerceIn(0.45f, 1.0f),
            language = VoiceLanguage.fromCode(p[Keys.LANGUAGE]),
            silenceTimeoutSec = (p[Keys.SILENCE_SEC] ?: 3).coerceIn(2, 6),
            autoCopyEnabled = p[Keys.AUTO_COPY] ?: true,
            bubbleFontSizeSp = (p[Keys.BUBBLE_FONT_SP] ?: 15f).coerceIn(13f, 22f),
            onboardingDone = p[Keys.ONBOARDING_DONE] ?: false
        )
    }

    suspend fun setIconSizeDp(dp: Int) {
        context.voiceDataStore.edit { it[Keys.ICON_SIZE_DP] = dp.coerceIn(48, 76) }
    }

    suspend fun setIconOpacity(opacity: Float) {
        context.voiceDataStore.edit { it[Keys.ICON_OPACITY] = opacity.coerceIn(0.45f, 1.0f) }
    }

    suspend fun setLanguage(lang: VoiceLanguage) {
        context.voiceDataStore.edit { it[Keys.LANGUAGE] = lang.code }
    }

    suspend fun setSilenceTimeoutSec(sec: Int) {
        context.voiceDataStore.edit { it[Keys.SILENCE_SEC] = sec.coerceIn(2, 6) }
    }

    suspend fun setAutoCopyEnabled(enabled: Boolean) {
        context.voiceDataStore.edit { it[Keys.AUTO_COPY] = enabled }
    }

    suspend fun setBubbleFontSizeSp(sp: Float) {
        context.voiceDataStore.edit { it[Keys.BUBBLE_FONT_SP] = sp.coerceIn(13f, 22f) }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.voiceDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }
}
