package com.example

import com.example.coloring.BabyLionIllustration
import com.example.coloring.BrushSizePreset
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringDocumentState
import com.example.coloring.ColoringEngine
import com.example.coloring.IllustrationCatalog
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import com.example.coloring.RegionMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Pure-JVM correctness and benchmark suite for RegionMask.CoverageTracker (P2 performance fix).
 */
class CoverageProgressPerformanceTest {

    private companion object {
        const val COLOR_RED = 0xFFE53935.toInt()
        const val COLOR_BLUE = 0xFF1E88E5.toInt()
        const val COLOR_GREEN = 0xFF43A047.toInt()
        const val WHITE_ARGB = -1
        const val EPS = 1e-6f
    }

    private fun assertExactParity(
        label: String,
        mask: RegionMask,
        tracker: RegionMask.CoverageTracker,
        doc: ColoringDocumentState
    ) {
        val ops = doc.effectivePaintOperations()
        val refFractions = mask.computeCoverageFractions(
            regionColors = doc.regionColors,
            strokes = doc.strokes,
            paintOperations = ops
        )
        val refCovered = mask.computeCoveredRegionIds(
            regionColors = doc.regionColors,
            strokes = doc.strokes,
            paintOperations = ops
        )
        val actualCovered = tracker.coveredRegionIds
        val actualFractions = tracker.snapshotFractions()

        assertEquals("$label: coveredRegionIds mismatch", refCovered, actualCovered)
        assertEquals("$label: fraction keys mismatch", refFractions.keys, actualFractions.keys)
        for ((regionId, expected) in refFractions) {
            val actual = actualFractions[regionId] ?: -1f
            assertTrue(
                "$label [$regionId]: expected $expected but was $actual",
                abs(expected - actual) <= EPS
            )
        }
    }

    private fun makeStroke(
        id: Long,
        targetRegionId: String?,
        anchorX: Float,
        anchorY: Float,
        isEraser: Boolean = false,
        colorArgb: Int = COLOR_RED,
        radius: Float = BrushSizePreset.MEDIUM.normalizedRadius,
        dx: Float = 0.04f,
        dy: Float = 0.02f
    ): BrushStroke {
        val pts = listOf(
            NormalizedPoint((anchorX - dx * 0.5f).coerceIn(0.01f, 0.99f), (anchorY - dy * 0.5f).coerceIn(0.01f, 0.99f)),
            NormalizedPoint(anchorX.coerceIn(0.01f, 0.99f), (anchorY + dy * 0.5f).coerceIn(0.01f, 0.99f)),
            NormalizedPoint((anchorX + dx * 0.5f).coerceIn(0.01f, 0.99f), anchorY.coerceIn(0.01f, 0.99f))
        )
        return BrushStroke(
            id = id,
            points = pts,
            colorArgb = colorArgb,
            normalizedRadius = radius,
            isEraser = isEraser,
            targetRegionId = if (isEraser) null else targetRegionId
        )
    }

    @Test
    fun all18Illustrations_matchReferenceAcrossFillBrushEraserUndoRedoClear() {
        for (entry in IllustrationCatalog.entries) {
            val illustration = entry.illustration
            val mask = RegionMask.buildSync(illustration)
            val tracker = mask.createCoverageTracker()
            val fillable = illustration.fillableRegions
            assertTrue("${illustration.id} must have fillable regions", fillable.isNotEmpty())

            var doc = ColoringDocumentState(illustration.id)
            var nextStrokeId = 1L

            // 1. Empty baseline
            tracker.sync(doc.effectivePaintOperations())
            assertExactParity("${illustration.id}/empty", mask, tracker, doc)

            // 2. Bucket fill first half
            val firstRegion = fillable.first()
            doc = ColoringEngine.applyBucketFill(doc, firstRegion.id, COLOR_RED)
            tracker.sync(doc.effectivePaintOperations())
            assertExactParity("${illustration.id}/fill1", mask, tracker, doc)
            assertTrue("${illustration.id}: filled region should be covered", firstRegion.id in tracker.coveredRegionIds)

            // 3. Erase across first region
            val eraser = makeStroke(
                id = nextStrokeId++,
                targetRegionId = null,
                anchorX = firstRegion.samplePoint.first,
                anchorY = firstRegion.samplePoint.second,
                isEraser = true,
                radius = BrushSizePreset.LARGE.normalizedRadius
            )
            doc = ColoringEngine.applyStroke(doc, eraser)
            tracker.sync(doc.effectivePaintOperations())
            assertExactParity("${illustration.id}/erase1", mask, tracker, doc)

            // 4. Targeted brush stroke over a second region (if available)
            val secondRegion = fillable.getOrNull(1) ?: firstRegion
            val brush = makeStroke(
                id = nextStrokeId++,
                targetRegionId = secondRegion.id,
                anchorX = secondRegion.samplePoint.first,
                anchorY = secondRegion.samplePoint.second,
                colorArgb = COLOR_BLUE
            )
            doc = ColoringEngine.applyStroke(doc, brush)
            tracker.sync(doc.effectivePaintOperations())
            assertExactParity("${illustration.id}/brush", mask, tracker, doc)

            // 5. Undo brush & undo erase (short <16-op histories have no checkpoint yet)
            assertEquals("${illustration.id}: appends must not full-rebuild", 0, tracker.fullRebuildCount)
            doc = ColoringEngine.undo(doc)
            tracker.sync(doc.effectivePaintOperations())
            assertExactParity("${illustration.id}/undoBrush", mask, tracker, doc)

            doc = ColoringEngine.undo(doc)
            tracker.sync(doc.effectivePaintOperations())
            assertExactParity("${illustration.id}/undoErase", mask, tracker, doc)
            val rebuildsAfterShortUndos = tracker.fullRebuildCount

            // 6. Redo erase & redo brush
            doc = ColoringEngine.redo(doc)
            tracker.sync(doc.effectivePaintOperations())
            assertExactParity("${illustration.id}/redoErase", mask, tracker, doc)

            doc = ColoringEngine.redo(doc)
            tracker.sync(doc.effectivePaintOperations())
            assertExactParity("${illustration.id}/redoBrush", mask, tracker, doc)

            // 7. Clear & Undo Clear (must hit PreClearSnapshot)
            val beforePreClearRestores = tracker.preClearRestoreCount
            doc = ColoringEngine.clearCanvas(doc)
            tracker.clearAndSnapshot()
            assertExactParity("${illustration.id}/clear", mask, tracker, doc)

            doc = ColoringEngine.undo(doc)
            assertEquals(0, tracker.estimateOpsToSync(doc.effectivePaintOperations()))
            tracker.sync(doc.effectivePaintOperations())
            assertExactParity("${illustration.id}/undoClear", mask, tracker, doc)
            assertEquals(beforePreClearRestores + 1, tracker.preClearRestoreCount)

            // 8. Complete all fillable regions via bucket fill
            for (r in fillable) {
                doc = ColoringEngine.applyBucketFill(doc, r.id, COLOR_GREEN)
                tracker.sync(doc.effectivePaintOperations())
            }
            assertExactParity("${illustration.id}/allFilled", mask, tracker, doc)
            assertEquals(fillable.size, tracker.coveredRegionIds.size)
            assertEquals(
                "${illustration.id}: redos, clear+undo, and appends must not full-rebuild",
                rebuildsAfterShortUndos,
                tracker.fullRebuildCount
            )
        }
    }

    @Test
    fun untargetedAndNonFiniteStrokes_andWhiteFill_matchReference() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration)
        val tracker = mask.createCoverageTracker()
        val firstRegion = illustration.fillableRegions.first()
        val (ax, ay) = firstRegion.samplePoint

        var doc = ColoringDocumentState(illustration.id)
        doc = ColoringEngine.applyBucketFill(doc, firstRegion.id, COLOR_RED)
        tracker.sync(doc.effectivePaintOperations())
        assertExactParity("fillRed", mask, tracker, doc)

        // White fill clears coverage in that region
        doc = ColoringEngine.applyBucketFill(doc, firstRegion.id, WHITE_ARGB)
        tracker.sync(doc.effectivePaintOperations())
        assertExactParity("fillWhite", mask, tracker, doc)
        assertFalse(firstRegion.id in tracker.coveredRegionIds)

        // Untargeted stroke crossing multiple regions
        val untargeted = BrushStroke(
            id = 1L,
            points = listOf(
                NormalizedPoint(0.25f, 0.35f),
                NormalizedPoint(0.50f, 0.50f),
                NormalizedPoint(0.75f, 0.65f)
            ),
            colorArgb = COLOR_BLUE,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = false,
            targetRegionId = null
        )
        doc = ColoringEngine.applyStroke(doc, untargeted)
        tracker.sync(doc.effectivePaintOperations())
        assertExactParity("untargeted", mask, tracker, doc)

        // Stroke containing non-finite points triggers fallback sanitization identically
        val withNaN = BrushStroke(
            id = 2L,
            points = listOf(
                NormalizedPoint(ax, ay),
                NormalizedPoint(Float.NaN, ay),
                NormalizedPoint(ax + 0.03f, ay + 0.02f),
                NormalizedPoint(ax, Float.POSITIVE_INFINITY)
            ),
            colorArgb = COLOR_GREEN,
            normalizedRadius = BrushSizePreset.MEDIUM.normalizedRadius,
            isEraser = false,
            targetRegionId = firstRegion.id
        )
        doc = ColoringEngine.applyStroke(doc, withNaN)
        tracker.sync(doc.effectivePaintOperations())
        assertExactParity("nonFinite", mask, tracker, doc)
    }

    @Test
    fun undoAcrossCheckpointBoundariesAndBeyondEviction_matchesReference() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration)
        val tracker = mask.createCoverageTracker()
        val fillable = illustration.fillableRegions

        // Build > 544 operations (past MAX_CHECKPOINTS * CHECKPOINT_INTERVAL = 512)
        val totalOps = 560
        val ops = ArrayList<PaintOperation>(totalOps)
        for (i in 0 until totalOps) {
            val r = fillable[i % fillable.size]
            val (ax, ay) = r.samplePoint
            val op: PaintOperation = when (i % 5) {
                0 -> PaintOperation.Fill(opId = (i + 1).toLong(), regionId = r.id, colorArgb = COLOR_RED)
                3 -> PaintOperation.Stroke(
                    opId = (i + 1).toLong(),
                    stroke = makeStroke(
                        id = (i + 1).toLong(),
                        targetRegionId = null,
                        anchorX = ax,
                        anchorY = ay,
                        isEraser = true,
                        radius = BrushSizePreset.SMALL.normalizedRadius
                    )
                )
                else -> PaintOperation.Stroke(
                    opId = (i + 1).toLong(),
                    stroke = makeStroke(
                        id = (i + 1).toLong(),
                        targetRegionId = r.id,
                        anchorX = ax + ((i % 7) - 3) * 0.01f,
                        anchorY = ay + ((i % 5) - 2) * 0.01f,
                        colorArgb = COLOR_BLUE
                    )
                )
            }
            ops.add(op)
            tracker.sync(ops)
        }
        assertEquals(0, tracker.fullRebuildCount)
        assertEquals(totalOps, tracker.incrementalOpCount)

        // Undo within retained checkpoint window (should use checkpoint, NOT full rebuild)
        val after540 = ops.subList(0, 540).toList()
        val est540 = tracker.estimateOpsToSync(after540)
        assertTrue("Expected checkpointed replay <= 15 ops, was $est540", est540 in 0..15)
        val cpBefore = tracker.checkpointRestoreCount
        tracker.sync(after540)
        assertEquals(cpBefore + 1, tracker.checkpointRestoreCount)
        assertEquals(0, tracker.fullRebuildCount)
        assertEquals(
            mask.computeCoveredRegionIds(emptyMap(), emptyList(), after540),
            tracker.coveredRegionIds
        )

        // Undo way back past evicted oldest checkpoint (must fall back to exact full rebuild)
        val after10 = ops.subList(0, 10).toList()
        val est10 = tracker.estimateOpsToSync(after10)
        assertEquals(10, est10)
        tracker.sync(after10)
        assertEquals(1, tracker.fullRebuildCount)
        assertEquals(
            mask.computeCoveredRegionIds(emptyMap(), emptyList(), after10),
            tracker.coveredRegionIds
        )
    }

    @Test
    fun clearThenFillThenUndoBoth_usesPreClearSnapshotAccurately() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration)
        val tracker = mask.createCoverageTracker()
        val rA = illustration.fillableRegions[0]
        val rB = illustration.fillableRegions[1]

        var doc = ColoringDocumentState(illustration.id)
        doc = ColoringEngine.applyBucketFill(doc, rA.id, COLOR_RED)
        tracker.sync(doc.effectivePaintOperations())
        assertTrue(rA.id in tracker.coveredRegionIds)

        doc = ColoringEngine.clearCanvas(doc)
        tracker.clearAndSnapshot()
        assertTrue(tracker.coveredRegionIds.isEmpty())

        doc = ColoringEngine.applyBucketFill(doc, rB.id, COLOR_BLUE)
        tracker.sync(doc.effectivePaintOperations())
        assertTrue(rB.id in tracker.coveredRegionIds)
        assertFalse(rA.id in tracker.coveredRegionIds)

        // Undo B -> empty (pushes [B] pre-clear snapshot)
        doc = ColoringEngine.undo(doc)
        tracker.sync(doc.effectivePaintOperations())
        assertTrue(tracker.coveredRegionIds.isEmpty())

        // Undo clear -> restores [A] from pre-clear snapshot
        doc = ColoringEngine.undo(doc)
        tracker.sync(doc.effectivePaintOperations())
        assertExactParity("undoClearRestoresA", mask, tracker, doc)
        assertEquals(1, tracker.preClearRestoreCount)
        assertEquals(0, tracker.fullRebuildCount)
    }

    @Test
    fun brushCompletionThresholdRemains080f() {
        assertEquals(0.80f, RegionMask.DEFAULT_BRUSH_COVERAGE_THRESHOLD, 0f)
    }

    @Test
    fun benchmark_largeHistory_incrementalVsBaseline() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration)
        val fillable = illustration.fillableRegions

        // Prepare a 400-operation mixed history (fills + brush strokes + erasers)
        val baseOps = ArrayList<PaintOperation>(450)
        for (i in 0 until 400) {
            val r = fillable[i % fillable.size]
            val (ax, ay) = r.samplePoint
            val op: PaintOperation = when (i % 6) {
                0 -> PaintOperation.Fill(opId = (i + 1).toLong(), regionId = r.id, colorArgb = COLOR_RED)
                4 -> PaintOperation.Stroke(
                    opId = (i + 1).toLong(),
                    stroke = makeStroke(
                        id = (i + 1).toLong(),
                        targetRegionId = null,
                        anchorX = ax,
                        anchorY = ay,
                        isEraser = true,
                        radius = BrushSizePreset.SMALL.normalizedRadius
                    )
                )
                else -> PaintOperation.Stroke(
                    opId = (i + 1).toLong(),
                    stroke = makeStroke(
                        id = (i + 1).toLong(),
                        targetRegionId = r.id,
                        anchorX = ax + ((i % 7) - 3) * 0.008f,
                        anchorY = ay + ((i % 5) - 2) * 0.008f,
                        colorArgb = COLOR_BLUE
                    )
                )
            }
            baseOps.add(op)
        }
        val extraOps = ArrayList<PaintOperation>(50)
        for (i in 400 until 450) {
            val r = fillable[i % fillable.size]
            val (ax, ay) = r.samplePoint
            extraOps.add(
                PaintOperation.Stroke(
                    opId = (i + 1).toLong(),
                    stroke = makeStroke(
                        id = (i + 1).toLong(),
                        targetRegionId = r.id,
                        anchorX = ax,
                        anchorY = ay,
                        colorArgb = COLOR_GREEN
                    )
                )
            )
        }

        // Warm up JIT once on baseline + tracker
        mask.computeCoveredRegionIds(emptyMap(), emptyList(), baseOps)
        val warmTracker = mask.createCoverageTracker()
        warmTracker.sync(baseOps)

        // Benchmark 1: 50 consecutive appended strokes over a 400-op base history
        val seqOpsBaseline = ArrayList(baseOps)
        val tBaseAppendStart = System.nanoTime()
        var baselineLastResult: Set<String> = emptySet()
        for (op in extraOps) {
            seqOpsBaseline.add(op)
            baselineLastResult = mask.computeCoveredRegionIds(emptyMap(), emptyList(), seqOpsBaseline)
        }
        val baselineAppendMs = (System.nanoTime() - tBaseAppendStart) / 1_000_000.0

        val tracker = mask.createCoverageTracker()
        val seqOpsTracked = ArrayList(baseOps)
        tracker.sync(seqOpsTracked)
        val tIncAppendStart = System.nanoTime()
        var trackedLastResult: Set<String> = emptySet()
        for (op in extraOps) {
            seqOpsTracked.add(op)
            trackedLastResult = tracker.sync(seqOpsTracked)
        }
        val incAppendMs = (System.nanoTime() - tIncAppendStart) / 1_000_000.0
        assertEquals(baselineLastResult, trackedLastResult)

        // Benchmark 2: 20 consecutive undo steps from 450 down to 430
        val tBaseUndoStart = System.nanoTime()
        var baseUndoLast: Set<String> = emptySet()
        for (size in 449 downTo 430) {
            baseUndoLast = mask.computeCoveredRegionIds(emptyMap(), emptyList(), seqOpsBaseline.subList(0, size))
        }
        val baselineUndoMs = (System.nanoTime() - tBaseUndoStart) / 1_000_000.0

        val tIncUndoStart = System.nanoTime()
        var trackedUndoLast: Set<String> = emptySet()
        for (size in 449 downTo 430) {
            trackedUndoLast = tracker.sync(seqOpsTracked.subList(0, size))
        }
        val incUndoMs = (System.nanoTime() - tIncUndoStart) / 1_000_000.0
        assertEquals(baseUndoLast, trackedUndoLast)

        // Benchmark 3: 20 consecutive redo steps from 430 back up to 450
        val tBaseRedoStart = System.nanoTime()
        var baseRedoLast: Set<String> = emptySet()
        for (size in 431..450) {
            baseRedoLast = mask.computeCoveredRegionIds(emptyMap(), emptyList(), seqOpsBaseline.subList(0, size))
        }
        val baselineRedoMs = (System.nanoTime() - tBaseRedoStart) / 1_000_000.0

        val tIncRedoStart = System.nanoTime()
        var trackedRedoLast: Set<String> = emptySet()
        for (size in 431..450) {
            trackedRedoLast = tracker.sync(seqOpsTracked.subList(0, size))
        }
        val incRedoMs = (System.nanoTime() - tIncRedoStart) / 1_000_000.0
        assertEquals(baseRedoLast, trackedRedoLast)

        // Benchmark 4: Clear -> Undo Clear at 450 ops
        val tBaseClearUndoStart = System.nanoTime()
        val baseClearUndo = mask.computeCoveredRegionIds(emptyMap(), emptyList(), seqOpsBaseline)
        val baselineClearUndoMs = (System.nanoTime() - tBaseClearUndoStart) / 1_000_000.0

        tracker.clearAndSnapshot()
        val tIncClearUndoStart = System.nanoTime()
        val trackedClearUndo = tracker.sync(seqOpsTracked)
        val incClearUndoMs = (System.nanoTime() - tIncClearUndoStart) / 1_000_000.0
        assertEquals(baseClearUndo, trackedClearUndo)
        assertEquals(1, tracker.preClearRestoreCount)

        println(
            String.format(
                "BENCHMARK [400-op base history, %s]:\n" +
                    "  50 appends: baseline=%.2f ms, tracker=%.2f ms (%.1fx)\n" +
                    "  20 undos:   baseline=%.2f ms, tracker=%.2f ms (%.1fx)\n" +
                    "  20 redos:   baseline=%.2f ms, tracker=%.2f ms (%.1fx)\n" +
                    "  clear+undo: baseline=%.2f ms, tracker=%.2f ms (%.1fx)",
                illustration.id,
                baselineAppendMs, incAppendMs, baselineAppendMs / incAppendMs.coerceAtLeast(0.001),
                baselineUndoMs, incUndoMs, baselineUndoMs / incUndoMs.coerceAtLeast(0.001),
                baselineRedoMs, incRedoMs, baselineRedoMs / incRedoMs.coerceAtLeast(0.001),
                baselineClearUndoMs, incClearUndoMs, baselineClearUndoMs / incClearUndoMs.coerceAtLeast(0.001)
            )
        )

        assertTrue(
            "Expected incremental 50-append time ($incAppendMs ms) to be faster than baseline ($baselineAppendMs ms)",
            incAppendMs < baselineAppendMs
        )
        assertTrue(
            "Expected checkpointed 20-undo time ($incUndoMs ms) to be faster than baseline ($baselineUndoMs ms)",
            incUndoMs < baselineUndoMs
        )
    }
}
