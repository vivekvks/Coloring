package com.example.coloring

import androidx.compose.runtime.Immutable

/**
 * Immutable zoom and pan state of the coloring canvas viewport.
 * Coordinates align with Compose graphicsLayer(TransformOrigin.Center) with scale and translation.
 */
@Immutable
data class ViewportState(
    val scale: Float = MIN_SCALE,
    val panX: Float = 0f,
    val panY: Float = 0f
) {
    val isZoomed: Boolean
        get() = scale > MIN_SCALE + 0.02f

    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 4f
    }
}

object ViewportTransform {

    /**
     * Maps a touch coordinate in viewport space to normalized [0f..1f] illustration space.
     * Returns null if canvas size is invalid or if the touch falls outside [0f..1f].
     */
    fun screenToNormalizedOrNull(
        screenX: Float,
        screenY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        viewport: ViewportState
    ): NormalizedPoint? {
        if (!screenX.isFinite() || !screenY.isFinite() ||
            !canvasWidth.isFinite() || !canvasHeight.isFinite() ||
            !viewport.scale.isFinite() || !viewport.panX.isFinite() || !viewport.panY.isFinite()
        ) return null
        if (canvasWidth <= 0f || canvasHeight <= 0f || viewport.scale <= 0f) return null
        val centerX = canvasWidth * 0.5f
        val centerY = canvasHeight * 0.5f

        val localX = centerX + (screenX - centerX - viewport.panX) / viewport.scale
        val localY = centerY + (screenY - centerY - viewport.panY) / viewport.scale

        val nx = localX / canvasWidth
        val ny = localY / canvasHeight
        if (!nx.isFinite() || !ny.isFinite() || nx < 0f || nx > 1f || ny < 0f || ny > 1f) return null
        return NormalizedPoint(nx, ny)
    }

    /**
     * Maps a touch coordinate in viewport space to normalized [0f..1f] space clamped to the artboard.
     * Used during active brush/eraser drags so fast strokes near edges finish smoothly.
     */
    fun screenToNormalizedClamped(
        screenX: Float,
        screenY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        viewport: ViewportState
    ): NormalizedPoint? {
        if (!screenX.isFinite() || !screenY.isFinite() ||
            !canvasWidth.isFinite() || !canvasHeight.isFinite() ||
            !viewport.scale.isFinite() || !viewport.panX.isFinite() || !viewport.panY.isFinite()
        ) return null
        if (canvasWidth <= 0f || canvasHeight <= 0f || viewport.scale <= 0f) return null
        val centerX = canvasWidth * 0.5f
        val centerY = canvasHeight * 0.5f

        val localX = centerX + (screenX - centerX - viewport.panX) / viewport.scale
        val localY = centerY + (screenY - centerY - viewport.panY) / viewport.scale

        val rawNx = localX / canvasWidth
        val rawNy = localY / canvasHeight
        if (!rawNx.isFinite() || !rawNy.isFinite()) return null
        val nx = rawNx.coerceIn(0f, 1f)
        val ny = rawNy.coerceIn(0f, 1f)
        return NormalizedPoint(nx, ny)
    }

    /**
     * Clamps pan offsets so the illustration artboard never leaves the viewport.
     */
    fun clampPan(
        panX: Float,
        panY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        scale: Float
    ): Pair<Float, Float> {
        if (!panX.isFinite() || !panY.isFinite() ||
            !canvasWidth.isFinite() || !canvasHeight.isFinite() || !scale.isFinite()
        ) {
            return 0f to 0f
        }
        if (canvasWidth <= 0f || canvasHeight <= 0f || scale <= ViewportState.MIN_SCALE) {
            return 0f to 0f
        }
        val maxPanX = ((scale - 1f) * canvasWidth) * 0.5f
        val maxPanY = ((scale - 1f) * canvasHeight) * 0.5f
        return panX.coerceIn(-maxPanX, maxPanX) to panY.coerceIn(-maxPanY, maxPanY)
    }

    /**
     * Applies pinch-zoom and pan deltas with focal-point anchoring and clamped boundaries.
     */
    fun transformByGesture(
        current: ViewportState,
        centroidX: Float,
        centroidY: Float,
        panChangeX: Float,
        panChangeY: Float,
        zoomChange: Float,
        canvasWidth: Float,
        canvasHeight: Float
    ): ViewportState {
        if (!centroidX.isFinite() || !centroidY.isFinite() ||
            !panChangeX.isFinite() || !panChangeY.isFinite() ||
            !zoomChange.isFinite() || zoomChange <= 0f ||
            !canvasWidth.isFinite() || !canvasHeight.isFinite() ||
            canvasWidth <= 0f || canvasHeight <= 0f
        ) return current

        val newScale = (current.scale * zoomChange).coerceIn(
            ViewportState.MIN_SCALE,
            ViewportState.MAX_SCALE
        )
        if (newScale <= ViewportState.MIN_SCALE + 0.005f) {
            return ViewportState()
        }

        val scaleRatio = newScale / current.scale
        val centerX = canvasWidth * 0.5f
        val centerY = canvasHeight * 0.5f
        val focalOffsetX = centroidX - centerX
        val focalOffsetY = centroidY - centerY

        val rawPanX = (current.panX - focalOffsetX) * scaleRatio + focalOffsetX + panChangeX
        val rawPanY = (current.panY - focalOffsetY) * scaleRatio + focalOffsetY + panChangeY

        val (clampedX, clampedY) = clampPan(rawPanX, rawPanY, canvasWidth, canvasHeight, newScale)
        return ViewportState(scale = newScale, panX = clampedX, panY = clampedY)
    }

    /**
     * Applies a discrete zoom step (e.g. from accessible zoom buttons) keeping viewport center anchored.
     */
    fun stepZoom(
        current: ViewportState,
        deltaScale: Float,
        canvasWidth: Float,
        canvasHeight: Float
    ): ViewportState {
        if (!deltaScale.isFinite() || !canvasWidth.isFinite() || !canvasHeight.isFinite()) {
            return current
        }
        val newScale = (current.scale + deltaScale).coerceIn(
            ViewportState.MIN_SCALE,
            ViewportState.MAX_SCALE
        )
        if (newScale <= ViewportState.MIN_SCALE + 0.005f) {
            return ViewportState()
        }
        val scaleRatio = if (current.scale > 0f) newScale / current.scale else 1f
        val (clampedX, clampedY) = clampPan(
            panX = current.panX * scaleRatio,
            panY = current.panY * scaleRatio,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            scale = newScale
        )
        return ViewportState(scale = newScale, panX = clampedX, panY = clampedY)
    }
}
