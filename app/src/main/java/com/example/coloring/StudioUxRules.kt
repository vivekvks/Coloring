package com.example.coloring

/**
 * Pure interaction rules for Coloring Studio UX polish.
 * Kept Android-free so gesture arbitration, clear-safety, viewport reset, and
 * swatch checkmark contrast rules are directly unit-testable on the JVM.
 */
object StudioUxRules {

    const val CLEAR_ARM_TIMEOUT_MS: Long = 3500L
    const val STROKE_DRAG_SLOP_FACTOR: Float = 0.45f
    private const val BRIGHT_LUMINANCE_THRESHOLD = 0.58f

    enum class ClearActionOutcome {
        IGNORED,
        ARMED,
        CLEAR_CONFIRMED
    }

    enum class BrushGestureAction {
        WAIT,
        START_DRAG,
        COMMIT_SINGLE_DAB,
        CANCEL_FOR_GESTURE
    }

    /**
     * Returns true when a color swatch is bright enough to require a dark checkmark
     * icon for clear visual contrast.
     */
    fun usesDarkCheckmark(colorArgb: Int): Boolean {
        val r = ((colorArgb ushr 16) and 0xFF) / 255f
        val g = ((colorArgb ushr 8) and 0xFF) / 255f
        val b = (colorArgb and 0xFF) / 255f
        val luminance = 0.299f * r + 0.587f * g + 0.114f * b
        return luminance > BRIGHT_LUMINANCE_THRESHOLD
    }

    /**
     * Returns true only when resetting the viewport would change zoom or pan.
     */
    fun canResetViewport(viewport: ViewportState): Boolean {
        return viewport.isZoomed || viewport.panX != 0f || viewport.panY != 0f
    }

    /**
     * Two-step Clear Canvas guard to prevent accidental single-tap wipes.
     */
    fun nextClearAction(isArmed: Boolean, hasCanvasContent: Boolean): ClearActionOutcome {
        if (!hasCanvasContent) return ClearActionOutcome.IGNORED
        return if (isArmed) ClearActionOutcome.CLEAR_CONFIRMED else ClearActionOutcome.ARMED
    }

    /**
     * Decides when a Brush/Eraser gesture should begin drawing so pinch-to-zoom
     * never leaves an accidental dot or fires a premature sound on finger 1.
     */
    fun resolveBrushGestureAction(
        activePointerCount: Int,
        isMultiTouch: Boolean,
        strokeStarted: Boolean,
        movedPastDragThreshold: Boolean,
        hasPendingStart: Boolean
    ): BrushGestureAction {
        if (activePointerCount >= 2) {
            return if (strokeStarted || hasPendingStart) {
                BrushGestureAction.CANCEL_FOR_GESTURE
            } else {
                BrushGestureAction.WAIT
            }
        }
        if (activePointerCount == 0) {
            return when {
                isMultiTouch -> BrushGestureAction.CANCEL_FOR_GESTURE
                !strokeStarted && hasPendingStart -> BrushGestureAction.COMMIT_SINGLE_DAB
                else -> BrushGestureAction.WAIT
            }
        }
        if (isMultiTouch) {
            return BrushGestureAction.WAIT
        }
        return if (!strokeStarted && hasPendingStart && movedPastDragThreshold) {
            BrushGestureAction.START_DRAG
        } else {
            BrushGestureAction.WAIT
        }
    }
}
