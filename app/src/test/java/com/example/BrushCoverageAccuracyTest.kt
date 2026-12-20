package com.example

import com.example.coloring.BabyLionIllustration
import com.example.coloring.BabyPandaIllustration
import com.example.coloring.BrushSizePreset
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringDocumentState
import com.example.coloring.ColoringEngine
import com.example.coloring.ColoringIllustration
import com.example.coloring.IllustrationCatalog
import com.example.coloring.NormalizedPoint
import com.example.coloring.RegionMask
import com.example.coloring.toHitTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-JVM regression suite guarding against premature brush completion across all 18 illustrations.
 *
 * Verifies:
 *  - ~25% and ~50% visible coverage NEVER trigger region or illustration completion.
 *  - Fast zig-zag / curved strokes match rendered quadratic midpoint Bezier geometry (no corner over-count).
 *  - Pupil-only strokes over fixedAccents never count hidden pixels toward eye coverage.
 *  - Small, medium, large, and thin regions all evaluate accurately and remain completable with MEDIUM brush.
 *  - Repeated/overlapping strokes, out-of-region locked strokes, eraser, undo/redo, mixed bucket+brush,
 *    and save/restore all behave consistently.
 */
class BrushCoverageAccuracyTest {

    private data class ReferenceVisibleMask(
        val size: Int,
        val regionIds: List<String>,
        val owner: IntArray,
        val totals: IntArray
    )

    private fun buildReferenceVisibleMask(illustration: ColoringIllustration, size: Int = 512): ReferenceVisibleMask {
        val sorted = illustration.regions.sortedBy { it.zOrder }
        val regionIds = sorted.map { it.id }
        val fillableIds = illustration.fillableRegions.map { it.id }.toSet()
        val owner = IntArray(size * size) { -1 }
        val inv = 1f / size.toFloat()

        sorted.forEachIndexed { idx, region ->
            val ht = region.geometry.toHitTester()
            val code = if (region.isFillable) idx else -2
            for (py in 0 until size) {
                val ny = (py + 0.5f) * inv
                val row = py * size
                for (px in 0 until size) {
                    val nx = (px + 0.5f) * inv
                    if (ht.contains(nx, ny)) owner[row + px] = code
                }
            }
        }

        val halfOutline = max(1f, illustration.outlineStrokeFraction * size * 0.50f)
        val halfOutlineInt = ceil(halfOutline).toInt()
        val halfOutlineSq = halfOutline * halfOutline
        val visible = owner.copyOf()

        for (py in 0 until size) {
            val row = py * size
            for (px in 0 until size) {
                val c = owner[row + px]
                val l = if (px > 0) owner[row + px - 1] else -1
                val t = if (py > 0) owner[row - size + px] else -1
                if (c != l || c != t) {
                    for (by in max(0, py - halfOutlineInt)..min(size - 1, py + halfOutlineInt)) {
                        val dy = (by - py).toFloat()
                        val bRow = by * size
                        for (bx in max(0, px - halfOutlineInt)..min(size - 1, px + halfOutlineInt)) {
                            val dx = (bx - px).toFloat()
                            if (dx * dx + dy * dy <= halfOutlineSq) visible[bRow + bx] = -3
                        }
                    }
                }
            }
        }

        for (accent in illustration.fixedAccents) {
            val rSq = accent.radius * accent.radius
            for (py in 0 until size) {
                val ny = (py + 0.5f) * inv
                val dy = ny - accent.cy
                val row = py * size
                for (px in 0 until size) {
                    val nx = (px + 0.5f) * inv
                    val dx = nx - accent.cx
                    if (dx * dx + dy * dy <= rSq) visible[row + px] = -4
                }
            }
        }

        val totals = IntArray(regionIds.size)
        for (i in visible.indices) {
            val v = visible[i]
            if (v >= 0 && regionIds[v] in fillableIds) totals[v]++ else visible[i] = -1
        }
        return ReferenceVisibleMask(size, regionIds, visible, totals)
    }

    private fun buildHorizontalSweepStrokes(
        ref: ReferenceVisibleMask,
        regionId: String,
        maxXFractionOfBox: Float,
        brushRadius: Float,
        stepNormalized: Float,
        colorArgb: Int = 0xFFFF7A2F.toInt(),
        startId: Long = 1L
    ): List<BrushStroke> {
        val rIdx = ref.regionIds.indexOf(regionId)
        if (rIdx < 0) return emptyList()
        var minX = ref.size; var maxX = 0; var minY = ref.size; var maxY = 0
        for (py in 0 until ref.size) {
            val row = py * ref.size
            for (px in 0 until ref.size) {
                if (ref.owner[row + px] == rIdx) {
                    if (px < minX) minX = px
                    if (px > maxX) maxX = px
                    if (py < minY) minY = py
                    if (py > maxY) maxY = py
                }
            }
        }
        val xStart = (minX / ref.size.toFloat()).coerceIn(0f, 1f)
        val xEnd = ((minX + (maxX - minX) * maxXFractionOfBox) / ref.size.toFloat()).coerceIn(xStart, 1f)
        val yStart = (minY / ref.size.toFloat()).coerceIn(0f, 1f)
        val yEnd = (maxY / ref.size.toFloat()).coerceIn(yStart, 1f)
        val list = mutableListOf<BrushStroke>()
        var y = yStart
        var id = startId
        while (y <= yEnd + stepNormalized * 0.4f) {
            list.add(
                BrushStroke(
                    id = id++,
                    points = listOf(
                        NormalizedPoint(xStart, y.coerceIn(0f, 1f)),
                        NormalizedPoint(xEnd, y.coerceIn(0f, 1f))
                    ),
                    colorArgb = colorArgb,
                    normalizedRadius = brushRadius,
                    isEraser = false,
                    targetRegionId = regionId
                )
            )
            y += stepNormalized
        }
        return list
    }

    private fun computeReferenceVisiblePaintedFraction(
        ref: ReferenceVisibleMask,
        strokes: List<BrushStroke>
    ): Double {
        val size = ref.size
        val painted = BooleanArray(size * size)
        val idxById = ref.regionIds.withIndex().associate { (i, id) -> id to i }
        for (stroke in strokes) {
            val rIdx = stroke.targetRegionId?.let { idxById[it] } ?: continue
            val r = stroke.normalizedRadius * size
            val rSq = r * r
            val pts = stroke.points
            if (pts.isEmpty()) continue
            fun stamp(ax: Float, ay: Float, bx: Float, by: Float) {
                val abx = bx - ax; val aby = by - ay
                val lenSq = abx * abx + aby * aby
                val minX = floor((min(ax, bx) - r).toDouble()).toInt().coerceIn(0, size - 1)
                val maxX = ceil((max(ax, bx) + r).toDouble()).toInt().coerceIn(0, size - 1)
                val minY = floor((min(ay, by) - r).toDouble()).toInt().coerceIn(0, size - 1)
                val maxY = ceil((max(ay, by) + r).toDouble()).toInt().coerceIn(0, size - 1)
                for (py in minY..maxY) {
                    val cy = py + 0.5f; val row = py * size
                    for (px in minX..maxX) {
                        val idx = row + px
                        if (painted[idx] || ref.owner[idx] != rIdx) continue
                        val cx = px + 0.5f
                        val dSq = if (lenSq <= 1e-6f) {
                            val dx = cx - ax; val dy = cy - ay; dx * dx + dy * dy
                        } else {
                            val t = (((cx - ax) * abx + (cy - ay) * aby) / lenSq).coerceIn(0f, 1f)
                            val dx = cx - (ax + t * abx); val dy = cy - (ay + t * aby); dx * dx + dy * dy
                        }
                        if (dSq <= rSq) painted[idx] = true
                    }
                }
            }
            if (pts.size == 1) stamp(pts[0].x * size, pts[0].y * size, pts[0].x * size, pts[0].y * size)
            else for (i in 1 until pts.size) stamp(pts[i - 1].x * size, pts[i - 1].y * size, pts[i].x * size, pts[i].y * size)
        }
        var totalVisible = 0
        var totalHit = 0
        for (i in ref.owner.indices) {
            if (ref.owner[i] >= 0) {
                totalVisible++
                if (painted[i]) totalHit++
            }
        }
        return if (totalVisible > 0) totalHit.toDouble() / totalVisible else 0.0
    }

    @Test
    fun threshold_matchesSpecAndRejectsSmallPartialAndHalfPaintedRegions() {
        assertEquals(0.80f, RegionMask.DEFAULT_BRUSH_COVERAGE_THRESHOLD, 0.0001f)
        val leo = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(leo, size = RegionMask.DEFAULT_MASK_SIZE)
        val ref = buildReferenceVisibleMask(leo, 512)
        val color = 0xFFFF7A2F.toInt()

        // 1. Small brush single stroke in large mane must stay far below completion
        val smallStroke = BrushStroke(
            id = 1L,
            points = listOf(NormalizedPoint(0.50f, 0.145f), NormalizedPoint(0.54f, 0.145f)),
            colorArgb = color,
            normalizedRadius = BrushSizePreset.SMALL.normalizedRadius,
            isEraser = false,
            targetRegionId = "mane"
        )
        val smallFrac = mask.computeBrushCoverageFractions(listOf(smallStroke))["mane"] ?: 0f
        assertTrue("Expected tiny mane stroke well below 0.25, got $smallFrac", smallFrac < 0.25f)
        assertTrue(mask.computeBrushCoveredRegionIds(listOf(smallStroke)).isEmpty())

        // 2. ~25% and ~50% of large (mane, body), medium (ear_left), and small-ish (muzzle) regions must NOT complete
        for (regionId in listOf("mane", "body", "ear_left", "muzzle")) {
            val qStrokes = buildHorizontalSweepStrokes(ref, regionId, 0.25f, BrushSizePreset.SMALL.normalizedRadius, 0.015f)
            val qFrac = mask.computeBrushCoverageFractions(qStrokes)[regionId] ?: 0f
            assertFalse("Expected $regionId NOT complete at ~25% (got $qFrac)", regionId in mask.computeBrushCoveredRegionIds(qStrokes))

            val halfStrokes = buildHorizontalSweepStrokes(ref, regionId, 0.45f, BrushSizePreset.SMALL.normalizedRadius, 0.015f)
            val halfFrac = mask.computeBrushCoverageFractions(halfStrokes)[regionId] ?: 0f
            assertFalse("Expected $regionId NOT complete at ~50% (got $halfFrac)", regionId in mask.computeBrushCoveredRegionIds(halfStrokes))
        }

        // 3. Repeated/overlapping strokes over the same 50% area must NEVER inflate coverage
        val leftBody = buildHorizontalSweepStrokes(ref, "body", 0.49f, BrushSizePreset.SMALL.normalizedRadius, 0.015f, startId = 1L)
        val repeatedLeftBody = leftBody + leftBody.map { it.copy(id = it.id + 1000L) }
        val singleFrac = mask.computeBrushCoverageFractions(leftBody)["body"] ?: 0f
        val repeatedFrac = mask.computeBrushCoverageFractions(repeatedLeftBody)["body"] ?: 0f
        assertEquals("Overlapping repeated strokes must not inflate coverage", singleFrac, repeatedFrac, 0.0001f)
        assertFalse("Repeated strokes on left half of body must NOT complete body", "body" in mask.computeBrushCoveredRegionIds(repeatedLeftBody))

        // 4. Out-of-region stroke locked to ear_left must never credit mane or face
        val lockedCrossRegion = BrushStroke(
            id = 500L,
            points = listOf(NormalizedPoint(0.285f, 0.138f), NormalizedPoint(0.50f, 0.32f), NormalizedPoint(0.50f, 0.70f)),
            colorArgb = color,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = false,
            targetRegionId = "ear_left"
        )
        val crossFracs = mask.computeBrushCoverageFractions(listOf(lockedCrossRegion))
        assertEquals(0f, crossFracs["mane"] ?: 0f, 0.0001f)
        assertEquals(0f, crossFracs["face"] ?: 0f, 0.0001f)
        assertEquals(0f, crossFracs["body"] ?: 0f, 0.0001f)
    }

    @Test
    fun smoothQuadraticCurveMatching_preventsFastZigZagCornerOverCount() {
        val leo = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(leo, size = RegionMask.DEFAULT_MASK_SIZE)
        val fastZigZag = BrushStroke(
            id = 1L,
            points = listOf(
                NormalizedPoint(0.22f, 0.25f),
                NormalizedPoint(0.78f, 0.28f),
                NormalizedPoint(0.22f, 0.35f),
                NormalizedPoint(0.78f, 0.38f),
                NormalizedPoint(0.22f, 0.45f),
                NormalizedPoint(0.78f, 0.48f)
            ),
            colorArgb = 0xFFFF7A2F.toInt(),
            normalizedRadius = BrushSizePreset.MEDIUM.normalizedRadius,
            isEraser = false,
            targetRegionId = "mane"
        )
        val frac = mask.computeBrushCoverageFractions(listOf(fastZigZag))["mane"] ?: 0f
        // Old straight-line stamping counted ~0.299 (3.15x too high!). Smooth quadratic midpoint curve paints ~0.095.
        assertTrue(
            "Expected smooth quadratic sampling on fast mane zig-zag to match rendered ~0.095 (got $frac)",
            frac < 0.14f
        )
    }

    @Test
    fun pupilOnlyStrokes_registerZeroEyeCoverageAcrossAllSixteenCharacterIllustrations() {
        val color = 0xFFFF7A2F.toInt()
        var checkedEyes = 0
        for (entry in IllustrationCatalog.entries) {
            val ill = entry.illustration
            val mask = RegionMask.buildSync(ill, size = RegionMask.DEFAULT_MASK_SIZE)
            for (region in ill.fillableRegions.filter { it.id.startsWith("eye") && !it.id.contains("patch") }) {
                val pupil = ill.fixedAccents.firstOrNull { acc ->
                    acc.radius >= 0.012f && region.geometry.toHitTester().contains(acc.cx, acc.cy)
                } ?: continue
                checkedEyes++
                val pupilStroke = BrushStroke(
                    id = 1L,
                    points = listOf(NormalizedPoint(pupil.cx, pupil.cy)),
                    colorArgb = color,
                    normalizedRadius = pupil.radius,
                    isEraser = false,
                    targetRegionId = region.id
                )
                val frac = mask.computeBrushCoverageFractions(listOf(pupilStroke))[region.id] ?: 0f
                assertEquals(
                    "Expected zero visible eye coverage when brushing only under ${ill.id}:${region.id} pupil",
                    0f,
                    frac,
                    0.0001f
                )
            }
        }
        assertTrue("Expected at least 30 character eyes checked, got $checkedEyes", checkedEyes >= 30)
    }

    @Test
    fun allEighteenIllustrations_rejectHalfVisiblePainting_andCompleteAfterThoroughMediumBrushPass() {
        val color = 0xFF38BDF8.toInt()
        IllustrationCatalog.entries.forEach { entry ->
            val ill = entry.illustration
            val mask = RegionMask.buildSync(ill, size = RegionMask.DEFAULT_MASK_SIZE)
            val ref = buildReferenceVisibleMask(ill, 512)

            // Negative case: painting only left ~50% of every region must NEVER complete the illustration
            var nextId = 1L
            val halfStrokes = mutableListOf<BrushStroke>()
            ill.fillableRegions.forEach { region ->
                val list = buildHorizontalSweepStrokes(
                    ref = ref,
                    regionId = region.id,
                    maxXFractionOfBox = 0.45f,
                    brushRadius = BrushSizePreset.SMALL.normalizedRadius,
                    stepNormalized = 0.018f,
                    colorArgb = color,
                    startId = nextId
                )
                nextId += list.size + 1L
                halfStrokes.addAll(list)
            }
            val halfDoc = halfStrokes.fold(ColoringDocumentState(ill.id)) { acc, s -> ColoringEngine.applyStroke(acc, s) }
            val halfCovered = mask.computeCoveredRegionIds(halfDoc.regionColors, halfDoc.strokes, halfDoc.effectivePaintOperations())
            assertFalse(
                "Expected ${ill.id} NOT completed when only left half is painted (covered ${halfCovered.size}/${ill.fillableRegions.size})",
                halfDoc.isCompleted(ill, halfCovered)
            )

            // Positive case: normal full MEDIUM brush pass completes ALL regions with high visible coverage (>= 80%)
            val fullStrokes = mutableListOf<BrushStroke>()
            ill.fillableRegions.forEach { region ->
                val list = buildHorizontalSweepStrokes(
                    ref = ref,
                    regionId = region.id,
                    maxXFractionOfBox = 1.0f,
                    brushRadius = BrushSizePreset.MEDIUM.normalizedRadius,
                    stepNormalized = 0.036f,
                    colorArgb = color,
                    startId = nextId
                )
                nextId += list.size + 1L
                fullStrokes.addAll(list)
            }
            val fullDoc = fullStrokes.fold(ColoringDocumentState(ill.id)) { acc, s -> ColoringEngine.applyStroke(acc, s) }
            val fullCovered = mask.computeCoveredRegionIds(fullDoc.regionColors, fullDoc.strokes, fullDoc.effectivePaintOperations())
            assertEquals(
                "Expected ${ill.id} all regions completed after full MEDIUM pass, missing=${ill.fillableRegions.map { it.id }.toSet() - fullCovered}",
                ill.fillableRegions.size,
                fullCovered.size
            )
            val visiblePainted = computeReferenceVisiblePaintedFraction(ref, fullStrokes)
            assertTrue(
                "Expected ${ill.id} visible painted area >= 80% when completed, got ${"%.1f".format(visiblePainted * 100)}%",
                visiblePainted >= 0.80
            )

            // Save & restore consistency preserves exact coverage and completion
            val restored = ColoringEngine.restoreDocument(
                illustration = ill,
                mask = mask,
                regionColors = fullDoc.regionColors,
                strokes = fullDoc.strokes,
                paintOperations = fullDoc.effectivePaintOperations(),
                lastEditedTimestamp = 12345L
            )
            val restoredCovered = mask.computeCoveredRegionIds(
                restored.document.regionColors,
                restored.document.strokes,
                restored.document.effectivePaintOperations()
            )
            assertEquals(fullCovered, restoredCovered)
            assertTrue(restored.document.isCompleted(ill, restoredCovered))
        }
    }

    @Test
    fun eraserUndoRedoAndMixedBucketBrush_remainConsistentAtNewThreshold() {
        val panda = BabyPandaIllustration.illustration
        val mask = RegionMask.buildSync(panda, size = RegionMask.DEFAULT_MASK_SIZE)
        val ref = buildReferenceVisibleMask(panda, 512)
        val gold = 0xFFFFCA3A.toInt()
        val mint = 0xFF34D399.toInt()

        // Bucket-fill 13 regions, leave "face" for brush
        var doc = ColoringDocumentState(panda.id)
        panda.fillableRegions.filter { it.id != "face" }.forEach { r ->
            doc = ColoringEngine.applyBucketFill(doc, r.id, gold)
        }
        assertEquals(13, mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations()).size)

        // Painting only half of "face" must NOT complete the illustration
        val halfFace = buildHorizontalSweepStrokes(ref, "face", 0.50f, BrushSizePreset.MEDIUM.normalizedRadius, 0.036f, mint, 1L)
        val halfDoc = halfFace.fold(doc) { acc, s -> ColoringEngine.applyStroke(acc, s) }
        assertFalse(
            halfDoc.isCompleted(panda, mask.computeCoveredRegionIds(halfDoc.regionColors, halfDoc.strokes, halfDoc.effectivePaintOperations()))
        )

        // Painting full "face" completes the illustration
        val fullFace = buildHorizontalSweepStrokes(ref, "face", 1.0f, BrushSizePreset.MEDIUM.normalizedRadius, 0.036f, mint, 100L)
        doc = fullFace.fold(doc) { acc, s -> ColoringEngine.applyStroke(acc, s) }
        assertTrue(doc.isCompleted(panda, mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())))

        // Erasing a vertical strip through the middle of "face" drops coverage below 0.80 -> incomplete
        doc = ColoringEngine.applyStroke(
            doc,
            BrushStroke(
                id = 500L,
                points = listOf(NormalizedPoint(0.50f, 0.16f), NormalizedPoint(0.50f, 0.46f)),
                colorArgb = 0,
                normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                isEraser = true
            )
        )
        assertFalse(doc.isCompleted(panda, mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())))

        // Undo eraser -> completed again; Redo eraser -> incomplete again
        doc = ColoringEngine.undo(doc)
        assertTrue(doc.isCompleted(panda, mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())))
        doc = ColoringEngine.redo(doc)
        assertFalse(doc.isCompleted(panda, mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())))
    }
}
