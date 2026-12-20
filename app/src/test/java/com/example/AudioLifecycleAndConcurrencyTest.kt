package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AndroidAudioBackend
import com.example.audio.AudioFocusState
import com.example.audio.GameAudioEngine
import com.example.audio.MusicMood
import com.example.audio.MusicPlayerFactory
import com.example.audio.MusicPlayerHandle
import com.example.audio.SoundEffect
import com.example.audio.SoundPoolHandle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioLifecycleAndConcurrencyTest {

    private val context: Application
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        resetAndroidViewModelFactorySingleton()
    }

    @After
    fun tearDown() {
        resetAndroidViewModelFactorySingleton()
    }

    private fun resetAndroidViewModelFactorySingleton() {
        runCatching {
            val field = ViewModelProvider.AndroidViewModelFactory::class.java
                .getDeclaredField("sInstance")
            field.isAccessible = true
            field.set(null, null)
        }
    }

    private class FakeMusicPlayerHandle(
        val mood: MusicMood,
        private val throwOnStart: Boolean = false
    ) : MusicPlayerHandle {
        private val lock = Any()
        private var playing = false
        private var releasedFlag = false
        val startCount = AtomicInteger(0)
        val pauseCount = AtomicInteger(0)
        val stopCount = AtomicInteger(0)
        val releaseCount = AtomicInteger(0)
        val volumeHistory = Collections.synchronizedList(mutableListOf<Float>())
        val callsAfterRelease = Collections.synchronizedList(mutableListOf<String>())

        @Volatile
        var lastVolume: Float = 0f
            private set

        override val isPlaying: Boolean
            get() = synchronized(lock) { playing && !releasedFlag }

        override fun setVolume(volume: Float) {
            synchronized(lock) {
                if (releasedFlag) {
                    callsAfterRelease.add("setVolume($volume)")
                    return
                }
                lastVolume = volume
                volumeHistory.add(volume)
            }
        }

        override fun start() {
            synchronized(lock) {
                if (releasedFlag) {
                    callsAfterRelease.add("start()")
                    return
                }
                startCount.incrementAndGet()
                if (throwOnStart) {
                    throw IllegalStateException("Simulated MediaPlayer.start failure")
                }
                playing = true
            }
        }

        override fun pause() {
            synchronized(lock) {
                if (releasedFlag) {
                    callsAfterRelease.add("pause()")
                    return
                }
                pauseCount.incrementAndGet()
                playing = false
            }
        }

        override fun stop() {
            synchronized(lock) {
                if (releasedFlag) {
                    callsAfterRelease.add("stop()")
                    return
                }
                stopCount.incrementAndGet()
                playing = false
            }
        }

        override fun release() {
            synchronized(lock) {
                releaseCount.incrementAndGet()
                playing = false
                releasedFlag = true
            }
        }
    }

    private class FakeSoundPoolHandle : SoundPoolHandle {
        private val nextId = AtomicInteger(1)
        val loadedResIds = Collections.synchronizedList(mutableListOf<Int>())
        val playedIds = Collections.synchronizedList(mutableListOf<Triple<Int, Float, Float>>())
        val releaseCount = AtomicInteger(0)
        val callsAfterRelease = Collections.synchronizedList(mutableListOf<String>())

        override fun load(context: Context, rawResId: Int): Int {
            if (releaseCount.get() > 0) {
                callsAfterRelease.add("load($rawResId)")
                return -1
            }
            loadedResIds.add(rawResId)
            return nextId.getAndIncrement()
        }

        override fun play(soundId: Int, volume: Float, rate: Float) {
            if (releaseCount.get() > 0) {
                callsAfterRelease.add("play($soundId)")
                return
            }
            playedIds.add(Triple(soundId, volume, rate))
        }

        override fun release() {
            releaseCount.incrementAndGet()
        }
    }

    private class ManualQueuedDispatcher : CoroutineDispatcher() {
        private val queue = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            synchronized(queue) {
                queue.addLast(block)
            }
        }

        fun runNext(): Boolean {
            val next = synchronized(queue) { queue.removeFirstOrNull() } ?: return false
            next.run()
            return true
        }

        fun runAll() {
            while (runNext()) {
                // drain
            }
        }
    }

    private fun waitForLatch(latch: CountDownLatch, label: String) {
        assertTrue("Timed out waiting for $label", latch.await(3, TimeUnit.SECONDS))
    }

    private fun noisyReceiverCount(): Int {
        return Shadows.shadowOf(context).registeredReceivers.count { wrapper ->
            wrapper.intentFilter.hasAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        }
    }

    @Test
    fun prepareLoopingRunsOffMainAndRapidMoodSwitchesKeepOnlyLatestPlayer() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val createdPlayers = mutableListOf<FakeMusicPlayerHandle>()
        val pool = FakeSoundPoolHandle()

        val testThread = Thread.currentThread()
        val workerExecutor = Executors.newSingleThreadExecutor()
        val workerDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                workerExecutor.execute(block)
            }
        }

        try {
            val observedPrepareThread = AtomicReference<Thread?>()
            val preparedLatch = CountDownLatch(1)
            val offMainBackend = AndroidAudioBackend(
                context = context,
                scope = scope,
                ioDispatcher = workerDispatcher,
                mainDispatcher = mainDispatcher,
                musicPlayerFactory = object : MusicPlayerFactory {
                    override fun prepareLooping(
                        mood: MusicMood,
                        attributes: AudioAttributes,
                        isCancelled: () -> Boolean
                    ): MusicPlayerHandle {
                        observedPrepareThread.set(Thread.currentThread())
                        preparedLatch.countDown()
                        return FakeMusicPlayerHandle(mood).also { createdPlayers.add(it) }
                    }
                },
                soundPoolFactory = { pool }
            )
            offMainBackend.startOrSwitchMusic(MusicMood.HOME, targetVolume = 0.2f, fadeInMs = 0L)
            waitForLatch(preparedLatch, "off-main prepareLooping")
            assertTrue("prepareLooping must run off Main thread", observedPrepareThread.get() !== testThread)
            offMainBackend.release()
            createdPlayers.clear()

            // Rapid consecutive switches on deterministic queued ioDispatcher: HOME -> EXPLORE -> STUDIO
            val rapidScope = CoroutineScope(SupervisorJob() + mainDispatcher)
            val rapidPlayers = mutableListOf<FakeMusicPlayerHandle>()
            val rapidPool = FakeSoundPoolHandle()
            val rapidBackend = AndroidAudioBackend(
                context = context,
                scope = rapidScope,
                ioDispatcher = ioDispatcher,
                mainDispatcher = mainDispatcher,
                musicPlayerFactory = object : MusicPlayerFactory {
                    override fun prepareLooping(
                        mood: MusicMood,
                        attributes: AudioAttributes,
                        isCancelled: () -> Boolean
                    ): MusicPlayerHandle? {
                        if (isCancelled()) return null
                        return FakeMusicPlayerHandle(mood).also { rapidPlayers.add(it) }
                    }
                },
                soundPoolFactory = { rapidPool }
            )

            rapidBackend.startOrSwitchMusic(MusicMood.HOME, targetVolume = 0.2f, fadeInMs = 0L)
            rapidBackend.startOrSwitchMusic(MusicMood.EXPLORE, targetVolume = 0.2f, fadeInMs = 0L)
            rapidBackend.startOrSwitchMusic(MusicMood.STUDIO, targetVolume = 0.22f, fadeInMs = 0L)

            ioDispatcher.runAll()
            scheduler.advanceUntilIdle()

            assertEquals(1, rapidPlayers.size)
            assertEquals(MusicMood.STUDIO, rapidPlayers[0].mood)
            assertEquals(1, rapidPlayers[0].startCount.get())
            assertEquals(0.22f, rapidPlayers[0].lastVolume, 0.001f)

            rapidBackend.release()
            assertEquals(1, rapidPlayers[0].releaseCount.get())
        } finally {
            workerExecutor.shutdownNow()
        }
    }

    @Test
    fun stalePreparationCompletingAfterNewerMoodStartedIsReleasedWithoutStarting() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val ioExecutor = Executors.newFixedThreadPool(2)
        val ioDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                ioExecutor.execute(block)
            }
        }

        val homeStartedPrepare = CountDownLatch(1)
        val allowHomeFinish = CountDownLatch(1)
        val homeDone = CountDownLatch(1)
        val exploreDone = CountDownLatch(1)
        val homePlayerRef = AtomicReference<FakeMusicPlayerHandle?>()
        val explorePlayerRef = AtomicReference<FakeMusicPlayerHandle?>()
        val pool = FakeSoundPoolHandle()

        try {
            val backend = AndroidAudioBackend(
                context = context,
                scope = scope,
                ioDispatcher = ioDispatcher,
                mainDispatcher = mainDispatcher,
                musicPlayerFactory = object : MusicPlayerFactory {
                    override fun prepareLooping(
                        mood: MusicMood,
                        attributes: AudioAttributes,
                        isCancelled: () -> Boolean
                    ): MusicPlayerHandle {
                        val handle = FakeMusicPlayerHandle(mood)
                        if (mood == MusicMood.HOME) {
                            homePlayerRef.set(handle)
                            homeStartedPrepare.countDown()
                            allowHomeFinish.await(3, TimeUnit.SECONDS)
                            homeDone.countDown()
                        } else {
                            explorePlayerRef.set(handle)
                            exploreDone.countDown()
                        }
                        return handle
                    }
                },
                soundPoolFactory = { pool }
            )

            // Start HOME and wait until it is blocked inside prepareLooping.
            backend.startOrSwitchMusic(MusicMood.HOME, targetVolume = 0.2f, fadeInMs = 0L)
            waitForLatch(homeStartedPrepare, "HOME enter prepareLooping")

            // Switch to EXPLORE and let EXPLORE finish and become active first.
            backend.startOrSwitchMusic(MusicMood.EXPLORE, targetVolume = 0.24f, fadeInMs = 0L)
            waitForLatch(exploreDone, "EXPLORE prepareLooping")
            // Give the worker thread a brief deterministic hand-off to complete start() on EXPLORE
            val explorePlayer = explorePlayerRef.get()
            assertNotNull(explorePlayer)
            val startDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
            while (explorePlayer!!.startCount.get() == 0 && System.nanoTime() < startDeadline) {
                Thread.yield()
            }
            assertEquals(1, explorePlayer.startCount.get())

            // Now let stale HOME prepare return a prepared handle.
            allowHomeFinish.countDown()
            waitForLatch(homeDone, "HOME prepareLooping exit")
            val homePlayer = homePlayerRef.get()
            assertNotNull(homePlayer)
            val releaseDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
            while (homePlayer!!.releaseCount.get() == 0 && System.nanoTime() < releaseDeadline) {
                Thread.yield()
            }

            assertEquals("Stale HOME player must never start", 0, homePlayer.startCount.get())
            assertTrue("Stale HOME player must not receive setVolume", homePlayer.volumeHistory.isEmpty())
            assertEquals("Stale HOME player must be released once", 1, homePlayer.releaseCount.get())
            assertTrue("EXPLORE must remain active and unreleased", explorePlayer.isPlaying)

            backend.release()
            assertEquals(1, explorePlayer.releaseCount.get())
            assertEquals(1, homePlayer.releaseCount.get())
        } finally {
            allowHomeFinish.countDown()
            ioExecutor.shutdownNow()
        }
    }

    @Test
    fun releaseDuringMusicPreparationReleasesInFlightPlayerAndCancelsScope() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val ioExecutor = Executors.newSingleThreadExecutor()
        val ioDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                ioExecutor.execute(block)
            }
        }

        val enteredPrepare = CountDownLatch(1)
        val allowPrepareFinish = CountDownLatch(1)
        val exitedPrepare = CountDownLatch(1)
        val handleRef = AtomicReference<FakeMusicPlayerHandle?>()
        val pool = FakeSoundPoolHandle()

        try {
            val backend = AndroidAudioBackend(
                context = context,
                scope = scope,
                ioDispatcher = ioDispatcher,
                mainDispatcher = mainDispatcher,
                musicPlayerFactory = object : MusicPlayerFactory {
                    override fun prepareLooping(
                        mood: MusicMood,
                        attributes: AudioAttributes,
                        isCancelled: () -> Boolean
                    ): MusicPlayerHandle {
                        val h = FakeMusicPlayerHandle(mood)
                        handleRef.set(h)
                        enteredPrepare.countDown()
                        allowPrepareFinish.await(3, TimeUnit.SECONDS)
                        exitedPrepare.countDown()
                        return h
                    }
                },
                soundPoolFactory = { pool }
            )

            backend.preloadEffects(SoundEffect.entries)
            backend.startOrSwitchMusic(MusicMood.HOME, targetVolume = 0.2f, fadeInMs = 200L)
            waitForLatch(enteredPrepare, "entered prepareLooping")

            // Release while prepareLooping is still blocked.
            backend.release()
            assertFalse("Backend scope must be cancelled on release", scope.isActive)
            assertEquals(1, pool.releaseCount.get())

            // Unblock prepareLooping and wait for self-release.
            allowPrepareFinish.countDown()
            waitForLatch(exitedPrepare, "exited prepareLooping")
            val handle = handleRef.get()
            assertNotNull(handle)
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
            while (handle!!.releaseCount.get() == 0 && System.nanoTime() < deadline) {
                Thread.yield()
            }

            assertEquals(0, handle.startCount.get())
            assertTrue(handle.volumeHistory.isEmpty())
            assertEquals(1, handle.releaseCount.get())
            assertTrue(handle.callsAfterRelease.isEmpty())
            assertTrue(pool.callsAfterRelease.isEmpty())
        } finally {
            allowPrepareFinish.countDown()
            ioExecutor.shutdownNow()
        }
    }

    @Test
    fun releaseDuringCrossfadeImmediatelyCancelsFadesAndReleasesAllPlayers() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val players = mutableListOf<FakeMusicPlayerHandle>()
        val pool = FakeSoundPoolHandle()

        val backend = AndroidAudioBackend(
            context = context,
            scope = scope,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            musicPlayerFactory = object : MusicPlayerFactory {
                override fun prepareLooping(
                    mood: MusicMood,
                    attributes: AudioAttributes,
                    isCancelled: () -> Boolean
                ): MusicPlayerHandle = FakeMusicPlayerHandle(mood).also { players.add(it) }
            },
            soundPoolFactory = { pool }
        )

        backend.preloadEffects(SoundEffect.entries)
        backend.startOrSwitchMusic(MusicMood.HOME, targetVolume = 0.25f, fadeInMs = 0L)
        ioDispatcher.runAll()
        scheduler.advanceTimeBy(10L)
        scheduler.runCurrent()

        backend.startOrSwitchMusic(MusicMood.EXPLORE, targetVolume = 0.25f, fadeInMs = 320L)
        ioDispatcher.runAll()
        // Advance halfway through crossfade
        scheduler.advanceTimeBy(100L)
        scheduler.runCurrent()

        assertEquals(2, players.size)
        val home = players[0]
        val explore = players[1]
        assertEquals(0, home.releaseCount.get())
        assertEquals(0, explore.releaseCount.get())

        backend.release()

        assertEquals(1, home.releaseCount.get())
        assertEquals(1, explore.releaseCount.get())
        assertEquals(1, pool.releaseCount.get())
        val homeVolCountAtRelease = home.volumeHistory.size
        val exploreVolCountAtRelease = explore.volumeHistory.size

        // Advance well past all fade durations; no callbacks may touch released players.
        scheduler.advanceTimeBy(5_000L)
        scheduler.runCurrent()

        assertEquals(homeVolCountAtRelease, home.volumeHistory.size)
        assertEquals(exploreVolCountAtRelease, explore.volumeHistory.size)
        assertTrue(home.callsAfterRelease.isEmpty())
        assertTrue(explore.callsAfterRelease.isEmpty())
        assertTrue(pool.callsAfterRelease.isEmpty())
    }

    @Test
    fun releaseDuringStopMusicFadeOutCancelsFadeAndPreventsPostReleaseAccess() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val players = mutableListOf<FakeMusicPlayerHandle>()
        val pool = FakeSoundPoolHandle()

        val backend = AndroidAudioBackend(
            context = context,
            scope = scope,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            musicPlayerFactory = object : MusicPlayerFactory {
                override fun prepareLooping(
                    mood: MusicMood,
                    attributes: AudioAttributes,
                    isCancelled: () -> Boolean
                ): MusicPlayerHandle = FakeMusicPlayerHandle(mood).also { players.add(it) }
            },
            soundPoolFactory = { pool }
        )

        backend.startOrSwitchMusic(MusicMood.HOME, targetVolume = 0.2f, fadeInMs = 0L)
        ioDispatcher.runAll()
        val home = players.single()

        backend.stopMusic(fadeOutMs = 240L)
        scheduler.advanceTimeBy(45L)
        scheduler.runCurrent()
        assertEquals(0, home.releaseCount.get())

        backend.release()
        assertEquals(1, home.releaseCount.get())
        val volCountAtRelease = home.volumeHistory.size

        scheduler.advanceTimeBy(5_000L)
        scheduler.runCurrent()

        assertEquals(volCountAtRelease, home.volumeHistory.size)
        assertTrue(home.callsAfterRelease.isEmpty())
    }

    @Test
    fun repeatedReleaseCallsAreIdempotentOnBackendAndEngine() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val engineScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val players = mutableListOf<FakeMusicPlayerHandle>()
        val pool = FakeSoundPoolHandle()

        val backend = AndroidAudioBackend(
            context = context,
            scope = scope,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            musicPlayerFactory = object : MusicPlayerFactory {
                override fun prepareLooping(
                    mood: MusicMood,
                    attributes: AudioAttributes,
                    isCancelled: () -> Boolean
                ): MusicPlayerHandle = FakeMusicPlayerHandle(mood).also { players.add(it) }
            },
            soundPoolFactory = { pool }
        )

        val engine = GameAudioEngine(backend = backend, clockMs = { 1_000L }, ownScope = engineScope)
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.8f, soundVol = 0.8f)
        ioDispatcher.runAll()
        scheduler.runCurrent()

        engine.release()
        engine.release()
        backend.release()

        assertTrue(engine.state.value.isReleased)
        assertEquals(1, players.single().releaseCount.get())
        assertEquals(1, pool.releaseCount.get())
        assertFalse(scope.isActive)
        assertFalse(engineScope.isActive)
    }

    @Test
    fun fadeOutStartsFromActualCurrentVolumeAndSetMusicVolumeCancelsFadeIn() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val players = mutableListOf<FakeMusicPlayerHandle>()
        val pool = FakeSoundPoolHandle()

        val backend = AndroidAudioBackend(
            context = context,
            scope = scope,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            musicPlayerFactory = object : MusicPlayerFactory {
                override fun prepareLooping(
                    mood: MusicMood,
                    attributes: AudioAttributes,
                    isCancelled: () -> Boolean
                ): MusicPlayerHandle = FakeMusicPlayerHandle(mood).also { players.add(it) }
            },
            soundPoolFactory = { pool }
        )

        // Start with fade-in toward 0.25f, then duck to 0.05f mid-fade.
        backend.startOrSwitchMusic(MusicMood.HOME, targetVolume = 0.25f, fadeInMs = 320L)
        ioDispatcher.runAll()
        scheduler.advanceTimeBy(80L)
        scheduler.runCurrent()

        val home = players.single()
        backend.setMusicVolume(0.05f)
        scheduler.advanceTimeBy(1_000L)
        scheduler.runCurrent()

        assertEquals(
            "Fade-in must stay cancelled after setMusicVolume",
            0.05f,
            home.lastVolume,
            0.0001f
        )

        val historyBeforeStop = home.volumeHistory.size
        backend.stopMusic(fadeOutMs = 180L)
        scheduler.advanceUntilIdle()

        val fadeOutVolumes = home.volumeHistory.drop(historyBeforeStop)
        assertTrue("Expected fade-out volume steps", fadeOutVolumes.isNotEmpty())
        assertTrue(
            "Fade-out must start from actual ducked volume (<= 0.05f), never hardcoded 0.22f: $fadeOutVolumes",
            fadeOutVolumes.all { it <= 0.0501f }
        )
        assertEquals(0f, fadeOutVolumes.last(), 0.0001f)
        for (i in 1 until fadeOutVolumes.size) {
            assertTrue("Fade-out must be non-increasing: $fadeOutVolumes", fadeOutVolumes[i] <= fadeOutVolumes[i - 1] + 0.0001f)
        }
        assertEquals(1, home.releaseCount.get())
    }

    @Test
    fun musicDisabledDuringInFlightPreparationReleasesPreparedPlayerAndKeepsSfxWorking() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val engineScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val players = mutableListOf<FakeMusicPlayerHandle>()
        val pool = FakeSoundPoolHandle()

        val backend = AndroidAudioBackend(
            context = context,
            scope = scope,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            musicPlayerFactory = object : MusicPlayerFactory {
                override fun prepareLooping(
                    mood: MusicMood,
                    attributes: AudioAttributes,
                    isCancelled: () -> Boolean
                ): MusicPlayerHandle = FakeMusicPlayerHandle(mood).also { players.add(it) }
            },
            soundPoolFactory = { pool }
        )

        val engine = GameAudioEngine(backend = backend, clockMs = { 2_000L }, ownScope = engineScope)
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.7f, soundVol = 0.8f)
        // Disable music before IO runs queued prepareLooping.
        engine.applySettings(isMusicEnabled = false, isSoundEnabled = true, musicVol = 0.7f, soundVol = 0.8f)
        ioDispatcher.runAll()
        scheduler.advanceUntilIdle()

        assertTrue("Cancelled prepare must not create or start any player", players.isEmpty())
        assertFalse(engine.state.value.isMusicPlaying)
        assertTrue(engine.playButtonTap())
        assertEquals(1, pool.playedIds.size)

        engine.release()
    }

    @Test
    fun sfxDisabledWhileMusicRemainsEnabledAndSoundPoolIsNotRecreated() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val engineScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val soundPoolCreates = AtomicInteger(0)
        val pool = FakeSoundPoolHandle()
        val players = mutableListOf<FakeMusicPlayerHandle>()

        val backend = AndroidAudioBackend(
            context = context,
            scope = scope,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            musicPlayerFactory = object : MusicPlayerFactory {
                override fun prepareLooping(
                    mood: MusicMood,
                    attributes: AudioAttributes,
                    isCancelled: () -> Boolean
                ): MusicPlayerHandle = FakeMusicPlayerHandle(mood).also { players.add(it) }
            },
            soundPoolFactory = {
                soundPoolCreates.incrementAndGet()
                pool
            }
        )

        val engine = GameAudioEngine(backend = backend, clockMs = { 3_000L }, ownScope = engineScope)
        // Calling preloadEffects repeatedly must reuse the single SoundPool.
        backend.preloadEffects(SoundEffect.entries)
        backend.preloadEffects(SoundEffect.entries)
        assertEquals(1, soundPoolCreates.get())

        engine.applySettings(isMusicEnabled = true, isSoundEnabled = false, musicVol = 0.7f, soundVol = 0.8f)
        ioDispatcher.runAll()
        scheduler.advanceUntilIdle()

        assertTrue(engine.state.value.isMusicPlaying)
        assertTrue(players.single().isPlaying)
        assertFalse(engine.playBucketFill())
        assertEquals(0, pool.playedIds.size)

        engine.setMusicMood(MusicMood.STUDIO)
        ioDispatcher.runAll()
        scheduler.advanceUntilIdle()
        assertEquals(2, players.size)
        assertEquals(MusicMood.STUDIO, players[1].mood)
        assertTrue(players[1].isPlaying)
        assertEquals(1, players[0].releaseCount.get())

        engine.release()
    }

    @Test
    fun audioFocusLossRegainAndBackgroundGainAvoidDuplicatePlayback() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val engineScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val players = mutableListOf<FakeMusicPlayerHandle>()
        val pool = FakeSoundPoolHandle()

        val backend = AndroidAudioBackend(
            context = context,
            scope = scope,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            musicPlayerFactory = object : MusicPlayerFactory {
                override fun prepareLooping(
                    mood: MusicMood,
                    attributes: AudioAttributes,
                    isCancelled: () -> Boolean
                ): MusicPlayerHandle = FakeMusicPlayerHandle(mood).also { players.add(it) }
            },
            soundPoolFactory = { pool }
        )

        val engine = GameAudioEngine(backend = backend, clockMs = { 4_000L }, ownScope = engineScope)
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.75f, soundVol = 0.8f)
        ioDispatcher.runAll()
        scheduler.advanceUntilIdle()

        val player = players.single()
        assertEquals(1, player.startCount.get())

        // Transient loss pauses; GAIN resumes same player without creating a duplicate.
        engine.onAudioFocusChanged(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertFalse(player.isPlaying)
        assertEquals(AudioFocusState.TRANSIENT_LOST, engine.state.value.audioFocusState)

        engine.onAudioFocusChanged(AudioManager.AUDIOFOCUS_GAIN)
        ioDispatcher.runAll()
        scheduler.advanceUntilIdle()
        assertEquals(1, players.size)
        assertTrue(player.isPlaying)
        assertEquals(2, player.startCount.get())

        // Duplicate GAIN while already playing must not trigger a redundant start().
        engine.onAudioFocusChanged(AudioManager.AUDIOFOCUS_GAIN)
        ioDispatcher.runAll()
        scheduler.advanceUntilIdle()
        assertEquals(1, players.size)
        assertEquals(2, player.startCount.get())

        // GAIN while backgrounded must NOT restart music or claim GAINED.
        engine.onForegroundChanged(false)
        assertFalse(player.isPlaying)
        engine.onAudioFocusChanged(AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(player.isPlaying)
        assertEquals(AudioFocusState.NONE, engine.state.value.audioFocusState)
        assertFalse(engine.state.value.isMusicPlaying)

        // Returning to foreground resumes cleanly.
        engine.onForegroundChanged(true)
        ioDispatcher.runAll()
        scheduler.advanceUntilIdle()
        assertTrue(player.isPlaying)
        assertEquals(AudioFocusState.GAINED, engine.state.value.audioFocusState)
        assertEquals(1, players.size)

        engine.release()
    }

    @Test
    fun becomingNoisyBroadcastPausesMusicAndReceiverIsUnregisteredOnPauseStopAndRelease() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val engineScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val players = mutableListOf<FakeMusicPlayerHandle>()
        val pool = FakeSoundPoolHandle()

        val backend = AndroidAudioBackend(
            context = context,
            scope = scope,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            musicPlayerFactory = object : MusicPlayerFactory {
                override fun prepareLooping(
                    mood: MusicMood,
                    attributes: AudioAttributes,
                    isCancelled: () -> Boolean
                ): MusicPlayerHandle = FakeMusicPlayerHandle(mood).also { players.add(it) }
            },
            soundPoolFactory = { pool }
        )

        val engine = GameAudioEngine(backend = backend, clockMs = { 5_000L }, ownScope = engineScope)
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.7f, soundVol = 0.8f)
        ioDispatcher.runAll()
        scheduler.advanceUntilIdle()

        assertEquals(1, noisyReceiverCount())
        val player = players.single()
        assertTrue(player.isPlaying)

        // Simulate headphone/Bluetooth disconnect broadcast.
        context.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertFalse(player.isPlaying)
        assertEquals(AudioFocusState.TRANSIENT_LOST, engine.state.value.audioFocusState)
        assertFalse(engine.state.value.isMusicPlaying)
        assertEquals("Receiver must unregister on pause", 0, noisyReceiverCount())

        // Resume, then verify stopMusic unregisters receiver.
        engine.onAudioFocusChanged(AudioManager.AUDIOFOCUS_GAIN)
        ioDispatcher.runAll()
        scheduler.advanceUntilIdle()
        assertEquals(1, noisyReceiverCount())

        backend.stopMusic(fadeOutMs = 0L)
        assertEquals("Receiver must unregister on stopMusic", 0, noisyReceiverCount())

        // Start again, then verify release unregisters receiver.
        backend.startOrSwitchMusic(MusicMood.STUDIO, targetVolume = 0.2f, fadeInMs = 0L)
        ioDispatcher.runAll()
        assertEquals(1, noisyReceiverCount())

        engine.release()
        assertEquals("Receiver must unregister on release", 0, noisyReceiverCount())
    }

    @Test
    fun backgroundingCancelsPendingStaggeredReactionAndDuckRestore() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val engineScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val pool = FakeSoundPoolHandle()
        val players = mutableListOf<FakeMusicPlayerHandle>()

        val backend = AndroidAudioBackend(
            context = context,
            scope = scope,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            musicPlayerFactory = object : MusicPlayerFactory {
                override fun prepareLooping(
                    mood: MusicMood,
                    attributes: AudioAttributes,
                    isCancelled: () -> Boolean
                ): MusicPlayerHandle = FakeMusicPlayerHandle(mood).also { players.add(it) }
            },
            soundPoolFactory = { pool }
        )

        val engine = GameAudioEngine(backend = backend, clockMs = { 6_000L }, ownScope = engineScope)
        engine.applySettings(isMusicEnabled = true, isSoundEnabled = true, musicVol = 0.8f, soundVol = 0.85f)
        ioDispatcher.runAll()
        scheduler.advanceUntilIdle()

        assertTrue(engine.playRegionComplete(withCharacterReaction = true))
        val playsAfterRegionComplete = pool.playedIds.size
        assertTrue(engine.state.value.isMusicDucked)

        // Immediately background before 120ms stagger or 520ms duck restore fires.
        engine.onForegroundChanged(false)
        assertFalse(engine.state.value.isMusicDucked)

        scheduler.advanceTimeBy(2_000L)
        scheduler.runCurrent()

        assertEquals(
            "Delayed character reaction must not fire after backgrounding",
            playsAfterRegionComplete,
            pool.playedIds.size
        )
        assertFalse(players.single().isPlaying)

        engine.release()
    }

    @Test
    fun failedStartOnNewMoodRestoresPreviousActivePlayerWithoutLeaking() {
        val scheduler = TestCoroutineScheduler()
        val mainDispatcher = StandardTestDispatcher(scheduler)
        val ioDispatcher = ManualQueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val players = mutableListOf<FakeMusicPlayerHandle>()
        val pool = FakeSoundPoolHandle()

        val backend = AndroidAudioBackend(
            context = context,
            scope = scope,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            musicPlayerFactory = object : MusicPlayerFactory {
                override fun prepareLooping(
                    mood: MusicMood,
                    attributes: AudioAttributes,
                    isCancelled: () -> Boolean
                ): MusicPlayerHandle {
                    val failStart = mood == MusicMood.EXPLORE
                    return FakeMusicPlayerHandle(mood, throwOnStart = failStart).also { players.add(it) }
                }
            },
            soundPoolFactory = { pool }
        )

        backend.startOrSwitchMusic(MusicMood.HOME, targetVolume = 0.2f, fadeInMs = 0L)
        ioDispatcher.runAll()
        val home = players[0]
        assertTrue(home.isPlaying)

        backend.startOrSwitchMusic(MusicMood.EXPLORE, targetVolume = 0.2f, fadeInMs = 0L)
        ioDispatcher.runAll()
        val explore = players[1]

        assertEquals("Failed EXPLORE player must be released once", 1, explore.releaseCount.get())
        assertTrue("Previous HOME player must remain active", home.isPlaying)
        assertEquals(0, home.releaseCount.get())

        backend.release()
        assertEquals("HOME must be released cleanly on backend.release()", 1, home.releaseCount.get())
    }
}
