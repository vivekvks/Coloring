package com.example

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import com.example.coloring.BabyDinosaurIllustration
import com.example.coloring.BabyElephantIllustration
import com.example.coloring.BabyLionIllustration
import com.example.coloring.BabyPandaIllustration
import com.example.coloring.BrushSizePreset
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringDocumentState
import com.example.coloring.ColoringEngine
import com.example.coloring.ColoringTool
import com.example.coloring.IllustrationCatalog
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import com.example.coloring.RegionMask
import com.example.data.ArtworkStorageRepository
import com.example.data.SavedArtwork
import com.example.viewmodel.ColoringStudioViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @org.junit.Before
    fun resetPersistedArtworksBeforeTest() {
        cleanUpPersistedArtworks()
    }

    @org.junit.After
    fun tearDownPersistedArtworks() {
        cleanUpPersistedArtworks()
    }

    private fun cleanUpPersistedArtworks() {
        seenApplications.add(ApplicationProvider.getApplicationContext<Application>())
        runCatching { seenApplications.add(composeRule.activity.application) }
        val snapshot = seenApplications.toList()
        runBlocking {
            snapshot.forEach { ctx ->
                val repo = ArtworkStorageRepository(ctx)
                IllustrationCatalog.allIds.forEach { repo.deleteArtwork(it) }
            }
        }
    }

    companion object {
        // AndroidViewModelFactory caches the first Application instance across Robolectric tests
        // in the same JVM, so clean artwork files across every seen Application directory.
        private val seenApplications = LinkedHashSet<Application>()
    }

    @Test
    fun homeScreen_displaysAllRequiredElements() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("leo_mascot").assertIsDisplayed()
        composeRule.onNodeWithTag("play_button").assertIsDisplayed()
        composeRule.onNodeWithTag("category_animals").assertIsDisplayed()
        composeRule.onNodeWithTag("category_dinosaurs").assertIsDisplayed()
        composeRule.onNodeWithTag("category_ocean").assertIsDisplayed()
        composeRule.onNodeWithTag("category_fantasy").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("music_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("sound_toggle_button").assertIsDisplayed()
    }

    @Test
    fun playButton_opensWorldSelection_supportsScrollingAndBackNavigation() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("play_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("world_select_title").assertIsDisplayed()
        composeRule.onNodeWithTag("world_list")
            .performScrollToNode(hasTestTag("world_card_fantasy"))
        composeRule.onNodeWithTag("world_card_fantasy").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gallery_title").assertTextEquals("Fantasy")

        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("world_select_title").assertIsDisplayed()

        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("play_button").assertIsDisplayed()
    }

    @Test
    fun allFourCategories_openRespectiveGalleries_andSupportScrollingAndBack() {
        val categories = listOf(
            "category_animals" to "Animals",
            "category_dinosaurs" to "Dinosaurs",
            "category_ocean" to "Ocean",
            "category_fantasy" to "Fantasy"
        )

        categories.forEach { (tag, expectedTitle) ->
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(tag).performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("gallery_title").assertTextEquals(expectedTitle)
            composeRule.onNodeWithTag("back_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("play_button").assertIsDisplayed()
        }
    }

    @Test
    fun galleryGrid_scrollsAndOpensPlayablePage_andChipSwitchesWorld() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_animals").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gallery_grid")
            .performScrollToNode(hasTestTag("gallery_page_animals_fox"))
        composeRule.onNodeWithTag("gallery_page_animals_fox").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator")).fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("coloring_studio_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("0 / 16")
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gallery_chip_ocean").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_title").assertTextEquals("Ocean")
    }

    @Test
    fun settingsScreen_scrollsTogglesAndResets_andBackReturnsHome() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_title").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_haptics_switch")
            .performScrollTo()
            .assertIsOn()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_haptics_switch").assertIsOff()

        composeRule.onNodeWithTag("settings_reset_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_haptics_switch").assertIsOn()

        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("play_button").assertIsDisplayed()
    }

    @Test
    fun musicAndSoundToggles_workAndSyncAcrossHomeAndSettings() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("music_toggle_button").performClick()
        composeRule.onNodeWithTag("sound_toggle_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("music_toggle_button")
            .assertContentDescriptionEquals("Music is off, tap to turn on")
        composeRule.onNodeWithTag("sound_toggle_button")
            .assertContentDescriptionEquals("Sound effects are off, tap to turn on")

        composeRule.onNodeWithTag("settings_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_music_switch").assertIsOff()
        composeRule.onNodeWithTag("settings_sound_switch").assertIsOff()
        composeRule.onNodeWithTag("settings_test_sound_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("settings_music_switch").performClick()
        composeRule.onNodeWithTag("settings_sound_switch").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_music_switch").assertIsOn()
        composeRule.onNodeWithTag("settings_sound_switch").assertIsOn()
        composeRule.onNodeWithTag("settings_test_sound_button").assertIsEnabled()

        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("music_toggle_button")
            .assertContentDescriptionEquals("Music is on, tap to mute")
        composeRule.onNodeWithTag("sound_toggle_button")
            .assertContentDescriptionEquals("Sound effects are on, tap to mute")
    }

    @Test
    fun leoMascotTap_updatesGreetingText() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hi! I'm Leo! Let's color!").assertIsDisplayed()
        composeRule.onNodeWithTag("leo_mascot").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pick a magical world!").assertIsDisplayed()
    }

    @Test
    fun babyLionGalleryCard_opensColoringStudio_supportsBucketBrushEraserUndoRedoZoomSaveAndRestore() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_animals").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gallery_page_animals_leo").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator"))
                .fetchSemanticsNodes()
                .isEmpty()
        }
        composeRule.waitForIdle()

        // Studio screen & core controls visible
        composeRule.onNodeWithTag("coloring_studio_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("coloring_canvas_board").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("0 / 14")
        composeRule.onNodeWithTag("undo_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("redo_button").assertIsNotEnabled()

        // Bucket fill Leo's forehead (face region at x=0.50f, y=0.27f)
        composeRule.onNodeWithTag("color_swatch_1").performClick()
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            click(Offset(visibleSize.width * 0.50f, visibleSize.height * 0.27f))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("1 / 14")
        composeRule.onNodeWithTag("undo_button").assertIsEnabled()

        // Undo & Redo Bucket Fill
        composeRule.onNodeWithTag("undo_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("0 / 14")
        composeRule.onNodeWithTag("redo_button").assertIsEnabled()

        composeRule.onNodeWithTag("redo_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("1 / 14")

        // Switch to Brush tool, pick Large brush, draw a stroke
        composeRule.onNodeWithTag("tool_brush").performClick()
        composeRule.onNodeWithTag("brush_size_large").performClick()
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            swipe(
                start = Offset(visibleSize.width * 0.45f, visibleSize.height * 0.65f),
                end = Offset(visibleSize.width * 0.55f, visibleSize.height * 0.72f),
                durationMillis = 80L
            )
        }
        composeRule.waitForIdle()

        // Switch to Eraser tool & erase across stroke
        composeRule.onNodeWithTag("tool_eraser").performClick()
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            swipe(
                start = Offset(visibleSize.width * 0.45f, visibleSize.height * 0.65f),
                end = Offset(visibleSize.width * 0.55f, visibleSize.height * 0.72f),
                durationMillis = 80L
            )
        }
        composeRule.waitForIdle()

        // Zoom In, Verify 150%, Reset Zoom to 100%
        composeRule.onNodeWithTag("zoom_in_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("zoom_reset_button").assertTextContains("150%")

        composeRule.onNodeWithTag("zoom_reset_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("zoom_reset_button").assertTextContains("100%")

        // Save Artwork & Back to Gallery
        composeRule.onNodeWithTag("save_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("save_toast"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithTag("save_toast").assertIsDisplayed()

        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gallery_title").assertTextEquals("Animals")
        val app = ApplicationProvider.getApplicationContext<Application>()
        val savedOnDisk = kotlinx.coroutines.runBlocking {
            ArtworkStorageRepository(app).loadProgressSummary(BabyLionIllustration.ILLUSTRATION_ID)
        }
        assertNotNull(savedOnDisk)
        assertTrue(savedOnDisk!!.hasWork)

        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("gallery_badge_animals_leo"), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithTag("gallery_badge_animals_leo", useUnmergedTree = true)
            .assertIsDisplayed()

        // Re-open Leo and confirm saved progress restored cleanly
        composeRule.onNodeWithTag("gallery_page_animals_leo").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator"))
                .fetchSemanticsNodes()
                .isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("1 / 14")
    }

    @Test
    fun coloringStudioViewModel_persistsRestoresAndTriggersCompletionCelebration() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)

        val preSaved = SavedArtwork(
            illustrationId = BabyLionIllustration.ILLUSTRATION_ID,
            regionColors = mapOf("mane" to Color(0xFFFF7A2F).toArgb()),
            strokes = listOf(
                BrushStroke(
                    id = 5L,
                    points = listOf(NormalizedPoint(0.5f, 0.5f), NormalizedPoint(0.6f, 0.55f)),
                    colorArgb = Color(0xFF38BDF8).toArgb(),
                    normalizedRadius = 0.026f,
                    isEraser = false
                )
            ),
            filledRegionIds = setOf("mane"),
            isCompleted = false,
            lastEditedTimestamp = 123456L
        )
        assertTrue(repo.saveArtwork(preSaved))

        val loaded = repo.loadArtwork(BabyLionIllustration.ILLUSTRATION_ID)
        assertNotNull(loaded)
        assertEquals(1, loaded!!.strokes.size)
        assertEquals(Color(0xFFFF7A2F).toArgb(), loaded.regionColors["mane"])
        assertFalse(loaded.isCompleted)

        // Exercise Studio ViewModel restore + completion trigger
        val vm = ColoringStudioViewModel(app, BabyLionIllustration.ILLUSTRATION_ID)
        var waitAttempts = 0
        while (vm.uiState.value.isLoading && waitAttempts < 100) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
            waitAttempts++
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(vm.uiState.value.isMaskReady)
        assertEquals(1, vm.uiState.value.filledRegionCount)

        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFFFCA3A))

        // Fill remaining 13 regions via their sample points
        BabyLionIllustration.illustration.fillableRegions
            .filter { it.id != "mane" }
            .forEach { region ->
                assertFalse(vm.uiState.value.showCompletionDialog)
                val filled = vm.onBucketTap(region.samplePoint.first, region.samplePoint.second)
                assertTrue("Expected tap to fill ${region.id}", filled)
            }

        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)
        assertTrue(vm.uiState.value.showCompletionDialog)

        // Pump main looper briefly for auto-persist on completion and verify summary on disk
        repeat(10) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(20)
        }
        val completedSummary = repo.loadProgressSummary(BabyLionIllustration.ILLUSTRATION_ID)
        assertNotNull(completedSummary)
        assertTrue(completedSummary!!.isCompleted)
        assertEquals(14, completedSummary.filledCount)
    }

    @Test
    fun artworkStorageJson_roundTripsRegionsStrokesAndMetadata() {
        val original = SavedArtwork(
            illustrationId = BabyLionIllustration.ILLUSTRATION_ID,
            regionColors = mapOf("mane" to 0xFFFF7A2F.toInt(), "face" to 0xFFFFCA3A.toInt()),
            strokes = listOf(
                BrushStroke(
                    id = 7L,
                    points = listOf(NormalizedPoint(0.12f, 0.34f), NormalizedPoint(0.56f, 0.78f)),
                    colorArgb = 0xFF38BDF8.toInt(),
                    normalizedRadius = 0.026f,
                    isEraser = false,
                    targetRegionId = "ear_left"
                )
            ),
            filledRegionIds = setOf("mane", "face"),
            isCompleted = false,
            lastEditedTimestamp = 1770000123456L
        )

        val json = ArtworkStorageRepository.toJson(original)
        val restored = ArtworkStorageRepository.fromJson(json)

        assertEquals(original.illustrationId, restored.illustrationId)
        assertEquals(original.regionColors, restored.regionColors)
        assertEquals(original.filledRegionIds, restored.filledRegionIds)
        assertEquals(original.isCompleted, restored.isCompleted)
        assertEquals(original.lastEditedTimestamp, restored.lastEditedTimestamp)
        assertEquals(1, restored.strokes.size)
        assertEquals(original.strokes[0].id, restored.strokes[0].id)
        assertEquals(original.strokes[0].colorArgb, restored.strokes[0].colorArgb)
        assertEquals("ear_left", restored.strokes[0].targetRegionId)
        assertEquals(2, restored.strokes[0].points.size)
        assertEquals(0.56f, restored.strokes[0].points[1].x, 0.0001f)
    }

    @Test
    fun artworkStorageJson_handlesNaNAndMalformedEntriesWithoutCorruption() {
        val tricky = SavedArtwork(
            illustrationId = BabyLionIllustration.ILLUSTRATION_ID,
            regionColors = mapOf("mane" to 0xFFFF7A2F.toInt()),
            strokes = listOf(
                BrushStroke(
                    id = 1L,
                    points = listOf(
                        NormalizedPoint(Float.NaN, 0.5f),
                        NormalizedPoint(0.4f, 0.6f)
                    ),
                    colorArgb = 0xFF38BDF8.toInt(),
                    normalizedRadius = Float.POSITIVE_INFINITY,
                    isEraser = false
                )
            ),
            filledRegionIds = setOf("mane"),
            isCompleted = false,
            lastEditedTimestamp = 999L
        )
        val serialized = ArtworkStorageRepository.toJson(tricky).toString()
        val restored = ArtworkStorageRepository.fromJson(org.json.JSONObject(serialized))
        assertEquals(1, restored.strokes.size)
        assertEquals(1, restored.strokes[0].points.size)
        assertEquals(0.4f, restored.strokes[0].points[0].x, 0.0001f)
        assertTrue(restored.strokes[0].normalizedRadius.isFinite())

        val partialCorruptJson = org.json.JSONObject(
            """
            {
              "illustrationId": "animals_leo",
              "regionColors": { "mane": -34001, "bad_entry": "not_an_int" },
              "strokes": [
                { "id": 10, "color": -16777216, "radius": 0.02, "points": [{"x": 0.2, "y": 0.3}] },
                { "id": 11, "points": [] }
              ],
              "isCompleted": false,
              "lastEditedTimestamp": 555
            }
            """.trimIndent()
        )
        val recovered = ArtworkStorageRepository.fromJson(partialCorruptJson)
        assertEquals(1, recovered.regionColors.size)
        assertEquals(-34001, recovered.regionColors["mane"])
        assertEquals(1, recovered.strokes.size)
        assertEquals(10L, recovered.strokes[0].id)
    }

    @Test
    fun coloringStudio_zoomedTapTargetsAccurateRegionAndBrushUndoRedoAutoSavesOnBack() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        kotlinx.coroutines.runBlocking {
            ArtworkStorageRepository(app).deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_animals").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_page_animals_leo").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator"))
                .fetchSemanticsNodes()
                .isEmpty()
        }
        composeRule.waitForIdle()

        // Zoom to 150%: normalized face forehead (0.50, 0.27) moves to screen Y = 0.5 + (0.27 - 0.5) * 1.5 = 0.155
        // (At 100%, screen Y=0.155 is mane, whereas at 150% it must resolve strictly to face.)
        composeRule.onNodeWithTag("zoom_in_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("zoom_reset_button").assertTextContains("150%")

        composeRule.onNodeWithTag("color_swatch_1").performClick()
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            click(Offset(visibleSize.width * 0.50f, visibleSize.height * 0.155f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("1 / 14")

        // Draw two brush strokes, undo one, redo it, and exit via Back without tapping Save
        composeRule.onNodeWithTag("tool_brush").performClick()
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            swipe(
                start = Offset(visibleSize.width * 0.40f, visibleSize.height * 0.50f),
                end = Offset(visibleSize.width * 0.60f, visibleSize.height * 0.55f),
                durationMillis = 60L
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("undo_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("redo_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("gallery_title"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_title").assertTextEquals("Animals")

        // Wait briefly for NonCancellable IO save triggered by Back to finish and verify exact disk state
        var saved: SavedArtwork? = null
        var tries = 0
        while ((saved == null || saved.strokes.isEmpty()) && tries < 40) {
            kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.delay(25)
                saved = ArtworkStorageRepository(app).loadArtwork(BabyLionIllustration.ILLUSTRATION_ID)
            }
            tries++
        }
        assertNotNull(saved)
        val nonNullSaved = saved!!
        assertTrue("Expected zoomed tap at (0.50, 0.155) at 150% zoom to fill face", nonNullSaved.regionColors.containsKey("face"))
        assertFalse("Expected zoomed tap NOT to hit mane", nonNullSaved.regionColors.containsKey("mane"))
        assertEquals(1, nonNullSaved.strokes.size)
    }

    @Test
    fun coloringStudioViewModel_brushOnlyAndMixedCompletionHandlesEraseUndoRedoAndSaveRestore() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)

        val vm = ColoringStudioViewModel(app, BabyLionIllustration.ILLUSTRATION_ID)
        var attempts = 0
        while (vm.uiState.value.isLoading && attempts < 100) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
            attempts++
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(vm.uiState.value.isMaskReady)

        // 1. Small partial brush stroke inside mane must NOT mark mane complete
        vm.selectTool(ColoringTool.BRUSH)
        vm.selectBrushSize(com.example.coloring.BrushSizePreset.SMALL)
        vm.selectColor(Color(0xFFFF7A2F))
        vm.onStrokeStart(0.50f, 0.145f)
        vm.onStrokeMove(0.52f, 0.145f)
        vm.onStrokeEnd()
        assertEquals(0, vm.uiState.value.filledRegionCount)
        assertFalse(vm.uiState.value.isCompleted)

        // 2. Color each of the 14 regions thoroughly with LARGE brush horizontal sweeps -> completes illustration!
        vm.selectBrushSize(com.example.coloring.BrushSizePreset.LARGE)
        val leoRef = BabyLionIllustration.illustration
        val leoMask = com.example.coloring.RegionMask.buildSync(leoRef)
        leoRef.fillableRegions.forEach { region ->
            var minX = 512; var maxX = 0; var minY = 512; var maxY = 0
            for (py in 0 until 512 step 4) {
                for (px in 0 until 512 step 4) {
                    if (leoMask.lookupRegionId(px / 512f, py / 512f) == region.id) {
                        if (px < minX) minX = px; if (px > maxX) maxX = px
                        if (py < minY) minY = py; if (py > maxY) maxY = py
                    }
                }
            }
            val startX = region.samplePoint.first
            val startY = region.samplePoint.second
            var y = (minY / 512f)
            val yEnd = (maxY / 512f)
            while (y <= yEnd + 0.04f) {
                val cy = y.coerceIn(0.02f, 0.98f)
                vm.onStrokeStart(startX, startY)
                vm.onStrokeMove((minX / 512f).coerceIn(0.02f, 0.98f), cy)
                vm.onStrokeMove((maxX / 512f).coerceIn(0.02f, 0.98f), cy)
                vm.onStrokeEnd()
                y += 0.045f
            }
        }
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)
        assertTrue(vm.uiState.value.showCompletionDialog)

        // 3. Dismiss celebration, erase across face -> drops below 14 and becomes incomplete
        vm.dismissCompletionDialog()
        vm.selectTool(ColoringTool.ERASER)
        vm.selectBrushSize(com.example.coloring.BrushSizePreset.LARGE)
        vm.onStrokeStart(0.32f, 0.28f)
        vm.onStrokeMove(0.68f, 0.28f)
        vm.onStrokeEnd()
        vm.onStrokeStart(0.32f, 0.35f)
        vm.onStrokeMove(0.68f, 0.35f)
        vm.onStrokeEnd()
        assertFalse(vm.uiState.value.isCompleted)
        assertTrue(vm.uiState.value.filledRegionCount < 14)

        // 4. Undo eraser strokes -> returns to 14/14 completed
        vm.undo()
        vm.undo()
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)

        // 5. Redo eraser strokes -> drops incomplete again; finish remaining via Bucket (mixed)
        vm.redo()
        vm.redo()
        assertFalse(vm.uiState.value.isCompleted)

        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFFFCA3A))
        BabyLionIllustration.illustration.fillableRegions.forEach { region ->
            vm.onBucketTap(region.samplePoint.first, region.samplePoint.second)
        }
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)

        // Undo back to brush-only 14/14 state, save, and reopen in a fresh ViewModel
        while (vm.uiState.value.document.regionColors.isNotEmpty()) {
            vm.undo()
        }
        vm.undo()
        vm.undo()
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)
        assertTrue(vm.uiState.value.document.regionColors.isEmpty())

        vm.saveArtwork(explicitFeedback = true)
        repeat(15) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
        }

        val summary = repo.loadProgressSummary(BabyLionIllustration.ILLUSTRATION_ID)
        assertNotNull(summary)
        assertTrue("Expected brush-only saved summary to be marked completed", summary!!.isCompleted)
        assertEquals(14, summary.filledCount)

        // Reopen in fresh ViewModel and confirm completion state is restored from strokes
        val reopenedVm = ColoringStudioViewModel(app, BabyLionIllustration.ILLUSTRATION_ID)
        var loadWait = 0
        while (reopenedVm.uiState.value.isLoading && loadWait < 100) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
            loadWait++
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(14, reopenedVm.uiState.value.filledRegionCount)
        assertTrue(reopenedVm.uiState.value.isCompleted)
    }

    @Test
    fun coloringStudioUi_brushPaintingUpdatesProgressPillAndErasingRevertsIt() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        kotlinx.coroutines.runBlocking {
            ArtworkStorageRepository(app).deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_animals").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_page_animals_leo").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator"))
                .fetchSemanticsNodes()
                .isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("0 / 14")

        // Select Brush + Large size and thoroughly brush over Left Ear (center ~ 0.295, 0.148, r=0.072)
        composeRule.onNodeWithTag("tool_brush").performClick()
        composeRule.onNodeWithTag("brush_size_large").performClick()
        listOf(0.11f, 0.15f, 0.18f).forEach { yf ->
            composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
                swipe(
                    start = Offset(visibleSize.width * 0.23f, visibleSize.height * yf),
                    end = Offset(visibleSize.width * 0.35f, visibleSize.height * yf),
                    durationMillis = 80L
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("1 / 14")

        // Erase Left Ear -> drops back to 0 / 14
        composeRule.onNodeWithTag("tool_eraser").performClick()
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            swipe(
                start = Offset(visibleSize.width * 0.22f, visibleSize.height * 0.15f),
                end = Offset(visibleSize.width * 0.36f, visibleSize.height * 0.15f),
                durationMillis = 50L
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("0 / 14")

        // Undo eraser -> restores 1 / 14
        composeRule.onNodeWithTag("undo_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("1 / 14")
    }

    @Test
    fun coloringStudioViewModel_brushBoundaryLockPreventsBackgroundAndCrossRegionLeakage() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)

        val vm = ColoringStudioViewModel(app, BabyLionIllustration.ILLUSTRATION_ID)
        var attempts = 0
        while (vm.uiState.value.isLoading && attempts < 100) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
            attempts++
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(vm.uiState.value.isMaskReady)

        vm.selectTool(ColoringTool.BRUSH)
        vm.selectBrushSize(com.example.coloring.BrushSizePreset.LARGE)
        vm.selectColor(Color(0xFFFFCA3A))

        // 1. Touching white background outside left ear and dragging near/across ear must NOT paint
        vm.onStrokeStart(0.12f, 0.08f)
        vm.onStrokeMove(0.285f, 0.138f)
        vm.onStrokeMove(0.50f, 0.145f)
        vm.onStrokeEnd()
        assertTrue("Background drag must not commit any brush stroke", vm.uiState.value.document.strokes.isEmpty())
        assertEquals(0, vm.uiState.value.filledRegionCount)

        // 2. Starting inside ear_left and swiping rapidly into background and into mane/face
        // locks strictly to ear_left and never marks mane or face filled
        vm.onStrokeStart(0.285f, 0.138f)
        assertEquals("ear_left", vm.activeStrokeState.value.targetRegionId)
        vm.onStrokeMove(0.240f, 0.120f)
        vm.onStrokeMove(0.100f, 0.040f)
        vm.onStrokeMove(0.500f, 0.145f)
        vm.onStrokeMove(0.500f, 0.270f)
        vm.onStrokeEnd()

        assertEquals(1, vm.uiState.value.document.strokes.size)
        assertEquals("ear_left", vm.uiState.value.document.strokes[0].targetRegionId)
        assertTrue(vm.uiState.value.filledRegionCount <= 1)

        // 3. Undo & Redo preserve targetRegionId binding
        vm.undo()
        assertTrue(vm.uiState.value.document.strokes.isEmpty())
        vm.redo()
        assertEquals(1, vm.uiState.value.document.strokes.size)
        assertEquals("ear_left", vm.uiState.value.document.strokes[0].targetRegionId)

        // 4. Save & Reopen preserve targetRegionId binding
        vm.saveArtwork(explicitFeedback = true)
        repeat(15) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
        }
        val reloadedVm = ColoringStudioViewModel(app, BabyLionIllustration.ILLUSTRATION_ID)
        var reloadWait = 0
        while (reloadedVm.uiState.value.isLoading && reloadWait < 100) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
            reloadWait++
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(1, reloadedVm.uiState.value.document.strokes.size)
        assertEquals("ear_left", reloadedVm.uiState.value.document.strokes[0].targetRegionId)
    }

    @Test
    fun newIllustrations_maintainIndependentProgressSaveRestoreAndBrushOrBucketCompletion() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        IllustrationCatalog.allIds.forEach { repo.deleteArtwork(it) }

        suspend fun awaitReady(vm: ColoringStudioViewModel) {
            var wait = 0
            while (vm.uiState.value.isLoading && wait < 120) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                kotlinx.coroutines.delay(25)
                wait++
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            assertTrue(vm.uiState.value.isMaskReady)
        }

        // 1. Partially color Baby Panda (2 bucket fills + 1 clipped brush stroke) and save
        val pandaVm = ColoringStudioViewModel(app, BabyPandaIllustration.ILLUSTRATION_ID)
        awaitReady(pandaVm)
        pandaVm.selectTool(ColoringTool.BUCKET)
        pandaVm.selectColor(Color(0xFF34D399))
        assertTrue(pandaVm.onBucketTap(0.245f, 0.145f)) // ear_left
        assertTrue(pandaVm.onBucketTap(0.755f, 0.145f)) // ear_right
        pandaVm.selectTool(ColoringTool.BRUSH)
        pandaVm.selectBrushSize(BrushSizePreset.LARGE)
        pandaVm.onStrokeStart(0.50f, 0.393f) // nose
        pandaVm.onStrokeMove(0.51f, 0.393f)
        pandaVm.onStrokeEnd()
        assertEquals("nose", pandaVm.uiState.value.document.strokes.last().targetRegionId)
        assertEquals(3, pandaVm.uiState.value.filledRegionCount)
        assertFalse(pandaVm.uiState.value.isCompleted)
        pandaVm.saveArtwork(explicitFeedback = true)
        repeat(15) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
        }

        // 2. Complete Baby Elephant entirely via Bucket -> must NOT alter Baby Panda or Baby Dinosaur
        val elephantVm = ColoringStudioViewModel(app, BabyElephantIllustration.ILLUSTRATION_ID)
        awaitReady(elephantVm)
        assertEquals(0, elephantVm.uiState.value.filledRegionCount)
        elephantVm.selectTool(ColoringTool.BUCKET)
        elephantVm.selectColor(Color(0xFF38BDF8))
        BabyElephantIllustration.illustration.fillableRegions.forEach { region ->
            assertTrue("Bucket tap failed for elephant:${region.id}", elephantVm.onBucketTap(region.samplePoint.first, region.samplePoint.second))
        }
        assertEquals(13, elephantVm.uiState.value.filledRegionCount)
        assertTrue(elephantVm.uiState.value.isCompleted)
        assertTrue(elephantVm.uiState.value.showCompletionDialog)
        repeat(15) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
        }

        // 3. Color Baby Dinosaur entirely using brush strokes -> achieves brush-based completion!
        val dinoVm = ColoringStudioViewModel(app, BabyDinosaurIllustration.ILLUSTRATION_ID)
        awaitReady(dinoVm)
        assertEquals(0, dinoVm.uiState.value.filledRegionCount)
        dinoVm.selectTool(ColoringTool.BRUSH)
        dinoVm.selectBrushSize(BrushSizePreset.LARGE)
        dinoVm.selectColor(Color(0xFFFFCA3A))
        val dinoMask = com.example.coloring.RegionMask.buildSync(BabyDinosaurIllustration.illustration)
        BabyDinosaurIllustration.illustration.fillableRegions.forEach { region ->
            var minX = 512; var maxX = 0; var minY = 512; var maxY = 0
            for (py in 0 until 512 step 4) {
                for (px in 0 until 512 step 4) {
                    if (dinoMask.lookupRegionId(px / 512f, py / 512f) == region.id) {
                        if (px < minX) minX = px; if (px > maxX) maxX = px
                        if (py < minY) minY = py; if (py > maxY) maxY = py
                    }
                }
            }
            var y = minY / 512f
            val yEnd = maxY / 512f
            while (y <= yEnd + 0.04f) {
                val cy = y.coerceIn(0.02f, 0.98f)
                dinoVm.onStrokeStart(region.samplePoint.first, region.samplePoint.second)
                dinoVm.onStrokeMove((minX / 512f).coerceIn(0.02f, 0.98f), cy)
                dinoVm.onStrokeMove((maxX / 512f).coerceIn(0.02f, 0.98f), cy)
                dinoVm.onStrokeEnd()
                y += 0.055f
            }
        }
        assertEquals(14, dinoVm.uiState.value.filledRegionCount)
        assertTrue("Expected Baby Dinosaur completed via brush", dinoVm.uiState.value.isCompleted)
        repeat(15) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
        }

        // 4. Verify independent restore & summaries across all illustrations
        val pandaSummary = repo.loadProgressSummary(BabyPandaIllustration.ILLUSTRATION_ID)
        val elephantSummary = repo.loadProgressSummary(BabyElephantIllustration.ILLUSTRATION_ID)
        val dinoSummary = repo.loadProgressSummary(BabyDinosaurIllustration.ILLUSTRATION_ID)
        val leoSummary = repo.loadProgressSummary(BabyLionIllustration.ILLUSTRATION_ID)

        assertNotNull(pandaSummary)
        assertEquals(3, pandaSummary!!.filledCount)
        assertFalse(pandaSummary.isCompleted)

        assertNotNull(elephantSummary)
        assertEquals(13, elephantSummary!!.filledCount)
        assertTrue(elephantSummary.isCompleted)

        assertNotNull(dinoSummary)
        assertEquals(14, dinoSummary!!.filledCount)
        assertTrue(dinoSummary.isCompleted)

        assertTrue(leoSummary == null)

        // Reopen Baby Panda and confirm exact colors/strokes restored
        val reopenedPandaVm = ColoringStudioViewModel(app, BabyPandaIllustration.ILLUSTRATION_ID)
        awaitReady(reopenedPandaVm)
        assertEquals(3, reopenedPandaVm.uiState.value.filledRegionCount)
        assertEquals(2, reopenedPandaVm.uiState.value.document.regionColors.size)
        assertEquals(1, reopenedPandaVm.uiState.value.document.strokes.size)
    }

    @Test
    fun galleries_launchAllNewIllustrationsAndShowIndependentCompletionBadges() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        runBlocking {
            IllustrationCatalog.allIds.forEach { ArtworkStorageRepository(app).deleteArtwork(it) }
        }

        composeRule.waitForIdle()
        // Open Animals Gallery -> Verify Baby Panda & Baby Elephant cards + region progress
        composeRule.onNodeWithTag("category_animals").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gallery_page_animals_panda").assertIsDisplayed()
        composeRule.onNodeWithTag("gallery_progress_animals_panda", useUnmergedTree = true).assertTextContains("0/14")
        composeRule.onNodeWithTag("gallery_grid")
            .performScrollToNode(hasTestTag("gallery_page_animals_elephant"))
        composeRule.onNodeWithTag("gallery_page_animals_elephant").assertIsDisplayed()
        composeRule.onNodeWithTag("gallery_progress_animals_elephant", useUnmergedTree = true).assertTextContains("0/13")

        // Scroll back to Baby Panda Studio, fill nose via Bucket, Save, and return to Animals Gallery
        composeRule.onNodeWithTag("gallery_grid")
            .performScrollToNode(hasTestTag("gallery_page_animals_panda"))
        composeRule.onNodeWithTag("gallery_page_animals_panda").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator")).fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("0 / 14")
        composeRule.onNodeWithTag("color_swatch_1").performClick()
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            click(Offset(visibleSize.width * 0.50f, visibleSize.height * 0.393f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("1 / 14")

        composeRule.onNodeWithTag("save_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("save_toast")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()

        // Baby Panda shows badge and 1/14; Baby Elephant remains untouched 0/13
        composeRule.onNodeWithTag("gallery_grid")
            .performScrollToNode(hasTestTag("gallery_page_animals_panda"))
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("gallery_badge_animals_panda"), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("gallery_progress_animals_panda", useUnmergedTree = true).assertTextContains("1/14")
        composeRule.onNodeWithTag("gallery_grid")
            .performScrollToNode(hasTestTag("gallery_page_animals_elephant"))
        composeRule.onNodeWithTag("gallery_progress_animals_elephant", useUnmergedTree = true).assertTextContains("0/13")

        // Switch to Dinosaurs Gallery, open Baby Dinosaur, verify studio launches with 0 / 14
        composeRule.onNodeWithTag("gallery_chip_dinosaurs").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_grid")
            .performScrollToNode(hasTestTag("gallery_page_dino_baby"))
        composeRule.onNodeWithTag("gallery_page_dino_baby").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator")).fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("0 / 14")
    }

    @Test
    fun studioAnimations_emitRegionReactionAndCompletionBurstWithoutBreakingColoring() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        ArtworkStorageRepository(app).deleteArtwork(BabyElephantIllustration.ILLUSTRATION_ID)

        val vm = ColoringStudioViewModel(app, BabyElephantIllustration.ILLUSTRATION_ID)
        var wait = 0
        while (vm.uiState.value.isLoading && wait < 120) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
            wait++
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(vm.uiState.value.isMaskReady)
        assertTrue(vm.uiState.value.lastRegionReaction == null)
        assertEquals(0L, vm.uiState.value.completionBurstId)

        // 1. Background tap must NOT trigger a happy reaction
        vm.selectTool(ColoringTool.BUCKET)
        assertFalse(vm.onBucketTap(0.02f, 0.02f))
        assertTrue(vm.uiState.value.lastRegionReaction == null)

        // 2. Bucket fill emits RegionReactionEvent anchored at that region
        vm.selectColor(Color(0xFF38BDF8))
        assertTrue(vm.onBucketTap(0.405f, 0.300f)) // eye_left
        val firstReaction = vm.uiState.value.lastRegionReaction
        assertNotNull(firstReaction)
        assertEquals("eye_left", firstReaction!!.regionId)
        assertEquals(0L, vm.uiState.value.completionBurstId)

        // 3. Partial tiny brush dab on body does NOT emit a new completion reaction
        vm.selectTool(ColoringTool.BRUSH)
        vm.selectBrushSize(BrushSizePreset.SMALL)
        vm.onStrokeStart(0.430f, 0.650f)
        vm.onStrokeEnd()
        assertEquals(firstReaction.eventId, vm.uiState.value.lastRegionReaction?.eventId)

        // 4. Thorough brush fill of small eye_right triggers happy reaction with new eventId
        vm.selectBrushSize(BrushSizePreset.LARGE)
        vm.onStrokeStart(0.595f, 0.300f)
        vm.onStrokeMove(0.605f, 0.300f)
        vm.onStrokeEnd()
        val secondReaction = vm.uiState.value.lastRegionReaction
        assertNotNull(secondReaction)
        assertEquals("eye_right", secondReaction!!.regionId)
        assertTrue(secondReaction.eventId > firstReaction.eventId)
        assertEquals(0L, vm.uiState.value.completionBurstId)

        // 5. Completing all remaining regions triggers completionBurstId > 0 and completion dialog
        vm.selectTool(ColoringTool.BUCKET)
        BabyElephantIllustration.illustration.fillableRegions
            .filter { it.id != "eye_left" && it.id != "eye_right" }
            .forEach { region ->
                assertTrue(vm.onBucketTap(region.samplePoint.first, region.samplePoint.second))
            }
        assertTrue(vm.uiState.value.isCompleted)
        assertTrue(vm.uiState.value.showCompletionDialog)
        assertTrue(vm.uiState.value.completionBurstId >= 1L)
    }

    @Test
    fun audioSettings_toggleIndependentlyAndPersistAcrossViewModelRecreation() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val firstVm = com.example.viewmodel.ColorJoyViewModel(app)
        firstVm.resetSettings()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()

        assertTrue(firstVm.uiState.value.settings.isMusicEnabled)
        assertTrue(firstVm.uiState.value.settings.isSoundEnabled)
        assertTrue(firstVm.audioState.value.musicEnabled)
        assertTrue(firstVm.audioState.value.soundEnabled)

        // Mute SFX only -> Music stays active independently
        firstVm.toggleSound()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertFalse(firstVm.uiState.value.settings.isSoundEnabled)
        assertTrue(firstVm.uiState.value.settings.isMusicEnabled)
        assertFalse(firstVm.audioState.value.soundEnabled)
        assertTrue(firstVm.audioState.value.musicEnabled)

        // Adjust music volume and verify persistence in recreated ViewModel
        firstVm.setMusicVolume(0.42f)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val restoredVm = com.example.viewmodel.ColorJoyViewModel(app)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertFalse(restoredVm.uiState.value.settings.isSoundEnabled)
        assertTrue(restoredVm.uiState.value.settings.isMusicEnabled)
        assertEquals(0.42f, restoredVm.uiState.value.settings.musicVolume, 0.01f)
        assertFalse(restoredVm.audioState.value.soundEnabled)
        assertTrue(restoredVm.audioState.value.musicEnabled)

        // Restore Sound & mute Music -> SFX stays enabled independently
        restoredVm.toggleSound()
        restoredVm.toggleMusic()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(restoredVm.audioState.value.soundEnabled)
        assertFalse(restoredVm.audioState.value.musicEnabled)

        restoredVm.resetSettings()
    }

    @Test
    fun navigationAndStudioActions_updateMusicMoodsAndFireSoundCallbacksSafely() {
        composeRule.waitForIdle()
        // Home -> World Selection -> Gallery -> Coloring Studio -> Back Home
        composeRule.onNodeWithTag("play_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("world_select_title").assertIsDisplayed()

        composeRule.onNodeWithTag("world_card_animals").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_page_animals_leo").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator"))
                .fetchSemanticsNodes()
                .isEmpty()
        }
        composeRule.waitForIdle()

        // Color selection pop + rapid brush swipes + undo/redo work smoothly with audio enabled
        composeRule.onNodeWithTag("color_swatch_2").performClick()
        composeRule.onNodeWithTag("tool_brush").performClick()
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            swipe(
                start = Offset(visibleSize.width * 0.45f, visibleSize.height * 0.25f),
                end = Offset(visibleSize.width * 0.55f, visibleSize.height * 0.30f),
                durationMillis = 40L
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("undo_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("redo_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_title").assertTextEquals("Animals")
    }

    @Test
    fun coloringStudioViewModel_levelCompletionTriggersStrictlyOnceAcrossBrushBucketEraseUndoRedo() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(BabyPandaIllustration.ILLUSTRATION_ID)

        suspend fun awaitReady(vm: ColoringStudioViewModel) {
            var wait = 0
            while (vm.uiState.value.isLoading && wait < 120) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                kotlinx.coroutines.delay(25)
                wait++
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            assertTrue(vm.uiState.value.isMaskReady)
        }

        // 1. Complete Baby Panda entirely with Brush (using MEDIUM brush on eyes around pupils & LARGE sweeps elsewhere)
        val vm = ColoringStudioViewModel(app, BabyPandaIllustration.ILLUSTRATION_ID)
        awaitReady(vm)

        var completedSoundCount = 0
        var regionSoundCount = 0

        vm.selectTool(ColoringTool.BRUSH)
        vm.selectColor(Color(0xFF38BDF8))
        vm.selectBrushSize(BrushSizePreset.MEDIUM)

        // Brush left and right eyes around pupils using MEDIUM brush
        listOf(
            listOf(0.382f to 0.295f, 0.400f to 0.276f, 0.418f to 0.295f, 0.400f to 0.314f),
            listOf(0.582f to 0.295f, 0.600f to 0.276f, 0.618f to 0.295f, 0.600f to 0.314f)
        ).forEach { pts ->
            vm.onStrokeStart(pts.first().first, pts.first().second)
            pts.drop(1).forEach { (px, py) -> vm.onStrokeMove(px, py) }
            vm.onStrokeEnd(
                onRegionCompletedSound = { regionSoundCount++ },
                onCompletedSound = { completedSoundCount++ }
            )
        }
        assertEquals(2, vm.uiState.value.filledRegionCount)
        assertEquals(2, regionSoundCount)
        assertEquals(0, completedSoundCount)

        // Brush remaining 12 regions thoroughly with LARGE brush
        vm.selectBrushSize(BrushSizePreset.LARGE)
        val pandaMask = com.example.coloring.RegionMask.buildSync(BabyPandaIllustration.illustration)
        BabyPandaIllustration.illustration.fillableRegions
            .filter { it.id != "eye_left" && it.id != "eye_right" && it.id != "nose" }
            .forEach { region ->
                var minX = 512; var maxX = 0; var minY = 512; var maxY = 0
                for (py in 0 until 512 step 4) {
                    for (px in 0 until 512 step 4) {
                        if (pandaMask.lookupRegionId(px / 512f, py / 512f) == region.id) {
                            if (px < minX) minX = px; if (px > maxX) maxX = px
                            if (py < minY) minY = py; if (py > maxY) maxY = py
                        }
                    }
                }
                var y = minY / 512f
                val yEnd = maxY / 512f
                while (y <= yEnd + 0.04f) {
                    val cy = y.coerceIn(0.02f, 0.98f)
                    vm.onStrokeStart(region.samplePoint.first, region.samplePoint.second)
                    vm.onStrokeMove((minX / 512f).coerceIn(0.02f, 0.98f), cy)
                    vm.onStrokeMove((maxX / 512f).coerceIn(0.02f, 0.98f), cy)
                    vm.onStrokeEnd(
                        onRegionCompletedSound = { regionSoundCount++ },
                        onCompletedSound = { completedSoundCount++ }
                    )
                    y += 0.055f
                }
            }
        // Final single brush stroke on nose -> triggers completion exactly once
        vm.onStrokeStart(0.500f, 0.393f)
        vm.onStrokeMove(0.475f, 0.393f)
        vm.onStrokeMove(0.525f, 0.393f)
        vm.onStrokeEnd(
            onRegionCompletedSound = { regionSoundCount++ },
            onCompletedSound = { completedSoundCount++ }
        )
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)
        assertTrue(vm.uiState.value.showCompletionDialog)
        assertEquals(1, completedSoundCount)
        assertEquals(1L, vm.uiState.value.completionBurstId)

        // 2. Dismiss dialog; additional brush stroke or bucket fill must NOT re-trigger completion
        vm.dismissCompletionDialog()
        vm.onStrokeStart(0.500f, 0.670f)
        vm.onStrokeMove(0.520f, 0.670f)
        vm.onStrokeEnd(
            onRegionCompletedSound = { regionSoundCount++ },
            onCompletedSound = { completedSoundCount++ }
        )
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFFFCA3A))
        vm.onBucketTap(
            nx = 0.500f,
            ny = 0.670f,
            onCompletedSound = { completedSoundCount++ }
        )
        assertFalse(vm.uiState.value.showCompletionDialog)
        assertEquals(1, completedSoundCount)
        assertEquals(1L, vm.uiState.value.completionBurstId)

        // 3. Undo + Redo must update completion count/status accurately without re-triggering celebration
        vm.undo() // undo bucket
        vm.undo() // undo extra belly stroke
        vm.undo() // undo nose stroke -> 13/14
        assertEquals(13, vm.uiState.value.filledRegionCount)
        assertFalse(vm.uiState.value.isCompleted)

        vm.redo() // redo nose stroke -> 14/14
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)
        assertFalse(vm.uiState.value.showCompletionDialog)
        assertEquals(1, completedSoundCount)
        assertEquals(1L, vm.uiState.value.completionBurstId)

        // 4. Erase nose -> drops to 13/14, then re-paint nose via brush -> restores 14/14 without duplicate celebration
        vm.selectTool(ColoringTool.ERASER)
        vm.onStrokeStart(0.460f, 0.393f)
        vm.onStrokeMove(0.540f, 0.393f)
        vm.onStrokeEnd(onCompletedSound = { completedSoundCount++ })
        assertEquals(13, vm.uiState.value.filledRegionCount)
        assertFalse(vm.uiState.value.isCompleted)

        vm.selectTool(ColoringTool.BRUSH)
        vm.onStrokeStart(0.475f, 0.393f)
        vm.onStrokeMove(0.525f, 0.393f)
        vm.onStrokeEnd(onCompletedSound = { completedSoundCount++ })
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)
        assertFalse(vm.uiState.value.showCompletionDialog)
        assertEquals(1, completedSoundCount)
        assertEquals(1L, vm.uiState.value.completionBurstId)

        // 5. Clear canvas resets completion state and allows a new mixed brush+bucket playthrough to celebrate once
        vm.clearCanvas()
        assertEquals(0, vm.uiState.value.filledRegionCount)
        assertFalse(vm.uiState.value.isCompleted)
        assertFalse(vm.uiState.value.hasCelebratedCompletion)

        // Mix: Brush 2 regions thoroughly, Bucket remaining 12 regions -> completes and triggers once more (total 2 across full reset)
        vm.selectTool(ColoringTool.BRUSH)
        listOf("ear_left", "ear_right").forEach { earId ->
            val ear = BabyPandaIllustration.illustration.fillableRegions.first { it.id == earId }
            var minX = 512; var maxX = 0; var minY = 512; var maxY = 0
            for (py in 0 until 512 step 4) {
                for (px in 0 until 512 step 4) {
                    if (pandaMask.lookupRegionId(px / 512f, py / 512f) == earId) {
                        if (px < minX) minX = px; if (px > maxX) maxX = px
                        if (py < minY) minY = py; if (py > maxY) maxY = py
                    }
                }
            }
            var y = minY / 512f
            val yEnd = maxY / 512f
            while (y <= yEnd + 0.04f) {
                val cy = y.coerceIn(0.02f, 0.98f)
                vm.onStrokeStart(ear.samplePoint.first, ear.samplePoint.second)
                vm.onStrokeMove((minX / 512f).coerceIn(0.02f, 0.98f), cy)
                vm.onStrokeMove((maxX / 512f).coerceIn(0.02f, 0.98f), cy)
                vm.onStrokeEnd(onCompletedSound = { completedSoundCount++ })
                y += 0.055f
            }
        }
        assertEquals(2, vm.uiState.value.filledRegionCount)

        vm.selectTool(ColoringTool.BUCKET)
        BabyPandaIllustration.illustration.fillableRegions
            .filter { it.id != "ear_left" && it.id != "ear_right" }
            .forEach { region ->
                vm.onBucketTap(
                    nx = region.samplePoint.first,
                    ny = region.samplePoint.second,
                    onCompletedSound = { completedSoundCount++ }
                )
            }
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)
        assertTrue(vm.uiState.value.showCompletionDialog)
        assertEquals(2, completedSoundCount)
        assertEquals(2L, vm.uiState.value.completionBurstId)

        // Drain async completion persistence before removing test artifact
        repeat(15) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
        }
        repo.deleteArtwork(BabyPandaIllustration.ILLUSTRATION_ID)
        Unit
    }

    @Test
    fun allWorlds_remainingPagesLaunchStudioAndCompleteIndependently() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        IllustrationCatalog.allIds.forEach { repo.deleteArtwork(it) }

        // Launch Ocean -> Bubbly Baby Whale & Fantasy -> Rainbow Cloud Castle via UI
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_ocean").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_page_ocean_whale").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator")).fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("0 / 10")
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gallery_chip_fantasy").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_page_fantasy_castle").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator")).fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("0 / 12")
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()

        // Verify ViewModel completion across representative new pages from all 4 worlds
        listOf("animals_koala", "dino_trike", "ocean_octopus", "fantasy_dragon").forEach { id ->
            val illustration = IllustrationCatalog.findById(id)!!
            val vm = ColoringStudioViewModel(app, id)
            var wait = 0
            while (vm.uiState.value.isLoading && wait < 120) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                kotlinx.coroutines.delay(25)
                wait++
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            assertTrue("Mask failed to build for $id", vm.uiState.value.isMaskReady)

            vm.selectTool(ColoringTool.BUCKET)
            vm.selectColor(Color(0xFF38BDF8))
            illustration.fillableRegions.forEach { region ->
                assertTrue("Bucket tap failed for $id:${region.id}", vm.onBucketTap(region.samplePoint.first, region.samplePoint.second))
            }
            assertTrue("Expected $id completed", vm.uiState.value.isCompleted)
            assertEquals(illustration.fillableRegions.size, vm.uiState.value.filledRegionCount)
            repeat(10) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                kotlinx.coroutines.delay(20)
            }
            repo.deleteArtwork(id)
        }
    }

    @Test
    fun eraser_removesBothBucketAndBrushContentWithUndoRedoAndSaveRestore() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)

        suspend fun awaitReady(vm: ColoringStudioViewModel) {
            var wait = 0
            while (vm.uiState.value.isLoading && wait < 120) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                kotlinx.coroutines.delay(25)
                wait++
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            assertTrue(vm.uiState.value.isMaskReady)
        }

        val vm = ColoringStudioViewModel(app, BabyLionIllustration.ILLUSTRATION_ID)
        awaitReady(vm)

        // 1. Complete Baby Lion using Paint Bucket on 13 regions and Brush on ear_left
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFFFCA3A))
        BabyLionIllustration.illustration.fillableRegions
            .filter { it.id != "ear_left" }
            .forEach { region ->
                assertTrue(vm.onBucketTap(region.samplePoint.first, region.samplePoint.second))
            }
        assertEquals(13, vm.uiState.value.filledRegionCount)

        vm.selectTool(ColoringTool.BRUSH)
        vm.selectBrushSize(BrushSizePreset.LARGE)
        vm.onStrokeStart(0.240f, 0.115f)
        vm.onStrokeMove(0.335f, 0.115f)
        vm.onStrokeEnd()
        vm.onStrokeStart(0.240f, 0.160f)
        vm.onStrokeMove(0.335f, 0.160f)
        vm.onStrokeEnd()
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)
        vm.dismissCompletionDialog()

        // 2. Erase both brush-painted ear_left and bucket-filled face -> drops progress to 12/14
        vm.selectTool(ColoringTool.ERASER)
        vm.selectBrushSize(BrushSizePreset.LARGE)
        vm.onStrokeStart(0.24f, 0.14f)
        vm.onStrokeMove(0.32f, 0.14f)
        vm.onStrokeEnd()
        assertEquals(13, vm.uiState.value.filledRegionCount)
        assertFalse(vm.uiState.value.isCompleted)

        vm.onStrokeStart(0.32f, 0.28f)
        vm.onStrokeMove(0.68f, 0.28f)
        vm.onStrokeEnd()
        vm.onStrokeStart(0.32f, 0.35f)
        vm.onStrokeMove(0.68f, 0.35f)
        vm.onStrokeEnd()
        assertTrue(vm.uiState.value.filledRegionCount <= 12)
        assertFalse("face" in vm.uiState.value.coloredRegionIds)

        // 3. Undo eraser strokes -> restores erased bucket and brush content back to 14/14
        vm.undo()
        vm.undo()
        assertTrue("face" in vm.uiState.value.coloredRegionIds)
        vm.undo()
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)

        // 4. Redo eraser strokes -> drops back to <= 12/14 and save/restore preserves erased state
        vm.redo()
        vm.redo()
        vm.redo()
        val erasedCount = vm.uiState.value.filledRegionCount
        assertTrue(erasedCount <= 12)
        assertFalse(vm.uiState.value.isCompleted)

        vm.saveArtwork(explicitFeedback = true)
        repeat(15) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
        }

        val reopenedVm = ColoringStudioViewModel(app, BabyLionIllustration.ILLUSTRATION_ID)
        awaitReady(reopenedVm)
        assertEquals(erasedCount, reopenedVm.uiState.value.filledRegionCount)
        assertFalse(reopenedVm.uiState.value.isCompleted)
        assertFalse("face" in reopenedVm.uiState.value.coloredRegionIds)

        // 5. Re-fill erased face with Paint Bucket -> restores face completion
        reopenedVm.selectTool(ColoringTool.BUCKET)
        reopenedVm.selectColor(Color(0xFFFFCA3A))
        assertTrue(reopenedVm.onBucketTap(0.50f, 0.27f))
        assertTrue("face" in reopenedVm.uiState.value.coloredRegionIds)

        repo.deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)
        Unit
    }

    @Test
    fun savedArtworkJson_preservesChronologicalPaintOperationsForEraserAndSameColorRefill() {
        val gold = 0xFFFFCA3A.toInt()
        val blue = 0xFF38BDF8.toInt()
        var doc = ColoringDocumentState(BabyLionIllustration.ILLUSTRATION_ID)
        doc = ColoringEngine.applyBucketFill(doc, "face", gold)
        doc = ColoringEngine.applyStroke(
            doc,
            BrushStroke(
                id = 10L,
                points = listOf(NormalizedPoint(0.35f, 0.28f), NormalizedPoint(0.65f, 0.35f)),
                colorArgb = 0,
                normalizedRadius = BrushSizePreset.LARGE.normalizedRadius,
                isEraser = true
            )
        )
        doc = ColoringEngine.applyStroke(
            doc,
            BrushStroke(
                id = 11L,
                points = listOf(NormalizedPoint(0.42f, 0.27f), NormalizedPoint(0.58f, 0.27f)),
                colorArgb = blue,
                normalizedRadius = BrushSizePreset.MEDIUM.normalizedRadius,
                isEraser = false,
                targetRegionId = "face"
            )
        )

        val mask = RegionMask.buildSync(BabyLionIllustration.illustration, size = RegionMask.DEFAULT_MASK_SIZE)
        val expectedCovered = mask.computeCoveredRegionIds(doc.regionColors, doc.strokes, doc.effectivePaintOperations())
        val saved = SavedArtwork(
            illustrationId = doc.illustrationId,
            regionColors = doc.regionColors,
            strokes = doc.strokes,
            filledRegionIds = expectedCovered,
            isCompleted = false,
            lastEditedTimestamp = 12345L,
            paintOperations = doc.effectivePaintOperations()
        )

        val json = ArtworkStorageRepository.toJson(saved)
        val restored = ArtworkStorageRepository.fromJson(org.json.JSONObject(json.toString()))

        assertEquals(3, restored.paintOperations.size)
        assertTrue(restored.paintOperations[0] is PaintOperation.Fill)
        assertTrue(restored.paintOperations[1] is PaintOperation.Stroke)
        assertTrue((restored.paintOperations[1] as PaintOperation.Stroke).stroke.isEraser)
        assertTrue(restored.paintOperations[2] is PaintOperation.Stroke)
        assertEquals("face", (restored.paintOperations[2] as PaintOperation.Stroke).stroke.targetRegionId)

        val restoredCovered = mask.computeCoveredRegionIds(
            restored.regionColors,
            restored.strokes,
            restored.paintOperations
        )
        assertEquals(expectedCovered, restoredCovered)
    }

    @Test
    fun completionCelebrationDialog_displaysCompletedIllustrationArtworkIndependentOfGalleryPage() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)

        // Verify ViewModel completion state & completion-once guard across character & scenic non-Leo pages
        listOf("animals_panda", "fantasy_castle", "fantasy_mushroom").forEach { id ->
            repo.deleteArtwork(id)
            val entry = IllustrationCatalog.findEntryById(id)!!
            val vm = ColoringStudioViewModel(app, id)
            var wait = 0
            while (vm.uiState.value.isLoading && wait < 120) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                kotlinx.coroutines.delay(25)
                wait++
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            assertTrue(vm.uiState.value.isMaskReady)

            var celebrations = 0
            vm.selectTool(ColoringTool.BUCKET)
            vm.selectColor(Color(0xFFFFCA3A))
            entry.illustration.fillableRegions.forEach { region ->
                vm.onBucketTap(
                    nx = region.samplePoint.first,
                    ny = region.samplePoint.second,
                    onCompletedSound = { celebrations++ }
                )
            }
            assertEquals(id, vm.uiState.value.illustration.id)
            assertEquals(entry.displayName, vm.uiState.value.illustration.title)
            assertTrue(vm.uiState.value.showCompletionDialog)
            assertEquals(1, celebrations)

            vm.dismissCompletionDialog()
            val firstRegion = entry.illustration.fillableRegions.first()
            vm.selectColor(Color(0xFF38BDF8))
            vm.onBucketTap(
                nx = firstRegion.samplePoint.first,
                ny = firstRegion.samplePoint.second,
                onCompletedSound = { celebrations++ }
            )
            assertFalse(vm.uiState.value.showCompletionDialog)
            assertEquals(1, celebrations)
            repo.deleteArtwork(id)
        }

        // Verify UI dialog artwork matches the completed page (Rainbow Castle), not another gallery page
        val castleId = "fantasy_castle"
        val castleEntry = IllustrationCatalog.findEntryById(castleId)!!
        repo.saveArtwork(
            SavedArtwork(
                illustrationId = castleId,
                regionColors = castleEntry.illustration.fillableRegions.dropLast(1).associate {
                    it.id to 0xFFFFCA3A.toInt()
                },
                strokes = emptyList(),
                filledRegionIds = castleEntry.illustration.fillableRegions.dropLast(1).map { it.id }.toSet(),
                isCompleted = false,
                lastEditedTimestamp = 5000L
            )
        )

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_animals").performClick()
        composeRule.waitForIdle()
        // Select a different gallery card first (Baby Panda), then switch worlds and complete Rainbow Castle
        composeRule.onNodeWithTag("gallery_page_animals_panda").assertIsDisplayed()
        composeRule.onNodeWithTag("gallery_chip_fantasy").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_page_fantasy_castle").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator")).fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()

        // Tap the final unfilled region on the Rainbow Castle canvas to trigger completion celebration
        val lastRegion = castleEntry.illustration.fillableRegions.last()
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            click(Offset(width * lastRegion.samplePoint.first, height * lastRegion.samplePoint.second))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("completion_celebration").assertIsDisplayed()
        composeRule.onNodeWithTag("completion_stars_row", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("completion_celebration_artwork")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("${castleEntry.displayName} celebration artwork")
        composeRule.onNodeWithTag("completion_keep_button").performClick()
        composeRule.waitForIdle()

        repo.deleteArtwork(castleId)
        Unit
    }

    @Test
    fun inStudioAudioControls_syncWithHomeAndSettingsAndGuardClearAndEraserFeedback() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)

        // Start from Home with defaults ON, navigate into Baby Lion Studio
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("music_toggle_button")
            .assertContentDescriptionEquals("Music is on, tap to mute")
        composeRule.onNodeWithTag("sound_toggle_button")
            .assertContentDescriptionEquals("Sound effects are on, tap to mute")

        composeRule.onNodeWithTag("category_animals").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_page_animals_leo").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator")).fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()

        // Blank canvas keeps Clear disabled; Music and Sound toggles are displayed & ON
        composeRule.onNodeWithTag("clear_canvas_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("studio_music_toggle_button")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Music is on, tap to mute")
        composeRule.onNodeWithTag("studio_sound_toggle_button")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Sound effects are on, tap to mute")

        // Toggle Music OFF inside Studio -> Sound remains ON
        composeRule.onNodeWithTag("studio_music_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_music_toggle_button")
            .assertContentDescriptionEquals("Music is off, tap to turn on")
        composeRule.onNodeWithTag("studio_sound_toggle_button")
            .assertContentDescriptionEquals("Sound effects are on, tap to mute")

        // Toggle Sound OFF inside Studio -> Music remains OFF
        composeRule.onNodeWithTag("studio_sound_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_sound_toggle_button")
            .assertContentDescriptionEquals("Sound effects are off, tap to turn on")

        // Fill a region so Clear enables; first tap arms confirmation without wiping, second tap clears
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            click(Offset(width * 0.50f, height * 0.27f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clear_canvas_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clear_confirm_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("clear_canvas_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clear_canvas_button").assertIsNotEnabled()

        // Navigate back to Home -> controls match Studio toggles
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("music_toggle_button")
            .assertContentDescriptionEquals("Music is off, tap to turn on")
        composeRule.onNodeWithTag("sound_toggle_button")
            .assertContentDescriptionEquals("Sound effects are off, tap to turn on")

        // Settings reflects the same persisted preferences and re-enables cleanly
        composeRule.onNodeWithTag("settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_music_switch").assertIsOff()
        composeRule.onNodeWithTag("settings_sound_switch").assertIsOff()
        composeRule.onNodeWithTag("settings_music_switch").performClick()
        composeRule.onNodeWithTag("settings_sound_switch").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_music_switch").assertIsOn()
        composeRule.onNodeWithTag("settings_sound_switch").assertIsOn()

        // Verify ViewModel eraser callback fires only when artwork exists & over drawable bounds
        val vm = ColoringStudioViewModel(app, BabyLionIllustration.ILLUSTRATION_ID)
        var wait = 0
        while (vm.uiState.value.isLoading && wait < 120) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
            wait++
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        var eraserSoundCount = 0
        vm.selectTool(ColoringTool.ERASER)
        vm.onStrokeStart(0.50f, 0.27f, onEraserSound = { eraserSoundCount++ })
        vm.onStrokeEnd()
        assertEquals(0, eraserSoundCount) // silent on blank canvas

        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFFFCA3A))
        assertTrue(vm.onBucketTap(0.50f, 0.27f))
        vm.selectTool(ColoringTool.ERASER)
        vm.onStrokeStart(0.50f, 0.27f, onEraserSound = { eraserSoundCount++ })
        vm.onStrokeMove(0.56f, 0.27f, onEraserSound = { eraserSoundCount++ })
        vm.onStrokeEnd()
        assertTrue(eraserSoundCount >= 2)
        repo.deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)
        Unit
    }

    @Test
    fun artworkStorage_legacyWhiteEntryAndAllEighteenFilesPersistIndependently() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        IllustrationCatalog.allIds.forEach { repo.deleteArtwork(it) }

        // Legacy JSON missing filledRegionIds & paintOperations, with a white-cleared entry (-1)
        val legacyJson = org.json.JSONObject(
            """
            {
              "illustrationId": "animals_leo",
              "regionColors": { "mane": -13766, "face": -1 },
              "strokes": [
                { "id": 3, "color": -13058824, "radius": 0.026, "eraser": false, "points": [{"x": 0.50, "y": 0.402}, {"x": 0.51, "y": 0.402}] }
              ],
              "isCompleted": false,
              "lastEditedTimestamp": 1111
            }
            """.trimIndent()
        )
        val parsedLegacy = ArtworkStorageRepository.fromJson(legacyJson)
        assertEquals(setOf("mane"), parsedLegacy.filledRegionIds)
        assertTrue(parsedLegacy.paintOperations.isEmpty())

        // Save distinct files for all 18 illustrations and verify independent loadProgressSummary & cleanup
        IllustrationCatalog.entries.forEachIndexed { idx, entry ->
            val firstRegion = entry.illustration.fillableRegions.first().id
            val isDone = idx % 2 == 1
            val filledIds = if (isDone) {
                entry.illustration.fillableRegions.map { it.id }.toSet()
            } else {
                setOf(firstRegion)
            }
            val saved = SavedArtwork(
                illustrationId = entry.id,
                regionColors = filledIds.associateWith { 0xFFFFCA3A.toInt() },
                strokes = emptyList(),
                filledRegionIds = filledIds,
                isCompleted = isDone,
                lastEditedTimestamp = 2000L + idx,
                paintOperations = filledIds.mapIndexed { opIdx, regionId ->
                    PaintOperation.Fill(opId = opIdx + 1L, regionId = regionId, colorArgb = 0xFFFFCA3A.toInt())
                }
            )
            assertTrue("Expected saveArtwork to succeed for ${entry.id}", repo.saveArtwork(saved))
        }

        IllustrationCatalog.entries.forEachIndexed { idx, entry ->
            val summary = repo.loadProgressSummary(entry.id)
            assertNotNull("Expected saved summary for ${entry.id}", summary)
            val expectedDone = idx % 2 == 1
            assertEquals(expectedDone, summary!!.isCompleted)
            assertEquals(
                if (expectedDone) entry.illustration.fillableRegions.size else 1,
                summary.filledCount
            )
            assertEquals(2000L + idx, summary.lastEditedTimestamp)
        }

        IllustrationCatalog.allIds.forEach { repo.deleteArtwork(it) }
        Unit
    }

    @Test
    fun worldAndGalleryProgression_syncStarsAndReplayCompletedPageWithoutDuplicateReward() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        IllustrationCatalog.allIds.forEach { repo.deleteArtwork(it) }

        val leoId = BabyLionIllustration.ILLUSTRATION_ID
        val leoRegions = BabyLionIllustration.illustration.fillableRegions
        repo.saveArtwork(
            SavedArtwork(
                illustrationId = leoId,
                regionColors = leoRegions.associate { it.id to 0xFFFFCA3A.toInt() },
                strokes = emptyList(),
                filledRegionIds = leoRegions.map { it.id }.toSet(),
                isCompleted = true,
                lastEditedTimestamp = 5000L,
                paintOperations = leoRegions.mapIndexed { idx, r ->
                    PaintOperation.Fill(opId = idx + 1L, regionId = r.id, colorArgb = 0xFFFFCA3A.toInt())
                }
            )
        )

        // Open World Selection -> verify overall progress and Animals star badge synced
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("play_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("world_overall_progress").assertTextContains("3/54 Stars")
        composeRule.onNodeWithTag("world_overall_progress").assertTextContains("1/18 Done")
        composeRule.onNodeWithTag("world_stars_animals", useUnmergedTree = true)
            .assertContentDescriptionEquals("3 of 15 stars earned")
        composeRule.onNodeWithTag("world_progress_animals").assertTextContains("1/5 Done")
        composeRule.onNodeWithTag("world_next_animals").assertIsDisplayed()

        // Open Animals Gallery -> verify Done badge on Leo, Next cue on Panda, world stars 3/15
        composeRule.onNodeWithTag("world_card_animals").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_world_stars")
            .assertContentDescriptionEquals("3 of 15 stars earned")
        composeRule.onNodeWithTag("gallery_world_progress").assertTextContains("1/5 Done")
        composeRule.onNodeWithTag("gallery_badge_animals_leo").assertTextContains("Done")
        composeRule.onNodeWithTag("gallery_next_animals_panda").assertIsDisplayed()

        // Reopen completed Leo -> artwork stays intact, no duplicate celebration on reopen or recolor
        val reopenedVm = ColoringStudioViewModel(app, leoId)
        var wait = 0
        while (reopenedVm.uiState.value.isLoading && wait < 120) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
            wait++
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(leoRegions.size, reopenedVm.uiState.value.filledRegionCount)
        assertTrue(reopenedVm.uiState.value.isCompleted)
        assertTrue(reopenedVm.uiState.value.hasCelebratedCompletion)
        assertFalse(reopenedVm.uiState.value.showCompletionDialog)

        // Recoloring a region on replay keeps completion and does not re-trigger celebration
        var duplicateCelebrations = 0
        reopenedVm.selectTool(ColoringTool.BUCKET)
        reopenedVm.selectColor(Color(0xFF38BDF8))
        reopenedVm.onBucketTap(
            nx = leoRegions.first().samplePoint.first,
            ny = leoRegions.first().samplePoint.second,
            onCompletedSound = { duplicateCelebrations++ }
        )
        assertEquals(0, duplicateCelebrations)
        assertFalse(reopenedVm.uiState.value.showCompletionDialog)
        assertTrue(reopenedVm.uiState.value.isCompleted)

        // Clear + Undo keeps hasCelebratedCompletion true so subsequent tweaks don't duplicate celebration
        reopenedVm.clearCanvas()
        reopenedVm.undo()
        assertTrue(reopenedVm.uiState.value.isCompleted)
        assertTrue(reopenedVm.uiState.value.hasCelebratedCompletion)

        repo.deleteArtwork(leoId)
        Unit
    }

    @Test
    fun fullJourney_navigatesCleanly_switchesWorldWithoutDuplicates_andSyncsHomeProgress() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        runBlocking {
            IllustrationCatalog.allIds.forEach { ArtworkStorageRepository(app).deleteArtwork(it) }
        }

        // Fresh Home should hide progress summary pill
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodes(hasTestTag("home_progress_summary"))
                .fetchSemanticsNodes()
                .isEmpty()
        )

        // Home -> World Selection -> Animals Gallery
        composeRule.onNodeWithTag("play_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("world_select_title").assertIsDisplayed()

        composeRule.onNodeWithTag("world_card_animals").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_title").assertTextEquals("Animals")

        // Switch world via chip: Animals -> Dinosaurs -> Ocean (must NOT stack duplicate galleries)
        composeRule.onNodeWithTag("gallery_chip_dinosaurs").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_title").assertTextEquals("Dinosaurs")

        composeRule.onNodeWithTag("gallery_chip_ocean").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_title").assertTextEquals("Ocean")

        // Back from Ocean Gallery returns directly to World Selection (no Dinosaurs/Animals on stack)
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("world_select_title").assertIsDisplayed()

        // Back from World Selection returns cleanly to Home
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("play_button").assertIsDisplayed()

        // Direct Home category entry -> Open Studio -> Color a region -> Exit via system Back (auto-save)
        composeRule.onNodeWithTag("category_animals").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gallery_grid")
            .performScrollToNode(hasTestTag("gallery_page_animals_fox"))
        composeRule.onNodeWithTag("gallery_page_animals_fox").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("studio_loading_indicator"))
                .fetchSemanticsNodes()
                .isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("0 / 16")

        val foxRegion = IllustrationCatalog.findById("animals_fox")!!.fillableRegions.first()
        composeRule.onNodeWithTag("color_swatch_1").performClick()
        composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
            click(
                Offset(
                    visibleSize.width * foxRegion.samplePoint.first,
                    visibleSize.height * foxRegion.samplePoint.second
                )
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_progress_pill").assertTextContains("1 / 16")

        // Exit Studio via Android system Back dispatcher
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        // Verify returned to Animals Gallery with animals_fox still visible (scroll preserved)
        composeRule.onNodeWithTag("gallery_title").assertTextEquals("Animals")
        composeRule.onNodeWithTag("gallery_page_animals_fox").assertIsDisplayed()

        // Wait for auto-save triggered by system Back
        var savedFox: SavedArtwork? = null
        var tries = 0
        while (savedFox == null && tries < 40) {
            runBlocking {
                kotlinx.coroutines.delay(25)
                savedFox = ArtworkStorageRepository(app).loadArtwork("animals_fox")
            }
            tries++
        }
        assertNotNull("Expected system Back from Studio to auto-save animals_fox", savedFox)
        assertEquals(1, savedFox!!.filledRegionIds.size)

        // Return to Home -> verify live star progress summary & world card status now appear
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("play_button").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasTestTag("home_progress_summary"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithTag("home_progress_summary").assertTextContains("1/54")
        composeRule.onNodeWithTag("home_world_progress_animals", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertContentDescriptionEquals("1 of 15 stars earned")

        // Cleanup
        runBlocking { ArtworkStorageRepository(app).deleteArtwork("animals_fox") }
    }

    @Test
    fun navigationHelpers_unknownWorldAndDoubleBackSafety() {
        assertEquals(
            com.example.data.WorldCategory.ANIMALS,
            com.example.data.WorldCategory.fromId("unknown_world")
        )
        assertEquals(
            com.example.data.WorldCategory.ANIMALS,
            com.example.data.WorldCategory.fromId(null)
        )
        assertEquals(
            com.example.data.WorldCategory.DINOSAURS,
            com.example.data.WorldCategory.fromId("DINOSAURS")
        )

        // Rapid double Back from World Selection must land on Home without crashing or blanking
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("play_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("world_select_title").assertIsDisplayed()

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("play_button").assertIsDisplayed()
    }

    @Test
    fun coloringStudioViewModel_halfPaintedArtworkDoesNotTriggerCompletion_untilThoroughlyBrushed() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)

        val vm = ColoringStudioViewModel(app, BabyLionIllustration.ILLUSTRATION_ID)
        var attempts = 0
        while (vm.uiState.value.isLoading && attempts < 120) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
            attempts++
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(vm.uiState.value.isMaskReady)

        // Paint ONLY the left half of every region with SMALL brush (~50% visible artwork)
        val leo = BabyLionIllustration.illustration
        val mask = com.example.coloring.RegionMask.buildSync(leo)
        vm.selectTool(ColoringTool.BRUSH)
        vm.selectBrushSize(BrushSizePreset.SMALL)
        vm.selectColor(Color(0xFFFF7A2F))
        leo.fillableRegions.forEach { region ->
            var minX = 512; var maxX = 0; var minY = 512; var maxY = 0
            for (py in 0 until 512 step 4) {
                for (px in 0 until 512 step 4) {
                    if (mask.lookupRegionId(px / 512f, py / 512f) == region.id) {
                        if (px < minX) minX = px; if (px > maxX) maxX = px
                        if (py < minY) minY = py; if (py > maxY) maxY = py
                    }
                }
            }
            val midX = (minX + (maxX - minX) * 0.45f) / 512f
            val x0 = minX / 512f
            var y = minY / 512f
            val yEnd = maxY / 512f
            while (y <= yEnd + 0.01f) {
                val cy = y.coerceIn(0.02f, 0.98f)
                vm.onStrokeStart(region.samplePoint.first, region.samplePoint.second)
                vm.onStrokeMove(x0.coerceIn(0.02f, 0.98f), cy)
                vm.onStrokeMove(midX.coerceIn(0.02f, 0.98f), cy)
                vm.onStrokeEnd()
                y += 0.022f
            }
        }
        assertFalse("Half-painted artwork MUST NOT trigger completion", vm.uiState.value.isCompleted)
        assertFalse("Half-painted artwork MUST NOT show completion dialog", vm.uiState.value.showCompletionDialog)

        // Now paint thoroughly across all regions with LARGE brush -> completion & celebration trigger properly
        vm.selectBrushSize(BrushSizePreset.LARGE)
        leo.fillableRegions.forEach { region ->
            var minX = 512; var maxX = 0; var minY = 512; var maxY = 0
            for (py in 0 until 512 step 4) {
                for (px in 0 until 512 step 4) {
                    if (mask.lookupRegionId(px / 512f, py / 512f) == region.id) {
                        if (px < minX) minX = px; if (px > maxX) maxX = px
                        if (py < minY) minY = py; if (py > maxY) maxY = py
                    }
                }
            }
            var y = minY / 512f
            val yEnd = maxY / 512f
            while (y <= yEnd + 0.04f) {
                val cy = y.coerceIn(0.02f, 0.98f)
                vm.onStrokeStart(region.samplePoint.first, region.samplePoint.second)
                vm.onStrokeMove((minX / 512f).coerceIn(0.02f, 0.98f), cy)
                vm.onStrokeMove((maxX / 512f).coerceIn(0.02f, 0.98f), cy)
                vm.onStrokeEnd()
                y += 0.045f
            }
        }
        assertEquals(14, vm.uiState.value.filledRegionCount)
        assertTrue(vm.uiState.value.isCompleted)
        assertTrue(vm.uiState.value.showCompletionDialog)
        repo.deleteArtwork(BabyLionIllustration.ILLUSTRATION_ID)
        Unit
    }
}
