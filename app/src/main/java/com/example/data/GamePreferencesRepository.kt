package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GamePreferencesRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<GameSettings> = _settings.asStateFlow()

    private fun loadSettings(): GameSettings {
        return GameSettings(
            isMusicEnabled = prefs.getBoolean(KEY_MUSIC_ENABLED, true),
            isSoundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
            musicVolume = prefs.getFloat(KEY_MUSIC_VOLUME, 0.65f).coerceIn(0f, 1f),
            soundVolume = prefs.getFloat(KEY_SOUND_VOLUME, 0.85f).coerceIn(0f, 1f),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true),
            showGuidesEnabled = prefs.getBoolean(KEY_GUIDES_ENABLED, true)
        )
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val previous = _settings.value
        val updated = transform(previous)
        if (updated == previous) return
        _settings.value = updated
        val editor = prefs.edit()
        var changed = false
        if (updated.isMusicEnabled != previous.isMusicEnabled) {
            editor.putBoolean(KEY_MUSIC_ENABLED, updated.isMusicEnabled)
            changed = true
        }
        if (updated.isSoundEnabled != previous.isSoundEnabled) {
            editor.putBoolean(KEY_SOUND_ENABLED, updated.isSoundEnabled)
            changed = true
        }
        if (updated.musicVolume != previous.musicVolume) {
            editor.putFloat(KEY_MUSIC_VOLUME, updated.musicVolume)
            changed = true
        }
        if (updated.soundVolume != previous.soundVolume) {
            editor.putFloat(KEY_SOUND_VOLUME, updated.soundVolume)
            changed = true
        }
        if (updated.hapticsEnabled != previous.hapticsEnabled) {
            editor.putBoolean(KEY_HAPTICS_ENABLED, updated.hapticsEnabled)
            changed = true
        }
        if (updated.showGuidesEnabled != previous.showGuidesEnabled) {
            editor.putBoolean(KEY_GUIDES_ENABLED, updated.showGuidesEnabled)
            changed = true
        }
        if (changed) {
            editor.apply()
        }
    }

    fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        val previous = _settings.value
        if (kotlin.math.abs(clamped - previous.musicVolume) < VOLUME_CHANGE_EPSILON) return
        _settings.value = previous.copy(musicVolume = clamped)
        prefs.edit().putFloat(KEY_MUSIC_VOLUME, clamped).apply()
    }

    fun setSoundVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        val previous = _settings.value
        if (kotlin.math.abs(clamped - previous.soundVolume) < VOLUME_CHANGE_EPSILON) return
        _settings.value = previous.copy(soundVolume = clamped)
        prefs.edit().putFloat(KEY_SOUND_VOLUME, clamped).apply()
    }

    fun resetToDefaults() {
        val defaults = GameSettings()
        _settings.value = defaults
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "colorjoy_preferences"
        private const val KEY_MUSIC_ENABLED = "music_enabled"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_MUSIC_VOLUME = "music_volume"
        private const val KEY_SOUND_VOLUME = "sound_volume"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_GUIDES_ENABLED = "guides_enabled"
        private const val VOLUME_CHANGE_EPSILON = 0.0005f
    }
}
