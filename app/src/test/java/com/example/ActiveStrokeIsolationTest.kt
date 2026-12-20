package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.coloring.BabyDinosaurIllustration
import com.example.coloring.BabyPandaIllustration
import com.example.coloring.BrushSizePreset
import com.example.coloring.ColoringTool
import com.example.coloring.NormalizedPoint
import com.example.data.ArtworkStorageRepository
import com.example.coloring.StudioUxRules
import com.example.viewmodel.ActiveStrokeState
import com.example.viewmodel.ColoringStudioViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Robolectric tests verifying P3 active-stroke isolation, lifecycle cleanup,
 * 2,500-point stroke integrity, eraser/pinch-zoom arbitration, and recomposition counts.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ActiveStrokeIsolationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun waitForLoaded(vm: ColoringStudioViewModel) {
        repeat(100) {
            shadowOf(Looper.getMainLooper()).idle()
            if (!vm.uiState.value.isLoading && vm.uiState.value.isMaskReady) return
            Thread.sleep(10)
        }
        error("Timed out waiting for ColoringStudioViewModel to load")
    }

    @Test
    fun stroke2500Points_neverEmitsUiStateDuringMoves_andUndoRedoPreservesExactPoints(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val illustration = BabyPandaIllustration.illustration
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(illustration.id)

        val vm = ColoringStudioViewModel(app, illustration.id)
        waitForLoaded(vm)

        val targetRegion = illustration.fillableRegions.first()
        vm.selectTool(ColoringTool.BRUSH)
        vm.selectBrushSize(BrushSizePreset.MEDIUM)
        vm.selectColor(Color(0xFF1E88E5))

        val collectScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var uiStateEmissions = 0
        var activeStrokeEmissions = 0
        var isPaintingEmissions = 0

        val uiJob = collectScope.launch { vm.uiState.collect { uiStateEmissions++ } }
        val activeJob = collectScope.launch { vm.activeStrokeState.collect { activeStrokeEmissions++ } }
        val paintingJob = collectScope.launch { vm.isActivelyPainting.collect { isPaintingEmissions++ } }

        // Reset counters after initial StateFlow replay
        uiStateEmissions = 0
        activeStrokeEmissions = 0
        isPaintingEmissions = 0

        val startX = targetRegion.samplePoint.first
        val startY = targetRegion.samplePoint.second
        vm.onStrokeStart(startX, startY)
        assertEquals(0, uiStateEmissions)
        assertEquals(1, activeStrokeEmissions)
        assertEquals(1, isPaintingEmissions)
        assertTrue(vm.isActivelyPainting.value)
        assertEquals(targetRegion.id, vm.activeStrokeState.value.targetRegionId)

        // Generate 2,600 spaced moves oscillating inside the region bounds (spacing > 0.0032f)
        val expectedPoints = ArrayList<NormalizedPoint>(2500)
        expectedPoints.add(NormalizedPoint(startX, startY))
        var curX = startX
        var curY = startY
        for (i in 1 until 2600) {
            val dx = if (i % 2 == 1) 0.005f else -0.005f
            val dy = if ((i / 2) % 2 == 0) 0.004f else -0.004f
            curX = (curX + dx).coerceIn(0f, 1f)
            curY = (curY + dy).coerceIn(0f, 1f)
            vm.onStrokeMove(curX, curY)
            if (i < 2500) {
                expectedPoints.add(NormalizedPoint(curX, curY))
            }
        }

        // CRITICAL P3 ASSERTIONS: zero ColoringStudioUiState emissions, zero extra isActivelyPainting flips
        assertEquals("uiState must NOT emit during onStrokeMove", 0, uiStateEmissions)
        assertEquals("isActivelyPainting must NOT emit during onStrokeMove", 1, isPaintingEmissions)
        assertEquals(2500, activeStrokeEmissions)
        assertEquals(ColoringStudioViewModel.MAX_POINTS_PER_STROKE, vm.activeStrokeState.value.pointCount)

        // Commit stroke
        vm.onStrokeEnd()
        assertEquals(1, uiStateEmissions)
        assertFalse(vm.activeStrokeState.value.isActive)
        assertEquals(0, vm.activeStrokeState.value.pointCount)
        assertFalse(vm.isActivelyPainting.value)
        assertEquals(2, isPaintingEmissions)

        val committedStroke = vm.uiState.value.document.strokes.single()
        assertEquals(targetRegion.id, committedStroke.targetRegionId)
        assertEquals(2500, committedStroke.points.size)
        assertEquals(expectedPoints, committedStroke.points)

        // Undo & Redo preserve exact 2,500-point stroke
        vm.undo()
        assertTrue(vm.uiState.value.document.strokes.isEmpty())
        vm.redo()
        assertEquals(expectedPoints, vm.uiState.value.document.strokes.single().points)

        uiJob.cancel()
        activeJob.cancel()
        paintingJob.cancel()
        collectScope.cancel()
        repo.deleteArtwork(illustration.id)
    }

    @Test
    fun eraserPinchZoomCancellationAndHistoryActions_cleanUpTransientStrokeState(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val illustration = BabyDinosaurIllustration.illustration
        val repo = ArtworkStorageRepository(app)
        repo.deleteArtwork(illustration.id)

        val vm = ColoringStudioViewModel(app, illustration.id)
        waitForLoaded(vm)

        val region = illustration.fillableRegions.first()
        val (ax, ay) = region.samplePoint

        // Fill region so eraser has paint to erase
        vm.selectTool(ColoringTool.BUCKET)
        vm.selectColor(Color(0xFFE53935))
        assertTrue(vm.onBucketTap(ax, ay))

        // Eraser move must not emit uiState or flip isActivelyPainting
        val collectScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var uiMoves = 0
        val uiJob = collectScope.launch { vm.uiState.collect { uiMoves++ } }
        uiMoves = 0

        vm.selectTool(ColoringTool.ERASER)
        assertEquals(1, uiMoves)
        uiMoves = 0

        vm.onStrokeStart(ax, ay)
        vm.onStrokeMove(ax + 0.01f, ay)
        vm.onStrokeMove(ax + 0.02f, ay + 0.01f)
        assertEquals(0, uiMoves)
        assertFalse(vm.isActivelyPainting.value)
        assertEquals(3, vm.activeStrokeState.value.pointCount)
        vm.onStrokeEnd()
        assertEquals(0, vm.activeStrokeState.value.pointCount)
        assertEquals(1, vm.uiState.value.document.strokes.size)
        assertTrue(vm.uiState.value.document.strokes.single().isEraser)

        // Brush quick-tap dab commits 1 point cleanly
        vm.selectTool(ColoringTool.BRUSH)
        vm.onStrokeStart(ax, ay)
        vm.onStrokeEnd()
        assertEquals(2, vm.uiState.value.document.strokes.size)
        assertEquals(1, vm.uiState.value.document.strokes.last().points.size)
        assertFalse(vm.activeStrokeState.value.isActive)

        // Multi-touch pinch-zoom arbitration cancels active stroke cleanly
        vm.onStrokeStart(ax, ay)
        vm.onStrokeMove(ax + 0.01f, ay)
        assertTrue(vm.activeStrokeState.value.isActive)
        val action = StudioUxRules.resolveBrushGestureAction(
            activePointerCount = 2,
            isMultiTouch = true,
            strokeStarted = true,
            movedPastDragThreshold = true,
            hasPendingStart = false
        )
        assertEquals(StudioUxRules.BrushGestureAction.CANCEL_FOR_GESTURE, action)
        vm.onStrokeCancel()
        assertFalse(vm.activeStrokeState.value.isActive)
        assertFalse(vm.isActivelyPainting.value)
        assertEquals(2, vm.uiState.value.document.strokes.size)

        // Interruption by tool switch, undo, redo, and clearCanvas all clean transient buffer
        vm.onStrokeStart(ax, ay)
        assertTrue(vm.activeStrokeState.value.isActive)
        vm.selectTool(ColoringTool.BUCKET)
        assertFalse(vm.activeStrokeState.value.isActive)

        vm.selectTool(ColoringTool.BRUSH)
        vm.onStrokeStart(ax, ay)
        vm.undo()
        assertFalse(vm.activeStrokeState.value.isActive)
        assertFalse(vm.isActivelyPainting.value)

        vm.onStrokeStart(ax, ay)
        vm.redo()
        assertFalse(vm.activeStrokeState.value.isActive)

        vm.onStrokeStart(ax, ay)
        vm.clearCanvas()
        assertFalse(vm.activeStrokeState.value.isActive)
        assertFalse(vm.isActivelyPainting.value)

        uiJob.cancel()
        collectScope.cancel()
        repo.deleteArtwork(illustration.id)
    }

    @Test
    fun recompositionIsolation_unrelatedPanelsDoNotRecomposeDuring200PointerMoves() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val illustration = BabyPandaIllustration.illustration
        val vm = ColoringStudioViewModel(app, illustration.id)
        waitForLoaded(vm)

        val region = illustration.fillableRegions.first()
        vm.selectTool(ColoringTool.BRUSH)
        vm.selectColor(Color(0xFFFFB300))

        var topBarRecompositions = 0
        var utilityBarRecompositions = 0
        var bottomDockRecompositions = 0
        var artboardRecompositions = 0
        var paintLayerRecompositions = 0
        var canvasDraws = 0
        var lastDrawnPointCount = 0
        var hostView: android.view.View? = null

        @Composable
        fun TestTopBar(count: Int) {
            SideEffect { topBarRecompositions++ }
            androidx.compose.foundation.layout.Box(Modifier.size(1.dp))
        }

        @Composable
        fun TestUtilityBar(zoomed: Boolean) {
            SideEffect { utilityBarRecompositions++ }
            androidx.compose.foundation.layout.Box(Modifier.size(1.dp))
        }

        @Composable
        fun TestBottomDock(tool: ColoringTool) {
            SideEffect { bottomDockRecompositions++ }
            androidx.compose.foundation.layout.Box(Modifier.size(1.dp))
        }

        @Composable
        fun TestPaintLayer(
            activeStrokeFlow: StateFlow<ActiveStrokeState>,
            readPoints: ((List<NormalizedPoint>) -> Unit) -> Unit
        ) {
            SideEffect { paintLayerRecompositions++ }
            val activeStrokeState = activeStrokeFlow.collectAsStateWithLifecycle()
            val path = Path()
            Canvas(modifier = Modifier.size(100.dp)) {
                val stroke = activeStrokeState.value
                canvasDraws++
                lastDrawnPointCount = stroke.pointCount
                if (stroke.pointCount > 0) {
                    readPoints { pts ->
                        path.reset()
                        if (pts.isNotEmpty()) {
                            path.moveTo(pts[0].x * size.width, pts[0].y * size.height)
                            for (i in 1 until pts.size) {
                                path.lineTo(pts[i].x * size.width, pts[i].y * size.height)
                            }
                        }
                    }
                }
            }
        }

        composeRule.setContent {
            hostView = androidx.compose.ui.platform.LocalView.current
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            val isPainting by vm.isActivelyPainting.collectAsStateWithLifecycle()
            Column {
                TestTopBar(uiState.filledRegionCount)
                TestUtilityBar(uiState.viewport.isZoomed)
                TestBottomDock(uiState.selectedTool)
                SideEffect { artboardRecompositions++ }
                // Use isPainting in a read to match ColoringStudioScreen's real subscription
                if (isPainting) {
                    TestPaintLayer(vm.activeStrokeState, vm::readActiveStrokePoints)
                } else {
                    TestPaintLayer(vm.activeStrokeState, vm::readActiveStrokePoints)
                }
            }
        }
        val offscreenBitmap = android.graphics.Bitmap.createBitmap(200, 200, android.graphics.Bitmap.Config.ARGB_8888)
        val offscreenCanvas = android.graphics.Canvas(offscreenBitmap)
        fun pumpFrameAndDraw() {
            composeRule.waitForIdle()
            composeRule.runOnUiThread {
                hostView?.draw(offscreenCanvas)
            }
            composeRule.waitForIdle()
        }
        pumpFrameAndDraw()

        // Start stroke and let the single false->true isActivelyPainting transition settle
        val (sx, sy) = region.samplePoint
        vm.onStrokeStart(sx, sy)
        pumpFrameAndDraw()

        val topBefore = topBarRecompositions
        val utilBefore = utilityBarRecompositions
        val dockBefore = bottomDockRecompositions
        val artBefore = artboardRecompositions
        val layerBefore = paintLayerRecompositions
        val drawsBefore = canvasDraws

        // 200 continuous pointer moves — pump frames and draw periodically so Canvas actually redraws
        var cx = sx
        var cy = sy
        for (i in 1..200) {
            cx = (cx + if (i % 2 == 1) 0.005f else -0.005f).coerceIn(0f, 1f)
            cy = (cy + if ((i / 2) % 2 == 0) 0.004f else -0.004f).coerceIn(0f, 1f)
            vm.onStrokeMove(cx, cy)
            if (i % 20 == 0) {
                pumpFrameAndDraw()
            }
        }
        pumpFrameAndDraw()
        offscreenBitmap.recycle()

        val topDelta = topBarRecompositions - topBefore
        val utilDelta = utilityBarRecompositions - utilBefore
        val dockDelta = bottomDockRecompositions - dockBefore
        val artDelta = artboardRecompositions - artBefore
        val layerDelta = paintLayerRecompositions - layerBefore
        val drawDelta = canvasDraws - drawsBefore

        println(
            "RECOMPOSITION [200 pointer moves]: " +
                "topBar=$topDelta, utilityBar=$utilDelta, bottomDock=$dockDelta, " +
                "artboard=$artDelta, paintLayer=$layerDelta, canvasDraws=$drawDelta, " +
                "lastDrawnPointCount=$lastDrawnPointCount"
        )

        assertEquals(0, topDelta)
        assertEquals(0, utilDelta)
        assertEquals(0, dockDelta)
        assertEquals(0, artDelta)
        assertEquals(0, layerDelta)
        assertTrue("Expected Canvas to redraw during active stroke moves (was $drawDelta)", drawDelta > 0)
        assertEquals(201, lastDrawnPointCount)

        vm.onStrokeCancel()
    }
}
