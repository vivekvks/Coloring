package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.coloring.BrushSizePreset
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringDocumentState
import com.example.coloring.ColoringEngine
import com.example.coloring.ColoringIllustration
import com.example.coloring.IllustrationCatalog
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import com.example.coloring.RegionMask
import com.example.data.ArtworkProgressSummary
import com.example.data.WorldCategory
import com.example.data.WorldsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM persistence, restoration, migration, progress, and earned-star coverage
 * across all 18 playable catalog illustrations.
 */
class ArtworkPersistenceTest {

    private val goldArgb = 0xFFFFCA3A.toInt()
    private val blueArgb = 0xFF38BDF8.toInt()
    private val mintArgb = 0xFF34D399.toInt()
    private val whiteArgb = Color.White.toArgb()

    private val allPagesById by lazy {
        WorldCategory.entries.flatMap { WorldsRepository.pagesForWorld(it) }.associateBy { it.id }
    }

    private fun buildMasksForAll(): Map<String, RegionMask> {
        return IllustrationCatalog.entries.associate { entry ->
            entry.id to RegionMask.buildSync(entry.illustration, size = RegionMask.DEFAULT_MASK_SIZE)
        }
    }

    private fun snapshotSummary(
        illustration: ColoringIllustration,
        mask: RegionMask,
        doc: ColoringDocumentState
    ): ArtworkProgressSummary {
        val covered = mask.computeCoveredRegionIds(
            regionColors = doc.regionColors,
            strokes = doc.strokes,
            paintOperations = doc.effectivePaintOperations()
        )
        val completed = illustration.fillableRegions.isNotEmpty() &&
            covered.size >= illustration.fillableRegions.size
        return ArtworkProgressSummary(
            illustrationId = illustration.id,
            filledCount = covered.size,
            strokeCount = doc.strokes.size,
            isCompleted = completed,
            lastEditedTimestamp = doc.lastEditedTimestamp
        )
    }

    private fun eraserSweepAround(
        id: Long,
        centerX: Float,
        centerY: Float
    ): BrushStroke {
        return BrushStroke(
            id = id,
            points = listOf(
                NormalizedPoint((centerX - 0.08f).coerceIn(0f, 1f), (centerY - 0.04f).coerceIn(0f, 1f)),
                NormalizedPoint((centerX + 0.08f).coerceIn(0f, 1f), (centerY - 0.04f).coerceIn(0f, 1f)),
                NormalizedPoint((centerX - 0.08f).coerceIn(0f, 1f), centerY.coerceIn(0f, 1f)),
                NormalizedPoint((centerX + 0.08f).coerceIn(0f, 1f), centerY.coerceIn(0f, 1f)),
                NormalizedPoint((centerX - 0.08f).coerceIn(0f, 1f), (centerY + 0.04f).coerceIn(0f, 1f)),
                NormalizedPoint((centerX + 0.08f).coerceIn(0f, 1f), (centerY + 0.04f).coerceIn(0f, 1f))
            ),
            colorArgb = 0,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = true
        )
    }

    @Test
    fun allEighteenIllustrations_emptyArtworkInitializesCleanlyWithZeroProgressAndZeroStars() {
        assertEquals(18, IllustrationCatalog.entries.size)
        val masks = buildMasksForAll()

        IllustrationCatalog.entries.forEach { entry ->
            val illustration = entry.illustration
            val mask = masks.getValue(entry.id)
            val page = allPagesById.getValue(entry.id)

            val restored = ColoringEngine.restoreDocument(
                illustration = illustration,
                mask = mask,
                regionColors = emptyMap(),
                strokes = emptyList(),
                paintOperations = emptyList(),
                lastEditedTimestamp = 0L
            )
            assertFalse("Empty ${entry.id} should have no work on disk", restored.hasWorkOnDisk)
            assertEquals(1L, restored.nextStrokeId)
            assertTrue(restored.document.regionColors.isEmpty())
            assertTrue(restored.document.strokes.isEmpty())
            assertTrue(restored.document.paintOperations.isEmpty())
            assertFalse(restored.document.canUndo)
            assertFalse(restored.document.canRedo)

            val summary = snapshotSummary(illustration, mask, restored.document)
            assertEquals(0, summary.filledCount)
            assertEquals(0, summary.strokeCount)
            assertFalse(summary.isCompleted)
            assertFalse(summary.hasWork)
            assertEquals(0, WorldsRepository.computeEarnedStars(page, summary))
            assertEquals(0, WorldsRepository.computeEarnedStars(page, null))
        }
    }

    @Test
    fun allEighteenIllustrations_partialBrushAndBucketSaveRestorePreservesProgressAndStars() {
        val masks = buildMasksForAll()

        IllustrationCatalog.entries.forEachIndexed { idx, entry ->
            val illustration = entry.illustration
            val mask = masks.getValue(entry.id)
            val page = allPagesById.getValue(entry.id)
            val regions = illustration.fillableRegions
            assertTrue("${entry.id} must have >= 2 fillable regions", regions.size >= 2)

            val bucketRegion = regions[0]
            val brushRegion = regions[1]
            var doc = ColoringDocumentState(illustration.id)
            doc = ColoringEngine.applyBucketFill(doc, bucketRegion.id, goldArgb, timestamp = 1000L + idx)
            val brushStroke = BrushStroke(
                id = 7L,
                points = listOf(
                    NormalizedPoint(brushRegion.samplePoint.first, brushRegion.samplePoint.second),
                    NormalizedPoint(
                        (brushRegion.samplePoint.first + 0.01f).coerceIn(0f, 1f),
                        brushRegion.samplePoint.second
                    )
                ),
                colorArgb = blueArgb,
                normalizedRadius = BrushSizePreset.SMALL.normalizedRadius,
                isEraser = false,
                targetRegionId = brushRegion.id
            )
            doc = ColoringEngine.applyStroke(doc, brushStroke, timestamp = 2000L + idx)
            val savedSummary = snapshotSummary(illustration, mask, doc)
            assertFalse("Partial save for ${entry.id} must not be completed", savedSummary.isCompleted)
            assertTrue(savedSummary.filledCount >= 1)
            assertEquals(1, savedSummary.strokeCount)
            val savedStars = WorldsRepository.computeEarnedStars(page, savedSummary)
            assertTrue("Partial save for ${entry.id} should earn 1 or 2 stars", savedStars in 1..2)

            // Simulate reopening from persisted fields
            val restored = ColoringEngine.restoreDocument(
                illustration = illustration,
                mask = mask,
                regionColors = doc.regionColors,
                strokes = doc.strokes,
                paintOperations = doc.effectivePaintOperations(),
                lastEditedTimestamp = doc.lastEditedTimestamp
            )
            assertTrue(restored.hasWorkOnDisk)
            assertEquals(8L, restored.nextStrokeId)
            assertEquals(doc.regionColors, restored.document.regionColors)
            assertEquals(doc.strokes, restored.document.strokes)
            assertEquals(doc.effectivePaintOperations(), restored.document.paintOperations)
            assertEquals(doc.lastEditedTimestamp, restored.document.lastEditedTimestamp)
            assertFalse("Undo history is not persisted across sessions", restored.document.canUndo)
            assertFalse("Redo history is not persisted across sessions", restored.document.canRedo)

            val reopenedSummary = snapshotSummary(illustration, mask, restored.document)
            assertEquals(savedSummary, reopenedSummary)
            assertEquals(savedStars, WorldsRepository.computeEarnedStars(page, reopenedSummary))
        }
    }

    @Test
    fun allEighteenIllustrations_fullBucketAndMixedCompletionSaveRestoreEarnsThreeStarsAndResetsUndoRedo() {
        val masks = buildMasksForAll()

        IllustrationCatalog.entries.forEach { entry ->
            val illustration = entry.illustration
            val mask = masks.getValue(entry.id)
            val page = allPagesById.getValue(entry.id)
            val regions = illustration.fillableRegions

            // Fill all regions except the last with bucket, then paint the last with a clipped brush stroke
            var doc = ColoringDocumentState(illustration.id)
            regions.dropLast(1).forEachIndexed { idx, region ->
                doc = ColoringEngine.applyBucketFill(doc, region.id, goldArgb + idx, timestamp = 100L + idx)
            }
            val lastRegion = regions.last()
            val brushStroke = BrushStroke(
                id = if (lastRegion.id == "cloud_base") 49L else 50L,
                points = when (lastRegion.id) {
                    "trunk" -> listOf(
                        NormalizedPoint(0.500f, 0.390f),
                        NormalizedPoint(0.500f, 0.475f),
                        NormalizedPoint(0.560f, 0.530f),
                        NormalizedPoint(0.625f, 0.510f),
                        NormalizedPoint(0.630f, 0.475f)
                    )
                    "cloud_base" -> listOf(
                        NormalizedPoint(0.20f, 0.78f),
                        NormalizedPoint(0.80f, 0.78f)
                    )
                    else -> listOf(
                        NormalizedPoint((lastRegion.samplePoint.first - 0.04f).coerceIn(0.05f, 0.95f), lastRegion.samplePoint.second),
                        NormalizedPoint(lastRegion.samplePoint.first, lastRegion.samplePoint.second),
                        NormalizedPoint((lastRegion.samplePoint.first + 0.04f).coerceIn(0.05f, 0.95f), lastRegion.samplePoint.second)
                    )
                },
                colorArgb = mintArgb,
                normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                isEraser = false,
                targetRegionId = lastRegion.id
            )
            doc = ColoringEngine.applyStroke(doc, brushStroke, timestamp = 9999L)
            if (lastRegion.id == "cloud_base") {
                doc = ColoringEngine.applyStroke(
                    doc,
                    BrushStroke(
                        id = 50L,
                        points = listOf(NormalizedPoint(0.18f, 0.84f), NormalizedPoint(0.82f, 0.84f)),
                        colorArgb = mintArgb,
                        normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                        isEraser = false,
                        targetRegionId = lastRegion.id
                    ),
                    timestamp = 10000L
                )
            }
            assertTrue("Expected ${entry.id} completed before save", doc.isCompleted(illustration, mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())))
            assertTrue(doc.canUndo)

            // Reopen and verify completion, exact count, 3 stars, and clean undo/redo stacks
            val restored = ColoringEngine.restoreDocument(
                illustration = illustration,
                mask = mask,
                regionColors = doc.regionColors,
                strokes = doc.strokes,
                paintOperations = doc.effectivePaintOperations(),
                lastEditedTimestamp = doc.lastEditedTimestamp
            )
            val reopenedSummary = snapshotSummary(illustration, mask, restored.document)
            assertTrue("Expected ${entry.id} still completed after restore", reopenedSummary.isCompleted)
            assertEquals(regions.size, reopenedSummary.filledCount)
            assertEquals(3, WorldsRepository.computeEarnedStars(page, reopenedSummary))
            assertFalse(restored.document.canUndo)
            assertFalse(restored.document.canRedo)
            assertEquals(51L, restored.nextStrokeId)
        }
    }

    @Test
    fun allEighteenIllustrations_eraseAfterBucketFillSaveRestoreUpdatesCoverageAndAllowsSameColorRefill() {
        val masks = buildMasksForAll()

        IllustrationCatalog.entries.forEach { entry ->
            val illustration = entry.illustration
            val mask = masks.getValue(entry.id)
            val page = allPagesById.getValue(entry.id)
            val regions = illustration.fillableRegions

            var fullDoc = ColoringDocumentState(illustration.id)
            regions.forEachIndexed { idx, region ->
                fullDoc = ColoringEngine.applyBucketFill(fullDoc, region.id, goldArgb, timestamp = 100L + idx)
            }
            assertEquals(regions.size, snapshotSummary(illustration, mask, fullDoc).filledCount)

            // Find a region cleanly erased by a LARGE eraser sweep around its samplePoint
            var erasedRegionId: String? = null
            var erasedDoc: ColoringDocumentState? = null
            for (region in regions.asReversed()) {
                val eraser = eraserSweepAround(99L, region.samplePoint.first, region.samplePoint.second)
                val candidate = ColoringEngine.applyStroke(fullDoc, eraser, timestamp = 5000L)
                val covered = mask.computeCoveredRegionIds(
                    candidate.regionColors,
                    candidate.strokes,
                    candidate.effectivePaintOperations()
                )
                if (region.id !in covered) {
                    erasedRegionId = region.id
                    erasedDoc = candidate
                    break
                }
            }
            assertTrue("Expected erasable region in ${entry.id}", erasedRegionId != null && erasedDoc != null)

            val beforeSaveSummary = snapshotSummary(illustration, mask, erasedDoc!!)
            assertFalse("Erased ${entry.id} must not remain completed", beforeSaveSummary.isCompleted)
            assertTrue(beforeSaveSummary.filledCount < regions.size)

            // Reopen after saving erased state
            val restored = ColoringEngine.restoreDocument(
                illustration = illustration,
                mask = mask,
                regionColors = erasedDoc.regionColors,
                strokes = erasedDoc.strokes,
                paintOperations = erasedDoc.effectivePaintOperations(),
                lastEditedTimestamp = erasedDoc.lastEditedTimestamp
            )
            val reopenedCovered = mask.computeCoveredRegionIds(
                restored.document.regionColors,
                restored.document.strokes,
                restored.document.effectivePaintOperations()
            )
            assertFalse("Expected $erasedRegionId to remain erased after reopen in ${entry.id}", erasedRegionId!! in reopenedCovered)
            assertTrue(restored.document.hasModifierAfterLastFill(erasedRegionId))

            val reopenedSummary = snapshotSummary(illustration, mask, restored.document)
            assertEquals(beforeSaveSummary, reopenedSummary)
            assertTrue(WorldsRepository.computeEarnedStars(page, reopenedSummary) < 3)

            // Re-filling the erased region with the exact SAME gold color must NOT no-op
            val refilled = ColoringEngine.applyBucketFill(restored.document, erasedRegionId, goldArgb, timestamp = 6000L)
            assertTrue("Same-color refill after reopen must mutate ${entry.id}:$erasedRegionId", refilled !== restored.document)
            val refilledCovered = mask.computeCoveredRegionIds(
                refilled.regionColors,
                refilled.strokes,
                refilled.effectivePaintOperations()
            )
            assertTrue("Refill must restore $erasedRegionId in ${entry.id}", erasedRegionId in refilledCovered)
        }
    }

    @Test
    fun allEighteenIllustrations_mixedChronologicalFillStrokeTimelineRestoresExactOrder() {
        val masks = buildMasksForAll()

        IllustrationCatalog.entries.forEach { entry ->
            val illustration = entry.illustration
            val mask = masks.getValue(entry.id)
            val region = illustration.fillableRegions.last()

            var doc = ColoringDocumentState(illustration.id)
            // 1. Bucket fill
            doc = ColoringEngine.applyBucketFill(doc, region.id, goldArgb, timestamp = 1L)
            // 2. Erase across it
            doc = ColoringEngine.applyStroke(
                doc,
                eraserSweepAround(10L, region.samplePoint.first, region.samplePoint.second),
                timestamp = 2L
            )
            // 3. Brush paint back over center
            doc = ColoringEngine.applyStroke(
                doc,
                BrushStroke(
                    id = 11L,
                    points = listOf(
                        NormalizedPoint(region.samplePoint.first, region.samplePoint.second),
                        NormalizedPoint((region.samplePoint.first + 0.01f).coerceIn(0f, 1f), region.samplePoint.second)
                    ),
                    colorArgb = blueArgb,
                    normalizedRadius = BrushSizePreset.MEDIUM.normalizedRadius,
                    isEraser = false,
                    targetRegionId = region.id
                ),
                timestamp = 3L
            )
            // 4. Bucket refill with mint
            doc = ColoringEngine.applyBucketFill(doc, region.id, mintArgb, timestamp = 4L)

            val originalOps = doc.effectivePaintOperations()
            assertEquals(4, originalOps.size)

            val restored = ColoringEngine.restoreDocument(
                illustration = illustration,
                mask = mask,
                regionColors = doc.regionColors,
                strokes = doc.strokes,
                paintOperations = originalOps,
                lastEditedTimestamp = doc.lastEditedTimestamp
            )
            val restoredOps = restored.document.paintOperations
            assertEquals(originalOps, restoredOps)
            assertTrue(restoredOps[0] is PaintOperation.Fill)
            assertTrue((restoredOps[1] as PaintOperation.Stroke).stroke.isEraser)
            assertFalse((restoredOps[2] as PaintOperation.Stroke).stroke.isEraser)
            assertEquals(mintArgb, (restoredOps[3] as PaintOperation.Fill).colorArgb)
            assertFalse(restored.document.hasModifierAfterLastFill(region.id))
            assertTrue(
                region.id in mask.computeCoveredRegionIds(
                    restored.document.regionColors,
                    restored.document.strokes,
                    restoredOps
                )
            )
        }
    }

    @Test
    fun legacySaves_migrateMissingPaintOperationsWhiteEntriesAndInferStrokeTargetRegion() {
        val masks = buildMasksForAll()

        IllustrationCatalog.entries.forEach { entry ->
            val illustration = entry.illustration
            val mask = masks.getValue(entry.id)
            val regions = illustration.fillableRegions
            val bucketRegion = regions[0]
            val whiteClearedRegion = regions[1]
            val legacyBrushRegion = regions.last()

            val legacyRegions = mapOf(
                bucketRegion.id to goldArgb,
                whiteClearedRegion.id to whiteArgb,
                "obsolete_deleted_region" to blueArgb
            )
            val legacyStrokeWithoutTarget = BrushStroke(
                id = 12L,
                points = listOf(
                    NormalizedPoint(legacyBrushRegion.samplePoint.first, legacyBrushRegion.samplePoint.second),
                    NormalizedPoint(
                        (legacyBrushRegion.samplePoint.first + 0.01f).coerceIn(0f, 1f),
                        legacyBrushRegion.samplePoint.second
                    )
                ),
                colorArgb = mintArgb,
                normalizedRadius = BrushSizePreset.MEDIUM.normalizedRadius,
                isEraser = false,
                targetRegionId = null
            )

            // Pre-paintOperations legacy save: paintOperations = emptyList()
            val restored = ColoringEngine.restoreDocument(
                illustration = illustration,
                mask = mask,
                regionColors = legacyRegions,
                strokes = listOf(legacyStrokeWithoutTarget),
                paintOperations = emptyList(),
                lastEditedTimestamp = 4242L
            )
            assertEquals(mapOf(bucketRegion.id to goldArgb), restored.document.regionColors)
            assertEquals(1, restored.document.strokes.size)
            assertEquals(
                "Legacy brush stroke should infer targetRegionId for ${entry.id}",
                legacyBrushRegion.id,
                restored.document.strokes[0].targetRegionId
            )
            assertEquals(2, restored.document.paintOperations.size)
            assertTrue(restored.document.paintOperations[0] is PaintOperation.Fill)
            assertTrue(restored.document.paintOperations[1] is PaintOperation.Stroke)
            assertEquals(
                legacyBrushRegion.id,
                (restored.document.paintOperations[1] as PaintOperation.Stroke).stroke.targetRegionId
            )
            assertEquals(13L, restored.nextStrokeId)
            assertEquals(4242L, restored.document.lastEditedTimestamp)
        }
    }

    @Test
    fun partialCorruptedPaintOperations_recoversOmittedFillsAndStrokesWithoutReordering() {
        val entry = IllustrationCatalog.findEntryById("animals_leo")!!
        val mask = RegionMask.buildSync(entry.illustration, size = RegionMask.DEFAULT_MASK_SIZE)

        val brushStroke = BrushStroke(
            id = 20L,
            points = listOf(NormalizedPoint(0.50f, 0.402f), NormalizedPoint(0.51f, 0.402f)),
            colorArgb = blueArgb,
            normalizedRadius = BrushSizePreset.MEDIUM.normalizedRadius,
            isEraser = false,
            targetRegionId = null
        )
        val omittedStroke = BrushStroke(
            id = 21L,
            points = listOf(NormalizedPoint(0.285f, 0.138f), NormalizedPoint(0.295f, 0.138f)),
            colorArgb = mintArgb,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = false,
            targetRegionId = "ear_left"
        )

        // Simulate partial paintOperations that kept only one Stroke op and dropped "mane" Fill & stroke #21
        val partialOps = listOf<PaintOperation>(
            PaintOperation.Stroke(opId = 5L, stroke = brushStroke)
        )
        val restored = ColoringEngine.restoreDocument(
            illustration = entry.illustration,
            mask = mask,
            regionColors = mapOf("mane" to goldArgb, "nonexistent_region" to blueArgb),
            strokes = listOf(brushStroke, omittedStroke),
            paintOperations = partialOps,
            lastEditedTimestamp = 777L
        )

        val ops = restored.document.paintOperations
        assertEquals(3, ops.size)
        // Missing fill recovered before existing operations, existing op preserved, omitted stroke appended
        assertTrue(ops[0] is PaintOperation.Fill)
        assertEquals("mane", (ops[0] as PaintOperation.Fill).regionId)
        assertTrue(ops[1] is PaintOperation.Stroke)
        assertEquals(20L, (ops[1] as PaintOperation.Stroke).stroke.id)
        assertEquals("nose", (ops[1] as PaintOperation.Stroke).stroke.targetRegionId)
        assertTrue(ops[2] is PaintOperation.Stroke)
        assertEquals(21L, (ops[2] as PaintOperation.Stroke).stroke.id)
        assertEquals(22L, restored.nextStrokeId)
    }

    @Test
    fun allEighteenIllustrations_maintainIndependentSavedProgressAndEarnedStars() {
        val masks = buildMasksForAll()
        val savedStates = LinkedHashMap<String, ColoringEngine.RestoredDocumentResult>()

        // Give each illustration a distinct progress tier (0 = empty, 1 = 1 fill, 2 = half filled, 3 = completed)
        IllustrationCatalog.entries.forEachIndexed { idx, entry ->
            val illustration = entry.illustration
            val mask = masks.getValue(entry.id)
            val regions = illustration.fillableRegions
            var doc = ColoringDocumentState(illustration.id)
            when (idx % 4) {
                0 -> Unit // empty -> 0 stars
                1 -> doc = ColoringEngine.applyBucketFill(doc, regions[0].id, goldArgb, timestamp = 100L + idx) // 1 star
                2 -> {
                    val half = (regions.size / 2).coerceAtLeast(1)
                    regions.take(half).forEach { r ->
                        doc = ColoringEngine.applyBucketFill(doc, r.id, blueArgb, timestamp = 200L + idx)
                    } // 2 stars
                }
                3 -> regions.forEach { r ->
                    doc = ColoringEngine.applyBucketFill(doc, r.id, mintArgb, timestamp = 300L + idx)
                } // 3 stars
            }
            savedStates[entry.id] = ColoringEngine.restoreDocument(
                illustration = illustration,
                mask = mask,
                regionColors = doc.regionColors,
                strokes = doc.strokes,
                paintOperations = doc.effectivePaintOperations(),
                lastEditedTimestamp = doc.lastEditedTimestamp
            )
        }

        // Verify every illustration independently retained its exact progress tier & star count
        IllustrationCatalog.entries.forEachIndexed { idx, entry ->
            val mask = masks.getValue(entry.id)
            val page = allPagesById.getValue(entry.id)
            val restored = savedStates.getValue(entry.id)
            val summary = snapshotSummary(entry.illustration, mask, restored.document)
            val expectedStars = idx % 4
            assertEquals(
                "Unexpected earned stars for ${entry.id}",
                expectedStars,
                WorldsRepository.computeEarnedStars(page, summary)
            )
        }

        // Clearing one completed illustration must leave all other 17 saved states unchanged
        val clearedId = IllustrationCatalog.entries.first { (IllustrationCatalog.entries.indexOf(it) % 4) == 3 }.id
        val clearedEntry = IllustrationCatalog.findEntryById(clearedId)!!
        val clearedDoc = ColoringEngine.clearCanvas(savedStates.getValue(clearedId).document, timestamp = 9999L)
        savedStates[clearedId] = ColoringEngine.restoreDocument(
            illustration = clearedEntry.illustration,
            mask = masks.getValue(clearedId),
            regionColors = clearedDoc.regionColors,
            strokes = clearedDoc.strokes,
            paintOperations = clearedDoc.effectivePaintOperations(),
            lastEditedTimestamp = clearedDoc.lastEditedTimestamp
        )
        assertEquals(0, WorldsRepository.computeEarnedStars(
            allPagesById.getValue(clearedId),
            snapshotSummary(clearedEntry.illustration, masks.getValue(clearedId), savedStates.getValue(clearedId).document)
        ))
        IllustrationCatalog.entries.forEachIndexed { idx, entry ->
            if (entry.id == clearedId) return@forEachIndexed
            val summary = snapshotSummary(entry.illustration, masks.getValue(entry.id), savedStates.getValue(entry.id).document)
            assertEquals(idx % 4, WorldsRepository.computeEarnedStars(allPagesById.getValue(entry.id), summary))
        }
    }
}
