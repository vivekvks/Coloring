package com.example

import android.media.AudioManager
import com.example.audio.AudioFocusState
import com.example.audio.AudioPlatformBackend
import com.example.audio.GameAudioEngine
import com.example.audio.MusicMood
import com.example.audio.SoundEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameAudioEngineTest {

    private data class PlayedEffect(
        val effect: SoundEffect,
        val volume: Float,
        val rate: Float
    )

    private class FakeAudioBackend : AudioPlatformBackend {
        val preloaded = mutableListOf<SoundEffect>()
        val playedEffects = mutableListOf<PlayedEffect>()
        val startedMoods = mutableListOf<MusicMood>()
        val volumeUpdates = mutableListOf<Float>()
        var pauseCount = 0
        var resumeCount = 0
        var stopCount = 0
        var focusRequestCount = 0
        var focusAbandonCount = 0
        var focusGrantResult = true
        var releaseCount = 0
        var activeMood: MusicMood? = null
            private set

        override fun preloadEffects(effects: List<SoundEffect>) {
            preloaded.addAll(effects)
        }

        override fun playEffect(effect: SoundEffect, volume: Float, rate: Float) {
            playedEffects.add(PlayedEffect(effect, volume, rate))
        }

        override fun startOrSwitchMusic(mood: MusicMood, targetVolume: Float, fadeInMs: Long) {
            activeMood = mood
            startedMoods.add(mood)
            volumeUpdates.add(targetVolume)
        }

        override fun setMusicVolume(volume: Float) {
            volumeUpdates.add(volume)
        }

        override fun pauseMusic() {
            pauseCount++
        }

        override fun resumeMusic(targetVolume: Float) {
            resumeCount++
            volumeUpdates.add(targetVolume)
        }

        override fun stopMusic(fadeOutMs: Long) {
            activeMood = null
            stopCount++
        }

        override fun requestAudioFocus(listener: AudioManager.OnAudioFocusChangeListener): Boolean {
            focusRequestCount++
            return focusGrantResult
        }

        override fun abandonAudioFocus(listener: AudioManager.OnAudioFocusChangeListener) {
            focusAbandonCount++
        }

        override fun release() {
            releaseCount++
        }
    }

    @Test
    fun preloadsAllSoundEffectsAndSupportsIndependentMusicAndSfxToggles() {
        var nowMs = 1_000L
        val backend = FakeAudioBackend()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = GameAudioEngine(backend = backend, clockMs = { nowMs }, ownScope = scope)

        assertEquals(SoundEffect.entries.size, backend.preloaded.size)
        assertEquals(SoundEffect.entries.size, engine.state.value.preloadedSfxCount)

        // Both enabled: music starts HOME and SFX plays
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.8f, soundVol = 0.9f)
        assertTrue(engine.state.value.isMusicPlaying)
        assertEquals(MusicMood.HOME, backend.activeMood)
        assertTrue(engine.playButtonTap())
        assertEquals(SoundEffect.UI_TAP, backend.playedEffects.last().effect)

        // Disable SFX only: music keeps playing, SFX suppressed
        nowMs += 500L
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = false, musicVol = 0.8f, soundVol = 0.9f)
        assertTrue(engine.state.value.isMusicPlaying)
        assertFalse(engine.playBucketFill())
        assertFalse(engine.playBrushStroke())
        assertFalse(engine.playCelebration())
        assertEquals(1, backend.playedEffects.size)

        // Re-enable SFX and disable Music only: music stops, SFX works
        nowMs += 500L
        engine.applySettings(isMusicEnabled = false, isSoundEnabled = true, musicVol = 0.8f, soundVol = 0.9f)
        assertFalse(engine.state.value.isMusicPlaying)
        assertTrue(backend.stopCount >= 1)
        assertTrue(engine.playBucketFill())
        assertEquals(SoundEffect.BUCKET_FILL, backend.playedEffects.last().effect)

        engine.release()
        assertTrue(engine.state.value.isReleased)
        assertEquals(1, backend.releaseCount)
        assertFalse(engine.playButtonTap())
        scope.cancel()
    }

    @Test
    fun rapidBrushAndBucketCallsAreRateLimitedAndStudioEffectsDispatchDistinctSounds() {
        var nowMs = 5_000L
        val backend = FakeAudioBackend()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = GameAudioEngine(backend = backend, clockMs = { nowMs }, ownScope = scope)
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.65f, soundVol = 0.85f)

        // Rapid brush moves inside minIntervalMs (210ms) should play only once
        assertTrue(engine.playBrushStroke())
        nowMs += 30L
        assertFalse(engine.playBrushStroke())
        nowMs += 80L
        assertFalse(engine.playBrushStroke())
        // Advance past 210ms -> next brush sound allowed
        nowMs += 150L
        assertTrue(engine.playBrushStroke())
        assertEquals(2, backend.playedEffects.count { it.effect == SoundEffect.BRUSH_STROKE })

        // Color select varies rate across palette indices
        nowMs += 200L
        assertTrue(engine.playColorSelect(0))
        nowMs += 100L
        assertTrue(engine.playColorSelect(3))
        val colorPops = backend.playedEffects.filter { it.effect == SoundEffect.COLOR_SELECT }
        assertEquals(2, colorPops.size)
        assertTrue(colorPops[0].rate != colorPops[1].rate)

        // Distinct undo & redo sounds
        nowMs += 200L
        assertTrue(engine.playUndo())
        nowMs += 200L
        assertTrue(engine.playRedo())
        assertTrue(backend.playedEffects.any { it.effect == SoundEffect.UNDO })
        assertTrue(backend.playedEffects.any { it.effect == SoundEffect.REDO })

        // Bucket rate limiting
        nowMs += 200L
        assertTrue(engine.playBucketFill())
        nowMs += 20L
        assertFalse(engine.playBucketFill())
        nowMs += 100L
        assertTrue(engine.playBucketFill())

        // Level celebration plays LEVEL_COMPLETE and ducks music volume
        val volBeforeCelebration = backend.volumeUpdates.last()
        nowMs += 500L
        assertTrue(engine.playCelebration())
        assertEquals(SoundEffect.LEVEL_COMPLETE, backend.playedEffects.last().effect)
        assertTrue(engine.state.value.isMusicDucked)
        assertTrue(backend.volumeUpdates.last() < volBeforeCelebration)

        engine.release()
        scope.cancel()
    }

    @Test
    fun moodTransitionsAudioFocusAndLifecycleTransitionsBehaveCleanly() {
        val backend = FakeAudioBackend()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = GameAudioEngine(backend = backend, clockMs = { 10_000L }, ownScope = scope)
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.7f, soundVol = 0.8f)

        assertEquals(MusicMood.HOME, engine.state.value.currentMood)
        assertEquals(listOf(MusicMood.HOME), backend.startedMoods)

        // Mood transitions: HOME -> EXPLORE -> STUDIO -> HOME
        engine.setMusicMood(MusicMood.EXPLORE)
        engine.setMusicMood(MusicMood.EXPLORE) // no-op duplicate
        engine.setMusicMood(MusicMood.STUDIO)
        engine.setMusicMood(MusicMood.HOME)
        assertEquals(
            listOf(MusicMood.HOME, MusicMood.EXPLORE, MusicMood.STUDIO, MusicMood.HOME),
            backend.startedMoods
        )

        // Background / foreground lifecycle
        engine.onForegroundChanged(false)
        assertFalse(engine.state.value.isMusicPlaying)
        assertTrue(backend.pauseCount >= 1)
        assertTrue(backend.focusAbandonCount >= 1)

        engine.onForegroundChanged(true)
        assertTrue(engine.state.value.isMusicPlaying)
        assertEquals(AudioFocusState.GAINED, engine.state.value.audioFocusState)

        // Transient ducking reduces music volume cleanly and GAIN restores it
        val normalVolume = backend.volumeUpdates.last()
        engine.onAudioFocusChanged(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertEquals(AudioFocusState.DUCKED, engine.state.value.audioFocusState)
        assertTrue(backend.volumeUpdates.last() < normalVolume)

        engine.onAudioFocusChanged(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(AudioFocusState.GAINED, engine.state.value.audioFocusState)
        assertEquals(normalVolume, backend.volumeUpdates.last(), 0.001f)

        // Transient loss pauses, then GAIN resumes
        engine.onAudioFocusChanged(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertFalse(engine.state.value.isMusicPlaying)
        engine.onAudioFocusChanged(AudioManager.AUDIOFOCUS_GAIN)
        assertTrue(engine.state.value.isMusicPlaying)

        // Permanent loss pauses & abandons focus
        engine.onAudioFocusChanged(AudioManager.AUDIOFOCUS_LOSS)
        assertEquals(AudioFocusState.LOST, engine.state.value.audioFocusState)
        assertFalse(engine.state.value.isMusicPlaying)

        engine.release()
        scope.cancel()
    }

    @Test
    fun regionCompletionAudio_suppressesCharacterHappyForScenicPagesWhilePreservingSparkleAndCharacterReactions() = kotlinx.coroutines.runBlocking {
        var nowMs = 20_000L
        val backend = FakeAudioBackend()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = GameAudioEngine(backend = backend, clockMs = { nowMs }, ownScope = scope)
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.7f, soundVol = 0.85f)

        // 1. Scenic pages (fantasy_castle, fantasy_mushroom) must NOT play CHARACTER_REACTION, only REGION_COMPLETE
        assertTrue(
            engine.playRegionComplete(
                withCharacterReaction = com.example.coloring.IllustrationCatalog.hasCharacter("fantasy_castle")
            )
        )
        kotlinx.coroutines.delay(220L)
        nowMs += 300L
        assertTrue(
            engine.playRegionComplete(
                withCharacterReaction = com.example.coloring.IllustrationCatalog.hasCharacter("fantasy_mushroom")
            )
        )
        kotlinx.coroutines.delay(220L)

        assertEquals(2, backend.playedEffects.count { it.effect == SoundEffect.REGION_COMPLETE })
        assertEquals(0, backend.playedEffects.count { it.effect == SoundEffect.CHARACTER_REACTION })

        // 2. Character pages (animals_leo, animals_panda) MUST play both REGION_COMPLETE and staggered CHARACTER_REACTION
        nowMs += 500L
        assertTrue(
            engine.playRegionComplete(
                withCharacterReaction = com.example.coloring.IllustrationCatalog.hasCharacter("animals_leo")
            )
        )
        kotlinx.coroutines.delay(220L)
        nowMs += 500L
        assertTrue(
            engine.playRegionComplete(
                withCharacterReaction = com.example.coloring.IllustrationCatalog.hasCharacter("animals_panda")
            )
        )
        kotlinx.coroutines.delay(220L)

        assertEquals(4, backend.playedEffects.count { it.effect == SoundEffect.REGION_COMPLETE })
        assertEquals(2, backend.playedEffects.count { it.effect == SoundEffect.CHARACTER_REACTION })

        // 3. Level completion audio remains unchanged for scenic pages
        nowMs += 600L
        assertTrue(engine.playCelebration())
        assertEquals(SoundEffect.LEVEL_COMPLETE, backend.playedEffects.last().effect)

        engine.release()
        scope.cancel()
        Unit
    }

    @Test
    fun eraserStroke_playsDistinctThrottledSoundAndRespectsSfxMuteWithoutAffectingMusic() {
        var nowMs = 30_000L
        val backend = FakeAudioBackend()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = GameAudioEngine(backend = backend, clockMs = { nowMs }, ownScope = scope)
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.7f, soundVol = 0.85f)

        // Preloaded alongside all other sound effects
        assertTrue(backend.preloaded.contains(SoundEffect.ERASER_STROKE))

        // Rapid eraser movements inside minIntervalMs (230ms) throttle cleanly to one play
        assertTrue(engine.playEraserStroke())
        nowMs += 40L
        assertFalse(engine.playEraserStroke())
        nowMs += 120L
        assertFalse(engine.playEraserStroke())
        // Advance past 230ms -> allowed again with subtle pitch variation
        nowMs += 100L
        assertTrue(engine.playEraserStroke())
        val eraserPlays = backend.playedEffects.filter { it.effect == SoundEffect.ERASER_STROKE }
        assertEquals(2, eraserPlays.size)
        assertTrue(eraserPlays[0].rate != eraserPlays[1].rate)

        // Distinct gain and pitch from brush stroke
        nowMs += 300L
        assertTrue(engine.playBrushStroke())
        val brushPlay = backend.playedEffects.last { it.effect == SoundEffect.BRUSH_STROKE }
        assertTrue(eraserPlays[0].volume < brushPlay.volume)
        assertTrue(eraserPlays[0].rate > brushPlay.rate)

        // Muting SFX suppresses eraser and toggle sounds without stopping music
        nowMs += 500L
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = false, musicVol = 0.7f, soundVol = 0.85f)
        assertTrue(engine.state.value.isMusicPlaying)
        assertFalse(engine.playEraserStroke())
        assertFalse(engine.playToggle(false))
        assertEquals(2, backend.playedEffects.count { it.effect == SoundEffect.ERASER_STROKE })

        // Disabling music alone leaves eraser SFX working
        nowMs += 500L
        engine.applySettings(isMusicEnabled = false, isSoundEnabled = true, musicVol = 0.7f, soundVol = 0.85f)
        assertFalse(engine.state.value.isMusicPlaying)
        assertTrue(engine.playEraserStroke())
        assertEquals(3, backend.playedEffects.count { it.effect == SoundEffect.ERASER_STROKE })

        engine.release()
        scope.cancel()
    }
}
