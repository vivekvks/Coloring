package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.coloring.BabyDinosaurIllustration
import com.example.coloring.BabyLionIllustration
import com.example.coloring.BabyPandaIllustration
import com.example.coloring.BrushStroke
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import com.example.data.ArtworkProgressSummary
import com.example.data.ArtworkStorageRepository
import com.example.data.ArtworkSyncBus
import com.example.data.SavedArtwork
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.WorldSelectionScreen
import com.example.ui.theme.ColorJoyTheme
import com.example.viewmodel.ColorJoyViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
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
import kotlin.coroutines.CoroutineContext

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ColdStartSummaryOptimizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var tempDir: File

    private val directDispatcher = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
    }

    private val touchedIds = listOf(
        BabyLionIllustration.ILLUSTRATION_ID,
        BabyPandaIllustration.ILLUSTRATION_ID,
        BabyDinosaurIllustration.ILLUSTRATION_ID,
        "p7_stream_normal",
        "p7_stream_legacy",
        "p7_stream_fallback_colors",
        "p7_stream_order",
        "p7_stream_empty_filled",
        "p7_stream_strokes",
        "p7_stream_ops",
        "p7_stream_lenient",
        "p7_stream_corrupt",
        "p7_stream_missing_id",
        "p7_stream_blank",
        "p7_cache_hit",
        "p7_cache_rename"
    )

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        tempDir = File(app.cacheDir, "p7_test_${System.nanoTime()}").apply { mkdirs() }
        touchedIds.forEach { ArtworkSyncBus.notifyDeleted(it) }
    }

    @After
    fun tearDown() {
        touchedIds.forEach { ArtworkSyncBus.notifyDeleted(it) }
        tempDir.deleteRecursively()
    }

    private fun newRepo() = ArtworkStorageRepository(tempDir, directDispatcher, null, null)

    private fun writeRaw(id: String, json: String): File {
        val file = File(tempDir, "$id.json")
        file.writeText(json, Charsets.UTF_8)
        return file
    }

    private fun expectedSummaryFromDom(raw: String): ArtworkProgressSummary {
        val parsed = ArtworkStorageRepository.fromJson(JSONObject(raw))
        return ArtworkProgressSummary(
            illustrationId = parsed.illustrationId,
            filledCount = parsed.filledRegionIds.size,
            strokeCount = parsed.strokes.size,
            isCompleted = parsed.isCompleted,
            lastEditedTimestamp = parsed.lastEditedTimestamp
        )
    }

    private fun makeStroke(id: Long, pointCount: Int, colorArgb: Int = 0xFFFF7A2F.toInt()): BrushStroke {
        val points = List(pointCount) { i ->
            val t = i.toFloat() / pointCount.coerceAtLeast(1)
            NormalizedPoint(0.1f + 0.8f * t, 0.1f + 0.8f * t)
        }
        return BrushStroke(
            id = id,
            points = points,
            colorArgb = colorArgb,
            normalizedRadius = 0.026f,
            isEraser = false,
            targetRegionId = "mane"
        )
    }

    private fun drainMain() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun coldStartStreaming_parsesNormalArtworkAndMatchesDomSummary(): Unit = runBlocking {
        val repo = newRepo()
        val stroke1 = makeStroke(1L, 120)
        val stroke2 = makeStroke(2L, 80, colorArgb = 0xFF2563EB.toInt())
        val artwork = SavedArtwork(
            illustrationId = "p7_stream_normal",
            regionColors = mapOf("mane" to 0xFFFF7A2F.toInt(), "face" to 0xFFFFCA3A.toInt(), "body" to -1),
            strokes = listOf(stroke1, stroke2),
            filledRegionIds = setOf("mane", "face"),
            isCompleted = true,
            lastEditedTimestamp = 1_700_000_123L,
            paintOperations = listOf(
                PaintOperation.Fill(1L, "mane", 0xFFFF7A2F.toInt()),
                PaintOperation.Stroke(2L, stroke1),
                PaintOperation.Fill(3L, "face", 0xFFFFCA3A.toInt()),
                PaintOperation.Stroke(4L, stroke2)
            )
        )
        val raw = ArtworkStorageRepository.toJson(artwork).toString()
        writeRaw("p7_stream_normal", raw)

        val actual = repo.loadProgressSummary("p7_stream_normal")
        val expected = expectedSummaryFromDom(raw)

        assertEquals(expected, actual)
        assertEquals(1, repo.summaryParseCount)
        assertEquals(1, repo.summaryStreamParseCount)
        assertEquals(0, repo.summaryFallbackParseCount)
    }

    @Test
    fun streaming_handlesLegacyFilesWithMissingOptionalFields(): Unit = runBlocking {
        val repo = newRepo()
        val raw = """{"illustrationId":"p7_stream_legacy"}"""
        writeRaw("p7_stream_legacy", raw)

        val actual = repo.loadProgressSummary("p7_stream_legacy")
        assertEquals(expectedSummaryFromDom(raw), actual)
        assertEquals(0, actual?.filledCount)
        assertEquals(0, actual?.strokeCount)
        assertEquals(false, actual?.isCompleted)
        assertEquals(0L, actual?.lastEditedTimestamp)
        assertEquals(1, repo.summaryStreamParseCount)
        assertEquals(0, repo.summaryFallbackParseCount)
    }

    @Test
    fun streaming_filledRegionIdsAndRegionColorsFallbackMatchDom(): Unit = runBlocking {
        val repo = newRepo()

        // 1. Missing filledRegionIds falls back to non-white numeric regionColors (ignoring white/-1 and strings)
        val fallbackRaw = """
            {
              "illustrationId": "p7_stream_fallback_colors",
              "regionColors": {
                "mane": -34257,
                "body": -1,
                "face": 12345,
                "tail": "not_a_number",
                "ear": null,
                "dup": -500,
                "dup": -1
              },
              "isCompleted": false,
              "lastEditedTimestamp": 555
            }
        """.trimIndent()
        writeRaw("p7_stream_fallback_colors", fallbackRaw)
        val fallbackActual = repo.loadProgressSummary("p7_stream_fallback_colors")
        assertEquals(expectedSummaryFromDom(fallbackRaw), fallbackActual)
        assertEquals(2, fallbackActual?.filledCount)

        // 2. regionColors appearing BEFORE filledRegionIds: filledRegionIds wins (including deduping blanks/duplicates)
        val orderRaw = """
            {
              "illustrationId": "p7_stream_order",
              "regionColors": { "a": -100, "b": -200, "c": -300 },
              "filledRegionIds": ["a", "a", "", "  ", "d"],
              "lastEditedTimestamp": 777
            }
        """.trimIndent()
        writeRaw("p7_stream_order", orderRaw)
        val orderActual = repo.loadProgressSummary("p7_stream_order")
        assertEquals(expectedSummaryFromDom(orderRaw), orderActual)
        assertEquals(2, orderActual?.filledCount)

        // 3. Explicit empty filledRegionIds array still takes precedence over non-white regionColors
        val emptyFilledRaw = """
            {
              "illustrationId": "p7_stream_empty_filled",
              "regionColors": { "mane": -34257 },
              "filledRegionIds": [],
              "lastEditedTimestamp": 999
            }
        """.trimIndent()
        writeRaw("p7_stream_empty_filled", emptyFilledRaw)
        val emptyFilledActual = repo.loadProgressSummary("p7_stream_empty_filled")
        assertEquals(expectedSummaryFromDom(emptyFilledRaw), emptyFilledActual)
        assertEquals(0, emptyFilledActual?.filledCount)
        assertEquals(0, repo.summaryFallbackParseCount)

        // 4. Legacy null element inside filledRegionIds falls back to fromJson for exact org.json parity
        val nullElementRaw = """
            {
              "illustrationId": "p7_stream_order",
              "filledRegionIds": ["a", null, "d"],
              "lastEditedTimestamp": 778
            }
        """.trimIndent()
        writeRaw("p7_stream_order", nullElementRaw)
        val nullElementActual = repo.loadProgressSummary("p7_stream_order")
        assertEquals(expectedSummaryFromDom(nullElementRaw), nullElementActual)
        assertEquals(1, repo.summaryFallbackParseCount)
    }

    @Test
    fun streaming_countsValidStrokesWithoutMaterializingPointsAndSkipsPaintOperations(): Unit = runBlocking {
        val repo = newRepo()
        val bigStroke1 = makeStroke(1L, 2_500)
        val bigStroke2 = makeStroke(2L, 2_500)
        val serializedBig = ArtworkStorageRepository.toJson(
            SavedArtwork(
                illustrationId = "p7_stream_ops",
                regionColors = mapOf("mane" to -34257),
                strokes = listOf(bigStroke1, bigStroke2),
                filledRegionIds = setOf("mane"),
                isCompleted = false,
                lastEditedTimestamp = 42_000L,
                paintOperations = listOf(
                    PaintOperation.Fill(1L, "mane", -34257),
                    PaintOperation.Stroke(2L, bigStroke1),
                    PaintOperation.Stroke(3L, bigStroke2)
                )
            )
        ).toString()
        writeRaw("p7_stream_ops", serializedBig)

        val bigSummary = repo.loadProgressSummary("p7_stream_ops")
        assertEquals(expectedSummaryFromDom(serializedBig), bigSummary)
        assertEquals(2, bigSummary?.strokeCount)
        assertEquals(1, repo.summaryStreamParseCount)
        assertEquals(0, repo.summaryFallbackParseCount)

        // Mix of valid, empty, missing-points, invalid-first-then-valid, and null stroke entries
        val mixedStrokesRaw = """
            {
              "illustrationId": "p7_stream_strokes",
              "strokes": [
                { "id": 1, "points": [] },
                { "id": 2 },
                null,
                { "id": 3, "points": [{ "x": null, "y": 0.5 }, { "x": 0.2, "y": 0.4 }] },
                { "id": 4, "points": [{ "x": 0.5 }] },
                { "id": 5, "points": [{ "x": -0.5, "y": 1.8 }] }
              ],
              "paintOperations": [
                { "type": "nested", "extra": [1, 2, { "deep": true }] },
                { "type": "fill", "opId": 99, "regionId": "mane", "color": -34257 }
              ],
              "lastEditedTimestamp": -50
            }
        """.trimIndent()
        writeRaw("p7_stream_strokes", mixedStrokesRaw)
        val mixedSummary = repo.loadProgressSummary("p7_stream_strokes")
        assertEquals(expectedSummaryFromDom(mixedStrokesRaw), mixedSummary)
        assertEquals(2, mixedSummary?.strokeCount)
        assertEquals(0L, mixedSummary?.lastEditedTimestamp)
        assertEquals(0, repo.summaryFallbackParseCount)
    }

    @Test
    fun malformedAndNonStandardJson_fallbackSafelyAndBlankReturnsNull(): Unit = runBlocking {
        val repo = newRepo()

        // 1. Non-standard JSON (string boolean) triggers fallback to fromJson and preserves parity
        val lenientRaw = """{"illustrationId":"p7_stream_lenient","isCompleted":"true","lastEditedTimestamp":1234}"""
        writeRaw("p7_stream_lenient", lenientRaw)
        val lenientSummary = repo.loadProgressSummary("p7_stream_lenient")
        assertEquals(expectedSummaryFromDom(lenientRaw), lenientSummary)
        assertEquals(true, lenientSummary?.isCompleted)
        assertEquals(1, repo.summaryFallbackParseCount)

        // 2. Truly malformed JSON returns null cleanly
        writeRaw("p7_stream_corrupt", """{"illustrationId":"p7_stream_corrupt","strokes":[{""")
        assertNull(repo.loadProgressSummary("p7_stream_corrupt"))

        // 3. Missing/blank illustrationId returns null cleanly
        writeRaw("p7_stream_missing_id", """{"illustrationId":"   ","filledRegionIds":["mane"]}""")
        assertNull(repo.loadProgressSummary("p7_stream_missing_id"))

        // 4. Blank file returns null without incrementing parse count
        val parsesBeforeBlank = repo.summaryParseCount
        writeRaw("p7_stream_blank", "   \n\t  ")
        assertNull(repo.loadProgressSummary("p7_stream_blank"))
        assertEquals(parsesBeforeBlank, repo.summaryParseCount)
    }

    @Test
    fun summaryCache_hitsForUnchangedFileAndInvalidatesOnSaveDeleteOrSameLengthRename(): Unit = runBlocking {
        val repo = newRepo()
        val id = "p7_cache_hit"
        val initial = SavedArtwork(
            illustrationId = id,
            regionColors = mapOf("mane" to -34257),
            strokes = emptyList(),
            filledRegionIds = setOf("mane"),
            isCompleted = false,
            lastEditedTimestamp = 1_000L
        )
        writeRaw(id, ArtworkStorageRepository.toJson(initial).toString())

        val first = repo.loadProgressSummary(id)
        assertEquals(1, first?.filledCount)
        assertEquals(1, repo.summaryParseCount)

        // Repeated call on unchanged file hits cache
        val second = repo.loadProgressSummary(id)
        assertEquals(first, second)
        assertEquals(1, repo.summaryParseCount)

        // Save updates cache directly without re-parsing
        val savedV2 = initial.copy(
            regionColors = mapOf("mane" to -34257, "face" to -13766),
            filledRegionIds = setOf("mane", "face"),
            lastEditedTimestamp = 2_000L
        )
        assertTrue(repo.saveArtwork(savedV2))
        val afterSave = repo.loadProgressSummary(id)
        assertEquals(2, afterSave?.filledCount)
        assertEquals(1, repo.summaryParseCount)

        // External atomic rename overwrite with EXACT SAME byte length AND SAME lastModifiedMillis
        val renameId = "p7_cache_rename"
        val v1Json = """{"illustrationId":"$renameId","filledRegionIds":["a"],"isCompleted":false,"lastEditedTimestamp":100}"""
        val v2Json = """{"illustrationId":"$renameId","filledRegionIds":["b"],"isCompleted":true ,"lastEditedTimestamp":100}"""
        assertEquals(v1Json.toByteArray(Charsets.UTF_8).size, v2Json.toByteArray(Charsets.UTF_8).size)

        val targetFile = File(tempDir, "$renameId.json")
        targetFile.writeText(v1Json, Charsets.UTF_8)
        val pinnedMillis = 1_700_000_000_000L
        targetFile.setLastModified(pinnedMillis)

        val loadedV1 = repo.loadProgressSummary(renameId)
        assertEquals(false, loadedV1?.isCompleted)
        val parsesAfterV1 = repo.summaryParseCount

        val replacement = File(tempDir, "$renameId.replacement.tmp")
        replacement.writeText(v2Json, Charsets.UTF_8)
        replacement.setLastModified(pinnedMillis)
        assertTrue(replacement.renameTo(targetFile))

        val loadedV2 = repo.loadProgressSummary(renameId)
        assertEquals(true, loadedV2?.isCompleted)
        assertEquals(parsesAfterV1 + 1, repo.summaryParseCount)

        // Delete removes cache entry and returns null
        assertTrue(repo.deleteArtwork(renameId))
        assertNull(repo.loadProgressSummary(renameId))
    }

    @Test
    fun homeAndWorldSelection_updateImmediatelyForMultipleSavesAndDeletesWithoutLatestSummarySlot() {
        val repo = newRepo()
        val vm = ColorJoyViewModel(app, repo, directDispatcher)
        drainMain()

        val leoId = BabyLionIllustration.ILLUSTRATION_ID
        val pandaId = BabyPandaIllustration.ILLUSTRATION_ID
        val leoRegions = BabyLionIllustration.illustration.fillableRegions.size
        val pandaRegions = BabyPandaIllustration.illustration.fillableRegions.size

        // Render HomeScreen driven solely by viewModel.uiState
        composeRule.setContent {
            val state by vm.uiState.collectAsState()
            ColorJoyTheme {
                HomeScreen(
                    uiState = state,
                    onPlayClick = {},
                    onCategoryClick = {},
                    onSettingsClick = {},
                    onToggleMusic = {},
                    onToggleSound = {},
                    onLeoClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Two rapid saves for different artworks — single-slot latestSummary would lose Leo
        ArtworkSyncBus.notifySaved(
            ArtworkProgressSummary(leoId, filledCount = leoRegions, strokeCount = 0, isCompleted = true, lastEditedTimestamp = 1_000L)
        )
        ArtworkSyncBus.notifySaved(
            ArtworkProgressSummary(pandaId, filledCount = pandaRegions, strokeCount = 0, isCompleted = true, lastEditedTimestamp = 1_001L)
        )
        drainMain()
        composeRule.waitForIdle()

        // Home reflects BOTH completed pages (6/54 stars)
        composeRule.onNodeWithTag("home_progress_summary")
            .assertContentDescriptionEquals("6 of 54 stars earned")

        // Navigate/refresh without bus change does not lose or miss any update
        vm.refreshArtworkProgress()
        drainMain()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_progress_summary")
            .assertContentDescriptionEquals("6 of 54 stars earned")

        // Delete Leo — Home updates immediately to 3/54 stars
        ArtworkSyncBus.notifyDeleted(leoId)
        drainMain()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_progress_summary")
            .assertContentDescriptionEquals("3 of 54 stars earned")
    }

    @Test
    fun worldSelectionScreen_reflectsRapidMultiArtworkUpdatesAndRefreshNavigation() {
        val repo = newRepo()
        val vm = ColorJoyViewModel(app, repo, directDispatcher)
        drainMain()

        val leoId = BabyLionIllustration.ILLUSTRATION_ID
        val dinoId = BabyDinosaurIllustration.ILLUSTRATION_ID
        val leoRegions = BabyLionIllustration.illustration.fillableRegions.size
        val dinoRegions = BabyDinosaurIllustration.illustration.fillableRegions.size

        composeRule.setContent {
            val state by vm.uiState.collectAsState()
            ColorJoyTheme {
                WorldSelectionScreen(
                    uiState = state,
                    onBackClick = {},
                    onWorldClick = {},
                    onSettingsClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Save one page in Animals and one in Dinosaurs back-to-back
        ArtworkSyncBus.notifySaved(
            ArtworkProgressSummary(leoId, filledCount = leoRegions, strokeCount = 0, isCompleted = true, lastEditedTimestamp = 2_000L)
        )
        ArtworkSyncBus.notifySaved(
            ArtworkProgressSummary(dinoId, filledCount = dinoRegions, strokeCount = 0, isCompleted = true, lastEditedTimestamp = 2_001L)
        )
        drainMain()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("world_overall_progress")
            .assertContentDescriptionEquals("6 of 54 stars earned, 2 of 18 pages done")
        composeRule.onNodeWithTag("world_progress_animals")
            .assertContentDescriptionEquals("1 of 5 pages done")

        // First navigation refresh after external bus updates syncs revision cleanly
        vm.refreshArtworkProgress()
        drainMain()
        composeRule.waitForIdle()
        val scansAfterSync = vm.refreshScanCount

        // Subsequent navigation refresh with unchanged bus revision skips redundant disk rescan
        vm.refreshArtworkProgress()
        drainMain()
        composeRule.waitForIdle()
        assertEquals("Unchanged bus revision must skip redundant disk rescan", scansAfterSync, vm.refreshScanCount)
        composeRule.onNodeWithTag("world_overall_progress")
            .assertContentDescriptionEquals("6 of 54 stars earned, 2 of 18 pages done")
    }
}
