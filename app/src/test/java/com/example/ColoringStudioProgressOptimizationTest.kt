package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.coloring.BabyDinosaurIllustration
import com.example.coloring.BabyPandaIllustration
import com.example.coloring.BrushSizePreset
import com.example.coloring.ColoringTool
import com.example.coloring.IllustrationCatalog
import com.example.coloring.RegionMask
import com.example.data.ArtworkStorageRepository
import com.example.viewmodel.ColoringStudioViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.ArrayDeque
import kotlin.coroutines.CoroutineContext

/**
 * Robolectric tests verifying ColoringStudioViewModel P2 progress optimizations:
 * - Zero redundant full-history scans during bucket fill, brush/eraser stroke, undo/redo, and save.
 * - No-op undo/redo/clear skip progress calculation completely.
 * - Stale background rebuild results cannot overwrite newer document state.
 * - Rapid consecutive painting actions maintain exact parity with RegionMask.
 * - Persistence during a pending async rebuild saves accurate off-Main progress.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ColoringStudioProgressOptimizationTest {

    /**
     * Manual FIFO dispatcher simulating a delayed background thread so tests can deterministically
     * hold an async rebuild in flight, mutate the document to a newer revision, and release it.
     */
    private class QueuedTestDispatcher : CoroutineDispatcher() {
        private val queue = ArrayDeque<Runnable>()

        val pendingCount: Int get() = queue.size

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            queue.addLast(block)
        }

        fun runNext(): Boolean {
            val task = queue.pollFirst() ?: return false
            task.run()
            return true
        }

        fun runAll() {
            while (queue.isNotEmpty()) {
                queue.pollFirst().run()
            }
        }
    }

    private fun waitForLoaded(
        vm: ColoringStudioViewModel,
        dispatcher: QueuedTestDispatcher? = null
    ) {
        repeat(100) {
            dispatcher?.runAll()
            shadowOf(Looper.getMainLooper()).idle()
            if (!vm.uiState.value.isLoading && vm.uiState.value.isMaskReady) return
            Thread.sleep(10)
        }
        error("Timed out waiting for ColoringStudioViewModel to load")
    }

    private fun drainMainAndBackground(dispatcher: QueuedTestDispatcher) {
        repeat(20) {
            dispatcher.runAll()
            shadowOf(Looper.getMainLooper()).idle()
            if (dispatcher.pendingCount == 0) return
        }
    }

    @Test
    fun bucketBrushEraserAndSave_eliminateDuplicateProgressCalculations(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val illustration = BabyPandaIllustration.illustration
        val mask = RegionMask.buildSync(illustration)
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(illustration.id)

        val vm = ColoringStudioViewModel(app, illustration.id)
        waitForLoaded(vm)

        val r0 = illustration.fillableRegions[0]
        val r1 = illustration.fillableRegions[1]

        // Bucket fill: 1 incremental sync, 0 full rebuilds
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFE53935))
        assertTrue(vm.onBucketTap(r0.samplePoint.first, r0.samplePoint.second))
        assertEquals(1, vm.incrementalProgressSyncCount)
        assertEquals(0, vm.fullProgressRebuildCount)

        // Brush stroke: 1 incremental sync, 0 full rebuilds
        vm.selectTool(ColoringTool.BRUSH)
        vm.selectBrushSize(BrushSizePreset.LARGE)
        vm.selectColor(Color(0xFF1E88E5))
        vm.onStrokeStart(r1.samplePoint.first, r1.samplePoint.second)
        vm.onStrokeMove(r1.samplePoint.first + 0.02f, r1.samplePoint.second)
        vm.onStrokeEnd()
        assertEquals(2, vm.incrementalProgressSyncCount)
        assertEquals(0, vm.fullProgressRebuildCount)

        // Eraser stroke: 1 incremental sync, 0 full rebuilds
        vm.selectTool(ColoringTool.ERASER)
        vm.onStrokeStart(r0.samplePoint.first, r0.samplePoint.second)
        vm.onStrokeMove(r0.samplePoint.first + 0.02f, r0.samplePoint.second)
        vm.onStrokeEnd()
        assertEquals(3, vm.incrementalProgressSyncCount)
        assertEquals(0, vm.fullProgressRebuildCount)

        // Exact parity with reference mask
        val doc = vm.uiState.value.document
        val refCovered = mask.computeCoveredRegionIds(
            regionColors = doc.regionColors,
            strokes = doc.strokes,
            paintOperations = doc.effectivePaintOperations()
        )
        assertEquals(refCovered, vm.uiState.value.coloredRegionIds)

        // Save reuses cached up-to-date progress without recomputing
        vm.saveArtwork(explicitFeedback = true)
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(50)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, vm.persistedReusedProgressCount)
        assertEquals(3, vm.incrementalProgressSyncCount)
        assertEquals(0, vm.fullProgressRebuildCount)

        val saved = repo.loadArtwork(illustration.id)
        assertNotNull(saved)
        assertEquals(refCovered, saved!!.filledRegionIds)

        repo.deleteArtwork(illustration.id)
    }

    @Test
    fun noOpUndoRedoClear_skipProgressWork() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val illustration = BabyPandaIllustration.illustration
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(illustration.id)

        val vm = ColoringStudioViewModel(app, illustration.id)
        waitForLoaded(vm)

        var undoSounds = 0
        var redoSounds = 0
        var clearSounds = 0

        vm.undo { undoSounds++ }
        vm.redo { redoSounds++ }
        vm.clearCanvas { clearSounds++ }

        assertEquals(0, undoSounds)
        assertEquals(0, redoSounds)
        assertEquals(0, clearSounds)
        assertEquals(3, vm.noOpHistoryActionCount)
        assertEquals(0, vm.incrementalProgressSyncCount)
        assertEquals(0, vm.fullProgressRebuildCount)
    }

    @Test
    fun staleBackgroundRebuild_neverOverwritesNewerDocumentState(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val illustration = BabyDinosaurIllustration.illustration
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(illustration.id)

        val dispatcher = QueuedTestDispatcher()
        // Force undo/redo replays onto background dispatcher by setting syncUndoReplayOpLimit = 0
        val vm = ColoringStudioViewModel(
            application = app,
            illustrationId = illustration.id,
            progressDispatcher = dispatcher,
            syncUndoReplayOpLimit = 0
        )
        waitForLoaded(vm, dispatcher)

        val fillable = illustration.fillableRegions
        val r0 = fillable[0]
        val r1 = fillable[1]
        val r2 = fillable[2]

        // Create 3 filled regions synchronously via incremental appends
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFE53935))
        assertTrue(vm.onBucketTap(r0.samplePoint.first, r0.samplePoint.second))
        assertTrue(vm.onBucketTap(r1.samplePoint.first, r1.samplePoint.second))
        assertTrue(vm.onBucketTap(r2.samplePoint.first, r2.samplePoint.second))
        assertEquals(setOf(r0.id, r1.id, r2.id), vm.uiState.value.coloredRegionIds)

        // Undo r2 -> triggers async rebuild for {r0, r1} (held in queue!)
        vm.undo()
        assertFalse(vm.isProgressUpToDate())
        assertEquals(1, dispatcher.pendingCount)

        // While rev-N undo rebuild is still queued, user immediately fills r2 again (rev N+1)
        assertTrue(vm.onBucketTap(r2.samplePoint.first, r2.samplePoint.second))
        val revNPlus1Doc = vm.uiState.value.document

        // Drain all queued tasks: stale rebuild must NOT leave {r0, r1}; final state MUST match rev N+1 ({r0, r1, r2})
        drainMainAndBackground(dispatcher)

        val expectedIds = setOf(r0.id, r1.id, r2.id)
        assertTrue(vm.isProgressUpToDate())
        assertEquals(revNPlus1Doc, vm.uiState.value.document)
        assertEquals(expectedIds, vm.uiState.value.coloredRegionIds)
        assertEquals(expectedIds.size, vm.uiState.value.filledRegionCount)

        repo.deleteArtwork(illustration.id)
    }

    @Test
    fun persistProgress_whileAsyncRebuildPending_computesFreshProgressOffMainAndSavesAccurately(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val illustration = BabyDinosaurIllustration.illustration
        val mask = RegionMask.buildSync(illustration)
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(illustration.id)

        val dispatcher = QueuedTestDispatcher()
        val vm = ColoringStudioViewModel(
            application = app,
            illustrationId = illustration.id,
            progressDispatcher = dispatcher,
            syncUndoReplayOpLimit = 0
        )
        waitForLoaded(vm, dispatcher)

        val fillable = illustration.fillableRegions
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFF43A047))
        assertTrue(vm.onBucketTap(fillable[0].samplePoint.first, fillable[0].samplePoint.second))
        assertTrue(vm.onBucketTap(fillable[1].samplePoint.first, fillable[1].samplePoint.second))

        // Undo fillable[1] -> async rebuild queued; state.coloredRegionIds still holds {r0, r1}
        vm.undo()
        assertFalse(vm.isProgressUpToDate())
        assertEquals(2, vm.uiState.value.filledRegionCount) // stale display value before rebuild lands

        // Persist immediately while rebuild is pending
        vm.saveArtwork(explicitFeedback = true)
        assertEquals(0, vm.persistedReusedProgressCount) // MUST NOT reuse stale progress!

        // Let background work & IO finish
        drainMainAndBackground(dispatcher)
        repeat(20) {
            Thread.sleep(15)
            shadowOf(Looper.getMainLooper()).idle()
            if (repo.loadArtwork(illustration.id) != null) return@repeat
        }

        val expectedIds = mask.computeCoveredRegionIds(
            regionColors = vm.uiState.value.document.regionColors,
            strokes = vm.uiState.value.document.strokes,
            paintOperations = vm.uiState.value.document.effectivePaintOperations()
        )
        val saved = repo.loadArtwork(illustration.id)
        assertNotNull(saved)
        assertEquals(setOf(fillable[0].id), expectedIds)
        assertEquals(expectedIds, saved!!.filledRegionIds)
        assertEquals(expectedIds, vm.uiState.value.coloredRegionIds)
        assertTrue(vm.isProgressUpToDate())

        repo.deleteArtwork(illustration.id)
    }

    @Test
    fun rapidConsecutivePaintingAndCompletion_matchesReferenceAndPersists(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val illustration = IllustrationCatalog.findById(BabyPandaIllustration.ILLUSTRATION_ID)!!
        val mask = RegionMask.buildSync(illustration)
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(illustration.id)

        val vm = ColoringStudioViewModel(app, illustration.id)
        waitForLoaded(vm)

        var completionSounds = 0
        var regionSounds = 0

        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFFFB300))
        val fillable = illustration.fillableRegions
        for (i in 0 until fillable.size - 1) {
            val r = fillable[i]
            assertTrue(
                vm.onBucketTap(
                    r.samplePoint.first,
                    r.samplePoint.second,
                    onRegionCompletedSound = { regionSounds++ },
                    onCompletedSound = { completionSounds++ }
                )
            )
        }
        assertFalse(vm.uiState.value.isCompleted)
        assertEquals(0, completionSounds)

        // Rapid undo + redo on last filled region
        vm.undo()
        vm.redo()
        assertEquals(
            mask.computeCoveredRegionIds(
                vm.uiState.value.document.regionColors,
                vm.uiState.value.document.strokes,
                vm.uiState.value.document.effectivePaintOperations()
            ),
            vm.uiState.value.coloredRegionIds
        )

        // Fill final region -> triggers completion celebration and persists reusing state
        val last = fillable.last()
        assertTrue(
            vm.onBucketTap(
                last.samplePoint.first,
                last.samplePoint.second,
                onRegionCompletedSound = { regionSounds++ },
                onCompletedSound = { completionSounds++ }
            )
        )
        assertTrue(vm.uiState.value.isCompleted)
        assertTrue(vm.uiState.value.hasCelebratedCompletion)
        assertEquals(1, completionSounds)
        assertEquals(1, vm.persistedReusedProgressCount)
        assertEquals(0, vm.fullProgressRebuildCount)

        // Wait for async save to land
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idle()
            if (repo.loadArtwork(illustration.id)?.isCompleted == true) return@repeat
            Thread.sleep(15)
        }
        val saved = repo.loadArtwork(illustration.id)
        assertNotNull(saved)
        assertTrue(saved!!.isCompleted)
        assertEquals(fillable.size, saved.filledRegionIds.size)

        repo.deleteArtwork(illustration.id)
    }
}
