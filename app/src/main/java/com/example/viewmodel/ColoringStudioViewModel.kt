package com.example.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.coloring.BabyLionIllustration
import com.example.coloring.BrushSizePreset
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringDocumentState
import com.example.coloring.ColoringEngine
import com.example.coloring.ColoringIllustration
import com.example.coloring.ColoringPalette
import com.example.coloring.ColoringTool
import com.example.coloring.IllustrationCatalog
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import com.example.coloring.RegionMask
import com.example.coloring.ViewportState
import com.example.coloring.ViewportTransform
import com.example.data.ArtworkStorageRepository
import com.example.data.SavedArtwork
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.hypot

@Immutable
data class RegionReactionEvent(
    val eventId: Long,
    val regionId: String,
    val anchorX: Float,
    val anchorY: Float,
    val colorArgb: Int
)

data class ColoringStudioUiState(
    val illustration: ColoringIllustration = BabyLionIllustration.illustration,
    val document: ColoringDocumentState = ColoringDocumentState(BabyLionIllustration.ILLUSTRATION_ID),
    val selectedTool: ColoringTool = ColoringTool.BUCKET,
    val selectedColor: Color = ColoringPalette.colors.first().second,
    val brushSize: BrushSizePreset = BrushSizePreset.MEDIUM,
    val viewport: ViewportState = ViewportState(),
    val isMaskReady: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val saveConfirmationCount: Int = 0,
    val saveErrorCount: Int = 0,
    val showCompletionDialog: Boolean = false,
    val coloredRegionIds: Set<String> = emptySet(),
    val filledRegionCount: Int = 0,
    val totalFillableCount: Int = BabyLionIllustration.illustration.fillableRegions.size,
    val isCompleted: Boolean = false,
    val hasCelebratedCompletion: Boolean = false,
    val lastRegionReaction: RegionReactionEvent? = null,
    val completionBurstId: Long = 0L
)

class ColoringStudioViewModel internal constructor(
    application: Application,
    private val illustrationId: String,
    private val progressDispatcher: CoroutineDispatcher,
    private val syncUndoReplayOpLimit: Int,
    private val storageRepo: ArtworkStorageRepository
) : AndroidViewModel(application) {

    internal constructor(
        application: Application,
        illustrationId: String,
        progressDispatcher: CoroutineDispatcher,
        syncUndoReplayOpLimit: Int
    ) : this(
        application = application,
        illustrationId = illustrationId,
        progressDispatcher = progressDispatcher,
        syncUndoReplayOpLimit = syncUndoReplayOpLimit,
        storageRepo = ArtworkStorageRepository(application)
    )

    constructor(
        application: Application,
        illustrationId: String
    ) : this(
        application = application,
        illustrationId = illustrationId,
        progressDispatcher = Dispatchers.Default,
        syncUndoReplayOpLimit = DEFAULT_SYNC_UNDO_REPLAY_OP_LIMIT,
        storageRepo = ArtworkStorageRepository(application)
    )

    private val illustration: ColoringIllustration =
        IllustrationCatalog.findById(illustrationId) ?: BabyLionIllustration.illustration

    private val _uiState = MutableStateFlow(
        ColoringStudioUiState(
            illustration = illustration,
            document = ColoringDocumentState(illustration.id),
            totalFillableCount = illustration.fillableRegions.size
        )
    )
    val uiState: StateFlow<ColoringStudioUiState> = _uiState.asStateFlow()

    private val activeStrokeBuffer = ActiveStrokeBuffer()
    private val _activeStrokeState = MutableStateFlow(ActiveStrokeState())
    val activeStrokeState: StateFlow<ActiveStrokeState> = _activeStrokeState.asStateFlow()

    private val _isActivelyPainting = MutableStateFlow(false)
    val isActivelyPainting: StateFlow<Boolean> = _isActivelyPainting.asStateFlow()

    fun readActiveStrokePoints(block: (List<NormalizedPoint>) -> Unit) {
        activeStrokeBuffer.readPoints(block)
    }

    private fun clearTransientStrokeState() {
        strokeStartedOnBackground = false
        val cleared = activeStrokeBuffer.clearIfActive()
        if (cleared != null) {
            _activeStrokeState.value = cleared
        }
        if (_isActivelyPainting.value) {
            _isActivelyPainting.value = false
        }
    }

    @Volatile
    private var regionMask: RegionMask? = null

    private var coverageTracker: RegionMask.CoverageTracker? = null

    @Volatile
    private var documentRevision: Long = 0L

    @Volatile
    private var progressRevision: Long = 0L

    private var pendingProgressJob: Job? = null

    internal var fullProgressRebuildCount: Int = 0
        private set
    internal var incrementalProgressSyncCount: Int = 0
        private set
    internal var persistedReusedProgressCount: Int = 0
        private set
    internal var staleAsyncResultDiscardedCount: Int = 0
        private set
    internal var noOpHistoryActionCount: Int = 0
        private set

    internal fun isProgressUpToDate(): Boolean = progressRevision == documentRevision

    internal fun currentTrackerStats(): TrackerStats? = coverageTracker?.let {
        TrackerStats(
            fullRebuildCount = it.fullRebuildCount,
            incrementalOpCount = it.incrementalOpCount,
            checkpointRestoreCount = it.checkpointRestoreCount,
            preClearRestoreCount = it.preClearRestoreCount
        )
    }

    internal data class TrackerStats(
        val fullRebuildCount: Int,
        val incrementalOpCount: Int,
        val checkpointRestoreCount: Int,
        val preClearRestoreCount: Int
    )

    private data class AsyncProgressResult(
        val tracker: RegionMask.CoverageTracker,
        val coloredRegionIds: Set<String>,
        val isCompleted: Boolean
    )

    private val nextStrokeId = AtomicLong(1L)
    private val nextReactionId = AtomicLong(1L)

    private val saveMutex = Mutex()

    @Volatile
    private var lastPersistedRevision: Long = 0L

    private var latestQueuedSaveRevision: Long = 0L
    private var inFlightSaveCount: Int = 0
    private var lastSaveJob: Job? = null

    @Volatile
    private var hasLoadedSavedProgress: Boolean = false

    @Volatile
    private var hasUnsavedChanges: Boolean = false

    @Volatile
    private var hadWorkOnDisk: Boolean = false

    @Volatile
    private var strokeStartedOnBackground: Boolean = false

    init {
        loadIllustrationAndSavedProgress()
    }

    private fun loadIllustrationAndSavedProgress() {
        viewModelScope.launch {
            val maskDeferred = RegionMask.buildAsync(illustration)
            regionMask = maskDeferred

            val saved = storageRepo.loadArtwork(illustration.id)
            val restored = if (saved != null) {
                ColoringEngine.restoreDocument(
                    illustration = illustration,
                    mask = maskDeferred,
                    regionColors = saved.regionColors,
                    strokes = saved.strokes,
                    paintOperations = saved.paintOperations,
                    lastEditedTimestamp = saved.lastEditedTimestamp
                )
            } else {
                null
            }
            val restoredDocument = restored?.document ?: ColoringDocumentState(illustrationId = illustration.id)
            if (restored != null) {
                nextStrokeId.set(restored.nextStrokeId)
            }

            val restoredOps = restoredDocument.effectivePaintOperations()
            val (initialTracker, coloredIds) = withContext(progressDispatcher) {
                val tracker = maskDeferred.createCoverageTracker()
                val ids = tracker.sync(restoredOps)
                tracker to ids
            }
            val fillableCount = illustration.fillableRegions.size
            val completed = fillableCount > 0 && coloredIds.size >= fillableCount

            coverageTracker = initialTracker
            progressRevision = documentRevision
            lastPersistedRevision = documentRevision
            if (restoredOps.isNotEmpty()) {
                fullProgressRebuildCount++
            }
            hadWorkOnDisk = restored?.hasWorkOnDisk == true
            hasUnsavedChanges = false
            hasLoadedSavedProgress = true

            _uiState.update { state ->
                state.copy(
                    document = restoredDocument,
                    isMaskReady = true,
                    isLoading = false,
                    coloredRegionIds = coloredIds,
                    filledRegionCount = coloredIds.size,
                    totalFillableCount = fillableCount,
                    isCompleted = completed,
                    hasCelebratedCompletion = completed
                )
            }
        }
    }

    private fun isCompletedFor(coloredIds: Set<String>): Boolean {
        val fillableCount = illustration.fillableRegions.size
        return fillableCount > 0 && coloredIds.size >= fillableCount
    }

    private fun scheduleAsyncProgressRebuild(
        doc: ColoringDocumentState,
        targetRevision: Long,
        isUndoAction: Boolean,
        canTriggerCompletionCelebration: Boolean,
        pendingReactionRegionId: String? = null,
        pendingReactionAnchor: Pair<Float, Float>? = null,
        pendingReactionColorArgb: Int = 0,
        onRegionCompletedSound: () -> Unit = {},
        onCompletedSound: () -> Unit = {}
    ) {
        val mask = regionMask ?: return
        val ops = doc.effectivePaintOperations()
        val fillableCount = illustration.fillableRegions.size
        pendingProgressJob?.cancel()
        pendingProgressJob = viewModelScope.launch {
            val result = withContext(progressDispatcher) {
                val tracker = mask.createCoverageTracker()
                val coloredIds = tracker.sync(ops)
                val completed = fillableCount > 0 && coloredIds.size >= fillableCount
                AsyncProgressResult(
                    tracker = tracker,
                    coloredRegionIds = coloredIds,
                    isCompleted = completed
                )
            }
            if (targetRevision != documentRevision) {
                staleAsyncResultDiscardedCount++
                return@launch
            }
            coverageTracker = result.tracker
            progressRevision = targetRevision
            fullProgressRebuildCount++

            var triggerCompletionCelebration = false
            var triggerRegionReactionSound = false

            _uiState.update { state ->
                if (targetRevision != documentRevision) {
                    staleAsyncResultDiscardedCount++
                    return@update state
                }
                val wasCompleted = state.isCompleted
                val prevColoredIds = state.coloredRegionIds
                val coloredIds = result.coloredRegionIds
                val nowCompleted = result.isCompleted

                if (canTriggerCompletionCelebration &&
                    !state.hasCelebratedCompletion &&
                    !wasCompleted &&
                    nowCompleted
                ) {
                    triggerCompletionCelebration = true
                }
                val reaction = if (pendingReactionRegionId != null &&
                    pendingReactionRegionId !in prevColoredIds &&
                    pendingReactionRegionId in coloredIds
                ) {
                    triggerRegionReactionSound = !triggerCompletionCelebration
                    RegionReactionEvent(
                        eventId = nextReactionId.getAndIncrement(),
                        regionId = pendingReactionRegionId,
                        anchorX = pendingReactionAnchor?.first ?: 0.5f,
                        anchorY = pendingReactionAnchor?.second ?: 0.5f,
                        colorArgb = pendingReactionColorArgb
                    )
                } else {
                    null
                }

                state.copy(
                    coloredRegionIds = coloredIds,
                    filledRegionCount = coloredIds.size,
                    isCompleted = nowCompleted,
                    hasCelebratedCompletion = if (isUndoAction) {
                        state.hasCelebratedCompletion || nowCompleted
                    } else {
                        state.hasCelebratedCompletion || triggerCompletionCelebration || nowCompleted
                    },
                    showCompletionDialog = when {
                        triggerCompletionCelebration -> true
                        isUndoAction && !nowCompleted -> false
                        else -> state.showCompletionDialog
                    },
                    lastRegionReaction = reaction ?: state.lastRegionReaction,
                    completionBurstId = if (triggerCompletionCelebration) {
                        state.completionBurstId + 1L
                    } else {
                        state.completionBurstId
                    }
                )
            }

            if (triggerCompletionCelebration) {
                onCompletedSound()
                persistProgress(explicitFeedback = false)
            } else if (triggerRegionReactionSound) {
                onRegionCompletedSound()
            }
        }
    }

    fun selectTool(tool: ColoringTool) {
        clearTransientStrokeState()
        _uiState.update { it.copy(selectedTool = tool) }
    }

    fun selectColor(color: Color) {
        if (_uiState.value.selectedTool == ColoringTool.ERASER) {
            clearTransientStrokeState()
        }
        _uiState.update { state ->
            val nextTool = if (state.selectedTool == ColoringTool.ERASER) {
                ColoringTool.BRUSH
            } else {
                state.selectedTool
            }
            state.copy(selectedColor = color, selectedTool = nextTool)
        }
    }

    fun selectBrushSize(preset: BrushSizePreset) {
        _uiState.update { it.copy(brushSize = preset) }
    }

    fun onBucketTap(
        nx: Float,
        ny: Float,
        onFilledSound: () -> Unit = {},
        onRegionCompletedSound: () -> Unit = {},
        onCompletedSound: () -> Unit = {}
    ): Boolean {
        if (!hasLoadedSavedProgress || _uiState.value.isLoading) return false
        if (!nx.isFinite() || !ny.isFinite()) return false
        val mask = regionMask ?: return false
        val regionId = mask.lookupRegionId(nx, ny) ?: return false

        val state = _uiState.value
        val colorArgb = state.selectedColor.toArgb()
        val updatedDoc = ColoringEngine.applyBucketFill(
            state = state.document,
            regionId = regionId,
            colorArgb = colorArgb
        )
        if (updatedDoc === state.document) return false

        hasUnsavedChanges = true
        val prevRevision = documentRevision
        val targetRevision = ++documentRevision
        pendingProgressJob?.cancel()

        val region = illustration.regions.firstOrNull { it.id == regionId }
        val anchorX = region?.samplePoint?.first ?: 0.5f
        val anchorY = region?.samplePoint?.second ?: 0.5f
        val reaction = RegionReactionEvent(
            eventId = nextReactionId.getAndIncrement(),
            regionId = regionId,
            anchorX = anchorX,
            anchorY = anchorY,
            colorArgb = colorArgb
        )

        val tracker = coverageTracker
        if (tracker != null && progressRevision == prevRevision) {
            val prevColoredIds = state.coloredRegionIds
            val wasCompleted = state.isCompleted
            val coloredIds = tracker.sync(updatedDoc.effectivePaintOperations())
            incrementalProgressSyncCount++
            progressRevision = targetRevision
            val nowCompleted = isCompletedFor(coloredIds)
            val newlyCompletedRegion = regionId !in prevColoredIds && regionId in coloredIds
            val triggerCompletionCelebration =
                !state.hasCelebratedCompletion && !wasCompleted && nowCompleted

            _uiState.update { current ->
                current.copy(
                    document = updatedDoc,
                    coloredRegionIds = coloredIds,
                    filledRegionCount = coloredIds.size,
                    isCompleted = nowCompleted,
                    hasCelebratedCompletion = current.hasCelebratedCompletion || triggerCompletionCelebration,
                    showCompletionDialog = current.showCompletionDialog || triggerCompletionCelebration,
                    lastRegionReaction = reaction,
                    completionBurstId = if (triggerCompletionCelebration) {
                        current.completionBurstId + 1L
                    } else {
                        current.completionBurstId
                    }
                )
            }

            if (triggerCompletionCelebration) {
                onCompletedSound()
                persistProgress(explicitFeedback = false)
            } else {
                onFilledSound()
                if (newlyCompletedRegion) {
                    onRegionCompletedSound()
                }
            }
        } else {
            _uiState.update { current ->
                current.copy(
                    document = updatedDoc,
                    lastRegionReaction = reaction
                )
            }
            onFilledSound()
            scheduleAsyncProgressRebuild(
                doc = updatedDoc,
                targetRevision = targetRevision,
                isUndoAction = false,
                canTriggerCompletionCelebration = true,
                pendingReactionRegionId = regionId,
                pendingReactionAnchor = anchorX to anchorY,
                pendingReactionColorArgb = colorArgb,
                onRegionCompletedSound = onRegionCompletedSound,
                onCompletedSound = onCompletedSound
            )
        }
        return true
    }

    fun onStrokeStart(
        nx: Float,
        ny: Float,
        onBrushSound: () -> Unit = {},
        onEraserSound: () -> Unit = {}
    ) {
        if (!hasLoadedSavedProgress || _uiState.value.isLoading) return
        if (!nx.isFinite() || !ny.isFinite()) return
        val state = _uiState.value
        if (state.selectedTool != ColoringTool.BRUSH && state.selectedTool != ColoringTool.ERASER) {
            return
        }
        val clampedX = nx.coerceIn(0f, 1f)
        val clampedY = ny.coerceIn(0f, 1f)

        if (state.selectedTool == ColoringTool.ERASER) {
            strokeStartedOnBackground = false
            val hasPaint = hasCanvasPaint(state.document)
            val overArtwork = regionMask?.rawCodeAt(clampedX, clampedY) != 0
            _activeStrokeState.value = activeStrokeBuffer.start(
                targetRegionId = null,
                initialPoint = NormalizedPoint(clampedX, clampedY)
            )
            if (_isActivelyPainting.value) {
                _isActivelyPainting.value = false
            }
            if (hasPaint && overArtwork) {
                onEraserSound()
            }
            return
        }

        val mask = regionMask ?: return
        val regionId = mask.lookupRegionId(clampedX, clampedY)
        if (regionId != null) {
            strokeStartedOnBackground = false
            _activeStrokeState.value = activeStrokeBuffer.start(
                targetRegionId = regionId,
                initialPoint = NormalizedPoint(clampedX, clampedY)
            )
            if (!_isActivelyPainting.value) {
                _isActivelyPainting.value = true
            }
            onBrushSound()
        } else if (mask.rawCodeAt(clampedX, clampedY) == -1) {
            // Landed right on an outline line; wait to lock once pointer moves into a fillable region
            clearTransientStrokeState()
        } else {
            // Started on outside background: prevent painting outside the artwork
            clearTransientStrokeState()
            strokeStartedOnBackground = true
        }
    }

    fun onStrokeMove(
        nx: Float,
        ny: Float,
        onBrushSound: () -> Unit = {},
        onEraserSound: () -> Unit = {}
    ) {
        if (!hasLoadedSavedProgress || !nx.isFinite() || !ny.isFinite()) return
        val clampedX = nx.coerceIn(0f, 1f)
        val clampedY = ny.coerceIn(0f, 1f)
        val currentState = _uiState.value
        val currentTool = currentState.selectedTool

        if (currentTool == ColoringTool.BRUSH && activeStrokeBuffer.currentTargetRegionId == null) {
            if (strokeStartedOnBackground) return
            val mask = regionMask ?: return
            val enteredRegionId = mask.lookupRegionId(clampedX, clampedY)
            if (enteredRegionId == null) {
                if (mask.rawCodeAt(clampedX, clampedY) == 0) {
                    strokeStartedOnBackground = true
                }
                return
            }
            _activeStrokeState.value = activeStrokeBuffer.start(
                targetRegionId = enteredRegionId,
                initialPoint = NormalizedPoint(clampedX, clampedY)
            )
            if (!_isActivelyPainting.value) {
                _isActivelyPainting.value = true
            }
            onBrushSound()
            return
        }

        val last = activeStrokeBuffer.lastPointOrNull() ?: return
        val dist = hypot(clampedX - last.x, clampedY - last.y)
        if (dist < MIN_STROKE_POINT_SPACING) return

        val nextState = activeStrokeBuffer.appendIfUnderLimit(
            point = NormalizedPoint(clampedX, clampedY),
            maxPoints = MAX_POINTS_PER_STROKE
        ) ?: return
        _activeStrokeState.value = nextState

        if (currentTool == ColoringTool.BRUSH) {
            onBrushSound()
        } else if (currentTool == ColoringTool.ERASER &&
            hasCanvasPaint(currentState.document) &&
            regionMask?.rawCodeAt(clampedX, clampedY) != 0
        ) {
            onEraserSound()
        }
    }

    private fun hasCanvasPaint(doc: ColoringDocumentState): Boolean {
        return doc.regionColors.isNotEmpty() ||
            doc.strokes.isNotEmpty() ||
            doc.effectivePaintOperations().isNotEmpty()
    }

    fun onStrokeEnd(
        onRegionCompletedSound: () -> Unit = {},
        onCompletedSound: () -> Unit = {}
    ) {
        strokeStartedOnBackground = false
        val state = _uiState.value
        val isEraser = state.selectedTool == ColoringTool.ERASER
        val committed = activeStrokeBuffer.commitAndClear(requireTargetRegion = !isEraser)
        if (committed == null) {
            clearTransientStrokeState()
            return
        }
        val targetRegionId = committed.targetRegionId
        val points = committed.points
        val colorArgb = state.selectedColor.toArgb()
        val stroke = BrushStroke(
            id = nextStrokeId.getAndIncrement(),
            points = points,
            colorArgb = colorArgb,
            normalizedRadius = state.brushSize.normalizedRadius,
            isEraser = isEraser,
            targetRegionId = targetRegionId
        )
        val updatedDoc = ColoringEngine.applyStroke(state.document, stroke)
        hasUnsavedChanges = true

        val prevRevision = documentRevision
        val targetRevision = ++documentRevision
        pendingProgressJob?.cancel()

        val tracker = coverageTracker
        if (tracker != null && progressRevision == prevRevision) {
            val wasCompleted = state.isCompleted
            val prevColoredIds = if (!isEraser) state.coloredRegionIds else emptySet()
            val coloredIds = tracker.sync(updatedDoc.effectivePaintOperations())
            incrementalProgressSyncCount++
            progressRevision = targetRevision
            val nowCompleted = isCompletedFor(coloredIds)
            val triggerCompletionCelebration =
                !state.hasCelebratedCompletion && !wasCompleted && nowCompleted
            val newlyColoredRegionId = if (!isEraser) {
                (coloredIds - prevColoredIds).firstOrNull()
            } else {
                null
            }
            val triggerRegionReactionSound =
                newlyColoredRegionId != null && !triggerCompletionCelebration
            val reaction = newlyColoredRegionId?.let { regionId ->
                val region = illustration.regions.firstOrNull { it.id == regionId }
                RegionReactionEvent(
                    eventId = nextReactionId.getAndIncrement(),
                    regionId = regionId,
                    anchorX = region?.samplePoint?.first ?: points.last().x,
                    anchorY = region?.samplePoint?.second ?: points.last().y,
                    colorArgb = colorArgb
                )
            }

            _uiState.update { current ->
                current.copy(
                    document = updatedDoc,
                    coloredRegionIds = coloredIds,
                    filledRegionCount = coloredIds.size,
                    isCompleted = nowCompleted,
                    hasCelebratedCompletion = current.hasCelebratedCompletion || triggerCompletionCelebration,
                    showCompletionDialog = current.showCompletionDialog || triggerCompletionCelebration,
                    lastRegionReaction = reaction ?: current.lastRegionReaction,
                    completionBurstId = if (triggerCompletionCelebration) {
                        current.completionBurstId + 1L
                    } else {
                        current.completionBurstId
                    }
                )
            }
            _activeStrokeState.value = committed.clearedState
            if (_isActivelyPainting.value) {
                _isActivelyPainting.value = false
            }

            if (triggerCompletionCelebration) {
                onCompletedSound()
                persistProgress(explicitFeedback = false)
            } else if (triggerRegionReactionSound) {
                onRegionCompletedSound()
            }
        } else {
            _uiState.update { current ->
                current.copy(document = updatedDoc)
            }
            _activeStrokeState.value = committed.clearedState
            if (_isActivelyPainting.value) {
                _isActivelyPainting.value = false
            }
            val anchor = if (targetRegionId != null) {
                val region = illustration.regions.firstOrNull { it.id == targetRegionId }
                (region?.samplePoint?.first ?: points.last().x) to
                    (region?.samplePoint?.second ?: points.last().y)
            } else {
                null
            }
            scheduleAsyncProgressRebuild(
                doc = updatedDoc,
                targetRevision = targetRevision,
                isUndoAction = false,
                canTriggerCompletionCelebration = true,
                pendingReactionRegionId = targetRegionId,
                pendingReactionAnchor = anchor,
                pendingReactionColorArgb = colorArgb,
                onRegionCompletedSound = onRegionCompletedSound,
                onCompletedSound = onCompletedSound
            )
        }
    }

    fun onStrokeCancel() {
        clearTransientStrokeState()
    }

    fun undo(onUndoSound: () -> Unit = {}) {
        if (!hasLoadedSavedProgress) return
        clearTransientStrokeState()
        val state = _uiState.value
        val updatedDoc = ColoringEngine.undo(state.document)
        if (updatedDoc === state.document) {
            noOpHistoryActionCount++
            return
        }
        hasUnsavedChanges = true
        applyHistoryDocumentChange(updatedDoc = updatedDoc, isUndoAction = true)
        onUndoSound()
    }

    fun redo(onRedoSound: () -> Unit = {}) {
        if (!hasLoadedSavedProgress) return
        clearTransientStrokeState()
        val state = _uiState.value
        val updatedDoc = ColoringEngine.redo(state.document)
        if (updatedDoc === state.document) {
            noOpHistoryActionCount++
            return
        }
        hasUnsavedChanges = true
        applyHistoryDocumentChange(updatedDoc = updatedDoc, isUndoAction = false)
        onRedoSound()
    }

    private fun applyHistoryDocumentChange(
        updatedDoc: ColoringDocumentState,
        isUndoAction: Boolean
    ) {
        val prevRevision = documentRevision
        val targetRevision = ++documentRevision
        pendingProgressJob?.cancel()

        val effectiveOps = updatedDoc.effectivePaintOperations()
        val tracker = coverageTracker
        if (effectiveOps.isEmpty()) {
            tracker?.clearAndSnapshot()
            progressRevision = targetRevision
            _uiState.update { current ->
                current.copy(
                    document = updatedDoc,
                    coloredRegionIds = emptySet(),
                    filledRegionCount = 0,
                    isCompleted = false,
                    showCompletionDialog = false
                )
            }
            return
        }

        if (tracker != null &&
            progressRevision == prevRevision &&
            tracker.estimateOpsToSync(effectiveOps) <= syncUndoReplayOpLimit
        ) {
            val coloredIds = tracker.sync(effectiveOps)
            incrementalProgressSyncCount++
            progressRevision = targetRevision
            val nowCompleted = isCompletedFor(coloredIds)
            _uiState.update { current ->
                current.copy(
                    document = updatedDoc,
                    coloredRegionIds = coloredIds,
                    filledRegionCount = coloredIds.size,
                    isCompleted = nowCompleted,
                    hasCelebratedCompletion = current.hasCelebratedCompletion || nowCompleted,
                    showCompletionDialog = if (isUndoAction && !nowCompleted) {
                        false
                    } else {
                        current.showCompletionDialog
                    }
                )
            }
            return
        }

        _uiState.update { current ->
            current.copy(
                document = updatedDoc,
                showCompletionDialog = if (isUndoAction) false else current.showCompletionDialog
            )
        }
        scheduleAsyncProgressRebuild(
            doc = updatedDoc,
            targetRevision = targetRevision,
            isUndoAction = isUndoAction,
            canTriggerCompletionCelebration = false
        )
    }

    fun clearCanvas(onClearedSound: () -> Unit = {}) {
        if (!hasLoadedSavedProgress) return
        clearTransientStrokeState()
        val state = _uiState.value
        val updatedDoc = ColoringEngine.clearCanvas(state.document)
        if (updatedDoc === state.document) {
            noOpHistoryActionCount++
            return
        }
        hasUnsavedChanges = true
        val targetRevision = ++documentRevision
        pendingProgressJob?.cancel()
        coverageTracker?.clearAndSnapshot()
        progressRevision = targetRevision

        _uiState.update { current ->
            current.copy(
                document = updatedDoc,
                coloredRegionIds = emptySet(),
                filledRegionCount = 0,
                isCompleted = false,
                hasCelebratedCompletion = false,
                showCompletionDialog = false,
                lastRegionReaction = null
            )
        }
        onClearedSound()
    }

    fun onGestureTransform(
        centroidX: Float,
        centroidY: Float,
        panChangeX: Float,
        panChangeY: Float,
        zoomChange: Float,
        canvasWidth: Float,
        canvasHeight: Float
    ) {
        _uiState.update { state ->
            state.copy(
                viewport = ViewportTransform.transformByGesture(
                    current = state.viewport,
                    centroidX = centroidX,
                    centroidY = centroidY,
                    panChangeX = panChangeX,
                    panChangeY = panChangeY,
                    zoomChange = zoomChange,
                    canvasWidth = canvasWidth,
                    canvasHeight = canvasHeight
                )
            )
        }
    }

    fun zoomIn(canvasWidth: Float, canvasHeight: Float) {
        _uiState.update { state ->
            state.copy(
                viewport = ViewportTransform.stepZoom(
                    current = state.viewport,
                    deltaScale = 0.5f,
                    canvasWidth = canvasWidth,
                    canvasHeight = canvasHeight
                )
            )
        }
    }

    fun zoomOut(canvasWidth: Float, canvasHeight: Float) {
        _uiState.update { state ->
            state.copy(
                viewport = ViewportTransform.stepZoom(
                    current = state.viewport,
                    deltaScale = -0.5f,
                    canvasWidth = canvasWidth,
                    canvasHeight = canvasHeight
                )
            )
        }
    }

    fun resetZoom() {
        _uiState.update { it.copy(viewport = ViewportState()) }
    }

    fun dismissCompletionDialog() {
        _uiState.update { it.copy(showCompletionDialog = false) }
    }

    fun saveArtwork(
        explicitFeedback: Boolean = true,
        onSavedSound: () -> Unit = {},
        onFinished: (() -> Unit)? = null
    ) {
        persistProgress(
            explicitFeedback = explicitFeedback,
            onSavedSound = onSavedSound,
            onFinished = onFinished
        )
    }

    private fun persistProgress(
        explicitFeedback: Boolean,
        onSavedSound: () -> Unit = {},
        onFinished: (() -> Unit)? = null
    ) {
        val state = _uiState.value
        if (!hasLoadedSavedProgress || state.isLoading) {
            onFinished?.invoke()
            return
        }

        val doc = state.document
        val effectiveOps = doc.effectivePaintOperations()
        val hasContent = doc.regionColors.isNotEmpty() || doc.strokes.isNotEmpty() || effectiveOps.isNotEmpty()
        if (!explicitFeedback && (!hasUnsavedChanges || (!hasContent && !hadWorkOnDisk && inFlightSaveCount == 0))) {
            val activeJob = lastSaveJob
            if (onFinished != null) {
                if (activeJob != null && activeJob.isActive) {
                    viewModelScope.launch {
                        activeJob.join()
                        onFinished()
                    }
                } else {
                    onFinished()
                }
            }
            return
        }

        val timestamp = if (doc.lastEditedTimestamp > 0L) doc.lastEditedTimestamp else System.currentTimeMillis()
        val snapshotRevision = documentRevision
        val reuseCurrentProgress = progressRevision == snapshotRevision
        val cachedColoredIds = if (reuseCurrentProgress) state.coloredRegionIds else null
        val cachedCompleted = if (reuseCurrentProgress) state.isCompleted else null
        if (reuseCurrentProgress) {
            persistedReusedProgressCount++
        }
        val maskForFallback = if (reuseCurrentProgress) null else regionMask

        latestQueuedSaveRevision = maxOf(latestQueuedSaveRevision, snapshotRevision)
        inFlightSaveCount++
        _uiState.update { it.copy(isSaving = true) }

        val job = viewModelScope.launch {
            var saved = false
            var skippedAsStale = false
            try {
                val (coloredIds, completed) = if (cachedColoredIds != null && cachedCompleted != null) {
                    cachedColoredIds to cachedCompleted
                } else {
                    withContext(progressDispatcher) {
                        val ids = if (maskForFallback != null) {
                            val tracker = maskForFallback.createCoverageTracker()
                            tracker.sync(effectiveOps)
                        } else {
                            doc.coloredRegionIds(illustration, emptySet())
                        }
                        ids to isCompletedFor(ids)
                    }
                }
                val snapshot = SavedArtwork(
                    illustrationId = illustration.id,
                    regionColors = doc.regionColors,
                    strokes = doc.strokes,
                    filledRegionIds = coloredIds,
                    isCompleted = completed,
                    lastEditedTimestamp = timestamp,
                    paintOperations = effectiveOps
                )
                saveMutex.withLock {
                    if (snapshotRevision < lastPersistedRevision ||
                        (!explicitFeedback && snapshotRevision <= lastPersistedRevision) ||
                        (!explicitFeedback && snapshotRevision < latestQueuedSaveRevision)
                    ) {
                        skippedAsStale = true
                        saved = true
                    } else {
                        saved = storageRepo.saveArtwork(snapshot)
                        if (saved) {
                            lastPersistedRevision = maxOf(lastPersistedRevision, snapshotRevision)
                            hadWorkOnDisk = hasContent
                            hasUnsavedChanges = documentRevision > lastPersistedRevision
                        } else {
                            hasUnsavedChanges = true
                        }
                    }
                }
            } finally {
                inFlightSaveCount = (inFlightSaveCount - 1).coerceAtLeast(0)
                val stillSaving = inFlightSaveCount > 0
                _uiState.update { current ->
                    current.copy(
                        isSaving = stillSaving,
                        saveConfirmationCount = if (explicitFeedback && saved && !skippedAsStale) {
                            current.saveConfirmationCount + 1
                        } else {
                            current.saveConfirmationCount
                        },
                        saveErrorCount = if (!saved && !skippedAsStale) {
                            current.saveErrorCount + 1
                        } else {
                            current.saveErrorCount
                        }
                    )
                }
                if (explicitFeedback && saved && !skippedAsStale) {
                    onSavedSound()
                }
                onFinished?.invoke()
            }
        }
        lastSaveJob = job
    }

    override fun onCleared() {
        clearTransientStrokeState()
        super.onCleared()
    }

    companion object {
        private const val MIN_STROKE_POINT_SPACING = 0.0032f
        internal const val MAX_POINTS_PER_STROKE = 2500
        internal const val DEFAULT_SYNC_UNDO_REPLAY_OP_LIMIT = 24
    }

    class Factory(
        private val application: Application,
        private val illustrationId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ColoringStudioViewModel(application, illustrationId) as T
        }
    }
}
