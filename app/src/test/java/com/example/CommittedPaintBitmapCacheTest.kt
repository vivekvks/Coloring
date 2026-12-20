package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.coloring.BabyLionIllustration
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringDocumentState
import com.example.coloring.ColoringEngine
import com.example.coloring.CommittedPaintBitmapCache
import com.example.coloring.IllustrationGeometryCache
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import com.example.coloring.replayOperationsToBitmap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric verification suite for Phase 2 — P6 (CommittedPaintBitmapCache):
 * - Pixel-exact replay parity (bucket fill, white clear fill, targeted/untargeted strokes, eraser, dab)
 * - Exact single-op incremental append fast path
 * - Hardened isSamePrefix() / isIdenticalContent() for legacy opId == 0L entries
 * - Large (>24-op) undo/redo and clear/undo-clear async replay with zero-flicker retention
 * - Resize & orientation changes dropping stale mismatched-dimension bitmaps
 * - Concurrent update revision gating (stale jobs cancelled/discarded)
 * - Safe lifecycle release() and dispose() mid-replay
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CommittedPaintBitmapCacheTest {

    private val illustration = BabyLionIllustration.illustration

    private val paletteArgb = listOf(
        Color(0xFFFF595E).toArgb(),
        Color(0xFFFFCA3A).toArgb(),
        Color(0xFF8AC926).toArgb(),
        Color(0xFF1982C4).toArgb(),
        Color(0xFF6A4C93).toArgb(),
        Color(0xFFFF924C).toArgb()
    )

    @Before
    fun setUp() {
        IllustrationGeometryCache.resetStatsAndCacheForTesting()
    }

    private fun buildMixedTimeline(): List<PaintOperation> {
        val regions = illustration.regions
        val r0 = regions[0]
        val r1 = regions[1.coerceAtMost(regions.lastIndex)]
        val r2 = regions[2.coerceAtMost(regions.lastIndex)]
        val (x0, y0) = r0.samplePoint
        val (x1, y1) = r1.samplePoint
        val (x2, y2) = r2.samplePoint

        var nextId = 1L
        return listOf(
            // 1. Bucket fill r0
            PaintOperation.Fill(opId = nextId++, regionId = r0.id, colorArgb = paletteArgb[0]),
            // 2. Bucket fill r1
            PaintOperation.Fill(opId = nextId++, regionId = r1.id, colorArgb = paletteArgb[1]),
            // 3. Bucket fill r2 then white clear fill on r2
            PaintOperation.Fill(opId = nextId++, regionId = r2.id, colorArgb = paletteArgb[2]),
            PaintOperation.Fill(opId = nextId++, regionId = r2.id, colorArgb = Color.White.toArgb()),
            // 4. Targeted brush stroke inside r0
            PaintOperation.Stroke(
                opId = nextId++,
                stroke = BrushStroke(
                    id = 101L,
                    points = listOf(
                        NormalizedPoint((x0 - 0.08f).coerceIn(0.05f, 0.95f), (y0 - 0.05f).coerceIn(0.05f, 0.95f)),
                        NormalizedPoint(x0, y0),
                        NormalizedPoint((x0 + 0.08f).coerceIn(0.05f, 0.95f), (y0 + 0.05f).coerceIn(0.05f, 0.95f))
                    ),
                    colorArgb = paletteArgb[3],
                    normalizedRadius = 0.026f,
                    isEraser = false,
                    targetRegionId = r0.id
                )
            ),
            // 5. Untargeted brush stroke clipped to allFillableClipPath
            PaintOperation.Stroke(
                opId = nextId++,
                stroke = BrushStroke(
                    id = 102L,
                    points = listOf(
                        NormalizedPoint(x0, y0),
                        NormalizedPoint((x0 + x1) * 0.5f, (y0 + y1) * 0.5f),
                        NormalizedPoint(x1, y1)
                    ),
                    colorArgb = paletteArgb[4],
                    normalizedRadius = 0.022f,
                    isEraser = false,
                    targetRegionId = null
                )
            ),
            // 6. Single-point dab
            PaintOperation.Stroke(
                opId = nextId++,
                stroke = BrushStroke(
                    id = 103L,
                    points = listOf(NormalizedPoint(x1, y1)),
                    colorArgb = paletteArgb[5],
                    normalizedRadius = 0.03f,
                    isEraser = false,
                    targetRegionId = null
                )
            ),
            // 7. Eraser crossing filled regions
            PaintOperation.Stroke(
                opId = nextId++,
                stroke = BrushStroke(
                    id = 104L,
                    points = listOf(
                        NormalizedPoint(x0, (y0 - 0.06f).coerceIn(0.05f, 0.95f)),
                        NormalizedPoint(x0, y0),
                        NormalizedPoint(x1, y1)
                    ),
                    colorArgb = Color.Black.toArgb(),
                    normalizedRadius = 0.025f,
                    isEraser = true,
                    targetRegionId = null
                )
            ),
            // 8. Re-fill r2 after earlier white clear
            PaintOperation.Fill(opId = nextId, regionId = r2.id, colorArgb = paletteArgb[2])
        )
    }

    private fun buildLargeHistory(count: Int, colorOffset: Int = 0): List<PaintOperation> {
        val regions = illustration.regions
        val ops = ArrayList<PaintOperation>(count)
        for (i in 0 until count) {
            val region = regions[i % regions.size]
            val opId = (i + 1).toLong()
            val color = paletteArgb[(i + colorOffset) % paletteArgb.size]
            val (rx, ry) = region.samplePoint
            when (i % 4) {
                0 -> ops.add(PaintOperation.Fill(opId = opId, regionId = region.id, colorArgb = color))
                1 -> ops.add(
                    PaintOperation.Stroke(
                        opId = opId,
                        stroke = BrushStroke(
                            id = opId,
                            points = listOf(
                                NormalizedPoint((rx - 0.04f).coerceIn(0.05f, 0.95f), ry),
                                NormalizedPoint((rx + 0.04f).coerceIn(0.05f, 0.95f), ry)
                            ),
                            colorArgb = color,
                            normalizedRadius = 0.02f,
                            isEraser = false,
                            targetRegionId = region.id
                        )
                    )
                )
                2 -> ops.add(
                    PaintOperation.Stroke(
                        opId = opId,
                        stroke = BrushStroke(
                            id = opId,
                            points = listOf(
                                NormalizedPoint(rx, (ry - 0.03f).coerceIn(0.05f, 0.95f)),
                                NormalizedPoint(rx, (ry + 0.03f).coerceIn(0.05f, 0.95f))
                            ),
                            colorArgb = Color.Black.toArgb(),
                            normalizedRadius = 0.015f,
                            isEraser = true,
                            targetRegionId = null
                        )
                    )
                )
                else -> ops.add(
                    PaintOperation.Fill(
                        opId = opId,
                        regionId = region.id,
                        colorArgb = if (i % 8 == 3) Color.White.toArgb() else color
                    )
                )
            }
        }
        return ops
    }

    private fun countNonTransparentPixels(bitmap: ImageBitmap): Int {
        val bmp = bitmap.asAndroidBitmap()
        val pixels = IntArray(bmp.width * bmp.height)
        bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        var count = 0
        for (p in pixels) {
            if ((p ushr 24) != 0) count++
        }
        return count
    }

    private fun assertBitmapsEqual(label: String, expected: ImageBitmap, actual: ImageBitmap) {
        val eb = expected.asAndroidBitmap()
        val ab = actual.asAndroidBitmap()
        assertEquals("$label width mismatch", eb.width, ab.width)
        assertEquals("$label height mismatch", eb.height, ab.height)
        val expectedPixels = IntArray(eb.width * eb.height)
        val actualPixels = IntArray(ab.width * ab.height)
        eb.getPixels(expectedPixels, 0, eb.width, 0, 0, eb.width, eb.height)
        ab.getPixels(actualPixels, 0, ab.width, 0, 0, ab.width, ab.height)
        for (i in expectedPixels.indices) {
            if (expectedPixels[i] != actualPixels[i]) {
                val x = i % eb.width
                val y = i / eb.width
                throw AssertionError(
                    "$label pixel mismatch at ($x, $y): expected=0x${expectedPixels[i].toUInt().toString(16)}, " +
                        "actual=0x${actualPixels[i].toUInt().toString(16)}"
                )
            }
        }
    }

    @Test
    fun pixelParity_mixedTimeline_matchesAcrossDirectSyncAndAsyncReplay() = runTest {
        val size = 160
        val geometry = IllustrationGeometryCache.getOrBuildSync(illustration, size, size)!!
        val ops = buildMixedTimeline()

        // Reference stateless replay
        val reference = replayOperationsToBitmap(ops, size, size, geometry)
        assertTrue("Reference bitmap must contain painted pixels", countNonTransparentPixels(reference) > 0)

        // Sync cache replay
        val syncCache = CommittedPaintBitmapCache(syncReplayOpLimit = 24)
        val syncBitmap = syncCache.ensureSynced(illustration, ops, size, size, geometry)
        assertNotNull(syncBitmap)
        assertEquals(1, syncCache.syncFullReplayCount)
        assertEquals(0, syncCache.asyncReplayStartedCount)
        assertBitmapsEqual("syncVsRef", reference, syncBitmap!!)

        // Async cache replay (force offload with syncReplayOpLimit = 0)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val asyncCache = CommittedPaintBitmapCache(
            syncReplayOpLimit = 0,
            replayDispatcher = dispatcher,
            mainDispatcher = dispatcher
        )
        var readyNotifications = 0
        val initial = asyncCache.ensureSynced(
            illustration = illustration,
            operations = ops,
            width = size,
            height = size,
            geometry = geometry,
            replayScope = scope,
            onAsyncBitmapReady = { readyNotifications++ }
        )
        assertNull("Cold async rebuild must not return stale bitmap", initial)
        assertEquals(1, asyncCache.asyncReplayStartedCount)
        assertTrue(asyncCache.isReplayInFlightForTesting())

        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, readyNotifications)
        assertEquals(1, asyncCache.asyncReplayCommittedCount)
        assertEquals(0, asyncCache.syncFullReplayCount)
        val swapped = asyncCache.ensureSynced(
            illustration = illustration,
            operations = ops,
            width = size,
            height = size,
            geometry = geometry,
            replayScope = scope,
            onAsyncBitmapReady = { readyNotifications++ }
        )
        assertNotNull(swapped)
        assertEquals("Fast path 0 must not trigger extra notification", 1, readyNotifications)
        assertBitmapsEqual("asyncVsRef", reference, swapped!!)
    }

    @Test
    fun singleOpAppend_usesIncrementalFastPathOnly() {
        val size = 128
        val geometry = IllustrationGeometryCache.getOrBuildSync(illustration, size, size)!!
        val regions = illustration.regions
        val r0 = regions[0]
        val r1 = regions[1.coerceAtMost(regions.lastIndex)]
        val cache = CommittedPaintBitmapCache(syncReplayOpLimit = 24)

        val op1 = PaintOperation.Fill(opId = 1L, regionId = r0.id, colorArgb = paletteArgb[0])
        val op2 = PaintOperation.Fill(opId = 2L, regionId = r1.id, colorArgb = paletteArgb[1])
        val op3 = PaintOperation.Stroke(
            opId = 3L,
            stroke = BrushStroke(
                id = 3L,
                points = listOf(
                    NormalizedPoint(r0.samplePoint.first, r0.samplePoint.second),
                    NormalizedPoint(r1.samplePoint.first, r1.samplePoint.second)
                ),
                colorArgb = paletteArgb[3],
                normalizedRadius = 0.025f,
                isEraser = false,
                targetRegionId = null
            )
        )
        val op4 = PaintOperation.Stroke(
            opId = 4L,
            stroke = BrushStroke(
                id = 4L,
                points = listOf(NormalizedPoint(r0.samplePoint.first, r0.samplePoint.second)),
                colorArgb = Color.Black.toArgb(),
                normalizedRadius = 0.03f,
                isEraser = true,
                targetRegionId = null
            )
        )

        val history = mutableListOf<PaintOperation>(op1)
        val firstBmp = cache.ensureSynced(illustration, history.toList(), size, size, geometry)
        assertNotNull(firstBmp)
        assertEquals(1, cache.syncFullReplayCount)
        assertEquals(0, cache.syncIncrementalAppendCount)

        for (next in listOf(op2, op3, op4)) {
            history.add(next)
            val bmp = cache.ensureSynced(illustration, history.toList(), size, size, geometry)
            assertSame("Incremental append must reuse existing bitmap", firstBmp, bmp)
        }

        assertEquals(1, cache.syncFullReplayCount)
        assertEquals(3, cache.syncIncrementalAppendCount)
        assertEquals(0, cache.asyncReplayStartedCount)

        val expected = replayOperationsToBitmap(history, size, size, geometry)
        assertBitmapsEqual("incrementalVsRef", expected, firstBmp!!)
    }

    @Test
    fun isSamePrefixAndIdenticalContent_hardenedAgainstLegacyZeroOpIds() {
        val r0 = illustration.regions[0]
        val fillRed = PaintOperation.Fill(opId = 0L, regionId = r0.id, colorArgb = paletteArgb[0])
        val fillRedCopy = PaintOperation.Fill(opId = 0L, regionId = r0.id, colorArgb = paletteArgb[0])
        val fillBlue = PaintOperation.Fill(opId = 0L, regionId = r0.id, colorArgb = paletteArgb[3])

        val strokeA = PaintOperation.Stroke(
            opId = 0L,
            stroke = BrushStroke(1L, listOf(NormalizedPoint(0.2f, 0.2f)), paletteArgb[0], 0.02f, false, r0.id)
        )
        val strokeB = PaintOperation.Stroke(
            opId = 0L,
            stroke = BrushStroke(1L, listOf(NormalizedPoint(0.3f, 0.3f)), paletteArgb[0], 0.02f, false, r0.id)
        )

        assertTrue(CommittedPaintBitmapCache.isIdenticalContent(listOf(fillRed), listOf(fillRedCopy)))
        assertFalse(CommittedPaintBitmapCache.isIdenticalContent(listOf(fillRed), listOf(fillBlue)))
        assertFalse(CommittedPaintBitmapCache.isSamePrefix(listOf(fillBlue, strokeA), listOf(fillRed)))
        assertTrue(CommittedPaintBitmapCache.isSamePrefix(listOf(fillRedCopy, strokeA), listOf(fillRed)))
        assertFalse(CommittedPaintBitmapCache.isSamePrefix(listOf(strokeB, fillRed), listOf(strokeA)))

        // Non-zero opIds take fast ID comparison
        val id1 = PaintOperation.Fill(opId = 10L, regionId = r0.id, colorArgb = paletteArgb[0])
        val id2 = PaintOperation.Fill(opId = 11L, regionId = r0.id, colorArgb = paletteArgb[0])
        assertFalse(CommittedPaintBitmapCache.isIdenticalContent(listOf(id1), listOf(id2)))
        assertTrue(CommittedPaintBitmapCache.isSamePrefix(listOf(id1, id2), listOf(id1)))

        // Verify cache actually rebuilds when legacy opId == 0L content changes
        val size = 128
        val geometry = IllustrationGeometryCache.getOrBuildSync(illustration, size, size)!!
        val cache = CommittedPaintBitmapCache()
        val first = cache.ensureSynced(illustration, listOf(fillRed), size, size, geometry)!!
        val second = cache.ensureSynced(illustration, listOf(fillBlue), size, size, geometry)!!
        assertEquals(2, cache.syncFullReplayCount)
        assertEquals(0, cache.syncIncrementalAppendCount)
        assertBitmapsEqual(
            "legacyReplaced",
            replayOperationsToBitmap(listOf(fillBlue), size, size, geometry),
            second
        )
        assertSame(first, second) // Same-size sync rebuild reuses backing bitmap
    }

    @Test
    fun largeHistory_undoRedoAndClearUndoClear_asyncReplayWithZeroFlicker() = runTest {
        val size = 128
        val geometry = IllustrationGeometryCache.getOrBuildSync(illustration, size, size)!!
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val cache = CommittedPaintBitmapCache(
            syncReplayOpLimit = 24,
            replayDispatcher = dispatcher,
            mainDispatcher = dispatcher
        )

        // Drive ColoringEngine to build a 30-op history and test undo/redo/clear/undo-clear
        var doc = ColoringDocumentState(illustrationId = illustration.id)
        val regions = illustration.regions
        for (i in 0 until 30) {
            val r = regions[i % regions.size]
            val color = paletteArgb[i % paletteArgb.size]
            doc = if (i % 3 == 0) {
                ColoringEngine.applyBucketFill(doc, r.id, color)
            } else {
                val isEraser = (i % 6 == 2)
                ColoringEngine.applyStroke(
                    state = doc,
                    stroke = BrushStroke(
                        id = (i + 1).toLong(),
                        points = listOf(
                            NormalizedPoint((r.samplePoint.first - 0.03f).coerceIn(0.05f, 0.95f), r.samplePoint.second),
                            NormalizedPoint((r.samplePoint.first + 0.03f).coerceIn(0.05f, 0.95f), r.samplePoint.second)
                        ),
                        colorArgb = if (isEraser) Color.Black.toArgb() else color,
                        normalizedRadius = 0.02f,
                        isEraser = isEraser,
                        targetRegionId = if (isEraser) null else r.id
                    )
                )
            }
        }
        val ops30 = doc.paintOperations
        assertTrue("Expected > 24 ops, got ${ops30.size}", ops30.size > 24)

        var readyTicks = 0
        // Initial async commit (30 ops)
        assertNull(cache.ensureSynced(illustration, ops30, size, size, geometry, scope) { readyTicks++ })
        dispatcher.scheduler.advanceUntilIdle()
        val bmp30 = cache.ensureSynced(illustration, ops30, size, size, geometry, scope) { readyTicks++ }
        assertNotNull(bmp30)
        assertBitmapsEqual("ops30", replayOperationsToBitmap(ops30, size, size, geometry), bmp30!!)

        // Single undo (29 ops) keeps same-size bmp30 visible during async rebuild
        doc = ColoringEngine.undo(doc)
        val ops29 = doc.paintOperations
        val duringUndo = cache.ensureSynced(illustration, ops29, size, size, geometry, scope) { readyTicks++ }
        assertSame("Same-size async undo must keep previous bitmap visible", bmp30, duringUndo)
        dispatcher.scheduler.advanceUntilIdle()
        val bmp29 = cache.ensureSynced(illustration, ops29, size, size, geometry, scope) { readyTicks++ }
        assertNotNull(bmp29)
        assertNotSame(bmp30, bmp29)
        assertBitmapsEqual("ops29", replayOperationsToBitmap(ops29, size, size, geometry), bmp29!!)

        // Multi-undo (down to 25 ops)
        repeat(4) { doc = ColoringEngine.undo(doc) }
        val ops25 = doc.paintOperations
        assertEquals(25, ops25.size)
        val duringMultiUndo = cache.ensureSynced(illustration, ops25, size, size, geometry, scope) { readyTicks++ }
        assertSame(bmp29, duringMultiUndo)
        dispatcher.scheduler.advanceUntilIdle()
        val bmp25 = cache.ensureSynced(illustration, ops25, size, size, geometry, scope) { readyTicks++ }
        assertBitmapsEqual("ops25", replayOperationsToBitmap(ops25, size, size, geometry), bmp25!!)

        // Redo 3 ops (up to 28 ops -> multi-op diff triggers async replay)
        repeat(3) { doc = ColoringEngine.redo(doc) }
        val ops28 = doc.paintOperations
        assertEquals(28, ops28.size)
        cache.ensureSynced(illustration, ops28, size, size, geometry, scope) { readyTicks++ }
        dispatcher.scheduler.advanceUntilIdle()
        val bmp28 = cache.ensureSynced(illustration, ops28, size, size, geometry, scope) { readyTicks++ }
        assertBitmapsEqual("ops28", replayOperationsToBitmap(ops28, size, size, geometry), bmp28!!)

        // Clear -> releases bitmap immediately
        doc = ColoringEngine.clearCanvas(doc)
        assertTrue(doc.paintOperations.isEmpty())
        assertNull(cache.ensureSynced(illustration, doc.paintOperations, size, size, geometry, scope) { readyTicks++ })
        assertNull(cache.currentBitmapForTesting())

        // Undo clear -> restores 28 ops asynchronously with exact pixel parity
        doc = ColoringEngine.undo(doc)
        assertEquals(28, doc.paintOperations.size)
        assertNull(cache.ensureSynced(illustration, doc.paintOperations, size, size, geometry, scope) { readyTicks++ })
        dispatcher.scheduler.advanceUntilIdle()
        val restored = cache.ensureSynced(illustration, doc.paintOperations, size, size, geometry, scope) { readyTicks++ }
        assertNotNull(restored)
        assertBitmapsEqual("undoClear28", replayOperationsToBitmap(ops28, size, size, geometry), restored!!)
        assertEquals(5, cache.asyncReplayCommittedCount)
        assertEquals(5, readyTicks)
    }

    @Test
    fun resizeAndOrientationChanges_dropsStaleBitmapAndMatchesTargetDimensions() = runTest {
        val ops = buildLargeHistory(28)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val cache = CommittedPaintBitmapCache(
            syncReplayOpLimit = 24,
            replayDispatcher = dispatcher,
            mainDispatcher = dispatcher
        )

        val dimensions = listOf(160 to 160, 224 to 160, 160 to 224, 128 to 128)
        for ((w, h) in dimensions) {
            val geom = IllustrationGeometryCache.getOrBuildSync(illustration, w, h)!!
            val beforeAdvance = cache.ensureSynced(illustration, ops, w, h, geom, scope)
            assertNull("Resize to ${w}x$h must drop old bitmap immediately", beforeAdvance)
            assertNull(cache.currentBitmapForTesting())

            dispatcher.scheduler.advanceUntilIdle()

            val afterAdvance = cache.ensureSynced(illustration, ops, w, h, geom, scope)
            assertNotNull(afterAdvance)
            assertEquals(w, afterAdvance!!.width)
            assertEquals(h, afterAdvance.height)
            assertBitmapsEqual("resize_${w}x$h", replayOperationsToBitmap(ops, w, h, geom), afterAdvance)
        }
        assertEquals(dimensions.size, cache.asyncReplayCommittedCount)
    }

    @Test
    fun concurrentUpdates_staleRevisionCancelledAndOnlyLatestCommits() = runTest {
        val size = 128
        val geometry = IllustrationGeometryCache.getOrBuildSync(illustration, size, size)!!
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val cache = CommittedPaintBitmapCache(
            syncReplayOpLimit = 24,
            replayDispatcher = dispatcher,
            mainDispatcher = dispatcher
        )

        val rev1 = buildLargeHistory(26, colorOffset = 0)
        val rev2 = buildLargeHistory(28, colorOffset = 2)
        val rev3 = buildLargeHistory(27, colorOffset = 4)
        var readyCount = 0

        cache.ensureSynced(illustration, rev1, size, size, geometry, scope) { readyCount++ }
        // Repeating the identical in-flight request must NOT cancel/restart it
        cache.ensureSynced(illustration, rev1.toList(), size, size, geometry, scope) { readyCount++ }
        assertEquals(1, cache.asyncReplayStartedCount)
        assertEquals(0, cache.asyncReplayCancelledCount)

        // Supersede with rev2 and rev3 before rev1 runs
        cache.ensureSynced(illustration, rev2, size, size, geometry, scope) { readyCount++ }
        cache.ensureSynced(illustration, rev3, size, size, geometry, scope) { readyCount++ }

        assertEquals(3, cache.asyncReplayStartedCount)
        assertEquals(2, cache.asyncReplayCancelledCount)

        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, cache.asyncReplayCommittedCount)
        assertEquals(1, readyCount)
        val committed = cache.ensureSynced(illustration, rev3, size, size, geometry, scope) { readyCount++ }
        assertNotNull(committed)
        assertBitmapsEqual("latestRev3", replayOperationsToBitmap(rev3, size, size, geometry), committed!!)
    }

    @Test
    fun lifecycleCleanup_disposeAndReleasePreventPostDisposeCommit() = runTest {
        val size = 128
        val geometry = IllustrationGeometryCache.getOrBuildSync(illustration, size, size)!!
        val ops = buildLargeHistory(28)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)

        // Test dispose() mid-replay
        val disposedCache = CommittedPaintBitmapCache(
            syncReplayOpLimit = 24,
            replayDispatcher = dispatcher,
            mainDispatcher = dispatcher
        )
        var disposedReadyCalls = 0
        disposedCache.ensureSynced(illustration, ops, size, size, geometry, scope) { disposedReadyCalls++ }
        assertTrue(disposedCache.isReplayInFlightForTesting())

        disposedCache.dispose()
        assertFalse(disposedCache.isReplayInFlightForTesting())
        assertNull(disposedCache.currentBitmapForTesting())

        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, disposedReadyCalls)
        assertEquals(0, disposedCache.asyncReplayCommittedCount)
        assertNull(disposedCache.currentBitmapForTesting())
        assertNull(disposedCache.ensureSynced(illustration, ops, size, size, geometry, scope) { disposedReadyCalls++ })

        // Test release() nulls references while keeping cache reusable
        val reusableCache = CommittedPaintBitmapCache(syncReplayOpLimit = 24)
        val smallOps = ops.take(5)
        assertNotNull(reusableCache.ensureSynced(illustration, smallOps, size, size, geometry))
        assertNotNull(reusableCache.currentBitmapForTesting())
        reusableCache.release()
        assertNull(reusableCache.currentBitmapForTesting())
        val rebuilt = reusableCache.ensureSynced(illustration, smallOps, size, size, geometry)
        assertNotNull(rebuilt)
        assertBitmapsEqual("rebuiltAfterRelease", replayOperationsToBitmap(smallOps, size, size, geometry), rebuilt!!)
    }
}
