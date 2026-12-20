package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.coloring.BabyLionIllustration
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringDocumentState
import com.example.coloring.ColoringIllustration
import com.example.coloring.ColoringRegion
import com.example.coloring.CurveSegment
import com.example.coloring.DecorativeStroke
import com.example.coloring.FixedAccentShape
import com.example.coloring.IllustrationCatalog
import com.example.coloring.IllustrationCatalogEntry
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import com.example.coloring.RegionMask
import com.example.coloring.ViewportState
import com.example.data.ArtworkProgressSummary
import com.example.data.ArtworkStorageRepository
import com.example.data.ArtworkSyncBus
import com.example.data.ColoringPagePreview
import com.example.data.GameSettings
import com.example.data.OverallProgressSummary
import com.example.data.PageProgressInfo
import com.example.data.ProgressionTracker
import com.example.data.SavedArtwork
import com.example.data.WorldProgressSummary
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.ColorJoyTheme
import com.example.viewmodel.ActiveStrokeBuffer
import com.example.viewmodel.ActiveStrokeState
import com.example.viewmodel.ColorJoyUiState
import com.example.viewmodel.ColorJoyViewModel
import com.example.viewmodel.ColoringStudioUiState
import com.example.viewmodel.RegionReactionEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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
class ComposeStabilityOptimizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var tempDir: File

    private val directDispatcher = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
    }

    private val leoId = BabyLionIllustration.ILLUSTRATION_ID

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        tempDir = File(app.cacheDir, "p10_test_${System.nanoTime()}").apply { mkdirs() }
        ArtworkSyncBus.notifyDeleted(leoId)
    }

    @After
    fun tearDown() {
        ArtworkSyncBus.notifyDeleted(leoId)
        tempDir.deleteRecursively()
    }

    private fun drainMain() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun assertThrowsUnsupported(block: () -> Unit) {
        try {
            block()
            fail("Expected UnsupportedOperationException when attempting to mutate published collection")
        } catch (_: UnsupportedOperationException) {
            // Expected
        }
    }

    @Test
    fun immutableValueModels_preserveStructuralEqualityAndCopySemantics() {
        val summary = ArtworkProgressSummary(leoId, filledCount = 3, strokeCount = 1, isCompleted = false, lastEditedTimestamp = 100L)
        assertEquals(summary, summary.copy())
        assertEquals(ViewportState(scale = 2f, panX = 10f, panY = -5f), ViewportState(scale = 2f, panX = 10f, panY = -5f))
        assertEquals(NormalizedPoint(0.25f, 0.75f), NormalizedPoint(0.25f, 0.75f))
        assertEquals(GameSettings(), GameSettings().copy())
        assertEquals(RegionReactionEvent(1L, "mane", 0.5f, 0.5f, 0xFFFF0000.toInt()), RegionReactionEvent(1L, "mane", 0.5f, 0.5f, 0xFFFF0000.toInt()))
        assertEquals(ActiveStrokeState(pointCount = 3, targetRegionId = "mane", version = 2L), ActiveStrokeState(3, "mane", 2L))
        assertEquals(FixedAccentShape(0.5f, 0.5f, 0.1f, -1), FixedAccentShape(0.5f, 0.5f, 0.1f, -1))
        assertEquals(CurveSegment.LineTo(0.1f, 0.2f), CurveSegment.LineTo(0.1f, 0.2f))
        assertEquals(CurveSegment.QuadTo(0.1f, 0.2f, 0.3f, 0.4f), CurveSegment.QuadTo(0.1f, 0.2f, 0.3f, 0.4f))
        assertEquals(CurveSegment.CubicTo(0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f), CurveSegment.CubicTo(0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f))
    }

    @Test
    fun overallProgressWorldSummaries_areUnmodifiable() {
        val overall = ProgressionTracker.overallProgress(emptyMap())
        assertEquals(4, overall.worldSummaries.size)
        assertThrowsUnsupported {
            @Suppress("UNCHECKED_CAST")
            (overall.worldSummaries as MutableList<WorldProgressSummary>).clear()
        }
    }

    @Test
    fun activeStrokeBufferCommittedPoints_areDetachedAndUnmodifiable() {
        val buffer = ActiveStrokeBuffer()
        val p1 = NormalizedPoint(0.2f, 0.3f)
        val p2 = NormalizedPoint(0.4f, 0.5f)
        buffer.start(targetRegionId = "mane", initialPoint = p1)
        buffer.appendIfUnderLimit(p2, maxPoints = 100)

        val committed = buffer.commitAndClear(requireTargetRegion = true)!!
        assertEquals(listOf(p1, p2), committed.points)

        assertThrowsUnsupported {
            @Suppress("UNCHECKED_CAST")
            (committed.points as MutableList<NormalizedPoint>).add(NormalizedPoint(0.9f, 0.9f))
        }

        // Reusing the buffer for a new stroke must not affect the previously committed point list
        buffer.start(targetRegionId = "face", initialPoint = NormalizedPoint(0.5f, 0.5f))
        buffer.appendIfUnderLimit(NormalizedPoint(0.6f, 0.6f), maxPoints = 100)
        assertEquals(listOf(p1, p2), committed.points)
    }

    @Test
    fun coverageTrackerSets_areUnmodifiableAndIsolatedAcrossUpdates() {
        val illustration = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(illustration, size = 128)
        val tracker = mask.createCoverageTracker()

        // Single-region fill path
        val fillOp = PaintOperation.Fill(opId = 1L, regionId = "mane", colorArgb = 0xFFFF7A2F.toInt())
        val afterFill = tracker.sync(listOf(fillOp))
        assertTrue("mane" in afterFill)
        assertThrowsUnsupported {
            @Suppress("UNCHECKED_CAST")
            (afterFill as MutableSet<String>).add("body")
        }

        // Multi-region stroke path (covers multiple regions with an eraser/brush)
        val stroke = BrushStroke(
            id = 1L,
            points = listOf(
                NormalizedPoint(0.50f, 0.27f),
                NormalizedPoint(0.50f, 0.70f)
            ),
            colorArgb = 0xFF2563EB.toInt(),
            normalizedRadius = 0.08f,
            isEraser = false,
            targetRegionId = null
        )
        val afterStroke = tracker.sync(listOf(fillOp, PaintOperation.Stroke(opId = 2L, stroke = stroke)))
        assertThrowsUnsupported {
            @Suppress("UNCHECKED_CAST")
            (afterStroke as MutableSet<String>).clear()
        }

        // Prior snapshot set must remain unchanged after subsequent sync
        assertEquals(setOf("mane"), afterFill)
        assertTrue(afterStroke.size >= afterFill.size)
    }

    @Test
    fun colorJoyViewModel_publishesUnmodifiableCollectionsAndUpdatesCompose() {
        val repo = ArtworkStorageRepository(tempDir, directDispatcher, null, null)
        val vm = ColorJoyViewModel(app, repo, directDispatcher)
        drainMain()

        val initialState = vm.uiState.value
        assertFalse(
            "WorldCategory.entries must not implement MutableList",
            initialState.worlds is MutableList<*>
        )
        if (initialState.artworkProgressById is MutableMap<*, *>) {
            assertThrowsUnsupported {
                @Suppress("UNCHECKED_CAST")
                (initialState.artworkProgressById as MutableMap<String, ArtworkProgressSummary>).clear()
            }
        }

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

        val leoRegions = BabyLionIllustration.illustration.fillableRegions.size
        ArtworkSyncBus.notifySaved(
            ArtworkProgressSummary(leoId, filledCount = leoRegions, strokeCount = 0, isCompleted = true, lastEditedTimestamp = 1_000L)
        )
        drainMain()
        composeRule.waitForIdle()

        val afterSaveState = vm.uiState.value
        assertThrowsUnsupported {
            @Suppress("UNCHECKED_CAST")
            (afterSaveState.artworkProgressById as MutableMap<String, ArtworkProgressSummary>).remove(leoId)
        }
        composeRule.onNodeWithTag("home_progress_summary")
            .assertContentDescriptionEquals("3 of 54 stars earned")

        ArtworkSyncBus.notifyDeleted(leoId)
        drainMain()
        composeRule.waitForIdle()

        val afterDeleteState = vm.uiState.value
        assertThrowsUnsupported {
            @Suppress("UNCHECKED_CAST")
            (afterDeleteState.artworkProgressById as MutableMap<String, ArtworkProgressSummary>)
                .put(leoId, ArtworkProgressSummary(leoId, 1, 0, false, 2_000L))
        }
        assertTrue(afterDeleteState.artworkProgressById.isEmpty())
    }

    @Test
    fun nestedCollectionModels_preserveExistingEqualityCopyAndCatalogBehavior() {
        val entry = IllustrationCatalog.findEntryById(leoId)!!
        assertEquals(leoId, entry.id)
        assertTrue(entry.previewColors.isNotEmpty())
        assertTrue(entry.illustration.regions.isNotEmpty())

        val doc = ColoringDocumentState(
            illustrationId = leoId,
            regionColors = mapOf("mane" to 0xFFFF7A2F.toInt())
        )
        val copied = doc.copy(lastEditedTimestamp = 42L)
        assertEquals(doc.regionColors, copied.regionColors)
        assertEquals(42L, copied.lastEditedTimestamp)

        val saved = SavedArtwork(
            illustrationId = leoId,
            regionColors = doc.regionColors,
            strokes = emptyList(),
            filledRegionIds = setOf("mane"),
            isCompleted = false,
            lastEditedTimestamp = 42L
        )
        assertEquals(saved, saved.copy())
    }
}
