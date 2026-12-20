package com.example

import com.example.coloring.BabyDinosaurIllustration
import com.example.coloring.BabyElephantIllustration
import com.example.coloring.BabyLionIllustration
import com.example.coloring.BabyPandaIllustration
import com.example.coloring.BrushSizePreset
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringDocumentState
import com.example.coloring.ColoringEngine
import com.example.coloring.IllustrationCatalog
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import com.example.coloring.RegionMask
import com.example.coloring.ViewportState
import com.example.coloring.ViewportTransform
import com.example.data.WorldCategory
import com.example.data.WorldsRepository
import com.example.navigation.ColorJoyRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun worldCategoryFromId_resolvesAllWorldsAndDefaultsSafely() {
        assertEquals(WorldCategory.ANIMALS, WorldCategory.fromId("animals"))
        assertEquals(WorldCategory.DINOSAURS, WorldCategory.fromId("dinosaurs"))
        assertEquals(WorldCategory.OCEAN, WorldCategory.fromId("ocean"))
        assertEquals(WorldCategory.FANTASY, WorldCategory.fromId("fantasy"))
        assertEquals(WorldCategory.ANIMALS, WorldCategory.fromId("unknown"))
        assertEquals(WorldCategory.ANIMALS, WorldCategory.fromId(null))
    }

    @Test
    fun worldsRepository_providesPagesForEveryCategory() {
        assertEquals(4, WorldsRepository.allWorlds.size)
        WorldsRepository.allWorlds.forEach { world ->
            val pages = WorldsRepository.pagesForWorld(world)
            assertTrue("Expected non-empty pages for ${world.id}", pages.isNotEmpty())
            assertEquals(pages.size, pages.map { it.id }.toSet().size)
        }
    }

    @Test
    fun galleryAndStudioRoutes_formatCorrectly() {
        assertEquals("gallery/animals", ColorJoyRoutes.galleryRoute(WorldCategory.ANIMALS))
        assertEquals("gallery/dinosaurs", ColorJoyRoutes.galleryRoute(WorldCategory.DINOSAURS))
        assertEquals("gallery/ocean", ColorJoyRoutes.galleryRoute(WorldCategory.OCEAN))
        assertEquals("gallery/fantasy", ColorJoyRoutes.galleryRoute(WorldCategory.FANTASY))
        assertEquals("studio/animals_leo", ColorJoyRoutes.studioRoute("animals_leo"))
    }

    @Test
    fun babyLionMask_isolatesAllFourteenRegionsAndPreventsBackgroundLeakage() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration, size = 256)

        assertEquals(14, illustration.fillableRegions.size)

        // Every region's samplePoint must resolve strictly to its own region ID and stay enclosed
        illustration.fillableRegions.forEach { region ->
            val (sx, sy) = region.samplePoint
            val found = mask.lookupRegionId(sx, sy)
            assertEquals("Sample point mismatch for ${region.id}", region.id, found)

            val flood = mask.traceContiguousFill(sx, sy)
            assertNotNull("Expected contiguous fill for ${region.id}", flood)
            assertEquals(region.id, flood?.first)
            assertTrue("Contiguous fill for ${region.id} should be bounded", (flood?.second ?: 0) in 10 until (256 * 256) / 2)
        }

        // White background outside Leo must NOT fill any region (prevents paint bucket leak)
        assertNull(mask.lookupRegionId(0.05f, 0.05f))
        assertNull(mask.lookupRegionId(0.95f, 0.95f))

        // Adjacent regions must remain cleanly distinct
        assertEquals("mane", mask.lookupRegionId(0.50f, 0.145f))
        assertEquals("face", mask.lookupRegionId(0.50f, 0.27f))
        assertEquals("belly", mask.lookupRegionId(0.50f, 0.70f))
        assertEquals("body", mask.lookupRegionId(0.38f, 0.68f))
        assertEquals("nose", mask.lookupRegionId(0.50f, 0.402f))
        assertEquals("muzzle", mask.lookupRegionId(0.50f, 0.445f))
    }

    @Test
    fun coloringEngine_bucketBrushEraserAndMultiStepUndoRedoWorkDeterministically() {
        val illustration = BabyLionIllustration.illustration
        var doc = ColoringDocumentState(illustration.id)
        val orange = 0xFFFF7A2F.toInt()
        val gold = 0xFFFFCA3A.toInt()

        // Step 1: Bucket fill mane
        doc = ColoringEngine.applyBucketFill(doc, "mane", orange, timestamp = 100L)
        assertEquals(orange, doc.regionColors["mane"])
        assertEquals(1, doc.filledRegionCount(illustration))
        assertTrue(doc.canUndo)
        assertFalse(doc.canRedo)

        // Step 2: Bucket fill face
        doc = ColoringEngine.applyBucketFill(doc, "face", gold, timestamp = 200L)
        assertEquals(gold, doc.regionColors["face"])
        assertEquals(2, doc.filledRegionCount(illustration))

        // Step 3: Brush stroke
        val brushStroke = BrushStroke(
            id = 1L,
            points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.3f, 0.3f)),
            colorArgb = orange,
            normalizedRadius = BrushSizePreset.MEDIUM.normalizedRadius,
            isEraser = false
        )
        doc = ColoringEngine.applyStroke(doc, brushStroke, timestamp = 300L)
        assertEquals(1, doc.strokes.size)

        // Step 4: Eraser stroke
        val eraserStroke = BrushStroke(
            id = 2L,
            points = listOf(NormalizedPoint(0.25f, 0.25f), NormalizedPoint(0.3f, 0.3f)),
            colorArgb = 0,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = true
        )
        doc = ColoringEngine.applyStroke(doc, eraserStroke, timestamp = 400L)
        assertEquals(2, doc.strokes.size)
        assertTrue(doc.strokes.last().isEraser)

        // Multi-step Undo: undo eraser -> undo brush -> undo face fill
        doc = ColoringEngine.undo(doc)
        assertEquals(1, doc.strokes.size)
        doc = ColoringEngine.undo(doc)
        assertEquals(0, doc.strokes.size)
        doc = ColoringEngine.undo(doc)
        assertNull(doc.regionColors["face"])
        assertEquals(orange, doc.regionColors["mane"])
        assertTrue(doc.canRedo)

        // Multi-step Redo: redo face fill -> redo brush
        doc = ColoringEngine.redo(doc)
        assertEquals(gold, doc.regionColors["face"])
        doc = ColoringEngine.redo(doc)
        assertEquals(1, doc.strokes.size)

        // Clear Canvas & Undo Clear
        doc = ColoringEngine.clearCanvas(doc)
        assertTrue(doc.regionColors.isEmpty())
        assertTrue(doc.strokes.isEmpty())
        doc = ColoringEngine.undo(doc)
        assertEquals(gold, doc.regionColors["face"])
        assertEquals(1, doc.strokes.size)
    }

    @Test
    fun coloringEngine_detectsCompletionWhenAllFillableRegionsColored() {
        val illustration = BabyLionIllustration.illustration
        var doc = ColoringDocumentState(illustration.id)
        val gold = 0xFFFFCA3A.toInt()

        illustration.fillableRegions.forEachIndexed { index, region ->
            assertFalse(doc.isCompleted(illustration))
            doc = ColoringEngine.applyBucketFill(doc, region.id, gold + index)
        }

        assertEquals(illustration.fillableRegions.size, doc.filledRegionCount(illustration))
        assertTrue(doc.isCompleted(illustration))

        // Undoing one region immediately drops completion status
        doc = ColoringEngine.undo(doc)
        assertFalse(doc.isCompleted(illustration))
        assertEquals(illustration.fillableRegions.size - 1, doc.filledRegionCount(illustration))
    }

    @Test
    fun viewportTransform_mapsZoomedAndPannedTouchCoordinatesAccurately() {
        val canvasWidth = 800f
        val canvasHeight = 800f

        // At 1x scale, screen (200, 600) maps to (0.25, 0.75)
        val pt1x = ViewportTransform.screenToNormalizedOrNull(
            screenX = 200f,
            screenY = 600f,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            viewport = ViewportState(scale = 1f, panX = 0f, panY = 0f)
        )
        assertNotNull(pt1x)
        assertEquals(0.25f, pt1x!!.x, 0.0001f)
        assertEquals(0.75f, pt1x.y, 0.0001f)

        // At 2x scale centered, center touch (400, 400) stays (0.5, 0.5) and (600, 400) maps to (0.625, 0.5)
        val pt2x = ViewportTransform.screenToNormalizedOrNull(
            screenX = 600f,
            screenY = 400f,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            viewport = ViewportState(scale = 2f, panX = 0f, panY = 0f)
        )
        assertNotNull(pt2x)
        assertEquals(0.625f, pt2x!!.x, 0.0001f)
        assertEquals(0.5f, pt2x.y, 0.0001f)

        // At 2x scale with panX = +200f, touch at (600, 400) hits the shifted center (0.5, 0.5)
        val ptPanned = ViewportTransform.screenToNormalizedOrNull(
            screenX = 600f,
            screenY = 400f,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            viewport = ViewportState(scale = 2f, panX = 200f, panY = 0f)
        )
        assertNotNull(ptPanned)
        assertEquals(0.5f, ptPanned!!.x, 0.0001f)
        assertEquals(0.5f, ptPanned.y, 0.0001f)

        // Pan clamping keeps canvas inside bounds
        val (clampedX, clampedY) = ViewportTransform.clampPan(
            panX = 9999f,
            panY = -9999f,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            scale = 2f
        )
        assertEquals(400f, clampedX, 0.0001f)
        assertEquals(-400f, clampedY, 0.0001f)

        // Non-finite inputs must be rejected safely instead of leaking NaN through coerceIn
        assertNull(
            ViewportTransform.screenToNormalizedOrNull(
                screenX = Float.NaN,
                screenY = 400f,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                viewport = ViewportState()
            )
        )
        assertNull(
            ViewportTransform.screenToNormalizedClamped(
                screenX = Float.POSITIVE_INFINITY,
                screenY = 400f,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                viewport = ViewportState()
            )
        )

        // stepZoom preserves viewport center anchor proportionally
        val pannedZoom = ViewportTransform.stepZoom(
            current = ViewportState(scale = 2f, panX = 100f, panY = -50f),
            deltaScale = 0.5f,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight
        )
        assertEquals(2.5f, pannedZoom.scale, 0.0001f)
        assertEquals(125f, pannedZoom.panX, 0.001f)
        assertEquals(-62.5f, pannedZoom.panY, 0.001f)
    }

    @Test
    fun babyLionMask_512DefaultSize_isolatesAllRegionsAndRejectsNonFiniteOrBorders() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration, size = RegionMask.DEFAULT_MASK_SIZE)

        illustration.fillableRegions.forEach { region ->
            val (sx, sy) = region.samplePoint
            val flood = mask.traceContiguousFill(sx, sy)
            assertNotNull("Expected 512px contiguous fill for ${region.id}", flood)
            assertEquals(region.id, flood?.first)
        }

        assertNull(mask.lookupRegionId(Float.NaN, 0.5f))
        assertNull(mask.lookupRegionId(0.5f, Float.POSITIVE_INFINITY))
        assertNull(mask.lookupRegionId(-0.1f, 0.5f))
        assertNull(mask.lookupRegionId(1.05f, 0.5f))
    }

    @Test
    fun coloringEngine_longSessionBoundsHistoryAndPreventsPrematureCompletion() {
        val illustration = BabyLionIllustration.illustration
        var doc = ColoringDocumentState(illustration.id)
        val gold = 0xFFFFCA3A.toInt()
        val white = 0xFFFFFFFF.toInt()

        // Bucket count remains 0 while small partial brush strokes never complete any region
        for (i in 1..120) {
            doc = ColoringEngine.applyStroke(
                doc,
                BrushStroke(
                    id = i.toLong(),
                    points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.3f, 0.3f)),
                    colorArgb = gold,
                    normalizedRadius = BrushSizePreset.SMALL.normalizedRadius,
                    isEraser = false
                )
            )
        }
        assertEquals(120, doc.strokes.size)
        assertEquals(ColoringEngine.MAX_HISTORY_STEPS, doc.undoStack.size)
        assertEquals(0, doc.filledRegionCount(illustration))
        assertFalse(doc.isCompleted(illustration))

        // Re-filling the same region 20 times counts as 1; filling with white clears it
        for (c in 0 until 20) {
            doc = ColoringEngine.applyBucketFill(doc, "mane", gold + c)
        }
        assertEquals(1, doc.filledRegionCount(illustration))
        assertFalse(doc.isCompleted(illustration))

        doc = ColoringEngine.applyBucketFill(doc, "mane", white)
        assertEquals(0, doc.filledRegionCount(illustration))
        assertFalse(doc.isCompleted(illustration))
    }

    @Test
    fun brushCompletion_tracksPartialCoverageEraserUndoRedoAndMixedBucket() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration, size = RegionMask.DEFAULT_MASK_SIZE)
        val orange = 0xFFFF7A2F.toInt()
        val gold = 0xFFFFCA3A.toInt()
        var doc = ColoringDocumentState(illustration.id)

        // 1. Background-only and single small stroke must NOT mark any region complete
        val bgStroke = BrushStroke(
            id = 1L,
            points = listOf(NormalizedPoint(0.05f, 0.05f), NormalizedPoint(0.95f, 0.05f)),
            colorArgb = orange,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = false
        )
        val tinyManeStroke = BrushStroke(
            id = 2L,
            points = listOf(NormalizedPoint(0.50f, 0.145f), NormalizedPoint(0.52f, 0.145f)),
            colorArgb = orange,
            normalizedRadius = BrushSizePreset.SMALL.normalizedRadius,
            isEraser = false
        )
        val tinyNoseStroke = BrushStroke(
            id = 3L,
            points = listOf(NormalizedPoint(0.50f, 0.402f)),
            colorArgb = orange,
            normalizedRadius = BrushSizePreset.SMALL.normalizedRadius,
            isEraser = false
        )
        doc = ColoringEngine.applyStroke(doc, bgStroke)
        doc = ColoringEngine.applyStroke(doc, tinyManeStroke)
        doc = ColoringEngine.applyStroke(doc, tinyNoseStroke)
        val partialCovered = mask.computeBrushCoveredRegionIds(doc.strokes)
        assertTrue("Expected partial strokes not to complete regions, got $partialCovered", partialCovered.isEmpty())
        assertFalse(doc.isCompleted(illustration, partialCovered))

        // 2. Color ALL 14 regions thoroughly using only brush sweeps across [0.10..0.92]
        var nextId = 10L
        var docBrushOnly = ColoringDocumentState(illustration.id)
        for (row in 0..16) {
            val y = 0.08f + row * 0.052f
            docBrushOnly = ColoringEngine.applyStroke(
                docBrushOnly,
                BrushStroke(
                    id = nextId++,
                    points = listOf(NormalizedPoint(0.18f, y), NormalizedPoint(0.88f, y)),
                    colorArgb = gold,
                    normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                    isEraser = false
                )
            )
        }
        val allBrushCovered = mask.computeBrushCoveredRegionIds(docBrushOnly.strokes)
        assertEquals(14, docBrushOnly.filledRegionCount(illustration, allBrushCovered))
        assertTrue(docBrushOnly.isCompleted(illustration, allBrushCovered))

        // 3. Erase across Leo's face (y = 0.25..0.38) -> drops completion below 14
        val eraserFace1 = BrushStroke(
            id = nextId++,
            points = listOf(NormalizedPoint(0.32f, 0.28f), NormalizedPoint(0.68f, 0.28f)),
            colorArgb = 0,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = true
        )
        val eraserFace2 = BrushStroke(
            id = nextId++,
            points = listOf(NormalizedPoint(0.32f, 0.35f), NormalizedPoint(0.68f, 0.35f)),
            colorArgb = 0,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = true
        )
        docBrushOnly = ColoringEngine.applyStroke(docBrushOnly, eraserFace1)
        docBrushOnly = ColoringEngine.applyStroke(docBrushOnly, eraserFace2)
        val afterErase = mask.computeBrushCoveredRegionIds(docBrushOnly.strokes)
        assertTrue("Expected face to be incomplete after erasing", "face" !in afterErase)
        assertFalse(docBrushOnly.isCompleted(illustration, afterErase))

        // 4. Undo both eraser strokes -> completion restores cleanly
        docBrushOnly = ColoringEngine.undo(docBrushOnly)
        docBrushOnly = ColoringEngine.undo(docBrushOnly)
        val afterUndoErase = mask.computeBrushCoveredRegionIds(docBrushOnly.strokes)
        assertTrue(docBrushOnly.isCompleted(illustration, afterUndoErase))

        // 5. Redo one eraser stroke + Bucket fill the erased face -> mixed brush+bucket completes!
        docBrushOnly = ColoringEngine.redo(docBrushOnly)
        docBrushOnly = ColoringEngine.redo(docBrushOnly)
        assertFalse(docBrushOnly.isCompleted(illustration, mask.computeBrushCoveredRegionIds(docBrushOnly.strokes)))
        // Bucket fill every region that was erased (face, eye_left, eye_right) -> total 14 again without double counting
        val remaining = illustration.fillableRegions
            .map { it.id }
            .filter { it !in mask.computeBrushCoveredRegionIds(docBrushOnly.strokes) }
        remaining.forEach { regionId ->
            docBrushOnly = ColoringEngine.applyBucketFill(docBrushOnly, regionId, orange)
        }
        val mixedCovered = mask.computeBrushCoveredRegionIds(docBrushOnly.strokes)
        assertEquals(14, docBrushOnly.filledRegionCount(illustration, mixedCovered))
        assertTrue(docBrushOnly.isCompleted(illustration, mixedCovered))
    }

    @Test
    fun brushClipping_strictlyIsolatesTargetRegionAndPreventsOutlineOrNeighborLeakage() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration, size = RegionMask.DEFAULT_MASK_SIZE)
        val yellow = 0xFFFFCA3A.toInt()
        val coral = 0xFFFF6B6B.toInt()

        // Left ear stroke starting inside ear_left and swiping rapidly outside into white background and into mane/face
        val earSwipeOutward = BrushStroke(
            id = 1L,
            points = listOf(
                NormalizedPoint(0.285f, 0.138f),
                NormalizedPoint(0.220f, 0.100f),
                NormalizedPoint(0.100f, 0.040f),
                NormalizedPoint(0.500f, 0.145f),
                NormalizedPoint(0.500f, 0.270f)
            ),
            colorArgb = yellow,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = false,
            targetRegionId = "ear_left"
        )
        val fractionsAfterEar = mask.computeBrushCoverageFractions(listOf(earSwipeOutward))
        assertTrue("Expected ear_left to receive brush paint", (fractionsAfterEar["ear_left"] ?: 0f) > 0.25f)
        illustration.fillableRegions
            .filter { it.id != "ear_left" }
            .forEach { other ->
                assertEquals(
                    "Expected zero brush leakage from ear_left into ${other.id}",
                    0f,
                    fractionsAfterEar[other.id] ?: 0f,
                    0.0001f
                )
            }

        // Body stroke sweeping right across overlapping belly (zOrder 4) and paw_left (zOrder 13)
        val bodySweepAcrossBelly = BrushStroke(
            id = 2L,
            points = listOf(
                NormalizedPoint(0.360f, 0.680f),
                NormalizedPoint(0.500f, 0.700f),
                NormalizedPoint(0.360f, 0.840f)
            ),
            colorArgb = coral,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = false,
            targetRegionId = "body"
        )
        val fractionsBody = mask.computeBrushCoverageFractions(listOf(bodySweepAcrossBelly))
        assertTrue("Expected body to receive brush paint", (fractionsBody["body"] ?: 0f) > 0.10f)
        assertEquals("Body brush must not leak into belly", 0f, fractionsBody["belly"] ?: 0f, 0.0001f)
        assertEquals("Body brush must not leak into paw_left", 0f, fractionsBody["paw_left"] ?: 0f, 0.0001f)
        assertEquals("Body brush must not leak into mane", 0f, fractionsBody["mane"] ?: 0f, 0.0001f)

        // Face stroke sweeping across eye_left, nose, and muzzle must stay strictly in face
        val faceSweep = BrushStroke(
            id = 3L,
            points = listOf(
                NormalizedPoint(0.500f, 0.270f),
                NormalizedPoint(0.435f, 0.320f),
                NormalizedPoint(0.500f, 0.402f),
                NormalizedPoint(0.500f, 0.455f)
            ),
            colorArgb = yellow,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = false,
            targetRegionId = "face"
        )
        val fractionsFace = mask.computeBrushCoverageFractions(listOf(faceSweep))
        assertTrue((fractionsFace["face"] ?: 0f) > 0.15f)
        assertEquals(0f, fractionsFace["eye_left"] ?: 0f, 0.0001f)
        assertEquals(0f, fractionsFace["nose"] ?: 0f, 0.0001f)
        assertEquals(0f, fractionsFace["muzzle"] ?: 0f, 0.0001f)
    }

    @Test
    fun illustrationCatalog_registersAllEighteenPlayableIllustrationsAndSyncsWithWorldsRepository() {
        val entries = IllustrationCatalog.entries
        assertEquals(18, entries.size)

        val expectedIds = setOf(
            "animals_leo",
            "animals_panda",
            "animals_elephant",
            "animals_koala",
            "animals_fox",
            "dino_baby",
            "dino_trike",
            "dino_trex",
            "dino_stego",
            "dino_ptero",
            "ocean_whale",
            "ocean_turtle",
            "ocean_starfish",
            "ocean_octopus",
            "fantasy_unicorn",
            "fantasy_castle",
            "fantasy_dragon",
            "fantasy_mushroom"
        )
        assertEquals(expectedIds, entries.map { it.id }.toSet())
        assertEquals(entries.size, IllustrationCatalog.allIds.toSet().size)

        assertEquals(5, IllustrationCatalog.entriesForWorld(WorldCategory.ANIMALS).size)
        assertEquals(5, IllustrationCatalog.entriesForWorld(WorldCategory.DINOSAURS).size)
        assertEquals(4, IllustrationCatalog.entriesForWorld(WorldCategory.OCEAN).size)
        assertEquals(4, IllustrationCatalog.entriesForWorld(WorldCategory.FANTASY).size)

        // Every single page in WorldsRepository is registered & playable in IllustrationCatalog
        WorldCategory.entries.forEach { world ->
            val worldPages = WorldsRepository.pagesForWorld(world)
            assertTrue("Expected non-empty pages for $world", worldPages.isNotEmpty())
            worldPages.forEach { page ->
                val catalogEntry = IllustrationCatalog.findEntryById(page.id)
                assertNotNull("Expected ${page.id} in WorldsRepository to be playable in IllustrationCatalog", catalogEntry)
                assertEquals(page.world, catalogEntry?.world)
                assertEquals(page.title, catalogEntry?.displayName)
                assertTrue("Expected >0 fillable regions for ${page.id}", (catalogEntry?.totalFillableRegions ?: 0) > 0)
                assertEquals(catalogEntry?.totalFillableRegions, page.totalRegions)
            }
        }

        entries.forEach { entry ->
            assertEquals(entry, IllustrationCatalog.findEntryById(entry.id))
            assertEquals(entry.illustration, IllustrationCatalog.findById(entry.id))
        }
    }

    @Test
    fun allCatalogIllustrations_haveEnclosedNonTinyMasksAndStrictBrushClippingPerRegion() {
        val testColor = 0xFF38BDF8.toInt()
        val backgroundCorners = listOf(
            0.03f to 0.03f,
            0.97f to 0.03f,
            0.03f to 0.97f,
            0.97f to 0.97f
        )

        IllustrationCatalog.entries.forEach { entry ->
            val illustration = entry.illustration
            val mask = RegionMask.buildSync(illustration, size = RegionMask.DEFAULT_MASK_SIZE)
            val regionIds = illustration.fillableRegions.map { it.id }

            // Unique region IDs inside every illustration
            assertEquals("Duplicate region IDs in ${entry.id}", regionIds.size, regionIds.toSet().size)

            // Outer background corners never resolve to a fillable region
            backgroundCorners.forEach { (bx, by) ->
                assertNull("Corner ($bx,$by) leaked in ${entry.id}", mask.lookupRegionId(bx, by))
            }

            // Every region has a cleanly isolated, bounded mask >= 150px and clips targeted brush strokes strictly
            illustration.fillableRegions.forEachIndexed { idx, region ->
                val (sx, sy) = region.samplePoint
                assertEquals(
                    "Sample point mismatch in ${entry.id}:${region.id}",
                    region.id,
                    mask.lookupRegionId(sx, sy)
                )

                val flood = mask.traceContiguousFill(sx, sy)
                assertNotNull("Expected bounded fill for ${entry.id}:${region.id}", flood)
                assertEquals(region.id, flood?.first)
                val fillPixels = flood?.second ?: 0
                assertTrue(
                    "Region ${entry.id}:${region.id} too tiny or leaked ($fillPixels px)",
                    fillPixels in 150 until (512 * 512) / 2
                )

                // Rapid LARGE swipe from this region across background and a neighboring region never leaks
                val neighbor = illustration.fillableRegions[(idx + 1) % illustration.fillableRegions.size]
                val swipe = BrushStroke(
                    id = idx.toLong() + 1L,
                    points = listOf(
                        NormalizedPoint(sx, sy),
                        NormalizedPoint(0.03f, 0.03f),
                        NormalizedPoint(neighbor.samplePoint.first, neighbor.samplePoint.second)
                    ),
                    colorArgb = testColor,
                    normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                    isEraser = false,
                    targetRegionId = region.id
                )
                val fractions = mask.computeBrushCoverageFractions(listOf(swipe))
                assertTrue(
                    "Expected positive coverage in ${entry.id}:${region.id}",
                    (fractions[region.id] ?: 0f) > 0f
                )
                illustration.fillableRegions
                    .filter { it.id != region.id }
                    .forEach { other ->
                        assertEquals(
                            "Brush leaked from ${entry.id}:${region.id} into ${other.id}",
                            0f,
                            fractions[other.id] ?: 0f,
                            0.0001f
                        )
                    }
            }
        }
    }

    @Test
    fun allCatalogIllustrations_supportBucketCompletionMixedCompletionAndUndoRedo() {
        val orange = 0xFFFF7A2F.toInt()
        val mint = 0xFF34D399.toInt()

        IllustrationCatalog.entries.forEach { entry ->
            val illustration = entry.illustration
            val mask = RegionMask.buildSync(illustration, size = RegionMask.DEFAULT_MASK_SIZE)
            var doc = ColoringDocumentState(illustration.id)
            val regions = illustration.fillableRegions

            // Bucket-fill all except last region -> incomplete
            regions.dropLast(1).forEach { region ->
                doc = ColoringEngine.applyBucketFill(doc, region.id, orange)
            }
            assertFalse(doc.isCompleted(illustration))
            assertEquals(regions.size - 1, doc.filledRegionCount(illustration))

            // Bucket-fill final region -> completed
            doc = ColoringEngine.applyBucketFill(doc, regions.last().id, mint)
            assertTrue("Expected ${illustration.id} completed via bucket", doc.isCompleted(illustration))
            assertEquals(regions.size, doc.filledRegionCount(illustration))

            // Undo last bucket -> incomplete, then complete via brush sweeps on last region -> mixed completion!
            doc = ColoringEngine.undo(doc)
            assertFalse(doc.isCompleted(illustration))

            val lastRegion = regions.last()
            val brushPoints = when (lastRegion.id) {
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
            }
            val brushLast = BrushStroke(
                id = 1L,
                points = brushPoints,
                colorArgb = mint,
                normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                isEraser = false,
                targetRegionId = lastRegion.id
            )
            doc = ColoringEngine.applyStroke(doc, brushLast)
            if (lastRegion.id == "cloud_base") {
                doc = ColoringEngine.applyStroke(
                    doc,
                    BrushStroke(
                        id = 2L,
                        points = listOf(NormalizedPoint(0.18f, 0.84f), NormalizedPoint(0.82f, 0.84f)),
                        colorArgb = mint,
                        normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                        isEraser = false,
                        targetRegionId = lastRegion.id
                    )
                )
            }
            val covered = mask.computeBrushCoveredRegionIds(doc.strokes)
            assertTrue(
                "Expected ${illustration.id} mixed completion with ${lastRegion.id}",
                doc.isCompleted(illustration, covered)
            )
        }
    }

    @Test
    fun brushCoverage_excludesOpaquePupilsAndSupportsMediumBrushCompletionAcrossAllIllustrations() {
        val color = 0xFF38BDF8.toInt()
        val mint = 0xFF34D399.toInt()

        // 1. Painting only the visible white eye ring around Baby Panda's opaque pupil must reach completion
        val pandaMask = RegionMask.buildSync(BabyPandaIllustration.illustration, size = RegionMask.DEFAULT_MASK_SIZE)
        val eyeRingStroke = BrushStroke(
            id = 1L,
            points = listOf(
                NormalizedPoint(0.376f, 0.295f),
                NormalizedPoint(0.400f, 0.271f),
                NormalizedPoint(0.424f, 0.295f),
                NormalizedPoint(0.400f, 0.319f),
                NormalizedPoint(0.376f, 0.295f)
            ),
            colorArgb = color,
            normalizedRadius = BrushSizePreset.SMALL.normalizedRadius,
            isEraser = false,
            targetRegionId = "eye_left"
        )
        val eyeFractions = pandaMask.computeBrushCoverageFractions(listOf(eyeRingStroke))
        assertTrue(
            "Expected visible white eye ring stroke around pupil to exceed threshold, got ${eyeFractions["eye_left"]}",
            (eyeFractions["eye_left"] ?: 0f) >= RegionMask.DEFAULT_BRUSH_COVERAGE_THRESHOLD
        )

        // 2. Every illustration completes using default MEDIUM brush strokes, reverses on erase, and restores on undo
        IllustrationCatalog.entries.forEach { entry ->
            val illustration = entry.illustration
            val mask = RegionMask.buildSync(illustration, size = RegionMask.DEFAULT_MASK_SIZE)
            var doc = ColoringDocumentState(illustration.id)
            var nextId = 100L

            // Sweeping MEDIUM brush grid per region (realistic manual coloring without LARGE brush)
            illustration.fillableRegions.forEach { region ->
                val sample = region.samplePoint
                val offsets = listOf(-0.07f, -0.035f, 0f, 0.035f, 0.07f)
                offsets.forEach { dy ->
                    val y = (sample.second + dy).coerceIn(0.05f, 0.95f)
                    val x0 = (sample.first - 0.14f).coerceIn(0.05f, 0.95f)
                    val x1 = (sample.first + 0.14f).coerceIn(0.05f, 0.95f)
                    doc = ColoringEngine.applyStroke(
                        doc,
                        BrushStroke(
                            id = nextId++,
                            points = listOf(NormalizedPoint(x0, y), NormalizedPoint(x1, y)),
                            colorArgb = mint,
                            normalizedRadius = BrushSizePreset.MEDIUM.normalizedRadius,
                            isEraser = false,
                            targetRegionId = region.id
                        )
                    )
                }
            }
            // Extra coverage sweeps across full canvas for large regions (e.g. mane whose samplePoint is near top)
            illustration.fillableRegions.forEach { region ->
                val coveredNow = mask.computeBrushCoveredRegionIds(doc.strokes)
                if (region.id !in coveredNow) {
                    for (step in 0..15) {
                        val y = 0.08f + step * 0.055f
                        doc = ColoringEngine.applyStroke(
                            doc,
                            BrushStroke(
                                id = nextId++,
                                points = listOf(NormalizedPoint(0.10f, y), NormalizedPoint(0.90f, y)),
                                colorArgb = color,
                                normalizedRadius = BrushSizePreset.MEDIUM.normalizedRadius,
                                isEraser = false,
                                targetRegionId = region.id
                            )
                        )
                    }
                }
            }

            val completedBrushIds = mask.computeBrushCoveredRegionIds(doc.strokes)
            assertEquals(
                "Expected all regions brush-completed in ${illustration.id}, missing ${illustration.fillableRegions.map { it.id }.toSet() - completedBrushIds}",
                illustration.fillableRegions.size,
                doc.filledRegionCount(illustration, completedBrushIds)
            )
            assertTrue("Expected ${illustration.id} completed with MEDIUM brush", doc.isCompleted(illustration, completedBrushIds))

            // Erase last region -> completion reverses; Undo -> restores; Redo -> reverses
            val target = illustration.fillableRegions.last()
            doc = ColoringEngine.applyStroke(
                doc,
                BrushStroke(
                    id = nextId++,
                    points = listOf(
                        NormalizedPoint((target.samplePoint.first - 0.28f).coerceIn(0f, 1f), target.samplePoint.second),
                        NormalizedPoint((target.samplePoint.first + 0.28f).coerceIn(0f, 1f), target.samplePoint.second)
                    ),
                    colorArgb = 0,
                    normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                    isEraser = true
                )
            )
            assertFalse(
                "Expected erasing ${target.id} in ${illustration.id} to drop completion",
                doc.isCompleted(illustration, mask.computeBrushCoveredRegionIds(doc.strokes))
            )

            doc = ColoringEngine.undo(doc)
            assertTrue(
                "Expected undo erase in ${illustration.id} to restore completion",
                doc.isCompleted(illustration, mask.computeBrushCoveredRegionIds(doc.strokes))
            )

            doc = ColoringEngine.redo(doc)
            assertFalse(
                "Expected redo erase in ${illustration.id} to drop completion again",
                doc.isCompleted(illustration, mask.computeBrushCoveredRegionIds(doc.strokes))
            )
        }
    }

    @Test
    fun bucketEraser_erasesBucketFilledRegionsAndUpdatesProgressUndoRedoAndRefill() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration, size = RegionMask.DEFAULT_MASK_SIZE)
        val gold = 0xFFFFCA3A.toInt()
        val blue = 0xFF38BDF8.toInt()
        var doc = ColoringDocumentState(illustration.id)

        // 1. Bucket-fill all 14 regions -> 14/14 completed
        illustration.fillableRegions.forEach { region ->
            doc = ColoringEngine.applyBucketFill(doc, region.id, gold)
        }
        val fullCovered = mask.computeCoveredRegionIds(
            doc.regionColors,
            doc.strokes,
            doc.effectivePaintOperations()
        )
        assertEquals(14, fullCovered.size)

        // 2. Erase across bucket-filled ear_left -> drops coverage below threshold and reverts completion
        val eraseLeftEar = BrushStroke(
            id = 1L,
            points = listOf(
                NormalizedPoint(0.24f, 0.14f),
                NormalizedPoint(0.32f, 0.14f),
                NormalizedPoint(0.28f, 0.11f),
                NormalizedPoint(0.28f, 0.17f)
            ),
            colorArgb = 0,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = true
        )
        doc = ColoringEngine.applyStroke(doc, eraseLeftEar)
        val afterErase = mask.computeCoveredRegionIds(
            doc.regionColors,
            doc.strokes,
            doc.effectivePaintOperations()
        )
        assertFalse("Expected ear_left to become incomplete after erasing bucket fill", "ear_left" in afterErase)
        assertEquals(13, afterErase.size)

        // 3. Undo eraser -> restores full 14/14 bucket coverage; Redo -> reapplies erasure to 13/14
        doc = ColoringEngine.undo(doc)
        assertEquals(
            14,
            mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations()).size
        )
        doc = ColoringEngine.redo(doc)
        assertEquals(
            13,
            mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations()).size
        )

        // 4. Re-fill erased ear_left with the SAME gold color -> must not no-op and restores 14/14
        doc = ColoringEngine.applyBucketFill(doc, "ear_left", gold)
        assertEquals(
            14,
            mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations()).size
        )

        // Undo re-fill returns to 13/14 erased state cleanly
        doc = ColoringEngine.undo(doc)
        assertEquals(
            13,
            mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations()).size
        )

        // Mixed brush paint over erased ear_left also restores 14/14 without leaking into mane
        val brushLeftEar = BrushStroke(
            id = 2L,
            points = listOf(
                NormalizedPoint(0.25f, 0.14f),
                NormalizedPoint(0.31f, 0.14f),
                NormalizedPoint(0.28f, 0.16f)
            ),
            colorArgb = blue,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = false,
            targetRegionId = "ear_left"
        )
        doc = ColoringEngine.applyStroke(doc, brushLeftEar)
        assertEquals(
            14,
            mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations()).size
        )
    }

    @Test
    fun coloringEngine_clearCanvasUndoAndMixedBucketBrushTimelinePreserveExactState() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration, size = RegionMask.DEFAULT_MASK_SIZE)
        val gold = 0xFFFFCA3A.toInt()
        val blue = 0xFF38BDF8.toInt()
        var doc = ColoringDocumentState(illustration.id)

        // Bucket-fill face -> erase across face -> paint brush stroke on face
        doc = ColoringEngine.applyBucketFill(doc, "face", gold)
        doc = ColoringEngine.applyStroke(
            doc,
            BrushStroke(
                id = 10L,
                points = listOf(NormalizedPoint(0.32f, 0.28f), NormalizedPoint(0.68f, 0.35f)),
                colorArgb = 0,
                normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                isEraser = true
            )
        )
        assertEquals(2, doc.effectivePaintOperations().size)
        assertTrue(doc.hasModifierAfterLastFill("face"))

        // Brush mane + partial bucket fill on muzzle, then ClearCanvas -> 0 coverage; Undo Clear -> exact timeline restored
        doc = ColoringEngine.applyStroke(
            doc,
            BrushStroke(
                id = 11L,
                points = listOf(
                    NormalizedPoint(0.50f, 0.145f),
                    NormalizedPoint(0.34f, 0.18f),
                    NormalizedPoint(0.26f, 0.35f),
                    NormalizedPoint(0.33f, 0.53f),
                    NormalizedPoint(0.50f, 0.59f),
                    NormalizedPoint(0.67f, 0.53f),
                    NormalizedPoint(0.74f, 0.35f),
                    NormalizedPoint(0.66f, 0.18f),
                    NormalizedPoint(0.50f, 0.145f)
                ),
                colorArgb = blue,
                normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                isEraser = false,
                targetRegionId = "mane"
            )
        )
        doc = ColoringEngine.applyBucketFill(doc, "muzzle", gold)
        val beforeClear = mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())
        assertTrue("muzzle" in beforeClear)
        assertTrue("mane" in beforeClear)

        doc = ColoringEngine.clearCanvas(doc)
        assertTrue(doc.effectivePaintOperations().isEmpty())
        assertEquals(0, mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations()).size)

        doc = ColoringEngine.undo(doc)
        val afterUndoClear = mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())
        assertEquals(beforeClear, afterUndoClear)
        assertEquals(4, doc.effectivePaintOperations().size)
    }

    @Test
    fun galleryPreviews_allEighteenResolveUniqueCatalogIllustrationsWithCompletePreviewColors() {
        val allPages = WorldCategory.entries.flatMap { WorldsRepository.pagesForWorld(it) }
        assertEquals(18, allPages.size)
        assertEquals(18, com.example.data.PageMotif.entries.size)

        val matchedCatalogIds = mutableSetOf<String>()
        allPages.forEach { page ->
            val byId = IllustrationCatalog.findEntryById(page.id)
            val byMotif = IllustrationCatalog.findEntryByMotif(page.motif)
            assertNotNull("Expected catalog entry by id for ${page.id}", byId)
            assertNotNull("Expected catalog entry by motif for ${page.id}", byMotif)
            assertEquals("Motif preview must match exact studio illustration for ${page.id}", byId, byMotif)
            assertTrue("Duplicate catalog mapping for ${page.id}", matchedCatalogIds.add(byMotif!!.id))

            // Every fillable region in the playable illustration has an explicit preview fill color
            byMotif.illustration.fillableRegions.forEach { region ->
                assertTrue(
                    "Missing previewColors key '${region.id}' for ${byMotif.id}",
                    byMotif.previewColors.containsKey(region.id)
                )
            }
        }
        assertEquals(IllustrationCatalog.entries.map { it.id }.toSet(), matchedCatalogIds)

        // Confirm the four previously overridden cards now resolve directly to their studio illustrations
        assertEquals(
            BabyLionIllustration.illustration,
            IllustrationCatalog.findEntryByMotif(com.example.data.PageMotif.LION_CUB)?.illustration
        )
        assertEquals(
            com.example.coloring.HappyTriceratopsIllustration.illustration,
            IllustrationCatalog.findEntryByMotif(com.example.data.PageMotif.TRICERATOPS)?.illustration
        )
        assertEquals(
            com.example.coloring.BubblyWhaleIllustration.illustration,
            IllustrationCatalog.findEntryByMotif(com.example.data.PageMotif.SMILING_WHALE)?.illustration
        )
        assertEquals(
            com.example.coloring.StarlightUnicornIllustration.illustration,
            IllustrationCatalog.findEntryByMotif(com.example.data.PageMotif.UNICORN)?.illustration
        )
    }

    @Test
    fun completionCelebration_allEighteenIllustrationIdsResolveExactCatalogArtworkAndFallbackSafely() {
        val allPages = WorldCategory.entries.flatMap { WorldsRepository.pagesForWorld(it) }
        assertEquals(18, allPages.size)

        val resolvedIllustrations = mutableSetOf<String>()
        allPages.forEach { page ->
            val resolved = IllustrationCatalog.resolveCelebrationEntry(page.id)
            assertEquals("Resolved ID mismatch for ${page.id}", page.id, resolved.id)
            assertEquals("Display name mismatch for ${page.id}", page.title, resolved.displayName)
            assertEquals("World mismatch for ${page.id}", page.world, resolved.world)
            assertEquals("Illustration object mismatch for ${page.id}", page.id, resolved.illustration.id)
            assertTrue("Expected distinct illustration per page for ${page.id}", resolvedIllustrations.add(resolved.illustration.id))

            resolved.illustration.fillableRegions.forEach { region ->
                assertTrue(
                    "Celebration preview color missing for ${page.id}:${region.id}",
                    resolved.previewColors.containsKey(region.id)
                )
            }
        }
        assertEquals(18, resolvedIllustrations.size)

        // Spot-check characters and scenic pages resolve to their own artwork rather than Leo mascot
        val pandaCelebration = IllustrationCatalog.resolveCelebrationEntry("animals_panda")
        assertEquals(BabyPandaIllustration.illustration, pandaCelebration.illustration)

        val elephantCelebration = IllustrationCatalog.resolveCelebrationEntry("animals_elephant")
        assertEquals(BabyElephantIllustration.illustration, elephantCelebration.illustration)

        val dinoCelebration = IllustrationCatalog.resolveCelebrationEntry("dino_baby")
        assertEquals(BabyDinosaurIllustration.illustration, dinoCelebration.illustration)

        val castleCelebration = IllustrationCatalog.resolveCelebrationEntry("fantasy_castle")
        assertEquals(com.example.coloring.RainbowCastleIllustration.illustration, castleCelebration.illustration)

        val mushroomCelebration = IllustrationCatalog.resolveCelebrationEntry("fantasy_mushroom")
        assertEquals(com.example.coloring.FairyToadstoolIllustration.illustration, mushroomCelebration.illustration)

        // Completed document's illustrationId — not another gallery page — determines the resolved celebration artwork
        val simulatedSelectedGalleryPageId = "dino_trike"
        val completedDoc = ColoringDocumentState("fantasy_castle")
        val celebrationForCompletedDoc = IllustrationCatalog.resolveCelebrationEntry(completedDoc.illustrationId)
        assertEquals("fantasy_castle", celebrationForCompletedDoc.id)
        assertTrue(celebrationForCompletedDoc.id != simulatedSelectedGalleryPageId)

        // Missing or invalid illustration IDs fall back gracefully without throwing
        assertNull(IllustrationCatalog.findEntryById(null))
        assertNull(IllustrationCatalog.findEntryById(""))
        assertNull(IllustrationCatalog.findEntryById("nonexistent_illustration_id"))
        assertEquals(BabyLionIllustration.ILLUSTRATION_ID, IllustrationCatalog.resolveCelebrationEntry(null).id)
        assertEquals(BabyLionIllustration.ILLUSTRATION_ID, IllustrationCatalog.resolveCelebrationEntry("").id)
        assertEquals(BabyLionIllustration.ILLUSTRATION_ID, IllustrationCatalog.resolveCelebrationEntry("   ").id)
        assertEquals(BabyLionIllustration.ILLUSTRATION_ID, IllustrationCatalog.resolveCelebrationEntry("nonexistent_illustration_id").id)
    }

    @Test
    fun babyLionDefaultStarsStartAtZero_andExistingSavedProgressPreservesEarnedStars() {
        val allPages = WorldCategory.entries.flatMap { WorldsRepository.pagesForWorld(it) }
        assertEquals(18, allPages.size)

        // Every page including animals_leo starts at 0 stars for a new player
        allPages.forEach { page ->
            assertEquals("Expected default starsEarned == 0 for ${page.id}", 0, page.starsEarned)
            assertEquals(0, WorldsRepository.computeEarnedStars(page, null))
        }

        val leoPage = allPages.first { it.id == BabyLionIllustration.ILLUSTRATION_ID }
        // Existing saved work preserves its earned stars cleanly (1, 2, or 3)
        assertEquals(
            0,
            WorldsRepository.computeEarnedStars(
                leoPage,
                com.example.data.ArtworkProgressSummary(
                    illustrationId = leoPage.id,
                    filledCount = 0,
                    strokeCount = 0,
                    isCompleted = false,
                    lastEditedTimestamp = 100L
                )
            )
        )
        assertEquals(
            1,
            WorldsRepository.computeEarnedStars(
                leoPage,
                com.example.data.ArtworkProgressSummary(
                    illustrationId = leoPage.id,
                    filledCount = 0,
                    strokeCount = 2,
                    isCompleted = false,
                    lastEditedTimestamp = 200L
                )
            )
        )
        assertEquals(
            2,
            WorldsRepository.computeEarnedStars(
                leoPage,
                com.example.data.ArtworkProgressSummary(
                    illustrationId = leoPage.id,
                    filledCount = 7,
                    strokeCount = 1,
                    isCompleted = false,
                    lastEditedTimestamp = 300L
                )
            )
        )
        assertEquals(
            3,
            WorldsRepository.computeEarnedStars(
                leoPage,
                com.example.data.ArtworkProgressSummary(
                    illustrationId = leoPage.id,
                    filledCount = 14,
                    strokeCount = 3,
                    isCompleted = true,
                    lastEditedTimestamp = 400L
                )
            )
        )
    }

    @Test
    fun activePaintingCharacterReactions_animateCharactersSmoothlyWithoutScenicMotionOrClippingInterference() {
        // Catalog metadata marks only scenic pages (castle, mushroom) without characters
        assertFalse(IllustrationCatalog.hasCharacter("fantasy_castle"))
        assertFalse(IllustrationCatalog.hasCharacter("fantasy_mushroom"))
        val characterIds = IllustrationCatalog.allIds.filter {
            it != "fantasy_castle" && it != "fantasy_mushroom"
        }
        assertEquals(16, characterIds.size)
        characterIds.forEach { id ->
            assertTrue("Expected $id to have hasCharacter = true", IllustrationCatalog.hasCharacter(id))
        }

        // Scenic pages never receive character breathing, curiosity tilt, or bounce transforms
        val scenicTransform = com.example.ui.components.computeStudioCharacterLayerTransform(
            hasCharacter = false,
            breath = 0.8f,
            paintingEngage = 1f,
            paintingWiggle = 0.7f,
            happy = 0.9f,
            isCelebrating = true,
            celebrationProgress = 0.4f
        )
        assertEquals(com.example.ui.components.StudioCharacterLayerTransform.Identity, scenicTransform)

        // Character pages keep smooth continuous breathing and gentle curiosity tilt during active painting
        val characterWhilePaintingNeutralWiggle = com.example.ui.components.computeStudioCharacterLayerTransform(
            hasCharacter = true,
            breath = 1f,
            paintingEngage = 1f,
            paintingWiggle = 0f,
            happy = 0f,
            isCelebrating = false,
            celebrationProgress = 0f
        )
        assertTrue(characterWhilePaintingNeutralWiggle.scaleY > 1f)
        assertTrue(characterWhilePaintingNeutralWiggle.translationYDp < 0f)

        val characterTiltedRight = com.example.ui.components.computeStudioCharacterLayerTransform(
            hasCharacter = true,
            breath = 0.5f,
            paintingEngage = 1f,
            paintingWiggle = 1f,
            happy = 0f,
            isCelebrating = false,
            celebrationProgress = 0f
        )
        val characterTiltedLeft = com.example.ui.components.computeStudioCharacterLayerTransform(
            hasCharacter = true,
            breath = 0.5f,
            paintingEngage = 1f,
            paintingWiggle = -1f,
            happy = 0f,
            isCelebrating = false,
            celebrationProgress = 0f
        )
        assertTrue(characterTiltedRight.rotationZ > 0f && characterTiltedRight.rotationZ <= 1.2f)
        assertTrue(characterTiltedLeft.rotationZ < 0f && characterTiltedLeft.rotationZ >= -1.2f)

        // Active painting motion does not alter brush boundary clipping or progress tracking
        val mask = RegionMask.buildSync(BabyLionIllustration.illustration, size = RegionMask.DEFAULT_MASK_SIZE)
        var doc = ColoringDocumentState(BabyLionIllustration.ILLUSTRATION_ID)
        val stroke = BrushStroke(
            id = 1L,
            points = listOf(
                NormalizedPoint(0.240f, 0.115f),
                NormalizedPoint(0.335f, 0.115f)
            ),
            colorArgb = 0xFFFFCA3A.toInt(),
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = false,
            targetRegionId = "ear_left"
        )
        val swipeOutStroke = BrushStroke(
            id = 2L,
            points = listOf(
                NormalizedPoint(0.240f, 0.160f),
                NormalizedPoint(0.335f, 0.160f),
                NormalizedPoint(0.100f, 0.040f) // fast swipe outside left ear boundary
            ),
            colorArgb = 0xFFFFCA3A.toInt(),
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = false,
            targetRegionId = "ear_left"
        )
        doc = ColoringEngine.applyStroke(doc, stroke)
        doc = ColoringEngine.applyStroke(doc, swipeOutStroke)
        val covered = mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())
        assertEquals(setOf("ear_left"), covered)
    }

    @Test
    fun studioUndoRedoClearAndEraser_preserveNoOpGuardsAndExactTimeline() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration, size = RegionMask.DEFAULT_MASK_SIZE)
        val gold = 0xFFFFCA3A.toInt()
        val mint = 0xFF34D399.toInt()

        // Empty canvas: undo, redo, and clear are strict reference-preserving no-ops
        val emptyDoc = ColoringDocumentState(illustration.id)
        assertTrue(ColoringEngine.undo(emptyDoc) === emptyDoc)
        assertTrue(ColoringEngine.redo(emptyDoc) === emptyDoc)
        assertTrue(ColoringEngine.clearCanvas(emptyDoc) === emptyDoc)

        // Bucket fill -> eraser stroke -> clear -> undo clear -> undo eraser -> redo eraser -> redo clear
        var doc = ColoringEngine.applyBucketFill(emptyDoc, "ear_left", gold)
        doc = ColoringEngine.applyBucketFill(doc, "ear_right", mint)
        assertEquals(
            setOf("ear_left", "ear_right"),
            mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())
        )

        val eraserStroke = BrushStroke(
            id = 1L,
            points = listOf(
                NormalizedPoint(0.24f, 0.14f),
                NormalizedPoint(0.32f, 0.14f),
                NormalizedPoint(0.28f, 0.11f),
                NormalizedPoint(0.28f, 0.17f)
            ),
            colorArgb = 0,
            normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
            isEraser = true
        )
        doc = ColoringEngine.applyStroke(doc, eraserStroke)
        assertEquals(
            setOf("ear_right"),
            mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())
        )

        val clearedDoc = ColoringEngine.clearCanvas(doc)
        assertTrue(clearedDoc !== doc)
        assertTrue(clearedDoc.effectivePaintOperations().isEmpty())
        assertTrue(ColoringEngine.clearCanvas(clearedDoc) === clearedDoc)

        val restoredAfterUndoClear = ColoringEngine.undo(clearedDoc)
        assertEquals(
            setOf("ear_right"),
            mask.computeCoveredRegionIds(
                restoredAfterUndoClear.regionColors,
                restoredAfterUndoClear.strokes,
                restoredAfterUndoClear.effectivePaintOperations()
            )
        )

        val restoredAfterUndoEraser = ColoringEngine.undo(restoredAfterUndoClear)
        assertEquals(
            setOf("ear_left", "ear_right"),
            mask.computeCoveredRegionIds(
                restoredAfterUndoEraser.regionColors,
                restoredAfterUndoEraser.strokes,
                restoredAfterUndoEraser.effectivePaintOperations()
            )
        )

        val reappliedEraser = ColoringEngine.redo(restoredAfterUndoEraser)
        assertEquals(
            setOf("ear_right"),
            mask.computeCoveredRegionIds(
                reappliedEraser.regionColors,
                reappliedEraser.strokes,
                reappliedEraser.effectivePaintOperations()
            )
        )

        val reclearedDoc = ColoringEngine.redo(reappliedEraser)
        assertTrue(reclearedDoc.effectivePaintOperations().isEmpty())
    }
}
