package com.example

import androidx.compose.ui.graphics.toArgb
import com.example.coloring.ColoringPalette
import com.example.coloring.StudioUxRules
import com.example.coloring.ViewportState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit tests for Coloring Studio UX interaction rules:
 * checkmark luminance contrast, viewport reset availability, two-tap Clear Canvas
 * safety, and pinch-safe Brush/Eraser gesture arbitration.
 */
class StudioUxRulesTest {

    @Test
    fun swatchCheckmarkContrast_picksDarkCheckOnBrightColorsAndWhiteOnDeepColors() {
        val byName = ColoringPalette.colors.toMap()
        assertEquals(16, byName.size)

        // Bright pastel colors must use dark checkmark for readable contrast
        listOf("Cream Puff", "Sunny Gold", "Warm Honey", "Mint Meadow", "Sky Lagoon").forEach { name ->
            val color = byName.getValue(name)
            assertTrue(
                "Expected dark checkmark for bright swatch '$name'",
                StudioUxRules.usesDarkCheckmark(color.toArgb())
            )
        }

        // Deep saturated colors must use white checkmark
        listOf("Ocean Blue", "Grape Berry", "Cinnamon", "Cocoa Brown", "Ruby Red", "Leaf Green", "Berry Pink").forEach { name ->
            val color = byName.getValue(name)
            assertFalse(
                "Expected white checkmark for dark swatch '$name'",
                StudioUxRules.usesDarkCheckmark(color.toArgb())
            )
        }
    }

    @Test
    fun canResetViewport_enabledOnlyWhenZoomedOrPanned() {
        assertFalse(StudioUxRules.canResetViewport(ViewportState()))
        assertFalse(StudioUxRules.canResetViewport(ViewportState(scale = 1.01f, panX = 0f, panY = 0f)))
        assertTrue(StudioUxRules.canResetViewport(ViewportState(scale = 1.5f, panX = 0f, panY = 0f)))
        assertTrue(StudioUxRules.canResetViewport(ViewportState(scale = 1f, panX = 24f, panY = 0f)))
        assertTrue(StudioUxRules.canResetViewport(ViewportState(scale = 1f, panX = 0f, panY = -12f)))
    }

    @Test
    fun clearCanvasGuard_requiresTwoDeliberateTapsWhenCanvasHasContent() {
        // Empty canvas never arms or clears
        assertEquals(
            StudioUxRules.ClearActionOutcome.IGNORED,
            StudioUxRules.nextClearAction(isArmed = false, hasCanvasContent = false)
        )
        assertEquals(
            StudioUxRules.ClearActionOutcome.IGNORED,
            StudioUxRules.nextClearAction(isArmed = true, hasCanvasContent = false)
        )

        // First tap on non-empty canvas arms confirmation; second tap clears
        assertEquals(
            StudioUxRules.ClearActionOutcome.ARMED,
            StudioUxRules.nextClearAction(isArmed = false, hasCanvasContent = true)
        )
        assertEquals(
            StudioUxRules.ClearActionOutcome.CLEAR_CONFIRMED,
            StudioUxRules.nextClearAction(isArmed = true, hasCanvasContent = true)
        )
    }

    @Test
    fun brushGestureArbitration_preventsAccidentalDotsOnPinchWhilePreservingDabsAndDrags() {
        // Touch down (before drag threshold, 1 pointer) waits silently
        assertEquals(
            StudioUxRules.BrushGestureAction.WAIT,
            StudioUxRules.resolveBrushGestureAction(
                activePointerCount = 1,
                isMultiTouch = false,
                strokeStarted = false,
                movedPastDragThreshold = false,
                hasPendingStart = true
            )
        )

        // Second finger lands before dragging -> cancels pending start for pinch-zoom without drawing
        assertEquals(
            StudioUxRules.BrushGestureAction.CANCEL_FOR_GESTURE,
            StudioUxRules.resolveBrushGestureAction(
                activePointerCount = 2,
                isMultiTouch = true,
                strokeStarted = false,
                movedPastDragThreshold = false,
                hasPendingStart = true
            )
        )

        // Second finger lands mid-stroke -> cancels active stroke cleanly
        assertEquals(
            StudioUxRules.BrushGestureAction.CANCEL_FOR_GESTURE,
            StudioUxRules.resolveBrushGestureAction(
                activePointerCount = 2,
                isMultiTouch = true,
                strokeStarted = true,
                movedPastDragThreshold = true,
                hasPendingStart = false
            )
        )

        // Single finger drags past threshold -> begins stroke immediately
        assertEquals(
            StudioUxRules.BrushGestureAction.START_DRAG,
            StudioUxRules.resolveBrushGestureAction(
                activePointerCount = 1,
                isMultiTouch = false,
                strokeStarted = false,
                movedPastDragThreshold = true,
                hasPendingStart = true
            )
        )

        // Quick single-finger release (no 2nd finger) -> commits single paint/erase dab
        assertEquals(
            StudioUxRules.BrushGestureAction.COMMIT_SINGLE_DAB,
            StudioUxRules.resolveBrushGestureAction(
                activePointerCount = 0,
                isMultiTouch = false,
                strokeStarted = false,
                movedPastDragThreshold = false,
                hasPendingStart = true
            )
        )

        // Releasing after a pinch gesture never commits a dab
        assertEquals(
            StudioUxRules.BrushGestureAction.CANCEL_FOR_GESTURE,
            StudioUxRules.resolveBrushGestureAction(
                activePointerCount = 0,
                isMultiTouch = true,
                strokeStarted = false,
                movedPastDragThreshold = false,
                hasPendingStart = true
            )
        )
    }
}
