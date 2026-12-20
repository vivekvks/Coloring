package com.example

import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioFocusState
import com.example.audio.AudioPlatformBackend
import com.example.audio.GameAudioEngine
import com.example.audio.MusicMood
import com.example.audio.SoundEffect
import com.example.data.GamePreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VolumeSliderOptimizationTest {

    private class RecordingAudioBackend : AudioPlatformBackend {
        val volumeCalls = mutableListOf<Float>()
        var stopCount = 0
        var startCount = 0
        var focusRequestCount = 0
        var focusAbandonCount = 0

        override fun preloadEffects(effects: List<SoundEffect>) = Unit
        override fun playEffect(effect: SoundEffect, volume: Float, rate: Float) = Unit

        override fun startOrSwitchMusic(mood: MusicMood, targetVolume: Float, fadeInMs: Long) {
            startCount++
            volumeCalls.add(targetVolume)
        }

        override fun setMusicVolume(volume: Float) {
            volumeCalls.add(volume)
        }

        override fun pauseMusic() = Unit
        override fun resumeMusic(targetVolume: Float) {
            volumeCalls.add(targetVolume)
        }

        override fun stopMusic(fadeOutMs: Long) {
            stopCount++
        }

        override fun requestAudioFocus(listener: AudioManager.OnAudioFocusChangeListener): Boolean {
            focusRequestCount++
            return true
        }

        override fun abandonAudioFocus(listener: AudioManager.OnAudioFocusChangeListener) {
            focusAbandonCount++
        }

        override fun release() = Unit
    }

    @Test
    fun rapidMusicPreview_throttlesBackendCallsAndDoesNotChurnFocusAroundZero() {
        var nowMs = 1_000L
        val backend = RecordingAudioBackend()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = GameAudioEngine(backend = backend, clockMs = { nowMs }, ownScope = scope)

        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.7f, soundVol = 0.8f)
        assertEquals(1, backend.focusRequestCount)
        assertEquals(0, backend.focusAbandonCount)
        assertEquals(1, backend.startCount)
        backend.volumeCalls.clear()

        // 10 rapid drag events over 27ms (well inside 50ms throttle window)
        for (i in 1..10) {
            nowMs += 3L
            engine.previewMusicVolume(0.7f - i * 0.04f)
        }
        assertTrue(
            "Expected rapid preview drags to be throttled, got ${backend.volumeCalls.size} calls",
            backend.volumeCalls.size <= 1
        )

        // Advance past throttle window -> next preview applies immediately
        nowMs += 60L
        engine.previewMusicVolume(0.25f)
        assertTrue(backend.volumeCalls.isNotEmpty())

        // Dragging down to 0f and back up must NOT stop music, abandon focus, or re-prepare
        engine.previewMusicVolume(0f)
        assertEquals(0f, backend.volumeCalls.last(), 0.0001f)
        assertEquals(0, backend.stopCount)
        assertEquals(0, backend.focusAbandonCount)
        assertEquals(1, backend.focusRequestCount)
        assertEquals(1, backend.startCount)
        assertEquals(AudioFocusState.GAINED, engine.state.value.audioFocusState)

        nowMs += 60L
        engine.previewMusicVolume(0.55f)
        assertEquals(0, backend.stopCount)
        assertEquals(0, backend.focusAbandonCount)
        assertEquals(1, backend.focusRequestCount)
        assertEquals(1, backend.startCount)

        // Final commit applies immediately regardless of throttle
        engine.setMusicVolume(0.62f)
        assertEquals(0.62f, engine.state.value.musicVolume, 0.001f)
        assertTrue(engine.state.value.isMusicPlaying)

        // Explicit music toggle OFF must still stop music and abandon audio focus
        engine.applySettings(isMusicEnabled = false, isSoundEnabled = true, musicVol = 0.62f, soundVol = 0.8f)
        assertFalse(engine.state.value.isMusicPlaying)
        assertEquals(1, backend.stopCount)
        assertEquals(1, backend.focusAbandonCount)

        engine.release()
        scope.cancel()
    }

    @Test
    fun soundVolumePreviewAndCommit_neverTouchMusicPlayerOrAudioFocus() {
        var nowMs = 5_000L
        val backend = RecordingAudioBackend()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = GameAudioEngine(backend = backend, clockMs = { nowMs }, ownScope = scope)

        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.65f, soundVol = 0.85f)
        val volCallsBefore = backend.volumeCalls.size
        val startBefore = backend.startCount
        val focusReqBefore = backend.focusRequestCount
        val focusAbandonBefore = backend.focusAbandonCount

        for (i in 1..15) {
            nowMs += 5L
            engine.previewSoundVolume(i / 15f)
        }
        engine.setSoundVolume(0.4f)

        assertEquals(0.4f, engine.state.value.soundVolume, 0.001f)
        assertEquals(volCallsBefore, backend.volumeCalls.size)
        assertEquals(startBefore, backend.startCount)
        assertEquals(focusReqBefore, backend.focusRequestCount)
        assertEquals(focusAbandonBefore, backend.focusAbandonCount)

        engine.release()
        scope.cancel()
    }

    @Test
    fun preferencesRepository_setVolumeUpdatesOnlyTargetKeyAndSkipsNoOps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawPrefs = context.getSharedPreferences("colorjoy_preferences", Context.MODE_PRIVATE)
        rawPrefs.edit().clear().commit()

        val repo = GamePreferencesRepository(context)
        repo.setMusicVolume(0.35f)
        assertEquals(setOf("music_volume"), rawPrefs.all.keys)
        assertEquals(0.35f, rawPrefs.getFloat("music_volume", -1f), 0.0001f)

        repo.setSoundVolume(0.55f)
        assertEquals(setOf("music_volume", "sound_volume"), rawPrefs.all.keys)
        assertEquals(0.55f, rawPrefs.getFloat("sound_volume", -1f), 0.0001f)

        var changeCallbacks = 0
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            changeCallbacks++
        }
        rawPrefs.registerOnSharedPreferenceChangeListener(listener)
        repo.setMusicVolume(0.35f)
        repo.setSoundVolume(0.55f)
        assertEquals("Unchanged volume writes must be skipped", 0, changeCallbacks)
        rawPrefs.unregisterOnSharedPreferenceChangeListener(listener)
    }
}
