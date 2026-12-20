package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.AudioEngineState
import com.example.audio.GameAudioEngine
import com.example.audio.MusicMood
import com.example.coloring.IllustrationCatalog
import com.example.data.ArtworkProgressSummary
import com.example.data.ArtworkStorageRepository
import com.example.data.ArtworkSyncBus
import com.example.data.ArtworkSyncEvent
import com.example.data.GamePreferencesRepository
import com.example.data.GameSettings
import com.example.data.WorldCategory
import com.example.data.WorldsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections

data class ColorJoyUiState(
    val settings: GameSettings = GameSettings(),
    val worlds: List<WorldCategory> = WorldsRepository.allWorlds,
    val leoGreetingRes: Int = R.string.leo_greeting_1,
    val leoBounceTrigger: Int = 0,
    val artworkProgressById: Map<String, ArtworkProgressSummary> = emptyMap()
)

class ColorJoyViewModel internal constructor(
    application: Application,
    private val artworkRepo: ArtworkStorageRepository,
    private val refreshDispatcher: CoroutineDispatcher
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        artworkRepo = ArtworkStorageRepository(application),
        refreshDispatcher = Dispatchers.Default
    )

    private val prefsRepo = GamePreferencesRepository(application)
    private val audioEngine = GameAudioEngine(application)
    val audioState: StateFlow<AudioEngineState> = audioEngine.state

    private val leoGreetings = listOf(
        R.string.leo_greeting_1,
        R.string.leo_greeting_2,
        R.string.leo_greeting_3
    )

    private val leoTapCount = MutableStateFlow(0)
    private val artworkProgress = MutableStateFlow<Map<String, ArtworkProgressSummary>>(emptyMap())

    private var refreshGeneration: Long = 0L
    private var refreshJob: Job? = null
    private var lastSyncedBusRevision: Long = -1L
    private var lastInFlightBusRevision: Long = -1L
    private var hasCompletedInitialRefresh: Boolean = false
    private val latestEventById = HashMap<String, ArtworkSyncEvent>()

    internal var refreshScanCount: Int = 0
        private set

    val uiState: StateFlow<ColorJoyUiState> = combine(
        prefsRepo.settings,
        leoTapCount,
        artworkProgress
    ) { settings, tapCount, progressMap ->
        ColorJoyUiState(
            settings = settings,
            worlds = WorldsRepository.allWorlds,
            leoGreetingRes = leoGreetings[tapCount % leoGreetings.size],
            leoBounceTrigger = tapCount,
            artworkProgressById = progressMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ColorJoyUiState(settings = prefsRepo.settings.value)
    )

    init {
        syncAudio(prefsRepo.settings.value)
        // Subscribe before starting the initial disk scan so concurrent saves/deletes are never missed.
        viewModelScope.launch(Dispatchers.Main.immediate) {
            ArtworkSyncBus.events.collect { event ->
                val prevEvent = latestEventById[event.illustrationId]
                if (prevEvent != null && event.sequence < prevEvent.sequence) {
                    return@collect
                }
                when (event) {
                    is ArtworkSyncEvent.Saved -> {
                        val existing = artworkProgress.value[event.illustrationId]
                        if (existing == null || event.summary.lastEditedTimestamp >= existing.lastEditedTimestamp) {
                            latestEventById[event.illustrationId] = event
                            artworkProgress.value = Collections.unmodifiableMap(
                                artworkProgress.value + (event.illustrationId to event.summary)
                            )
                        }
                    }
                    is ArtworkSyncEvent.Deleted -> {
                        latestEventById[event.illustrationId] = event
                        if (artworkProgress.value.containsKey(event.illustrationId)) {
                            artworkProgress.value = Collections.unmodifiableMap(
                                artworkProgress.value - event.illustrationId
                            )
                        }
                    }
                }
            }
        }
        refreshArtworkProgress(force = true)
    }

    fun refreshArtworkProgress(force: Boolean = false) {
        val (revBefore, busSnapshotBefore) = ArtworkSyncBus.snapshot()
        if (!force && refreshJob?.isActive == true && revBefore == lastInFlightBusRevision) {
            return
        }
        if (!force && hasCompletedInitialRefresh && refreshJob?.isActive != true && revBefore == lastSyncedBusRevision) {
            return
        }

        val myGen = ++refreshGeneration
        lastInFlightBusRevision = revBefore
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val scannedDiskMap = withContext(refreshDispatcher) {
                val map = HashMap<String, ArtworkProgressSummary>(IllustrationCatalog.allIds.size)
                for (id in IllustrationCatalog.allIds) {
                    if (!isActive) return@withContext null
                    val diskSummary = artworkRepo.loadProgressSummary(id)
                    if (diskSummary != null) {
                        map[id] = diskSummary
                    }
                }
                map
            } ?: return@launch

            if (myGen != refreshGeneration) {
                return@launch
            }

            refreshScanCount++
            val (revAfter, busSnapshotAfter) = ArtworkSyncBus.snapshot()
            val mergedMap = HashMap<String, ArtworkProgressSummary>(scannedDiskMap)

            // Apply snapshot from before the scan (newer or equal timestamp wins over stale disk reads).
            for ((id, summary) in busSnapshotBefore) {
                val current = mergedMap[id]
                if (current == null || summary.lastEditedTimestamp >= current.lastEditedTimestamp) {
                    mergedMap[id] = summary
                }
            }

            // Items present before the scan but absent after were deleted during the scan.
            for (id in busSnapshotBefore.keys) {
                if (!busSnapshotAfter.containsKey(id)) {
                    mergedMap.remove(id)
                }
            }

            // Apply latest live bus snapshot after the scan.
            for ((id, summary) in busSnapshotAfter) {
                val current = mergedMap[id]
                if (current == null || summary.lastEditedTimestamp >= current.lastEditedTimestamp) {
                    mergedMap[id] = summary
                }
            }

            // Replay per-illustration events received after revBefore in sequence order so
            // mid-scan saves and deletions (including save-then-delete) are never lost.
            val recentEvents = latestEventById.values
                .filter { it.sequence > revBefore }
                .sortedBy { it.sequence }
            var highestAppliedSeq = maxOf(revBefore, revAfter)
            for (event in recentEvents) {
                if (event.sequence > highestAppliedSeq) {
                    highestAppliedSeq = event.sequence
                }
                when (event) {
                    is ArtworkSyncEvent.Saved -> {
                        val current = mergedMap[event.illustrationId]
                        if (current == null || event.summary.lastEditedTimestamp >= current.lastEditedTimestamp) {
                            mergedMap[event.illustrationId] = event.summary
                        }
                    }
                    is ArtworkSyncEvent.Deleted -> {
                        mergedMap.remove(event.illustrationId)
                    }
                }
            }

            artworkProgress.value = Collections.unmodifiableMap(mergedMap)
            lastSyncedBusRevision = highestAppliedSeq
            hasCompletedInitialRefresh = true
        }
    }

    private fun syncAudio(settings: GameSettings) {
        audioEngine.applySettings(
            isMusicEnabled = settings.isMusicEnabled,
            isSoundEnabled = settings.isSoundEnabled,
            musicVol = settings.musicVolume,
            soundVol = settings.soundVolume
        )
    }

    fun onForegroundChanged(isForeground: Boolean) {
        audioEngine.onForegroundChanged(isForeground)
    }

    fun setMusicMood(mood: MusicMood) {
        audioEngine.setMusicMood(mood)
    }

    fun toggleMusic() {
        val next = !prefsRepo.settings.value.isMusicEnabled
        prefsRepo.updateSettings { it.copy(isMusicEnabled = next) }
        syncAudio(prefsRepo.settings.value)
        audioEngine.playToggle(next)
    }

    fun toggleSound() {
        val next = !prefsRepo.settings.value.isSoundEnabled
        prefsRepo.updateSettings { it.copy(isSoundEnabled = next) }
        syncAudio(prefsRepo.settings.value)
        if (next) {
            audioEngine.playToggle(true)
        }
    }

    fun previewMusicVolume(volume: Float) {
        audioEngine.previewMusicVolume(volume)
    }

    fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        prefsRepo.setMusicVolume(clamped)
        audioEngine.setMusicVolume(clamped)
    }

    fun previewSoundVolume(volume: Float) {
        audioEngine.previewSoundVolume(volume)
    }

    fun setSoundVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        prefsRepo.setSoundVolume(clamped)
        audioEngine.setSoundVolume(clamped)
    }

    fun toggleHaptics() {
        val next = !prefsRepo.settings.value.hapticsEnabled
        prefsRepo.updateSettings { it.copy(hapticsEnabled = next) }
        audioEngine.playToggle(next)
    }

    fun toggleGuides() {
        val next = !prefsRepo.settings.value.showGuidesEnabled
        prefsRepo.updateSettings { it.copy(showGuidesEnabled = next) }
        audioEngine.playToggle(next)
    }

    fun resetSettings() {
        prefsRepo.resetToDefaults()
        syncAudio(prefsRepo.settings.value)
        audioEngine.playToggle(true)
    }

    fun playTestSound() {
        audioEngine.playLeoCheer()
    }

    fun onButtonTap() {
        audioEngine.playButtonTap()
    }

    fun onWorldSelected() {
        audioEngine.playWorldOpen()
    }

    fun onLeoTapped() {
        leoTapCount.value = leoTapCount.value + 1
        audioEngine.playLeoCheer()
    }

    fun onColorSelected(swatchIndex: Int) {
        audioEngine.playColorSelect(swatchIndex)
    }

    fun onBrushStrokeSound() {
        audioEngine.playBrushStroke()
    }

    fun onEraserStrokeSound() {
        audioEngine.playEraserStroke()
    }

    fun onBucketFilled() {
        audioEngine.playBucketFill()
    }

    fun onUndoSound() {
        audioEngine.playUndo()
    }

    fun onRedoSound() {
        audioEngine.playRedo()
    }

    fun onRegionCompleted(withCharacterReaction: Boolean = true) {
        audioEngine.playRegionComplete(withCharacterReaction = withCharacterReaction)
    }

    fun onCharacterReaction() {
        audioEngine.playCharacterReaction()
    }

    fun onSaveSuccess() {
        audioEngine.playSaveSuccess()
    }

    fun onArtworkCompleted() {
        audioEngine.playCelebration()
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }
}
