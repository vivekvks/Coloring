package com.example.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RawRes
import com.example.R
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.EnumMap
import java.util.IdentityHashMap
import kotlin.math.abs

enum class MusicMood(@RawRes val rawResId: Int) {
    HOME(R.raw.bgm_home),
    EXPLORE(R.raw.bgm_explore),
    STUDIO(R.raw.bgm_studio)
}

enum class SoundEffect(
    @RawRes val rawResId: Int,
    val minIntervalMs: Long,
    val baseGain: Float
) {
    UI_TAP(R.raw.sfx_ui_tap, 50L, 0.36f),
    TOGGLE_ON(R.raw.sfx_toggle_on, 60L, 0.38f),
    TOGGLE_OFF(R.raw.sfx_toggle_off, 60L, 0.36f),
    COLOR_SELECT(R.raw.sfx_color_pop, 45L, 0.44f),
    BRUSH_STROKE(R.raw.sfx_brush_soft, 210L, 0.24f),
    ERASER_STROKE(R.raw.sfx_brush_soft, 230L, 0.19f),
    BUCKET_FILL(R.raw.sfx_bucket_magic, 80L, 0.48f),
    UNDO(R.raw.sfx_undo, 65L, 0.40f),
    REDO(R.raw.sfx_redo, 65L, 0.40f),
    REGION_COMPLETE(R.raw.sfx_region_sparkle, 160L, 0.50f),
    CHARACTER_REACTION(R.raw.sfx_character_happy, 220L, 0.50f),
    SAVE_SUCCESS(R.raw.sfx_save_chime, 120L, 0.45f),
    LEVEL_COMPLETE(R.raw.sfx_level_complete, 450L, 0.65f)
}

enum class AudioFocusState {
    NONE,
    GAINED,
    TRANSIENT_LOST,
    DUCKED,
    LOST
}

data class AudioEngineState(
    val musicEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val musicVolume: Float = 0.65f,
    val soundVolume: Float = 0.85f,
    val isForeground: Boolean = true,
    val currentMood: MusicMood = MusicMood.HOME,
    val audioFocusState: AudioFocusState = AudioFocusState.NONE,
    val isMusicPlaying: Boolean = false,
    val isMusicDucked: Boolean = false,
    val preloadedSfxCount: Int = 0,
    val isReleased: Boolean = false
)

internal interface MusicPlayerHandle {
    val isPlaying: Boolean
    fun setVolume(volume: Float)
    fun start()
    fun pause()
    fun stop()
    fun release()
}

internal interface MusicPlayerFactory {
    /**
     * Potentially blocking music preparation. Always invoked off the Main thread.
     * Should check [isCancelled] before/after expensive calls and clean up if cancelled.
     */
    fun prepareLooping(
        mood: MusicMood,
        attributes: AudioAttributes,
        isCancelled: () -> Boolean
    ): MusicPlayerHandle?
}

internal interface SoundPoolHandle {
    fun load(context: Context, @RawRes rawResId: Int): Int
    fun play(soundId: Int, volume: Float, rate: Float)
    fun release()
}

internal interface AudioPlatformBackend {
    fun preloadEffects(effects: List<SoundEffect>)
    fun playEffect(effect: SoundEffect, volume: Float, rate: Float)
    fun startOrSwitchMusic(mood: MusicMood, targetVolume: Float, fadeInMs: Long)
    fun setMusicVolume(volume: Float)
    fun pauseMusic()
    fun resumeMusic(targetVolume: Float)
    fun stopMusic(fadeOutMs: Long)
    fun requestAudioFocus(listener: AudioManager.OnAudioFocusChangeListener): Boolean
    fun abandonAudioFocus(listener: AudioManager.OnAudioFocusChangeListener)
    fun setBecomingNoisyListener(listener: (() -> Unit)?) {}
    fun release()
}

private class AndroidMusicPlayerHandle(
    private val player: MediaPlayer
) : MusicPlayerHandle {
    override val isPlaying: Boolean
        get() = runCatching { player.isPlaying }.getOrDefault(false)

    override fun setVolume(volume: Float) {
        val safe = volume.coerceIn(0f, 1f)
        player.setVolume(safe, safe)
    }

    override fun start() {
        player.start()
    }

    override fun pause() {
        player.pause()
    }

    override fun stop() {
        player.stop()
    }

    override fun release() {
        player.release()
    }
}

private class AndroidMusicPlayerFactory(
    private val appContext: Context
) : MusicPlayerFactory {
    override fun prepareLooping(
        mood: MusicMood,
        attributes: AudioAttributes,
        isCancelled: () -> Boolean
    ): MusicPlayerHandle? {
        if (isCancelled()) return null
        var rawPlayer: MediaPlayer? = null
        return try {
            val player = MediaPlayer()
            rawPlayer = player
            player.setAudioAttributes(attributes)
            val afd = appContext.resources.openRawResourceFd(mood.rawResId) ?: run {
                runCatching { player.release() }
                return null
            }
            afd.use {
                player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            if (isCancelled()) {
                runCatching { player.release() }
                return null
            }
            player.isLooping = true
            player.prepare()
            if (isCancelled()) {
                runCatching { player.release() }
                return null
            }
            AndroidMusicPlayerHandle(player)
        } catch (_: Throwable) {
            runCatching { rawPlayer?.release() }
            null
        }
    }
}

private class AndroidSoundPoolHandle(
    private val pool: SoundPool
) : SoundPoolHandle {
    private val loadedSoundIds = HashSet<Int>()

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(loadedSoundIds) {
                    loadedSoundIds.add(sampleId)
                }
            }
        }
    }

    override fun load(context: Context, rawResId: Int): Int {
        val id = pool.load(context, rawResId, 1)
        if (id > 0) {
            // Mark immediately usable as well; SoundPool safely ignores unready plays during decode.
            synchronized(loadedSoundIds) {
                loadedSoundIds.add(id)
            }
        }
        return id
    }

    override fun play(soundId: Int, volume: Float, rate: Float) {
        val safeVol = volume.coerceIn(0f, 1f)
        val safeRate = rate.coerceIn(0.5f, 2.0f)
        pool.play(soundId, safeVol, safeVol, 1, 0, safeRate)
    }

    override fun release() {
        synchronized(loadedSoundIds) {
            loadedSoundIds.clear()
        }
        pool.release()
    }

    companion object {
        fun create(maxStreams: Int, attributes: AudioAttributes): SoundPoolHandle? {
            return runCatching {
                val pool = SoundPool.Builder()
                    .setMaxStreams(maxStreams)
                    .setAudioAttributes(attributes)
                    .build()
                AndroidSoundPoolHandle(pool)
            }.getOrNull()
        }
    }
}

/**
 * Android audio platform backend with off-main music preparation, tracked crossfade jobs,
 * single-owner player release guards, volume-accurate fade-outs, and headphone-disconnect handling.
 *
 * Threading model:
 * - All mutable state is guarded by [stateLock] (never held across delays or blocking I/O).
 * - Blocking [MusicPlayerFactory.prepareLooping] runs strictly on [ioDispatcher].
 * - Fade volume stepping runs on [mainDispatcher] and re-checks release state under [stateLock].
 * - [release] cancels all tracked jobs and releases all players and SoundPool synchronously
 *   without blocking on in-flight preparation; stale prepare results self-release on [ioDispatcher].
 */
internal class AndroidAudioBackend(
    context: Context,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val musicPlayerFactory: MusicPlayerFactory = AndroidMusicPlayerFactory(context.applicationContext),
    private val soundPoolFactory: (AudioAttributes) -> SoundPoolHandle? = { attrs ->
        AndroidSoundPoolHandle.create(MAX_SFX_STREAMS, attrs)
    }
) : AudioPlatformBackend {

    private class TrackedPlayer(
        val handle: MusicPlayerHandle,
        var currentVolume: Float = 0f,
        var released: Boolean = false
    ) {
        fun setVolume(volume: Float) {
            if (released) return
            val safe = volume.coerceIn(0f, 1f)
            currentVolume = safe
            runCatching { handle.setVolume(safe) }
        }

        fun releaseOnce() {
            if (released) return
            released = true
            runCatching {
                if (handle.isPlaying) {
                    handle.stop()
                }
            }
            runCatching { handle.release() }
        }
    }

    private val appContext = context.applicationContext
    private val audioManager: AudioManager? = runCatching {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }.getOrNull()

    private val sfxAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val musicAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val stateLock = Any()

    private var soundPool: SoundPoolHandle? = null
    private val soundIds = EnumMap<SoundEffect, Int>(SoundEffect::class.java)

    private var activePlayer: TrackedPlayer? = null
    private var activeMood: MusicMood? = null
    private var isPaused: Boolean = false

    private var prepareGeneration: Long = 0L
    private var prepareJob: Job? = null
    private var pendingMood: MusicMood? = null
    private var pendingTargetVolume: Float = 0f
    private var pendingFadeInMs: Long = 0L

    private var fadeInJob: Job? = null
    private var volumeGeneration: Long = 0L
    private val outgoingPlayers = HashSet<TrackedPlayer>()
    private val outgoingFadeJobs = IdentityHashMap<TrackedPlayer, Job>()

    private var focusRequest: AudioFocusRequest? = null
    private var becomingNoisyListener: (() -> Unit)? = null
    private var noisyReceiverRegistered: Boolean = false
    private var isReleased: Boolean = false

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            val callback = synchronized(stateLock) {
                if (isReleased) null else becomingNoisyListener
            }
            callback?.invoke()
        }
    }

    override fun setBecomingNoisyListener(listener: (() -> Unit)?) {
        synchronized(stateLock) {
            becomingNoisyListener = if (isReleased) null else listener
        }
    }

    override fun preloadEffects(effects: List<SoundEffect>) {
        val existingPool = synchronized(stateLock) {
            if (isReleased) return
            soundPool
        }
        if (existingPool != null) return

        val pool = soundPoolFactory(sfxAttributes) ?: return
        var discardPool = false
        synchronized(stateLock) {
            if (isReleased || soundPool != null) {
                discardPool = true
            } else {
                effects.forEach { effect ->
                    runCatching {
                        val id = pool.load(appContext, effect.rawResId)
                        if (id > 0) {
                            soundIds[effect] = id
                        }
                    }
                }
                soundPool = pool
            }
        }
        if (discardPool) {
            runCatching { pool.release() }
        }
    }

    override fun playEffect(effect: SoundEffect, volume: Float, rate: Float) {
        val safeVol = volume.coerceIn(0f, 1f)
        val safeRate = rate.coerceIn(0.5f, 2.0f)
        val (pool, id) = synchronized(stateLock) {
            if (isReleased) return
            val p = soundPool ?: return
            val sId = soundIds[effect] ?: return
            p to sId
        }
        runCatching {
            pool.play(id, safeVol, safeRate)
        }
    }

    override fun startOrSwitchMusic(mood: MusicMood, targetVolume: Float, fadeInMs: Long) {
        val safeTarget = targetVolume.coerceIn(0f, 1f)
        var shouldRegisterNoisy = false
        var shouldLaunchPrepare = false
        var myGen = 0L

        synchronized(stateLock) {
            if (isReleased) return

            val current = activePlayer
            if (current != null && !current.released && activeMood == mood) {
                cancelPendingPrepareLocked()
                fadeInJob?.cancel()
                fadeInJob = null
                volumeGeneration++
                if (isPaused) {
                    current.setVolume(safeTarget)
                    runCatching {
                        if (!current.handle.isPlaying) {
                            current.handle.start()
                        }
                        isPaused = false
                    }
                    shouldRegisterNoisy = true
                } else {
                    current.setVolume(safeTarget)
                }
                return@synchronized
            }

            // If this exact mood is already preparing, just update target volume/fade without restarting I/O.
            if (pendingMood == mood && prepareJob?.isActive == true) {
                pendingTargetVolume = safeTarget
                pendingFadeInMs = fadeInMs
                return
            }

            cancelPendingPrepareLocked()
            myGen = ++prepareGeneration
            pendingMood = mood
            pendingTargetVolume = safeTarget
            pendingFadeInMs = fadeInMs
            shouldLaunchPrepare = true
        }

        if (shouldRegisterNoisy) {
            registerBecomingNoisyReceiver()
        }

        if (shouldLaunchPrepare) {
            val job = scope.launch(ioDispatcher) {
                prepareAndActivateMood(mood = mood, myGen = myGen)
            }
            synchronized(stateLock) {
                if (!isReleased && prepareGeneration == myGen) {
                    prepareJob = job
                } else {
                    job.cancel()
                }
            }
        }
    }

    private suspend fun prepareAndActivateMood(mood: MusicMood, myGen: Long) {
        val isCancelledCheck = {
            synchronized(stateLock) {
                isReleased || myGen != prepareGeneration
            }
        }
        if (isCancelledCheck()) return

        val preparedHandle = musicPlayerFactory.prepareLooping(
            mood = mood,
            attributes = musicAttributes,
            isCancelled = isCancelledCheck
        ) ?: run {
            synchronized(stateLock) {
                if (myGen == prepareGeneration) {
                    pendingMood = null
                    prepareJob = null
                }
            }
            return
        }

        val tracked = TrackedPlayer(preparedHandle)
        var outgoing: TrackedPlayer? = null
        var targetVol = 0f
        var fadeInDuration = 0L
        var acceptedVolumeGen = 0L
        var accepted = false
        var shouldRegisterNoisy = false

        synchronized(stateLock) {
            if (!isReleased && myGen == prepareGeneration) {
                accepted = true
                targetVol = pendingTargetVolume
                fadeInDuration = pendingFadeInMs
                pendingMood = null
                prepareJob = null

                val prevPlayer = activePlayer
                val prevMood = activeMood
                val prevPaused = isPaused

                fadeInJob?.cancel()
                fadeInJob = null
                acceptedVolumeGen = ++volumeGeneration
                activePlayer = tracked
                activeMood = mood
                isPaused = false

                val startVol = if (fadeInDuration > 0L) minOf(INITIAL_FADE_IN_VOL, targetVol) else targetVol
                tracked.setVolume(startVol)
                val started = runCatching {
                    tracked.handle.start()
                    true
                }.getOrDefault(false)
                if (!started) {
                    // Restore previous active player instead of leaking or dropping it.
                    activePlayer = prevPlayer
                    activeMood = prevMood
                    isPaused = prevPaused
                    accepted = false
                } else {
                    if (prevPlayer != null && !prevPlayer.released) {
                        outgoingPlayers.add(prevPlayer)
                        outgoing = prevPlayer
                    }
                    shouldRegisterNoisy = true
                }
            }
        }

        if (!accepted) {
            tracked.releaseOnce()
            return
        }

        if (shouldRegisterNoisy) {
            registerBecomingNoisyReceiver()
        }

        val outgoingPlayer = outgoing
        if (outgoingPlayer != null) {
            launchFadeOutAndRelease(outgoingPlayer, CROSSFADE_OUT_MS)
        }

        if (fadeInDuration > 0L && targetVol > 0f) {
            val shouldStartFade = synchronized(stateLock) {
                !isReleased && activePlayer === tracked && !isPaused && volumeGeneration == acceptedVolumeGen
            }
            if (!shouldStartFade) return

            val job = scope.launch(mainDispatcher) {
                val steps = FADE_IN_STEPS
                val stepMs = (fadeInDuration / steps).coerceAtLeast(MIN_FADE_STEP_MS)
                val startVol = minOf(INITIAL_FADE_IN_VOL, targetVol)
                for (i in 1..steps) {
                    delay(stepMs)
                    val shouldContinue = synchronized(stateLock) {
                        if (isReleased ||
                            activePlayer !== tracked ||
                            tracked.released ||
                            isPaused ||
                            volumeGeneration != acceptedVolumeGen
                        ) {
                            false
                        } else {
                            val fraction = i.toFloat() / steps
                            val nextVol = startVol + (targetVol - startVol) * fraction
                            tracked.setVolume(nextVol)
                            true
                        }
                    }
                    if (!shouldContinue) return@launch
                }
                synchronized(stateLock) {
                    if (activePlayer === tracked && volumeGeneration == acceptedVolumeGen) {
                        fadeInJob = null
                    }
                }
            }
            synchronized(stateLock) {
                if (!isReleased &&
                    activePlayer === tracked &&
                    !isPaused &&
                    volumeGeneration == acceptedVolumeGen
                ) {
                    fadeInJob = job
                } else {
                    job.cancel()
                }
            }
        }
    }

    override fun setMusicVolume(volume: Float) {
        val safeVol = volume.coerceIn(0f, 1f)
        synchronized(stateLock) {
            if (isReleased) return
            // Keep pending preparation aligned with latest requested volume.
            if (pendingMood != null) {
                pendingTargetVolume = safeVol
            }
            // Cancel any active fade-in so its next step does not jump over the new target volume.
            fadeInJob?.cancel()
            fadeInJob = null
            volumeGeneration++
            activePlayer?.setVolume(safeVol)
        }
    }

    override fun pauseMusic() {
        var shouldUnregisterNoisy = false
        synchronized(stateLock) {
            if (isReleased) return
            cancelPendingPrepareLocked()
            fadeInJob?.cancel()
            fadeInJob = null
            val player = activePlayer
            if (player != null && !player.released) {
                runCatching {
                    if (player.handle.isPlaying) {
                        player.handle.pause()
                    }
                    isPaused = true
                }
            }
            if (noisyReceiverRegistered) {
                shouldUnregisterNoisy = true
            }
        }
        if (shouldUnregisterNoisy) {
            unregisterBecomingNoisyReceiver()
        }
    }

    override fun resumeMusic(targetVolume: Float) {
        val safeVol = targetVolume.coerceIn(0f, 1f)
        var shouldRegisterNoisy = false
        synchronized(stateLock) {
            if (isReleased) return
            val player = activePlayer ?: return
            if (player.released) return
            fadeInJob?.cancel()
            fadeInJob = null
            volumeGeneration++
            player.setVolume(safeVol)
            runCatching {
                if (!player.handle.isPlaying) {
                    player.handle.start()
                }
                isPaused = false
                shouldRegisterNoisy = true
            }
        }
        if (shouldRegisterNoisy) {
            registerBecomingNoisyReceiver()
        }
    }

    override fun stopMusic(fadeOutMs: Long) {
        var detachedPlayer: TrackedPlayer? = null
        var shouldUnregisterNoisy = false
        synchronized(stateLock) {
            if (isReleased) return
            cancelPendingPrepareLocked()
            fadeInJob?.cancel()
            fadeInJob = null
            val player = activePlayer
            activePlayer = null
            activeMood = null
            isPaused = false
            if (player != null && !player.released) {
                detachedPlayer = player
                if (fadeOutMs > 0L && player.currentVolume > 0f) {
                    outgoingPlayers.add(player)
                }
            }
            if (noisyReceiverRegistered) {
                shouldUnregisterNoisy = true
            }
        }
        if (shouldUnregisterNoisy) {
            unregisterBecomingNoisyReceiver()
        }
        val toStop = detachedPlayer ?: return
        if (fadeOutMs <= 0L || toStop.currentVolume <= 0f) {
            toStop.releaseOnce()
        } else {
            launchFadeOutAndRelease(toStop, fadeOutMs)
        }
    }

    private fun launchFadeOutAndRelease(player: TrackedPlayer, durationMs: Long) {
        val job = scope.launch(mainDispatcher) {
            val startVol = synchronized(stateLock) {
                if (isReleased || player.released) return@launch
                player.currentVolume
            }
            if (startVol > 0f) {
                val steps = FADE_OUT_STEPS
                val stepMs = (durationMs / steps).coerceAtLeast(MIN_FADE_OUT_STEP_MS)
                for (i in steps - 1 downTo 0) {
                    delay(stepMs)
                    val shouldContinue = synchronized(stateLock) {
                        if (isReleased || player.released) {
                            false
                        } else {
                            val factor = i.toFloat() / steps
                            player.setVolume(startVol * factor)
                            true
                        }
                    }
                    if (!shouldContinue) return@launch
                }
            }
            val shouldRelease = synchronized(stateLock) {
                outgoingFadeJobs.remove(player)
                outgoingPlayers.remove(player) && !player.released
            }
            if (shouldRelease) {
                player.releaseOnce()
            }
        }
        synchronized(stateLock) {
            if (!isReleased && !player.released && outgoingPlayers.contains(player)) {
                outgoingFadeJobs[player] = job
            } else {
                job.cancel()
            }
        }
    }

    private fun cancelPendingPrepareLocked() {
        prepareGeneration++
        pendingMood = null
        prepareJob?.cancel()
        prepareJob = null
    }

    private fun registerBecomingNoisyReceiver() {
        val shouldRegister = synchronized(stateLock) {
            if (isReleased || noisyReceiverRegistered || isPaused || activePlayer == null) {
                false
            } else {
                noisyReceiverRegistered = true
                true
            }
        }
        if (!shouldRegister) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        val registered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(
                    becomingNoisyReceiver,
                    filter,
                    Context.RECEIVER_NOT_EXPORTED
                )
            } else {
                appContext.registerReceiver(becomingNoisyReceiver, filter)
            }
            true
        }.getOrDefault(false)
        if (!registered) {
            synchronized(stateLock) {
                noisyReceiverRegistered = false
            }
        }
    }

    private fun unregisterBecomingNoisyReceiver() {
        val shouldUnregister = synchronized(stateLock) {
            if (!noisyReceiverRegistered) {
                false
            } else {
                noisyReceiverRegistered = false
                true
            }
        }
        if (!shouldUnregister) return
        runCatching {
            appContext.unregisterReceiver(becomingNoisyReceiver)
        }
    }

    override fun requestAudioFocus(listener: AudioManager.OnAudioFocusChangeListener): Boolean {
        val manager = audioManager ?: return true
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = synchronized(stateLock) {
                    focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(musicAttributes)
                        .setAcceptsDelayedFocusGain(true)
                        .setOnAudioFocusChangeListener(listener)
                        .build()
                        .also { focusRequest = it }
                }
                manager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                manager.requestAudioFocus(
                    listener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        }.getOrDefault(true)
    }

    override fun abandonAudioFocus(listener: AudioManager.OnAudioFocusChangeListener) {
        val manager = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = synchronized(stateLock) { focusRequest }
                req?.let { manager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                manager.abandonAudioFocus(listener)
            }
        }
    }

    override fun release() {
        val playerToRelease: TrackedPlayer?
        val outgoingToRelease: List<TrackedPlayer>
        val poolToRelease: SoundPoolHandle?
        val shouldUnregisterNoisy: Boolean

        synchronized(stateLock) {
            if (isReleased) return
            isReleased = true

            cancelPendingPrepareLocked()
            fadeInJob?.cancel()
            fadeInJob = null

            outgoingFadeJobs.values.forEach { it.cancel() }
            outgoingFadeJobs.clear()

            playerToRelease = activePlayer
            activePlayer = null
            activeMood = null
            isPaused = false

            outgoingToRelease = outgoingPlayers.toList()
            outgoingPlayers.clear()

            poolToRelease = soundPool
            soundPool = null
            soundIds.clear()

            becomingNoisyListener = null
            shouldUnregisterNoisy = noisyReceiverRegistered
            noisyReceiverRegistered = false
        }

        if (shouldUnregisterNoisy) {
            runCatching { appContext.unregisterReceiver(becomingNoisyReceiver) }
        }
        playerToRelease?.releaseOnce()
        outgoingToRelease.forEach { it.releaseOnce() }
        runCatching { poolToRelease?.release() }
        scope.cancel()
    }

    companion object {
        private const val MAX_SFX_STREAMS = 4
        private const val INITIAL_FADE_IN_VOL = 0.01f
        private const val CROSSFADE_OUT_MS = 260L
        private const val FADE_IN_STEPS = 8
        private const val FADE_OUT_STEPS = 6
        private const val MIN_FADE_STEP_MS = 16L
        private const val MIN_FADE_OUT_STEP_MS = 15L
    }
}

/**
 * Child-friendly game audio engine managing preloaded SoundPool SFX (with rate limiting)
 * and seamless mood-based background music with Android audio focus & lifecycle support.
 */
class GameAudioEngine internal constructor(
    private val backend: AudioPlatformBackend,
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val ownScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {

    constructor(context: Context) : this(
        backend = AndroidAudioBackend(
            context = context,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        ),
        clockMs = { SystemClock.elapsedRealtime() }
    )

    private val lock = Any()
    private val lastPlayedMs = EnumMap<SoundEffect, Long>(SoundEffect::class.java)

    private val _state = MutableStateFlow(AudioEngineState())
    val state: StateFlow<AudioEngineState> = _state.asStateFlow()

    @Volatile
    private var musicEnabled: Boolean = true

    @Volatile
    private var soundEnabled: Boolean = true

    @Volatile
    private var musicVolume: Float = 0.65f

    @Volatile
    private var soundVolume: Float = 0.85f

    @Volatile
    private var isForeground: Boolean = true

    @Volatile
    private var currentMood: MusicMood = MusicMood.HOME

    @Volatile
    private var audioFocusState: AudioFocusState = AudioFocusState.NONE

    @Volatile
    private var focusDucked: Boolean = false

    @Volatile
    private var sfxDucked: Boolean = false

    @Volatile
    private var isReleased: Boolean = false

    private var sfxDuckJob: Job? = null
    private var staggerJob: Job? = null
    private var brushVariantIndex: Int = 0
    private var eraserVariantIndex: Int = 0
    private var hasAppliedMusicGain: Boolean = false
    private var lastAppliedMusicGain: Float = -1f
    private var hasDispatchedMusicVolume: Boolean = false
    private var lastMusicVolumeDispatchMs: Long = 0L
    private var hasPublishedSoundVolume: Boolean = false
    private var lastSoundVolumePublishMs: Long = 0L
    private var musicPlayerActive: Boolean = false

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        onAudioFocusChanged(focusChange)
    }

    init {
        backend.setBecomingNoisyListener {
            onAudioBecomingNoisy()
        }
        backend.preloadEffects(SoundEffect.entries)
        publishStateLocked(preloadedCount = SoundEffect.entries.size)
    }

    fun applySettings(
        isMusicEnabled: Boolean,
        isSoundEnabled: Boolean,
        musicVol: Float,
        soundVol: Float
    ) {
        synchronized(lock) {
            if (isReleased) return
            val wasMusicEnabled = this.musicEnabled
            this.musicEnabled = isMusicEnabled
            this.soundEnabled = isSoundEnabled
            this.musicVolume = musicVol.coerceIn(0f, 1f)
            this.soundVolume = soundVol.coerceIn(0f, 1f)

            // Explicit user re-enable resets permanent AUDIOFOCUS_LOSS so we re-request cleanly.
            if (!wasMusicEnabled && isMusicEnabled && audioFocusState == AudioFocusState.LOST) {
                audioFocusState = AudioFocusState.NONE
            }
            reconcileMusicLocked(fadeInMs = 280L)
        }
    }

    /**
     * Live slider drag update for music volume.
     * Throttles backend JNI volume writes and state publications, and avoids stopping playback
     * or abandoning/reacquiring audio focus when dragging across zero volume.
     */
    fun previewMusicVolume(volume: Float) {
        updateMusicVolumeInternal(volume = volume, isFinal = false)
    }

    /**
     * Final music volume commit (e.g. on slider release or direct ViewModel setter).
     */
    fun setMusicVolume(volume: Float) {
        updateMusicVolumeInternal(volume = volume, isFinal = true)
    }

    private fun updateMusicVolumeInternal(volume: Float, isFinal: Boolean) {
        val clamped = volume.coerceIn(0f, 1f)
        synchronized(lock) {
            if (isReleased) return
            val previousVolume = this.musicVolume
            this.musicVolume = clamped

            val isEndpoint = clamped == 0f || clamped == 1f
            val volumeChanged = abs(clamped - previousVolume) >= VOLUME_EPSILON
            val now = clockMs()
            val throttleElapsed = !hasDispatchedMusicVolume ||
                (now - lastMusicVolumeDispatchMs) >= VOLUME_PREVIEW_THROTTLE_MS

            if (!isFinal && !isEndpoint && !throttleElapsed) {
                return
            }

            if (canAdjustActiveMusicLocked()) {
                val targetGain = effectiveMusicVolumeLocked()
                val shouldDispatchBackend = !hasAppliedMusicGain ||
                    abs(targetGain - lastAppliedMusicGain) >= VOLUME_GAIN_EPSILON

                if (!musicPlayerActive && clamped > 0.01f) {
                    if (isFinal) {
                        reconcileMusicLocked(fadeInMs = 220L)
                        return
                    }
                    // During drag, defer full player prepare until user releases if player wasn't active yet.
                } else if (shouldDispatchBackend) {
                    backend.setMusicVolume(targetGain)
                    lastAppliedMusicGain = targetGain
                    hasAppliedMusicGain = true
                    lastMusicVolumeDispatchMs = now
                    hasDispatchedMusicVolume = true
                }
            }

            val publishedDelta = abs(clamped - _state.value.musicVolume)
            if (isFinal || isEndpoint || publishedDelta >= VOLUME_EPSILON) {
                if (publishedDelta >= VOLUME_EPSILON) {
                    publishStateLocked(isPlaying = musicPlayerActive && canPlayMusicNowLocked())
                    lastMusicVolumeDispatchMs = now
                    hasDispatchedMusicVolume = true
                } else if (isFinal && musicPlayerActive && canPlayMusicNowLocked() && !_state.value.isMusicPlaying) {
                    publishStateLocked(isPlaying = true)
                }
            }
        }
    }

    /**
     * Live slider drag update for SFX volume. Never touches MediaPlayer or audio focus.
     */
    fun previewSoundVolume(volume: Float) {
        updateSoundVolumeInternal(volume = volume, isFinal = false)
    }

    /**
     * Final SFX volume commit. Never touches MediaPlayer or audio focus.
     */
    fun setSoundVolume(volume: Float) {
        updateSoundVolumeInternal(volume = volume, isFinal = true)
    }

    private fun updateSoundVolumeInternal(volume: Float, isFinal: Boolean) {
        val clamped = volume.coerceIn(0f, 1f)
        synchronized(lock) {
            if (isReleased) return
            this.soundVolume = clamped
            val publishedDelta = abs(clamped - _state.value.soundVolume)
            if (publishedDelta < VOLUME_EPSILON && !isFinal) return
            val isEndpoint = clamped == 0f || clamped == 1f
            val now = clockMs()
            val throttleElapsed = !hasPublishedSoundVolume ||
                (now - lastSoundVolumePublishMs) >= VOLUME_PREVIEW_THROTTLE_MS
            if (!isFinal && !isEndpoint && !throttleElapsed) return
            if (publishedDelta >= VOLUME_EPSILON) {
                publishStateLocked()
                lastSoundVolumePublishMs = now
                hasPublishedSoundVolume = true
            }
        }
    }

    fun setMusicMood(mood: MusicMood) {
        synchronized(lock) {
            if (isReleased || currentMood == mood) return
            currentMood = mood
            reconcileMusicLocked(fadeInMs = 340L)
        }
    }

    fun onForegroundChanged(foreground: Boolean) {
        synchronized(lock) {
            if (isReleased) return
            isForeground = foreground
            if (!foreground) {
                sfxDuckJob?.cancel()
                sfxDuckJob = null
                staggerJob?.cancel()
                staggerJob = null
                sfxDucked = false
                backend.pauseMusic()
                hasAppliedMusicGain = false
                backend.abandonAudioFocus(audioFocusListener)
                if (audioFocusState != AudioFocusState.LOST) {
                    audioFocusState = AudioFocusState.NONE
                }
                publishStateLocked(isPlaying = false)
            } else {
                if (audioFocusState == AudioFocusState.LOST) {
                    audioFocusState = AudioFocusState.NONE
                }
                reconcileMusicLocked(fadeInMs = 260L)
            }
        }
    }

    fun onAudioFocusChanged(focusChange: Int) {
        synchronized(lock) {
            if (isReleased) return
            when (focusChange) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    if (!isForeground) {
                        // Do not claim active focus or restart music while backgrounded.
                        audioFocusState = AudioFocusState.NONE
                        focusDucked = false
                        backend.pauseMusic()
                        hasAppliedMusicGain = false
                        publishStateLocked(isPlaying = false)
                        return
                    }
                    audioFocusState = AudioFocusState.GAINED
                    focusDucked = false
                    reconcileMusicLocked(fadeInMs = 220L)
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    audioFocusState = AudioFocusState.TRANSIENT_LOST
                    focusDucked = false
                    backend.pauseMusic()
                    hasAppliedMusicGain = false
                    publishStateLocked(isPlaying = false)
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    audioFocusState = AudioFocusState.DUCKED
                    focusDucked = true
                    val targetGain = effectiveMusicVolumeLocked()
                    backend.setMusicVolume(targetGain)
                    lastAppliedMusicGain = targetGain
                    hasAppliedMusicGain = true
                    publishStateLocked(isPlaying = canPlayMusicNowLocked())
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    audioFocusState = AudioFocusState.LOST
                    focusDucked = false
                    backend.pauseMusic()
                    hasAppliedMusicGain = false
                    backend.abandonAudioFocus(audioFocusListener)
                    publishStateLocked(isPlaying = false)
                }
            }
        }
    }

    fun onAudioBecomingNoisy() {
        synchronized(lock) {
            if (isReleased) return
            audioFocusState = AudioFocusState.TRANSIENT_LOST
            focusDucked = false
            backend.pauseMusic()
            hasAppliedMusicGain = false
            publishStateLocked(isPlaying = false)
        }
    }

    fun playButtonTap(): Boolean = triggerEffect(SoundEffect.UI_TAP)

    fun playWorldOpen(): Boolean = triggerEffect(SoundEffect.UI_TAP, rate = 1.12f)

    fun playToggle(enabled: Boolean): Boolean =
        triggerEffect(if (enabled) SoundEffect.TOGGLE_ON else SoundEffect.TOGGLE_OFF)

    fun playColorSelect(swatchIndex: Int = 0): Boolean {
        val scaleRates = COLOR_POP_RATES
        val rate = scaleRates[swatchIndex.mod(scaleRates.size)]
        return triggerEffect(SoundEffect.COLOR_SELECT, rate = rate)
    }

    fun playBrushStroke(): Boolean {
        val rate = BRUSH_RATES[brushVariantIndex % BRUSH_RATES.size]
        brushVariantIndex++
        return triggerEffect(SoundEffect.BRUSH_STROKE, rate = rate)
    }

    fun playEraserStroke(): Boolean {
        val rate = ERASER_RATES[eraserVariantIndex % ERASER_RATES.size]
        eraserVariantIndex++
        return triggerEffect(SoundEffect.ERASER_STROKE, rate = rate)
    }

    fun playBucketFill(): Boolean = triggerEffect(SoundEffect.BUCKET_FILL)

    fun playUndo(): Boolean = triggerEffect(SoundEffect.UNDO)

    fun playRedo(): Boolean = triggerEffect(SoundEffect.REDO)

    fun playRegionComplete(withCharacterReaction: Boolean = false): Boolean {
        val played = triggerEffect(SoundEffect.REGION_COMPLETE)
        if (played) {
            duckMusicTemporarily(durationMs = 520L)
            if (withCharacterReaction) {
                synchronized(lock) {
                    if (isReleased || !isForeground) return played
                    staggerJob?.cancel()
                    staggerJob = ownScope.launch {
                        delay(120L)
                        synchronized(lock) {
                            if (isReleased || !isForeground) return@launch
                            staggerJob = null
                            playCharacterReaction()
                        }
                    }
                }
            }
        }
        return played
    }

    fun playCharacterReaction(): Boolean = triggerEffect(SoundEffect.CHARACTER_REACTION)

    fun playLeoCheer(): Boolean = playCharacterReaction()

    fun playSaveSuccess(): Boolean = triggerEffect(SoundEffect.SAVE_SUCCESS)

    fun playCelebration(): Boolean {
        val played = triggerEffect(SoundEffect.LEVEL_COMPLETE)
        if (played) {
            duckMusicTemporarily(durationMs = 1100L)
        }
        return played
    }

    private fun triggerEffect(effect: SoundEffect, rate: Float = 1.0f): Boolean {
        synchronized(lock) {
            if (isReleased || !soundEnabled || soundVolume <= 0.01f) return false
            val now = clockMs()
            val prev = lastPlayedMs[effect]
            if (prev != null && (now - prev) < effect.minIntervalMs) {
                return false
            }
            lastPlayedMs[effect] = now
            val gain = (soundVolume * effect.baseGain).coerceIn(0f, 1f)
            backend.playEffect(effect, gain, rate)
            return true
        }
    }

    private fun duckMusicTemporarily(durationMs: Long) {
        synchronized(lock) {
            if (isReleased) return
            sfxDuckJob?.cancel()
            sfxDucked = true
            if (canPlayMusicNowLocked()) {
                val targetGain = effectiveMusicVolumeLocked()
                backend.setMusicVolume(targetGain)
                lastAppliedMusicGain = targetGain
                hasAppliedMusicGain = true
                publishStateLocked(isPlaying = true)
            }
            sfxDuckJob = ownScope.launch {
                delay(durationMs)
                synchronized(lock) {
                    if (isReleased) return@launch
                    sfxDucked = false
                    sfxDuckJob = null
                    if (canPlayMusicNowLocked()) {
                        val targetGain = effectiveMusicVolumeLocked()
                        backend.setMusicVolume(targetGain)
                        lastAppliedMusicGain = targetGain
                        hasAppliedMusicGain = true
                        publishStateLocked(isPlaying = true)
                    }
                }
            }
        }
    }

    private fun canAdjustActiveMusicLocked(): Boolean {
        return !isReleased &&
            musicEnabled &&
            isForeground &&
            audioFocusState != AudioFocusState.LOST &&
            audioFocusState != AudioFocusState.TRANSIENT_LOST
    }

    private fun canPlayMusicNowLocked(): Boolean {
        return canAdjustActiveMusicLocked() && musicVolume > 0.01f
    }

    private fun effectiveMusicVolumeLocked(): Float {
        if (!canPlayMusicNowLocked()) return 0f
        val duckFactor = when {
            focusDucked -> FOCUS_DUCK_MULTIPLIER
            sfxDucked -> SFX_DUCK_MULTIPLIER
            else -> 1.0f
        }
        return (musicVolume * MAX_MUSIC_GAIN * duckFactor).coerceIn(0f, 1f)
    }

    private fun reconcileMusicLocked(fadeInMs: Long) {
        if (!musicEnabled) {
            backend.stopMusic(fadeOutMs = 180L)
            musicPlayerActive = false
            hasAppliedMusicGain = false
            backend.abandonAudioFocus(audioFocusListener)
            if (audioFocusState != AudioFocusState.LOST) {
                audioFocusState = AudioFocusState.NONE
            }
            publishStateLocked(isPlaying = false)
            return
        }

        if (musicVolume <= 0.01f) {
            // Mute silently without stopping the player or abandoning/reacquiring audio focus
            // so dragging the slider back above zero is instantaneous.
            if (musicPlayerActive) {
                backend.setMusicVolume(0f)
                lastAppliedMusicGain = 0f
                hasAppliedMusicGain = true
            }
            publishStateLocked(isPlaying = false)
            return
        }

        if (!isForeground) {
            backend.pauseMusic()
            hasAppliedMusicGain = false
            publishStateLocked(isPlaying = false)
            return
        }

        if (audioFocusState == AudioFocusState.LOST || audioFocusState == AudioFocusState.TRANSIENT_LOST) {
            backend.pauseMusic()
            hasAppliedMusicGain = false
            publishStateLocked(isPlaying = false)
            return
        }

        if (audioFocusState == AudioFocusState.NONE) {
            val granted = backend.requestAudioFocus(audioFocusListener)
            if (granted) {
                audioFocusState = AudioFocusState.GAINED
                focusDucked = false
            } else {
                audioFocusState = AudioFocusState.TRANSIENT_LOST
                publishStateLocked(isPlaying = false)
                return
            }
        }

        val targetGain = effectiveMusicVolumeLocked()
        backend.startOrSwitchMusic(
            mood = currentMood,
            targetVolume = targetGain,
            fadeInMs = fadeInMs
        )
        musicPlayerActive = true
        lastAppliedMusicGain = targetGain
        hasAppliedMusicGain = true
        lastMusicVolumeDispatchMs = clockMs()
        hasDispatchedMusicVolume = true
        publishStateLocked(isPlaying = true)
    }

    private fun publishStateLocked(
        isPlaying: Boolean = _state.value.isMusicPlaying,
        preloadedCount: Int = _state.value.preloadedSfxCount
    ) {
        _state.value = AudioEngineState(
            musicEnabled = musicEnabled,
            soundEnabled = soundEnabled,
            musicVolume = musicVolume,
            soundVolume = soundVolume,
            isForeground = isForeground,
            currentMood = currentMood,
            audioFocusState = audioFocusState,
            isMusicPlaying = isPlaying,
            isMusicDucked = focusDucked || sfxDucked,
            preloadedSfxCount = preloadedCount,
            isReleased = isReleased
        )
    }

    fun release() {
        synchronized(lock) {
            if (isReleased) return
            isReleased = true
            sfxDuckJob?.cancel()
            sfxDuckJob = null
            staggerJob?.cancel()
            staggerJob = null
            sfxDucked = false
            focusDucked = false
            backend.setBecomingNoisyListener(null)
            backend.abandonAudioFocus(audioFocusListener)
            backend.release()
            lastPlayedMs.clear()
            publishStateLocked(isPlaying = false, preloadedCount = 0)
            ownScope.cancel()
        }
    }

    companion object {
        private const val MAX_MUSIC_GAIN = 0.28f
        private const val FOCUS_DUCK_MULTIPLIER = 0.25f
        private const val SFX_DUCK_MULTIPLIER = 0.45f
        private const val VOLUME_PREVIEW_THROTTLE_MS = 50L
        private const val VOLUME_EPSILON = 0.005f
        private const val VOLUME_GAIN_EPSILON = 0.002f
        private val COLOR_POP_RATES = floatArrayOf(
            0.89f, 0.94f, 1.00f, 1.06f, 1.12f, 1.19f, 1.26f, 1.12f, 1.00f, 0.94f
        )
        private val BRUSH_RATES = floatArrayOf(0.95f, 1.00f, 1.05f, 0.98f)
        private val ERASER_RATES = floatArrayOf(1.22f, 1.28f, 1.18f, 1.25f)
    }
}
