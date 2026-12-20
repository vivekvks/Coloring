package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.coloring.IllustrationCatalog
import com.example.coloring.PaintOperation
import com.example.data.ArtworkStorageRepository
import com.example.data.ArtworkProgressSummary
import com.example.data.ArtworkSyncBus
import com.example.data.GameSettings
import com.example.data.WorldCategory
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import com.example.ui.components.ColorJoyLogo
import com.example.ui.components.Tactile3DButton
import com.example.ui.screens.CategoryGalleryScreen
import com.example.ui.screens.ColoringStudioScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WorldSelectionScreen
import com.example.ui.theme.BerryCoral
import com.example.ui.theme.BerryCoralDeep
import com.example.ui.theme.BerryCoralShadow
import com.example.ui.theme.ColorJoyTheme
import com.example.ui.theme.ContrastUtils
import com.example.ui.theme.CreamCloud
import com.example.ui.theme.ForestLeafAccessible
import com.example.ui.theme.ForestLeafGreen
import com.example.ui.theme.ForestLeafShadow
import com.example.ui.theme.LavenderDream
import com.example.ui.theme.LavenderDreamShadow
import com.example.ui.theme.LeoOrange
import com.example.ui.theme.LeoOrangeShadow
import com.example.ui.theme.SkyLagoonDeep
import com.example.ui.theme.SunbeamGold
import com.example.ui.theme.SunbeamGoldIcon
import com.example.ui.theme.SunbeamGoldLight
import com.example.ui.theme.WarmCocoa
import com.example.ui.theme.WhiteHighlight
import com.example.viewmodel.ColorJoyUiState
import com.example.viewmodel.ColoringStudioViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccessibilityImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Application
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        resetAndroidViewModelFactorySingleton()
    }

    @After
    fun tearDown() {
        resetAndroidViewModelFactorySingleton()
    }

    private fun resetAndroidViewModelFactorySingleton() {
        runCatching {
            val field = ViewModelProvider.AndroidViewModelFactory::class.java
                .getDeclaredField("sInstance")
            field.isAccessible = true
            field.set(null, null)
        }
    }

    private fun assertMinTouchTarget(tag: String, minWidthDp: Float = 48f, minHeightDp: Float = 48f) {
        val node = composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        val density = composeRule.density.density
        val width = node.touchBoundsInRoot.width / density
        val height = node.touchBoundsInRoot.height / density
        val layoutH = node.boundsInRoot.height / density
        assertTrue(
            "Expected $tag touch width >= ${minWidthDp}dp, was ${width}dp",
            width >= minWidthDp - 0.5f
        )
        assertTrue(
            "Expected $tag touch height >= ${minHeightDp}dp, was ${height}dp (layoutHeight=${layoutH}dp)",
            height >= minHeightDp - 0.5f
        )
    }

    @Test
    fun contrastUtils_calculatesExactWcagRatiosAndVerifiesAppPalette() {
        assertEquals(21.0, ContrastUtils.contrastRatio(Color.Black, Color.White), 0.01)
        assertEquals(1.0, ContrastUtils.contrastRatio(Color.White, Color.White), 0.001)
        assertTrue(ContrastUtils.meetsNormalText(Color.Black, Color.White))
        assertFalse(ContrastUtils.meetsLargeTextOrUi(Color.White, SunbeamGold))

        // Updated white-on-color badges, buttons, and icon containers must meet 4.5:1
        val normalWhiteTextBgs = listOf(
            "ForestLeafAccessible" to ForestLeafAccessible,
            "ForestLeafShadow" to ForestLeafShadow,
            "LeoOrangeShadow" to LeoOrangeShadow,
            "SkyLagoonDeep" to SkyLagoonDeep,
            "SkyTestSoundBottom" to Color(0xFF045687),
            "BerryCoralShadow" to BerryCoralShadow,
            "BerryCoralDeep" to BerryCoralDeep,
            "LavenderDreamShadow" to LavenderDreamShadow
        )
        normalWhiteTextBgs.forEach { (name, bg) ->
            val ratio = ContrastUtils.contrastRatio(WhiteHighlight, bg)
            assertTrue(
                "Expected White on $name >= 4.5:1, got ${"%.2f".format(ratio)}:1",
                ContrastUtils.meetsNormalText(WhiteHighlight, bg)
            )
        }

        // Every WorldCategory badgeContainerColor must pass 4.5:1 with white text
        WorldCategory.entries.forEach { world ->
            val ratio = ContrastUtils.contrastRatio(WhiteHighlight, world.badgeContainerColor)
            assertTrue(
                "Expected White on ${world.id}.badgeContainerColor >= 4.5:1, got ${"%.2f".format(ratio)}:1",
                ContrastUtils.meetsNormalText(WhiteHighlight, world.badgeContainerColor)
            )
        }

        // Theme on* tokens (WarmCocoa) on bright brand colors must pass 4.5:1
        val warmCocoaBgs = listOf(
            "LeoOrange" to LeoOrange,
            "SunbeamGold" to SunbeamGold,
            "ForestLeafGreen" to ForestLeafGreen,
            "LavenderDream" to LavenderDream,
            "BerryCoral" to BerryCoral,
            "DisabledBtnTop" to Color(0xFFD5CCB9),
            "DisabledBtnBot" to Color(0xFFB8AE9C),
            "FantasyCardBot" to Color(0xFFD6B9FE)
        )
        warmCocoaBgs.forEach { (name, bg) ->
            val ratio = ContrastUtils.contrastRatio(WarmCocoa, bg)
            assertTrue(
                "Expected WarmCocoa on $name >= 4.5:1, got ${"%.2f".format(ratio)}:1",
                ContrastUtils.meetsNormalText(WarmCocoa, bg)
            )
        }

        // Meaningful non-text icons and progress indicators must meet 3.0:1
        assertTrue(ContrastUtils.meetsLargeTextOrUi(SunbeamGoldIcon, CreamCloud))
        assertTrue(ContrastUtils.meetsLargeTextOrUi(SunbeamGoldIcon, WhiteHighlight))
        assertTrue(ContrastUtils.meetsLargeTextOrUi(SunbeamGoldLight, ForestLeafShadow))
        assertTrue(ContrastUtils.meetsLargeTextOrUi(ForestLeafShadow, CreamCloud))
        assertTrue(ContrastUtils.meetsLargeTextOrUi(SkyLagoonDeep, CreamCloud))
        assertTrue(ContrastUtils.meetsLargeTextOrUi(LeoOrangeShadow, WhiteHighlight))
        assertTrue(ContrastUtils.meetsLargeTextOrUi(BerryCoralShadow, Color(0xFFFFE1EA)))

        // Disabled & inactive control icon alphas must pass 3.0:1
        assertTrue(ContrastUtils.meetsLargeTextOrUi(WarmCocoa.copy(alpha = 0.60f), Color(0xFFD8D0C0)))
        assertTrue(ContrastUtils.meetsLargeTextOrUi(WarmCocoa.copy(alpha = 0.65f), Color(0xFFD0C6B2)))
        assertTrue(ContrastUtils.meetsLargeTextOrUi(WarmCocoa.copy(alpha = 0.55f), CreamCloud))
    }

    @Test
    fun colorJoyLogo_mergesLettersAndRibbonIntoSingleHeadingAnnouncement() {
        composeRule.setContent {
            ColorJoyTheme {
                ColorJoyLogo()
            }
        }

        val logoNode = composeRule.onNodeWithTag("app_logo")
        logoNode.assertIsDisplayed()
        logoNode.assertContentDescriptionEquals("ColorJoy Adventures")

        val semantics = logoNode.fetchSemanticsNode().config
        assertNotNull(
            "Logo must be marked as a heading",
            semantics.getOrNull(SemanticsProperties.Heading)
        )
        assertTrue(
            "Logo must not expose duplicate child text nodes (letters or transparent ribbon)",
            logoNode.fetchSemanticsNode().children.isEmpty()
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithContentDescription("ADVENTURES").fetchSemanticsNodes().size
        )
    }

    @Test
    fun tactile3DButton_enforces48dpClickableFaceEvenWithLipHeight() {
        composeRule.setContent {
            ColorJoyTheme {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Tactile3DButton(
                        onClick = {},
                        lipHeight = 8.dp,
                        testTag = "compact_tactile",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        androidx.compose.material3.Text("Go")
                    }
                }
            }
        }

        assertMinTouchTarget("compact_tactile", minWidthDp = 48f, minHeightDp = 48f)
    }

    @Test
    fun homeScreen_meetsTouchTargetsAndAvoidsDuplicateWorldAnnouncements() {
        composeRule.setContent {
            ColorJoyTheme {
                HomeScreen(
                    uiState = ColorJoyUiState(),
                    onPlayClick = {},
                    onCategoryClick = {},
                    onSettingsClick = {},
                    onToggleMusic = {},
                    onToggleSound = {},
                    onLeoClick = {}
                )
            }
        }

        listOf(
            "music_toggle_button",
            "sound_toggle_button",
            "settings_button",
            "play_button",
            "category_animals",
            "category_dinosaurs",
            "category_ocean",
            "category_fantasy"
        ).forEach { assertMinTouchTarget(it) }

        val leoConfig = composeRule.onNodeWithTag("leo_mascot").fetchSemanticsNode().config
        assertEquals(Role.Button, leoConfig.getOrNull(SemanticsProperties.Role))
        assertEquals(
            "Say hi to Leo",
            leoConfig.getOrNull(SemanticsActions.OnClick)?.label
        )

        // World medallion image must not duplicate the world title announcement
        assertEquals(
            0,
            composeRule.onAllNodesWithContentDescription("Animals", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
    }

    @Test
    fun worldSelectionAndGallery_avoidDuplicateAnnouncementsAndExposeChipSelectedState() {
        composeRule.setContent {
            ColorJoyTheme {
                WorldSelectionScreen(
                    uiState = ColorJoyUiState(),
                    onBackClick = {},
                    onWorldClick = {},
                    onSettingsClick = {}
                )
            }
        }
        assertEquals(
            0,
            composeRule.onAllNodesWithContentDescription(
                "4 enchanted lands waiting for color",
                useUnmergedTree = true
            ).fetchSemanticsNodes().size
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithContentDescription("Animals", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
    }

    @Test
    fun galleryScreen_exposesSelectedTabStateWithoutMarkingActiveChipDisabledOrDuplicatingTitles() {
        composeRule.setContent {
            ColorJoyTheme {
                CategoryGalleryScreen(
                    selectedWorld = WorldCategory.ANIMALS,
                    uiState = ColorJoyUiState(),
                    onBackClick = {},
                    onSwitchWorld = {},
                    onSettingsClick = {},
                    onPageSelected = {}
                )
            }
        }

        composeRule.onNodeWithTag("gallery_chip_animals")
            .assertIsSelected()
            .assertIsEnabled()
        composeRule.onNodeWithTag("gallery_chip_ocean")
            .assertIsNotSelected()
            .assertIsEnabled()

        assertMinTouchTarget("gallery_chip_animals")
        assertMinTouchTarget("gallery_chip_ocean")
        assertMinTouchTarget("back_button")
        assertMinTouchTarget("gallery_settings_button")

        // Page thumbnail & header medallion must not duplicate visible titles
        assertEquals(
            0,
            composeRule.onAllNodesWithContentDescription("Leo the Lion Cub", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithContentDescription("Animals", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
    }

    @Test
    fun settingsScreen_labelsSwitchesAndSlidersAndEnforces48dpTargetsAndDisabledState() {
        composeRule.setContent {
            ColorJoyTheme {
                SettingsScreen(
                    uiState = ColorJoyUiState(
                        settings = GameSettings(isSoundEnabled = false, isMusicEnabled = true)
                    ),
                    onBackClick = {},
                    onToggleMusic = {},
                    onToggleSound = {},
                    onMusicVolumeChange = {},
                    onSoundVolumeChange = {},
                    onTestSoundClick = {},
                    onToggleHaptics = {},
                    onToggleGuides = {},
                    onResetDefaults = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_music_switch")
            .assertContentDescriptionEquals("Background Music")
        composeRule.onNodeWithTag("settings_sound_switch")
            .assertContentDescriptionEquals("Sound Effects")
        composeRule.onNodeWithTag("settings_haptics_switch")
            .assertContentDescriptionEquals("Tactile Bounce")
        composeRule.onNodeWithTag("settings_guides_switch")
            .assertContentDescriptionEquals("Helpful Outlines")
        composeRule.onNodeWithTag("settings_music_slider")
            .assertContentDescriptionEquals("Background Music Volume")
        composeRule.onNodeWithTag("settings_sound_slider")
            .assertContentDescriptionEquals("Sound Effects Volume")
        composeRule.onNodeWithTag("settings_test_sound_button")
            .assertIsNotEnabled()

        listOf(
            "back_button",
            "settings_test_sound_button",
            "settings_music_switch",
            "settings_sound_switch",
            "settings_music_slider",
            "settings_sound_slider"
        ).forEach { assertMinTouchTarget(it) }
    }

    @Test
    fun coloringStudioScreen_enforcesTouchTargetsAndAccessibleToolBrushSwatchStates() {
        val studioVm = ColoringStudioViewModel(context, "animals_leo")

        composeRule.setContent {
            ColorJoyTheme {
                ColoringStudioScreen(
                    studioViewModel = studioVm,
                    hapticsEnabled = false,
                    onBackClick = {},
                    onPlayTapSound = {},
                    onPlayBucketSound = {},
                    onPlaySaveSound = {},
                    onPlayCelebrationSound = {}
                )
            }
        }
        composeRule.waitForIdle()

        listOf(
            "back_button",
            "undo_button",
            "redo_button",
            "save_button",
            "zoom_out_button",
            "zoom_reset_button",
            "zoom_in_button",
            "studio_music_toggle_button",
            "studio_sound_toggle_button",
            "clear_canvas_button",
            "tool_brush",
            "tool_bucket",
            "tool_eraser",
            "color_swatch_0",
            "color_swatch_1"
        ).forEach { assertMinTouchTarget(it) }

        composeRule.onNodeWithTag("undo_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("redo_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("clear_canvas_button").assertIsNotEnabled()

        // Default tool in studio is Bucket; switch to Brush to verify brush size selectors & labels
        composeRule.onNodeWithTag("tool_bucket").assertIsSelected()
        composeRule.onNodeWithTag("tool_brush").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tool_brush").assertIsSelected()
        composeRule.onNodeWithTag("tool_bucket").assertIsNotSelected()

        listOf("brush_size_small", "brush_size_medium", "brush_size_large").forEach {
            assertMinTouchTarget(it)
        }
        composeRule.onNodeWithTag("brush_size_medium")
            .assertIsSelected()
            .assertContentDescriptionEquals("Medium brush")
        composeRule.onNodeWithTag("brush_size_small")
            .assertIsNotSelected()
            .assertContentDescriptionEquals("Small brush")

        composeRule.onNodeWithTag("tool_eraser").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tool_eraser").assertIsSelected()
        composeRule.onNodeWithTag("brush_size_small")
            .assertContentDescriptionEquals("Small eraser")
    }

    @Test
    fun worldAndGalleryProgressPills_exposeDescriptiveContentDescriptions() {
        ArtworkSyncBus.notifyDeleted("animals_leo")
        val leoEntry = IllustrationCatalog.findEntryById("animals_leo")!!
        val totalLeoRegions = leoEntry.illustration.fillableRegions.size
        val summary = ArtworkProgressSummary(
            illustrationId = "animals_leo",
            filledCount = totalLeoRegions,
            strokeCount = 0,
            isCompleted = true,
            lastEditedTimestamp = 1_000L
        )
        val uiState = ColorJoyUiState(artworkProgressById = mapOf("animals_leo" to summary))

        composeRule.setContent {
            ColorJoyTheme {
                WorldSelectionScreen(
                    uiState = uiState,
                    onBackClick = {},
                    onWorldClick = {},
                    onSettingsClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("world_overall_progress")
            .assertContentDescriptionEquals("3 of 54 stars earned, 1 of 18 pages done")
        composeRule.onNodeWithTag("world_progress_animals")
            .assertContentDescriptionEquals("1 of 5 pages done")
    }

    @Test
    fun galleryProgressPills_exposeDescriptiveContentDescriptions() {
        ArtworkSyncBus.notifyDeleted("animals_leo")
        val leoEntry = IllustrationCatalog.findEntryById("animals_leo")!!
        val totalLeoRegions = leoEntry.illustration.fillableRegions.size
        val summary = ArtworkProgressSummary(
            illustrationId = "animals_leo",
            filledCount = totalLeoRegions,
            strokeCount = 0,
            isCompleted = true,
            lastEditedTimestamp = 1_000L
        )
        val uiState = ColorJoyUiState(artworkProgressById = mapOf("animals_leo" to summary))

        composeRule.setContent {
            ColorJoyTheme {
                CategoryGalleryScreen(
                    selectedWorld = WorldCategory.ANIMALS,
                    uiState = uiState,
                    onBackClick = {},
                    onSwitchWorld = {},
                    onSettingsClick = {},
                    onPageSelected = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gallery_world_progress")
            .assertContentDescriptionEquals("1 of 5 pages done")
        composeRule.onNodeWithTag("gallery_progress_animals_leo", useUnmergedTree = true)
            .assertContentDescriptionEquals("$totalLeoRegions of $totalLeoRegions parts colored")
    }

    @Test
    fun studioLoadingIndicator_exposesPoliteLiveRegionAndLoadingLabel() {
        val pausedDispatcher = StandardTestDispatcher()
        val studioVm = ColoringStudioViewModel(
            application = context,
            illustrationId = "animals_leo",
            progressDispatcher = pausedDispatcher,
            syncUndoReplayOpLimit = 8
        )

        composeRule.setContent {
            ColorJoyTheme {
                ColoringStudioScreen(
                    studioViewModel = studioVm,
                    hapticsEnabled = false,
                    onBackClick = {},
                    onPlayTapSound = {},
                    onPlayBucketSound = {},
                    onPlaySaveSound = {},
                    onPlayCelebrationSound = {}
                )
            }
        }

        val loadingNode = composeRule.onNodeWithTag("studio_loading_indicator")
        loadingNode.assertIsDisplayed()
        loadingNode.assertContentDescriptionEquals("Loading coloring page")
        assertEquals(
            LiveRegionMode.Polite,
            loadingNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.LiveRegion)
        )
    }

    @Test
    fun studioProgressBrushShorthandAndCompletionDialog_exposeCleanAccessibleSemantics() = runBlocking {
        val repo = ArtworkStorageRepository(context)
        val castleId = "fantasy_castle"
        val castleEntry = IllustrationCatalog.findEntryById(castleId)!!
        val fillableRegions = castleEntry.illustration.fillableRegions
        val allButLast = fillableRegions.dropLast(1)
        repo.saveArtwork(
            com.example.data.SavedArtwork(
                illustrationId = castleId,
                regionColors = allButLast.associate { it.id to 0xFFFFCA3A.toInt() },
                strokes = emptyList(),
                filledRegionIds = allButLast.map { it.id }.toSet(),
                isCompleted = false,
                lastEditedTimestamp = 1_000L,
                paintOperations = allButLast.mapIndexed { idx, r ->
                    PaintOperation.Fill(opId = idx + 1L, regionId = r.id, colorArgb = 0xFFFFCA3A.toInt())
                }
            )
        )

        try {
            val studioVm = ColoringStudioViewModel(context, castleId)
            composeRule.setContent {
                ColorJoyTheme {
                    ColoringStudioScreen(
                        studioViewModel = studioVm,
                        hapticsEnabled = false,
                        onBackClick = {},
                        onPlayTapSound = {},
                        onPlayBucketSound = {},
                        onPlaySaveSound = {},
                        onPlayCelebrationSound = {}
                    )
                }
            }
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodes(hasTestTag("studio_loading_indicator"))
                    .fetchSemanticsNodes().isEmpty()
            }
            composeRule.waitForIdle()

            // Studio progress pill exposes descriptive text and no live region (avoids rapid spam)
            val progressNode = composeRule.onNodeWithTag("studio_progress_pill")
            progressNode.assertContentDescriptionEquals(
                "${allButLast.size} of ${fillableRegions.size} parts colored"
            )
            assertEquals(
                null,
                progressNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.LiveRegion)
            )

            // Brush size button must not expose redundant shorthand letter ("S") alongside "Small brush"
            composeRule.onNodeWithTag("tool_brush").performClick()
            composeRule.waitForIdle()
            val smallBrushNode = composeRule.onNodeWithTag("brush_size_small").fetchSemanticsNode()
            assertEquals(listOf("Small brush"), smallBrushNode.config.getOrNull(SemanticsProperties.ContentDescription))
            assertTrue(
                "Expected no shorthand Text(\"S\") exposed inside brush_size_small",
                smallBrushNode.config.getOrNull(SemanticsProperties.Text).isNullOrEmpty()
            )

            // Switch back to Bucket and fill final region to trigger completion dialog
            composeRule.onNodeWithTag("tool_bucket").performClick()
            composeRule.waitForIdle()
            val lastRegion = fillableRegions.last()
            composeRule.onNodeWithTag("coloring_canvas_board").performTouchInput {
                click(Offset(width * lastRegion.samplePoint.first, height * lastRegion.samplePoint.second))
            }
            composeRule.waitForIdle()

            // Completed progress pill announces completion state
            composeRule.onNodeWithTag("studio_progress_pill")
                .assertContentDescriptionEquals("All ${fillableRegions.size} parts colored, completed")

            // Completion title announces politely as a heading; decorative stars row does not merge empty node
            val titleNode = composeRule.onNodeWithTag("completion_title", useUnmergedTree = true)
            titleNode.assertIsDisplayed()
            assertNotNull(titleNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Heading))
            assertEquals(
                LiveRegionMode.Polite,
                titleNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.LiveRegion)
            )
            assertFalse(
                "Decorative completion_stars_row should not merge empty descendants",
                composeRule.onNodeWithTag("completion_stars_row", useUnmergedTree = true)
                    .fetchSemanticsNode().config.isMergingSemanticsOfDescendants
            )
        } finally {
            repo.deleteArtwork(castleId)
            ArtworkSyncBus.notifyDeleted(castleId)
        }
        Unit
    }
}
