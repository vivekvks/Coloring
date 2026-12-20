package com.example.viewmodel

import androidx.compose.runtime.Immutable
import com.example.coloring.NormalizedPoint
import java.util.Collections

/**
 * Lightweight immutable signal describing transient active brush/eraser stroke state.
 * Kept separate from [ColoringStudioUiState] and excludes the backing point list so
 * high-frequency pointer moves never copy growing lists or trigger screen recomposition.
 */
@Immutable
data class ActiveStrokeState(
    val pointCount: Int = 0,
    val targetRegionId: String? = null,
    val version: Long = 0L
) {
    val isActive: Boolean get() = pointCount > 0
}

/**
 * Thread-safe reusable point buffer for transient pointer-movement state.
 * Appending is amortized O(1); committing detaches a single immutable copy O(n).
 */
internal class ActiveStrokeBuffer(
    initialCapacity: Int = INITIAL_CAPACITY
) {
    private val lock = Any()
    private val points = ArrayList<NormalizedPoint>(initialCapacity)
    private val readOnlyView: List<NormalizedPoint> = Collections.unmodifiableList(points)
    private var targetRegionId: String? = null
    private var version: Long = 0L

    val currentTargetRegionId: String?
        get() = synchronized(lock) { targetRegionId }

    val pointCount: Int
        get() = synchronized(lock) { points.size }

    val snapshot: ActiveStrokeState
        get() = synchronized(lock) {
            ActiveStrokeState(
                pointCount = points.size,
                targetRegionId = targetRegionId,
                version = version
            )
        }

    fun lastPointOrNull(): NormalizedPoint? = synchronized(lock) {
        if (points.isEmpty()) null else points[points.size - 1]
    }

    fun start(targetRegionId: String?, initialPoint: NormalizedPoint): ActiveStrokeState =
        synchronized(lock) {
            points.clear()
            points.add(initialPoint)
            this.targetRegionId = targetRegionId
            version++
            ActiveStrokeState(
                pointCount = points.size,
                targetRegionId = targetRegionId,
                version = version
            )
        }

    /**
     * Appends [point] if the buffer is active and currently holds fewer than [maxPoints].
     * Returns the updated [ActiveStrokeState], or null if ignored.
     */
    fun appendIfUnderLimit(
        point: NormalizedPoint,
        maxPoints: Int
    ): ActiveStrokeState? = synchronized(lock) {
        if (points.isEmpty() || points.size >= maxPoints) return null
        points.add(point)
        version++
        ActiveStrokeState(
            pointCount = points.size,
            targetRegionId = targetRegionId,
            version = version
        )
    }

    /**
     * Clears the transient buffer. Returns a new [ActiveStrokeState] only when state changed.
     */
    fun clearIfActive(): ActiveStrokeState? = synchronized(lock) {
        if (points.isEmpty() && targetRegionId == null) return null
        points.clear()
        targetRegionId = null
        version++
        ActiveStrokeState(
            pointCount = 0,
            targetRegionId = null,
            version = version
        )
    }

    /**
     * Detaches a single immutable copy of buffered points for committing to a BrushStroke
     * and clears the transient buffer atomically.
     */
    fun commitAndClear(requireTargetRegion: Boolean): CommittedStroke? = synchronized(lock) {
        val currentTarget = targetRegionId
        if (points.isEmpty() || (requireTargetRegion && currentTarget == null)) {
            if (points.isNotEmpty() || currentTarget != null) {
                points.clear()
                targetRegionId = null
                version++
            }
            return null
        }
        val detachedPoints = ArrayList<NormalizedPoint>(points.size)
        detachedPoints.addAll(points)
        points.clear()
        targetRegionId = null
        version++
        CommittedStroke(
            targetRegionId = currentTarget,
            points = Collections.unmodifiableList(detachedPoints),
            clearedState = ActiveStrokeState(
                pointCount = 0,
                targetRegionId = null,
                version = version
            )
        )
    }

    /**
     * Reads buffered points safely under the lock without allocating or copying.
     */
    fun readPoints(block: (List<NormalizedPoint>) -> Unit) {
        synchronized(lock) {
            block(readOnlyView)
        }
    }

    data class CommittedStroke(
        val targetRegionId: String?,
        val points: List<NormalizedPoint>,
        val clearedState: ActiveStrokeState
    )

    companion object {
        const val INITIAL_CAPACITY = 256
    }
}
