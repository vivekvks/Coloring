package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.coloring.BabyDinosaurIllustration
import com.example.coloring.BabyLionIllustration
import com.example.coloring.BabyPandaIllustration
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringTool
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import com.example.data.ArtworkProgressSummary
import com.example.data.ArtworkStorageRepository
import com.example.data.ArtworkSyncBus
import com.example.data.SavedArtwork
import com.example.ui.screens.ColoringStudioScreen
import com.example.ui.theme.ColorJoyTheme
import com.example.viewmodel.ColorJoyViewModel
import com.example.viewmodel.ColoringStudioViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProgressSyncAndSaveReliabilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var tempDir: File

    private val touchedIds = listOf(
        BabyLionIllustration.ILLUSTRATION_ID,
        BabyPandaIllustration.ILLUSTRATION_ID,
        BabyDinosaurIllustration.ILLUSTRATION_ID
    )

    private class QueuedDispatcher : CoroutineDispatcher() {
        private val queue = ArrayDeque<Runnable>()
        val pendingCount: Int get() = queue.size

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            synchronized(queue) {
                queue.addLast(block)
            }
        }

        fun runOne(): Boolean {
            val next = synchronized(queue) { queue.pollFirst() } ?: return false
            next.run()
            return true
        }

        fun runAll() {
            while (runOne()) {
                // drain all queued tasks
            }
        }
    }

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        tempDir = File(app.cacheDir, "s1s2_test_${System.nanoTime()}").apply { mkdirs() }
        touchedIds.forEach { ArtworkSyncBus.notifyDeleted(it) }
    }

    @After
    fun tearDown() {
        touchedIds.forEach { ArtworkSyncBus.notifyDeleted(it) }
        tempDir.deleteRecursively()
    }

    private fun drainMain() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun drain(vararg dispatchers: QueuedDispatcher) {
        repeat(40) {
            var progressed = false
            for (d in dispatchers) {
                while (d.runOne()) {
                    progressed = true
                }
            }
            drainMain()
            if (!progressed && dispatchers.all { it.pendingCount == 0 }) return
        }
    }

    private fun waitForStudioLoaded(
        vm: ColoringStudioViewModel,
        vararg dispatchers: QueuedDispatcher
    ) {
        repeat(100) {
            for (d in dispatchers) d.runAll()
            drainMain()
            if (!vm.uiState.value.isLoading && vm.uiState.value.isMaskReady) return
            Thread.sleep(5)
        }
        error("Timed out waiting for ColoringStudioViewModel to load")
    }

    private fun sampleArtwork(
        id: String,
        filledIds: Set<String>,
        timestamp: Long,
        strokes: List<BrushStroke> = emptyList(),
        ops: List<PaintOperation> = emptyList()
    ): SavedArtwork = SavedArtwork(
        illustrationId = id,
        regionColors = filledIds.associateWith { 0xFFFF7043.toInt() },
        strokes = strokes,
        filledRegionIds = filledIds,
        isCompleted = false,
        lastEditedTimestamp = timestamp,
        paintOperations = ops
    )

    private fun atomicWrite(target: File, temp: File, serialized: String): Boolean {
        temp.writeText(serialized, Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            target.writeText(serialized, Charsets.UTF_8)
        }
        return true
    }

    @Test
    fun concurrentRefresh_reverseOrder_discardsOlderScanAndKeepsNewer(): Unit = runBlocking {
        val directDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
        }
        val orderDispatcher = object : CoroutineDispatcher() {
            val tasks = mutableListOf<Runnable>()
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                tasks.add(block)
            }
        }
        val leoId = BabyLionIllustration.ILLUSTRATION_ID
        val repo = ArtworkStorageRepository(tempDir, directDispatcher, null, null)

        // Persist v1 (1 filled region) and enqueue refresh #1 (held before running).
        assertTrue(repo.saveArtwork(sampleArtwork(leoId, setOf("r1"), timestamp = 1_000L)))
        val vm = ColorJoyViewModel(app, repo, orderDispatcher)
        assertEquals(1, orderDispatcher.tasks.size)
        val refresh1 = orderDispatcher.tasks[0]

        // Persist v2 (3 filled regions, newer timestamp) and enqueue refresh #2.
        assertTrue(repo.saveArtwork(sampleArtwork(leoId, setOf("r1", "r2", "r3"), timestamp = 2_000L)))
        vm.refreshArtworkProgress(force = true)
        assertEquals(2, orderDispatcher.tasks.size)
        val refresh2 = orderDispatcher.tasks[1]

        // Complete refresh #2 FIRST.
        refresh2.run()
        drainMain()
        assertEquals(3, vm.uiState.value.artworkProgressById[leoId]?.filledCount)

        // Now complete older refresh #1 AFTER refresh #2. Its stale result must be discarded.
        refresh1.run()
        drainMain()
        assertEquals(3, vm.uiState.value.artworkProgressById[leoId]?.filledCount)
    }

    @Test
    fun midScanMultipleSavesAndDelete_noneLostAndDeletedNotResurrected(): Unit = runBlocking {
        val directDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
        }
        val leoId = BabyLionIllustration.ILLUSTRATION_ID
        val pandaId = BabyPandaIllustration.ILLUSTRATION_ID
        val foxId = BabyDinosaurIllustration.ILLUSTRATION_ID

        val writerRepo = ArtworkStorageRepository(tempDir, directDispatcher, null, null)
        assertTrue(writerRepo.saveArtwork(sampleArtwork(leoId, setOf("r1"), timestamp = 1_000L)))
        assertTrue(writerRepo.saveArtwork(sampleArtwork(pandaId, setOf("r1"), timestamp = 1_000L)))

        val injectedMidScan = AtomicBoolean(false)
        val scanRepo = ArtworkStorageRepository(
            artworkDir = tempDir,
            ioDispatcher = directDispatcher,
            writeInterceptor = null,
            readInterceptor = { id, _ ->
                if (id == pandaId && injectedMidScan.compareAndSet(false, true)) {
                    // Simulate multiple saves + deletion occurring while disk scan is midway through.
                    runBlocking {
                        writerRepo.saveArtwork(sampleArtwork(leoId, setOf("r1", "r2"), timestamp = 2_000L))
                        writerRepo.saveArtwork(sampleArtwork(foxId, setOf("f1"), timestamp = 2_100L))
                        writerRepo.deleteArtwork(pandaId)
                    }
                }
            }
        )

        val vm = ColorJoyViewModel(app, scanRepo, directDispatcher)
        drainMain()

        assertTrue("Mid-scan interceptor should have fired", injectedMidScan.get())
        val map = vm.uiState.value.artworkProgressById
        assertEquals(2, map[leoId]?.filledCount)
        assertEquals(1, map[foxId]?.filledCount)
        assertNull("Deleted panda artwork must not be resurrected by in-flight scan", map[pandaId])
    }

    @Test
    fun duplicateRefreshWithoutBusChange_skipsRescan_andCacheAvoidsReparse(): Unit = runBlocking {
        val directDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
        }
        val leoId = BabyLionIllustration.ILLUSTRATION_ID
        val repo = ArtworkStorageRepository(tempDir, directDispatcher, null, null)
        assertTrue(repo.saveArtwork(sampleArtwork(leoId, setOf("r1"), timestamp = 1_500L)))

        val vm = ColorJoyViewModel(app, repo, directDispatcher)
        drainMain()

        val initialScans = vm.refreshScanCount
        val initialParses = repo.summaryParseCount
        assertEquals(1, initialScans)
        assertEquals(0, initialParses) // saveArtwork populated summaryCache directly

        // Repeated non-forced refreshes with unchanged bus revision skip scanning entirely.
        vm.refreshArtworkProgress(force = false)
        vm.refreshArtworkProgress(force = false)
        drainMain()
        assertEquals(initialScans, vm.refreshScanCount)
        assertEquals(initialParses, repo.summaryParseCount)

        // Forced refresh rescans but still hits summaryCache without re-parsing JSON.
        vm.refreshArtworkProgress(force = true)
        drainMain()
        assertEquals(initialScans + 1, vm.refreshScanCount)
        assertEquals(initialParses, repo.summaryParseCount)
    }

    @Test
    fun concurrentPersistProgress_keepsIsSavingTrueUntilLastSaveFinishes(): Unit = runBlocking {
        val ioDispatcher = QueuedDispatcher()
        val progressDispatcher = QueuedDispatcher()
        val panda = BabyPandaIllustration.illustration
        val writesStarted = AtomicInteger(0)

        val repo = ArtworkStorageRepository(
            artworkDir = tempDir,
            ioDispatcher = ioDispatcher,
            writeInterceptor = { target, temp, serialized ->
                writesStarted.incrementAndGet()
                atomicWrite(target, temp, serialized)
            },
            readInterceptor = null
        )

        val vm = ColoringStudioViewModel(
            application = app,
            illustrationId = panda.id,
            progressDispatcher = progressDispatcher,
            syncUndoReplayOpLimit = ColoringStudioViewModel.DEFAULT_SYNC_UNDO_REPLAY_OP_LIMIT,
            storageRepo = repo
        )
        waitForStudioLoaded(vm, progressDispatcher, ioDispatcher)

        val r0 = panda.fillableRegions[0]
        val r1 = panda.fillableRegions[1]
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFFF7043))
        vm.onBucketTap(r0.samplePoint.first, r0.samplePoint.second)
        drain(progressDispatcher)

        // Queue save #1 (stays paused on ioDispatcher).
        vm.saveArtwork(explicitFeedback = true)
        drain(progressDispatcher)
        assertTrue(vm.uiState.value.isSaving)
        assertEquals(1, ioDispatcher.pendingCount)

        // Edit and queue save #2 behind save #1.
        vm.onBucketTap(r1.samplePoint.first, r1.samplePoint.second)
        drain(progressDispatcher)
        vm.saveArtwork(explicitFeedback = true)
        drain(progressDispatcher)
        assertTrue(vm.uiState.value.isSaving)

        // Complete save #1 only — save #2 is still queued, so isSaving MUST stay true.
        assertTrue(ioDispatcher.runOne())
        drainMain()
        assertTrue("isSaving must stay true while second save is still in flight", vm.uiState.value.isSaving)
        assertEquals(1, vm.uiState.value.saveConfirmationCount)

        // Complete save #2 — now isSaving becomes false and both regions are persisted.
        drain(progressDispatcher, ioDispatcher)
        assertFalse(vm.uiState.value.isSaving)
        assertEquals(2, vm.uiState.value.saveConfirmationCount)
        assertEquals(2, writesStarted.get())

        val directRepo = ArtworkStorageRepository(
            tempDir,
            object : CoroutineDispatcher() {
                override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
            },
            null,
            null
        )
        val restored = directRepo.loadArtwork(panda.id)
        assertNotNull(restored)
        assertEquals(setOf(r0.id, r1.id), restored!!.filledRegionIds)
    }

    @Test
    fun olderSaveRevision_cannotOverwriteNewerPersistedRevision(): Unit = runBlocking {
        val directDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
        }
        val progressDispatcher = QueuedDispatcher()
        val ioGate = QueuedDispatcher()
        val fox = BabyDinosaurIllustration.illustration
        val writes = mutableListOf<Int>()

        val gatedRepo = ArtworkStorageRepository(
            artworkDir = tempDir,
            ioDispatcher = ioGate,
            writeInterceptor = { target, temp, serialized ->
                val count = JSONObject(serialized).optJSONArray("filledRegionIds")?.length() ?: 0
                writes.add(count)
                atomicWrite(target, temp, serialized)
            },
            readInterceptor = null
        )
        // Use syncUndoReplayOpLimit = 0 so undo schedules an async progress rebuild on progressDispatcher,
        // letting us hold the older save before it acquires saveMutex while a newer save persists first.
        val vm = ColoringStudioViewModel(
            application = app,
            illustrationId = fox.id,
            progressDispatcher = progressDispatcher,
            syncUndoReplayOpLimit = 0,
            storageRepo = gatedRepo
        )
        waitForStudioLoaded(vm, progressDispatcher, ioGate)

        val r0 = fox.fillableRegions[0]
        val r1 = fox.fillableRegions[1]
        val r2 = fox.fillableRegions[2]
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFF42A5F5))

        // rev 1: fill r0, rev 2: fill r1 (sync incremental progress)
        vm.onBucketTap(r0.samplePoint.first, r0.samplePoint.second)
        vm.onBucketTap(r1.samplePoint.first, r1.samplePoint.second)
        // rev 3: undo back to r0 (non-empty, syncUndoReplayOpLimit=0 -> async rebuild pending on progressDispatcher)
        vm.undo()
        assertFalse(vm.isProgressUpToDate())
        // Queue older non-explicit save for rev 3 (1 region) — paused in progressDispatcher BEFORE saveMutex.
        vm.saveArtwork(explicitFeedback = false)

        // Advance to rev 4 (redo r1, 2 regions) -> rev 5 (fill r2, 3 regions).
        vm.redo()
        vm.onBucketTap(r2.samplePoint.first, r2.samplePoint.second)
        drain(progressDispatcher)
        assertTrue(vm.isProgressUpToDate())
        assertEquals(3, vm.uiState.value.filledRegionCount)

        // Verify rev 5 (3 regions) is persisted and writes never regress from newer back to older.
        vm.saveArtwork(explicitFeedback = true)
        drain(progressDispatcher, ioGate)
        assertFalse(vm.uiState.value.isSaving)
        assertEquals(writes.sorted(), writes)
        assertEquals(3, writes.last())

        val verifyRepo = ArtworkStorageRepository(tempDir, directDispatcher, null, null)
        val restored = verifyRepo.loadArtwork(fox.id)
        assertEquals(setOf(r0.id, r1.id, r2.id), restored?.filledRegionIds)
        assertEquals(3, ArtworkSyncBus.latestSummaries.value[fox.id]?.filledCount)
    }

    @Test
    fun saveFailure_incrementsErrorCount_keepsUnsaved_andRetrySucceeds(): Unit = runBlocking {
        val directDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
        }
        val panda = BabyPandaIllustration.illustration
        val failNextWrite = AtomicBoolean(true)

        val repo = ArtworkStorageRepository(
            artworkDir = tempDir,
            ioDispatcher = directDispatcher,
            writeInterceptor = { target, temp, serialized ->
                if (failNextWrite.compareAndSet(true, false)) {
                    temp.writeText("partial", Charsets.UTF_8)
                    false
                } else {
                    atomicWrite(target, temp, serialized)
                }
            },
            readInterceptor = null
        )

        val vm = ColoringStudioViewModel(
            application = app,
            illustrationId = panda.id,
            progressDispatcher = directDispatcher,
            syncUndoReplayOpLimit = ColoringStudioViewModel.DEFAULT_SYNC_UNDO_REPLAY_OP_LIMIT,
            storageRepo = repo
        )
        waitForStudioLoaded(vm)

        val r0 = panda.fillableRegions[0]
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFF66BB6A))
        vm.onBucketTap(r0.samplePoint.first, r0.samplePoint.second)
        drainMain()

        // First save fails: error counter increments, temp file cleaned up, no JSON created.
        vm.saveArtwork(explicitFeedback = true)
        drainMain()
        assertEquals(1, vm.uiState.value.saveErrorCount)
        assertEquals(0, vm.uiState.value.saveConfirmationCount)
        assertFalse(vm.uiState.value.isSaving)
        assertNull(repo.loadArtwork(panda.id))
        assertTrue(
            "Failed save must clean up temp files",
            tempDir.listFiles().orEmpty().none { it.name.endsWith(".tmp") }
        )

        // Because hasUnsavedChanges remained true, a non-explicit retry writes cleanly!
        vm.saveArtwork(explicitFeedback = false)
        drainMain()
        assertEquals(setOf(r0.id), repo.loadArtwork(panda.id)?.filledRegionIds)

        // Explicit retry confirms success.
        vm.saveArtwork(explicitFeedback = true)
        drainMain()
        assertEquals(1, vm.uiState.value.saveConfirmationCount)
        assertEquals(1, vm.uiState.value.saveErrorCount)
    }

    @Test
    fun exitSave_invokesOnFinishedOnlyAfterInFlightSaveCompletes(): Unit = runBlocking {
        val ioDispatcher = QueuedDispatcher()
        val progressDispatcher = QueuedDispatcher()
        val leo = BabyLionIllustration.illustration

        val repo = ArtworkStorageRepository(tempDir, ioDispatcher, null, null)
        val vm = ColoringStudioViewModel(
            application = app,
            illustrationId = leo.id,
            progressDispatcher = progressDispatcher,
            syncUndoReplayOpLimit = ColoringStudioViewModel.DEFAULT_SYNC_UNDO_REPLAY_OP_LIMIT,
            storageRepo = repo
        )
        waitForStudioLoaded(vm, progressDispatcher, ioDispatcher)

        val r0 = leo.fillableRegions[0]
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFFFCA28))
        vm.onBucketTap(r0.samplePoint.first, r0.samplePoint.second)
        drain(progressDispatcher)

        val exited = AtomicBoolean(false)
        vm.saveArtwork(explicitFeedback = false, onFinished = { exited.set(true) })
        drain(progressDispatcher)

        assertFalse("onFinished must wait until in-flight save completes", exited.get())
        assertTrue(vm.uiState.value.isSaving)

        drain(progressDispatcher, ioDispatcher)
        assertTrue("onFinished must run once save finishes", exited.get())
        assertFalse(vm.uiState.value.isSaving)
        assertEquals(1, ArtworkSyncBus.latestSummaries.value[leo.id]?.filledCount)
    }

    @Test
    fun exitSaveFailure_stillInvokesOnFinishedSoUserIsNotTrapped(): Unit = runBlocking {
        val directDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
        }
        val leo = BabyLionIllustration.illustration
        val repo = ArtworkStorageRepository(
            artworkDir = tempDir,
            ioDispatcher = directDispatcher,
            writeInterceptor = { _, _, _ -> false },
            readInterceptor = null
        )

        val vm = ColoringStudioViewModel(
            application = app,
            illustrationId = leo.id,
            progressDispatcher = directDispatcher,
            syncUndoReplayOpLimit = ColoringStudioViewModel.DEFAULT_SYNC_UNDO_REPLAY_OP_LIMIT,
            storageRepo = repo
        )
        waitForStudioLoaded(vm)

        val r0 = leo.fillableRegions[0]
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFFFCA28))
        vm.onBucketTap(r0.samplePoint.first, r0.samplePoint.second)
        drainMain()

        val exited = AtomicBoolean(false)
        vm.saveArtwork(explicitFeedback = false, onFinished = { exited.set(true) })
        drainMain()

        assertTrue(exited.get())
        assertEquals(1, vm.uiState.value.saveErrorCount)
        assertFalse(vm.uiState.value.isSaving)
    }

    @Test
    fun atomicWriteAndLegacyJsonCompatibility_preserved(): Unit = runBlocking {
        val directDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
        }
        val leoId = BabyLionIllustration.ILLUSTRATION_ID
        val repo = ArtworkStorageRepository(tempDir, directDispatcher, null, null)

        val stroke = BrushStroke(
            id = 7L,
            points = listOf(NormalizedPoint(0.2f, 0.3f), NormalizedPoint(0.4f, 0.5f)),
            colorArgb = 0xFFE91E63.toInt(),
            normalizedRadius = 0.03f,
            isEraser = false,
            targetRegionId = "r1"
        )
        val ops = listOf(
            PaintOperation.Fill(opId = 1L, regionId = "r1", colorArgb = 0xFF00BCD4.toInt()),
            PaintOperation.Stroke(opId = 2L, stroke = stroke)
        )
        assertTrue(repo.saveArtwork(sampleArtwork(leoId, setOf("r1"), timestamp = 3_000L, listOf(stroke), ops)))
        assertTrue(tempDir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })

        val loaded = repo.loadArtwork(leoId)
        assertNotNull(loaded)
        assertEquals(2, loaded!!.paintOperations.size)
        assertTrue(loaded.paintOperations[0] is PaintOperation.Fill)
        assertTrue(loaded.paintOperations[1] is PaintOperation.Stroke)

        // Legacy JSON missing filledRegionIds and paintOperations, with a white (-1) entry.
        val legacyFile = File(tempDir, "${BabyPandaIllustration.ILLUSTRATION_ID}.json")
        legacyFile.writeText(
            """
            {
              "version": 1,
              "illustrationId": "${BabyPandaIllustration.ILLUSTRATION_ID}",
              "regionColors": { "r1": -1, "r2": -65536 },
              "strokes": [],
              "isCompleted": false,
              "lastEditedTimestamp": 1234
            }
            """.trimIndent(),
            Charsets.UTF_8
        )
        val legacy = repo.loadArtwork(BabyPandaIllustration.ILLUSTRATION_ID)
        assertNotNull(legacy)
        assertEquals(setOf("r2"), legacy!!.filledRegionIds)
        assertTrue(legacy.paintOperations.isEmpty())
    }

    @Test
    fun artworkSyncBus_rejectsOlderTimestamp_andAcceptsAfterDelete() {
        val id = BabyDinosaurIllustration.ILLUSTRATION_ID
        val newer = ArtworkProgressSummary(id, filledCount = 3, strokeCount = 1, isCompleted = false, lastEditedTimestamp = 5_000L)
        val older = ArtworkProgressSummary(id, filledCount = 1, strokeCount = 0, isCompleted = false, lastEditedTimestamp = 4_000L)

        assertTrue(ArtworkSyncBus.notifySaved(newer))
        assertFalse(ArtworkSyncBus.notifySaved(older))
        assertEquals(3, ArtworkSyncBus.latestSummaries.value[id]?.filledCount)

        ArtworkSyncBus.notifyDeleted(id)
        assertNull(ArtworkSyncBus.latestSummaries.value[id])

        assertTrue(ArtworkSyncBus.notifySaved(older))
        assertEquals(1, ArtworkSyncBus.latestSummaries.value[id]?.filledCount)
    }

    @Test
    fun studioUi_displaysSaveErrorToastWhenSaveFails() {
        val directDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
        }
        val leo = BabyLionIllustration.illustration
        val failingRepo = ArtworkStorageRepository(
            artworkDir = tempDir,
            ioDispatcher = directDispatcher,
            writeInterceptor = { _, _, _ -> false },
            readInterceptor = null
        )
        val studioVm = ColoringStudioViewModel(
            application = app,
            illustrationId = leo.id,
            progressDispatcher = directDispatcher,
            syncUndoReplayOpLimit = ColoringStudioViewModel.DEFAULT_SYNC_UNDO_REPLAY_OP_LIMIT,
            storageRepo = failingRepo
        )
        waitForStudioLoaded(studioVm)

        composeRule.setContent {
            ColorJoyTheme {
                ColoringStudioScreen(
                    studioViewModel = studioVm,
                    hapticsEnabled = false,
                    isMusicEnabled = false,
                    isSoundEnabled = false,
                    onBackClick = {},
                    onToggleMusic = {},
                    onToggleSound = {},
                    onPlayTapSound = {},
                    onPlayColorSelectSound = {},
                    onPlayBrushSound = {},
                    onPlayEraserSound = {},
                    onPlayBucketSound = {},
                    onPlaySaveSound = {},
                    onPlayCelebrationSound = {}
                )
            }
        }
        composeRule.waitForIdle()

        studioVm.saveArtwork(explicitFeedback = true)
        drainMain()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("save_error_toast").assertIsDisplayed()
    }
}
