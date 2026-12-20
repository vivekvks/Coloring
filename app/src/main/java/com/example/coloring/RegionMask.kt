package com.example.coloring

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Resolution-independent pixel mask rasterized off the UI thread from enclosed region paths.
 * Values in [mask]:
 *  -  0 : Unfillable outside background
 *  - -1 : Sealed outline boundary barrier (prevents paint bucket leakage across borders)
 *  - 1..N : 1-based index into [regionIds]
 */
class RegionMask private constructor(
    val illustrationId: String,
    val size: Int,
    private val regionIds: List<String>,
    private val mask: IntArray,
    private val fillableIds: Set<String>,
    fixedAccents: List<FixedAccentShape> = emptyList()
) {
    private val coverageGridSize: Int = min(size, COVERAGE_GRID_MAX_SIZE).coerceAtLeast(1)
    private val coverageRegionIdx: IntArray
    private val regionTotalCells: IntArray
    private val regionIndexById: Map<String, Int> = regionIds.withIndex().associate { (index, id) -> id to index }
    private val regionCellsByIndex: Array<IntArray>

    init {
        val gSize = coverageGridSize
        val grid = IntArray(gSize * gSize) { -1 }
        val totals = IntArray(regionIds.size)
        val accentCount = fixedAccents.size
        val accentCx = FloatArray(accentCount)
        val accentCy = FloatArray(accentCount)
        val accentRSq = FloatArray(accentCount)
        for (i in 0 until accentCount) {
            val accent = fixedAccents[i]
            accentCx[i] = accent.cx
            accentCy[i] = accent.cy
            accentRSq[i] = accent.radius * accent.radius
        }
        for (gy in 0 until gSize) {
            val ny = (gy + 0.5f) / gSize
            val sy = (ny * size).toInt().coerceIn(0, size - 1)
            val maskRow = sy * size
            val gridRow = gy * gSize
            for (gx in 0 until gSize) {
                val nx = (gx + 0.5f) / gSize
                val sx = (nx * size).toInt().coerceIn(0, size - 1)
                val code = mask[maskRow + sx]
                if (code > 0) {
                    val idx = code - 1
                    if (idx in regionIds.indices && regionIds[idx] in fillableIds) {
                        var isOccludedByAccent = false
                        for (i in 0 until accentCount) {
                            val dx = nx - accentCx[i]
                            val dy = ny - accentCy[i]
                            if (dx * dx + dy * dy <= accentRSq[i]) {
                                isOccludedByAccent = true
                                break
                            }
                        }
                        if (!isOccludedByAccent) {
                            grid[gridRow + gx] = idx
                            totals[idx]++
                        }
                    }
                }
            }
        }
        coverageRegionIdx = grid
        regionTotalCells = totals

        val cellBuckets = Array(regionIds.size) { rIdx -> IntArray(totals[rIdx]) }
        val writeOffsets = IntArray(regionIds.size)
        for (cellIdx in grid.indices) {
            val rIdx = grid[cellIdx]
            if (rIdx >= 0) {
                cellBuckets[rIdx][writeOffsets[rIdx]++] = cellIdx
            }
        }
        regionCellsByIndex = cellBuckets
    }

    /**
     * Looks up the fillable region ID at normalized coordinates [nx, ny] in [0f..1f].
     * Returns null if tapping outside the illustration, on background, or on a black outline border.
     */
    fun lookupRegionId(nx: Float, ny: Float): String? {
        if (!nx.isFinite() || !ny.isFinite()) return null
        if (nx < 0f || nx >= 1f || ny < 0f || ny >= 1f) return null
        val px = (nx * size).toInt().coerceIn(0, size - 1)
        val py = (ny * size).toInt().coerceIn(0, size - 1)
        val code = mask[py * size + px]
        if (code <= 0) return null
        return regionIds.getOrNull(code - 1)
    }

    /**
     * Returns the raw mask code at normalized coordinates (0 = background, -1 = boundary, 1..N = region).
     */
    fun rawCodeAt(nx: Float, ny: Float): Int {
        if (!nx.isFinite() || !ny.isFinite()) return 0
        if (nx < 0f || nx >= 1f || ny < 0f || ny >= 1f) return 0
        val px = (nx * size).toInt().coerceIn(0, size - 1)
        val py = (ny * size).toInt().coerceIn(0, size - 1)
        return mask[py * size + px]
    }

    /**
     * Unified coverage evaluator across both Paint Bucket fills and Brush/Eraser strokes.
     * Evaluates operations in chronological order so erasing removes both brush-painted
     * and bucket-filled content consistently.
     */
    fun computeCoveredRegionIds(
        regionColors: Map<String, Int>,
        strokes: List<BrushStroke>,
        paintOperations: List<PaintOperation> = emptyList(),
        threshold: Float = DEFAULT_BRUSH_COVERAGE_THRESHOLD
    ): Set<String> {
        if (paintOperations.isEmpty() && regionColors.isEmpty() && strokes.isEmpty()) {
            return emptySet()
        }
        val fractions = computeCoverageFractions(regionColors, strokes, paintOperations)
        val safeThreshold = threshold.coerceIn(0.05f, 1f)
        val result = mutableSetOf<String>()
        for ((regionId, fraction) in fractions) {
            if (fraction >= safeThreshold) {
                result.add(regionId)
            }
        }
        return result
    }

    fun computeCoverageFractions(
        regionColors: Map<String, Int>,
        strokes: List<BrushStroke>,
        paintOperations: List<PaintOperation> = emptyList()
    ): Map<String, Float> {
        val ops: List<PaintOperation> = if (paintOperations.isNotEmpty()) {
            paintOperations
        } else {
            if (regionColors.isEmpty() && strokes.isEmpty()) return emptyMap()
            var nextId = 1L
            val fallback = ArrayList<PaintOperation>(regionColors.size + strokes.size)
            for ((regionId, colorArgb) in regionColors) {
                fallback.add(PaintOperation.Fill(opId = nextId++, regionId = regionId, colorArgb = colorArgb))
            }
            for (stroke in strokes) {
                fallback.add(PaintOperation.Stroke(opId = nextId++, stroke = stroke))
            }
            fallback
        }

        val gSize = coverageGridSize
        val painted = BooleanArray(gSize * gSize)
        val gridFloat = gSize.toFloat()

        for (op in ops) {
            applyOperationToGrid(
                op = op,
                painted = painted,
                gridSize = gSize,
                gridFloat = gridFloat,
                coveredCounts = null,
                touchedRegions = null
            )
        }

        val coveredCounts = IntArray(regionIds.size)
        for (i in painted.indices) {
            if (painted[i]) {
                val rIdx = coverageRegionIdx[i]
                if (rIdx >= 0) {
                    coveredCounts[rIdx]++
                }
            }
        }

        val fractions = HashMap<String, Float>(regionIds.size)
        for (idx in regionIds.indices) {
            val total = regionTotalCells[idx]
            val id = regionIds[idx]
            if (total > 0 && id in fillableIds) {
                fractions[id] = coveredCounts[idx].toFloat() / total.toFloat()
            }
        }
        return fractions
    }

    fun createCoverageTracker(
        threshold: Float = DEFAULT_BRUSH_COVERAGE_THRESHOLD
    ): CoverageTracker = CoverageTracker(threshold)

    /**
     * Stateful incremental evaluator mirroring [computeCoverageFractions] bit-for-bit.
     * - Exact appends (bucket fill, brush stroke, eraser stroke, redo) process only new ops.
     * - Compact packed-bitset checkpoints (3.2 KB each for 160x160) keep undo replays bounded.
     * - Pre-clear snapshots make Clear -> Undo instant without a full-history replay.
     * Not thread-safe on its own: keep one tracker confined to a single thread and swap in
     * freshly rebuilt trackers from background dispatchers using document revision guards.
     */
    inner class CoverageTracker internal constructor(
        threshold: Float = DEFAULT_BRUSH_COVERAGE_THRESHOLD
    ) {
        private val safeThreshold: Float = threshold.coerceIn(0.05f, 1f)
        private val gSize: Int = coverageGridSize
        private val gridFloat: Float = gSize.toFloat()
        private val painted: BooleanArray = BooleanArray(gSize * gSize)
        private val coveredCounts: IntArray = IntArray(regionIds.size)
        private val touchedRegions: BooleanArray = BooleanArray(regionIds.size)
        private val appliedOps: ArrayList<PaintOperation> = ArrayList()
        private val checkpoints: ArrayList<CoverageCheckpoint> = ArrayList()
        private val preClearSnapshots: ArrayDeque<PreClearSnapshot> = ArrayDeque()

        var coveredRegionIds: Set<String> = emptySet()
            private set

        internal var fullRebuildCount: Int = 0
            private set
        internal var incrementalOpCount: Int = 0
            private set
        internal var checkpointRestoreCount: Int = 0
            private set
        internal var preClearRestoreCount: Int = 0
            private set

        fun estimateOpsToSync(ops: List<PaintOperation>): Int {
            if (ops.isEmpty()) return 0
            val curSize = appliedOps.size
            val commonPrefix = commonPrefixLength(ops)
            if (ops.size == curSize && commonPrefix == curSize) return 0
            if (curSize == 0 && findMatchingPreClearSnapshotIndex(ops) >= 0) return 0
            if (ops.size > curSize && commonPrefix == curSize) return ops.size - curSize
            val bestCheckpoint = findBestCheckpoint(commonPrefix, ops.size)
            return if (bestCheckpoint != null) {
                ops.size - bestCheckpoint.opCount
            } else {
                ops.size
            }
        }

        fun sync(ops: List<PaintOperation>): Set<String> {
            if (ops.isEmpty()) {
                if (appliedOps.isNotEmpty()) {
                    pushPreClearSnapshot()
                    clearCurrentGridAndCheckpoints()
                }
                return coveredRegionIds
            }

            val curSize = appliedOps.size
            val commonPrefix = commonPrefixLength(ops)

            if (ops.size == curSize && commonPrefix == curSize) {
                return coveredRegionIds
            }

            if (curSize == 0) {
                val snapIdx = findMatchingPreClearSnapshotIndex(ops)
                if (snapIdx >= 0) {
                    restorePreClearSnapshot(preClearSnapshots.removeAt(snapIdx))
                    preClearRestoreCount++
                    return coveredRegionIds
                }
            }

            if (ops.size > curSize && commonPrefix == curSize) {
                val startIdx = curSize
                for (i in startIdx until ops.size) {
                    applySingleOpAndUpdateState(ops[i])
                    incrementalOpCount++
                    if (appliedOps.size % CHECKPOINT_INTERVAL == 0) {
                        saveCheckpoint()
                    }
                }
                return coveredRegionIds
            }

            val bestCheckpoint = findBestCheckpoint(commonPrefix, ops.size)
            if (bestCheckpoint != null) {
                restoreCheckpoint(bestCheckpoint)
                checkpointRestoreCount++
                while (checkpoints.isNotEmpty() && checkpoints.last().opCount > bestCheckpoint.opCount) {
                    checkpoints.removeAt(checkpoints.lastIndex)
                }
                for (i in bestCheckpoint.opCount until ops.size) {
                    applySingleOpAndUpdateState(ops[i])
                    incrementalOpCount++
                    if (appliedOps.size % CHECKPOINT_INTERVAL == 0) {
                        saveCheckpoint()
                    }
                }
                return coveredRegionIds
            }

            rebuildAll(ops)
            return coveredRegionIds
        }

        fun clearAndSnapshot() {
            if (appliedOps.isNotEmpty()) {
                pushPreClearSnapshot()
                clearCurrentGridAndCheckpoints()
            }
        }

        fun snapshotFractions(): Map<String, Float> {
            if (appliedOps.isEmpty()) return emptyMap()
            val fractions = HashMap<String, Float>(regionIds.size)
            for (idx in regionIds.indices) {
                val total = regionTotalCells[idx]
                val id = regionIds[idx]
                if (total > 0 && id in fillableIds) {
                    fractions[id] = coveredCounts[idx].toFloat() / total.toFloat()
                }
            }
            return fractions
        }

        private fun rebuildAll(ops: List<PaintOperation>) {
            fullRebuildCount++
            clearCurrentGridAndCheckpoints()
            for (i in ops.indices) {
                applySingleOpAndUpdateState(ops[i])
                if (appliedOps.size % CHECKPOINT_INTERVAL == 0) {
                    saveCheckpoint()
                }
            }
        }

        private fun clearCurrentGridAndCheckpoints() {
            painted.fill(false)
            coveredCounts.fill(0)
            touchedRegions.fill(false)
            appliedOps.clear()
            checkpoints.clear()
            coveredRegionIds = emptySet()
        }

        private fun applySingleOpAndUpdateState(op: PaintOperation) {
            val touchedSingleIdx = applyOperationToGrid(
                op = op,
                painted = painted,
                gridSize = gSize,
                gridFloat = gridFloat,
                coveredCounts = coveredCounts,
                touchedRegions = touchedRegions
            )
            appliedOps.add(op)
            if (touchedSingleIdx >= 0) {
                updateCoveredMembershipForIndex(touchedSingleIdx)
            } else if (touchedSingleIdx == TOUCHED_MULTIPLE_REGIONS) {
                var mutableCopy: LinkedHashSet<String>? = null
                for (idx in touchedRegions.indices) {
                    if (!touchedRegions[idx]) continue
                    touchedRegions[idx] = false
                    val id = regionIds[idx]
                    val total = regionTotalCells[idx]
                    val nowCovered = total > 0 && id in fillableIds &&
                        (coveredCounts[idx].toFloat() / total.toFloat()) >= safeThreshold
                    val wasCovered = id in (mutableCopy ?: coveredRegionIds)
                    if (nowCovered != wasCovered) {
                        val target = mutableCopy ?: LinkedHashSet(coveredRegionIds).also { mutableCopy = it }
                        if (nowCovered) target.add(id) else target.remove(id)
                    }
                }
                if (mutableCopy != null) {
                    coveredRegionIds = Collections.unmodifiableSet(mutableCopy)
                }
            }
        }

        private fun updateCoveredMembershipForIndex(idx: Int) {
            val total = regionTotalCells[idx]
            val id = regionIds[idx]
            val nowCovered = total > 0 && id in fillableIds &&
                (coveredCounts[idx].toFloat() / total.toFloat()) >= safeThreshold
            val wasCovered = id in coveredRegionIds
            if (nowCovered != wasCovered) {
                val updated = LinkedHashSet(coveredRegionIds)
                if (nowCovered) updated.add(id) else updated.remove(id)
                coveredRegionIds = Collections.unmodifiableSet(updated)
            }
        }

        private fun commonPrefixLength(ops: List<PaintOperation>): Int {
            val limit = min(appliedOps.size, ops.size)
            var i = 0
            while (i < limit && operationsMatch(appliedOps[i], ops[i])) {
                i++
            }
            return i
        }

        private fun saveCheckpoint() {
            val opCount = appliedOps.size
            if (checkpoints.isNotEmpty() && checkpoints.last().opCount == opCount) return
            checkpoints.add(
                CoverageCheckpoint(
                    opCount = opCount,
                    packedPainted = packPainted(painted),
                    coveredCounts = coveredCounts.copyOf(),
                    coveredRegionIds = coveredRegionIds
                )
            )
            if (checkpoints.size > MAX_CHECKPOINTS) {
                // Keep dense tail coverage by evicting oldest checkpoint
                checkpoints.removeAt(0)
            }
        }

        private fun findBestCheckpoint(commonPrefix: Int, targetSize: Int): CoverageCheckpoint? {
            val maxValid = min(commonPrefix, targetSize)
            for (i in checkpoints.indices.reversed()) {
                val cp = checkpoints[i]
                if (cp.opCount <= maxValid) {
                    return cp
                }
            }
            return null
        }

        private fun restoreCheckpoint(cp: CoverageCheckpoint) {
            unpackPainted(cp.packedPainted, painted)
            cp.coveredCounts.copyInto(coveredCounts)
            touchedRegions.fill(false)
            coveredRegionIds = cp.coveredRegionIds
            while (appliedOps.size > cp.opCount) {
                appliedOps.removeAt(appliedOps.lastIndex)
            }
        }

        private fun pushPreClearSnapshot() {
            val snap = PreClearSnapshot(
                ops = ArrayList(appliedOps),
                packedPainted = packPainted(painted),
                coveredCounts = coveredCounts.copyOf(),
                coveredRegionIds = coveredRegionIds,
                checkpoints = ArrayList(checkpoints)
            )
            preClearSnapshots.addLast(snap)
            while (preClearSnapshots.size > MAX_PRE_CLEAR_SNAPSHOTS) {
                preClearSnapshots.removeFirst()
            }
        }

        private fun findMatchingPreClearSnapshotIndex(ops: List<PaintOperation>): Int {
            for (i in preClearSnapshots.indices.reversed()) {
                val snap = preClearSnapshots[i]
                if (snap.ops.size == ops.size && listsMatch(snap.ops, ops)) {
                    return i
                }
            }
            return -1
        }

        private fun restorePreClearSnapshot(snap: PreClearSnapshot) {
            unpackPainted(snap.packedPainted, painted)
            snap.coveredCounts.copyInto(coveredCounts)
            touchedRegions.fill(false)
            coveredRegionIds = snap.coveredRegionIds
            appliedOps.clear()
            appliedOps.addAll(snap.ops)
            checkpoints.clear()
            checkpoints.addAll(snap.checkpoints)
        }
    }

    private class CoverageCheckpoint(
        val opCount: Int,
        val packedPainted: LongArray,
        val coveredCounts: IntArray,
        val coveredRegionIds: Set<String>
    )

    private class PreClearSnapshot(
        val ops: List<PaintOperation>,
        val packedPainted: LongArray,
        val coveredCounts: IntArray,
        val coveredRegionIds: Set<String>,
        val checkpoints: List<CoverageCheckpoint>
    )

    private fun listsMatch(a: List<PaintOperation>, b: List<PaintOperation>): Boolean {
        if (a.size != b.size) return false
        for (i in a.indices) {
            if (!operationsMatch(a[i], b[i])) return false
        }
        return true
    }

    private fun operationsMatch(a: PaintOperation, b: PaintOperation): Boolean {
        if (a === b) return true
        if (a.opId != b.opId) return false
        return when (a) {
            is PaintOperation.Fill -> b is PaintOperation.Fill &&
                a.regionId == b.regionId &&
                a.colorArgb == b.colorArgb
            is PaintOperation.Stroke -> b is PaintOperation.Stroke &&
                a.stroke.id == b.stroke.id &&
                a.stroke.isEraser == b.stroke.isEraser &&
                a.stroke.colorArgb == b.stroke.colorArgb &&
                a.stroke.targetRegionId == b.stroke.targetRegionId &&
                a.stroke.normalizedRadius == b.stroke.normalizedRadius &&
                a.stroke.points.size == b.stroke.points.size
        }
    }

    /**
     * Applies a single paint operation to [painted].
     * Returns:
     *  - `-1` if no fillable region changed
     *  - `0..N-1` if exactly one region index was touched
     *  - [TOUCHED_MULTIPLE_REGIONS] if multiple regions may have changed (check [touchedRegions])
     */
    private fun applyOperationToGrid(
        op: PaintOperation,
        painted: BooleanArray,
        gridSize: Int,
        gridFloat: Float,
        coveredCounts: IntArray?,
        touchedRegions: BooleanArray?
    ): Int {
        when (op) {
            is PaintOperation.Fill -> {
                if (op.regionId !in fillableIds) return -1
                val idx = regionIndexById[op.regionId] ?: return -1
                val paintValue = op.colorArgb != WHITE_ARGB
                val cells = regionCellsByIndex[idx]
                if (coveredCounts == null) {
                    for (i in cells.indices) {
                        painted[cells[i]] = paintValue
                    }
                    return -1
                }
                var delta = 0
                for (i in cells.indices) {
                    val cellIdx = cells[i]
                    if (painted[cellIdx] != paintValue) {
                        painted[cellIdx] = paintValue
                        delta += if (paintValue) 1 else -1
                    }
                }
                if (delta != 0) {
                    coveredCounts[idx] += delta
                    return idx
                }
                return -1
            }
            is PaintOperation.Stroke -> {
                val stroke = op.stroke
                val pts = stroke.points
                if (pts.isEmpty()) return -1
                val paintValue = !stroke.isEraser && stroke.colorArgb != WHITE_ARGB
                val targetRegionIdx: Int? = if (paintValue) {
                    val id = stroke.targetRegionId
                    if (id != null) {
                        val idx = regionIndexById[id] ?: return -1
                        if (id !in fillableIds) return -1
                        idx
                    } else {
                        null
                    }
                } else {
                    null
                }
                val rNorm = if (stroke.normalizedRadius.isFinite()) {
                    stroke.normalizedRadius.coerceIn(0.001f, 0.25f)
                } else {
                    0.026f
                }
                val rGrid = rNorm * gridFloat
                val rSq = rGrid * rGrid

                stampSmoothStroke(
                    painted = painted,
                    gridSize = gridSize,
                    gridFloat = gridFloat,
                    pts = pts,
                    rGrid = rGrid,
                    rSq = rSq,
                    paintValue = paintValue,
                    targetRegionIdx = targetRegionIdx,
                    coveredCounts = coveredCounts,
                    touchedRegions = if (targetRegionIdx == null) touchedRegions else null
                )
                return if (coveredCounts == null) {
                    -1
                } else if (targetRegionIdx != null) {
                    targetRegionIdx
                } else {
                    TOUCHED_MULTIPLE_REGIONS
                }
            }
        }
    }

    /**
     * Evaluates sequential brush & eraser strokes on the region coverage grid and returns
     * the set of fillable region IDs whose non-erased brush coverage meets [threshold].
     * Outlines, background, and non-fillable regions are never included.
     */
    fun computeBrushCoveredRegionIds(
        strokes: List<BrushStroke>,
        threshold: Float = DEFAULT_BRUSH_COVERAGE_THRESHOLD
    ): Set<String> = computeCoveredRegionIds(
        regionColors = emptyMap(),
        strokes = strokes,
        paintOperations = emptyList(),
        threshold = threshold
    )

    fun computeBrushCoverageFractions(strokes: List<BrushStroke>): Map<String, Float> =
        computeCoverageFractions(
            regionColors = emptyMap(),
            strokes = strokes,
            paintOperations = emptyList()
        )

    /**
     * Stamps a stroke using the exact same quadratic midpoint curve as
     * `buildSmoothStrokePath` in ColoringStudioScreen so fast zig-zag or curved
     * strokes never credit un-rendered corner pixels toward coverage.
     */
    private fun stampSmoothStroke(
        painted: BooleanArray,
        gridSize: Int,
        gridFloat: Float,
        pts: List<NormalizedPoint>,
        rGrid: Float,
        rSq: Float,
        paintValue: Boolean,
        targetRegionIdx: Int?,
        coveredCounts: IntArray? = null,
        touchedRegions: BooleanArray? = null
    ) {
        var hasNonFinite = false
        for (i in pts.indices) {
            val p = pts[i]
            if (!p.x.isFinite() || !p.y.isFinite()) {
                hasNonFinite = true
                break
            }
        }
        val validPts: List<NormalizedPoint> = if (!hasNonFinite) {
            pts
        } else {
            val filtered = ArrayList<NormalizedPoint>(pts.size)
            for (i in pts.indices) {
                val p = pts[i]
                if (p.x.isFinite() && p.y.isFinite()) {
                    filtered.add(p)
                }
            }
            filtered
        }
        if (validPts.isEmpty()) return

        if (validPts.size == 1) {
            val p0 = validPts[0]
            val x = p0.x.coerceIn(0f, 1f) * gridFloat
            val y = p0.y.coerceIn(0f, 1f) * gridFloat
            stampBrushSegment(
                painted, gridSize, x, y, x, y, rGrid, rSq, paintValue, targetRegionIdx, coveredCounts, touchedRegions
            )
            return
        }

        if (validPts.size == 2) {
            val a = validPts[0]
            val b = validPts[1]
            stampBrushSegment(
                painted = painted,
                gridSize = gridSize,
                ax = a.x.coerceIn(0f, 1f) * gridFloat,
                ay = a.y.coerceIn(0f, 1f) * gridFloat,
                bx = b.x.coerceIn(0f, 1f) * gridFloat,
                by = b.y.coerceIn(0f, 1f) * gridFloat,
                rGrid = rGrid,
                rSq = rSq,
                paintValue = paintValue,
                targetRegionIdx = targetRegionIdx,
                coveredCounts = coveredCounts,
                touchedRegions = touchedRegions
            )
            return
        }

        val p0 = validPts[0]
        var curX = p0.x.coerceIn(0f, 1f) * gridFloat
        var curY = p0.y.coerceIn(0f, 1f) * gridFloat
        for (i in 1 until validPts.size) {
            val prev = validPts[i - 1]
            val curr = validPts[i]
            val ctrlX = prev.x.coerceIn(0f, 1f) * gridFloat
            val ctrlY = prev.y.coerceIn(0f, 1f) * gridFloat
            val currX = curr.x.coerceIn(0f, 1f) * gridFloat
            val currY = curr.y.coerceIn(0f, 1f) * gridFloat
            val endX = (ctrlX + currX) * 0.5f
            val endY = (ctrlY + currY) * 0.5f

            val dev = 0.5f * hypot(
                ctrlX - 0.5f * (curX + endX),
                ctrlY - 0.5f * (curY + endY)
            )
            val steps = ceil(sqrt(dev / 0.35f)).toInt().coerceIn(1, 16)
            var sx0 = curX
            var sy0 = curY
            for (s in 1..steps) {
                val t = s.toFloat() / steps.toFloat()
                val inv = 1f - t
                val sx1 = inv * inv * curX + 2f * inv * t * ctrlX + t * t * endX
                val sy1 = inv * inv * curY + 2f * inv * t * ctrlY + t * t * endY
                stampBrushSegment(
                    painted, gridSize, sx0, sy0, sx1, sy1, rGrid, rSq, paintValue, targetRegionIdx, coveredCounts, touchedRegions
                )
                sx0 = sx1
                sy0 = sy1
            }
            curX = endX
            curY = endY
        }

        val last = validPts.last()
        val lastX = last.x.coerceIn(0f, 1f) * gridFloat
        val lastY = last.y.coerceIn(0f, 1f) * gridFloat
        stampBrushSegment(
            painted, gridSize, curX, curY, lastX, lastY, rGrid, rSq, paintValue, targetRegionIdx, coveredCounts, touchedRegions
        )
    }

    private fun stampBrushSegment(
        painted: BooleanArray,
        gridSize: Int,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        rGrid: Float,
        rSq: Float,
        paintValue: Boolean,
        targetRegionIdx: Int?,
        coveredCounts: IntArray? = null,
        touchedRegions: BooleanArray? = null
    ) {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        val minX = floor((min(ax, bx) - rGrid).toDouble()).toInt().coerceIn(0, gridSize - 1)
        val maxX = ceil((max(ax, bx) + rGrid).toDouble()).toInt().coerceIn(0, gridSize - 1)
        val minY = floor((min(ay, by) - rGrid).toDouble()).toInt().coerceIn(0, gridSize - 1)
        val maxY = ceil((max(ay, by) + rGrid).toDouble()).toInt().coerceIn(0, gridSize - 1)

        for (gy in minY..maxY) {
            val py = gy + 0.5f
            val rowOffset = gy * gridSize
            for (gx in minX..maxX) {
                val cellIdx = rowOffset + gx
                if (painted[cellIdx] == paintValue) continue
                val cellRegion = coverageRegionIdx[cellIdx]
                if (paintValue) {
                    if (cellRegion < 0) continue
                    if (targetRegionIdx != null && cellRegion != targetRegionIdx) continue
                }
                val px = gx + 0.5f
                val distSq = if (lenSq <= 1e-6f) {
                    val dx = px - ax
                    val dy = py - ay
                    dx * dx + dy * dy
                } else {
                    val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
                    val cx = ax + t * abx
                    val cy = ay + t * aby
                    val dx = px - cx
                    val dy = py - cy
                    dx * dx + dy * dy
                }
                if (distSq <= rSq) {
                    painted[cellIdx] = paintValue
                    if (coveredCounts != null && cellRegion >= 0) {
                        coveredCounts[cellRegion] += if (paintValue) 1 else -1
                        if (touchedRegions != null) {
                            touchedRegions[cellRegion] = true
                        }
                    }
                }
            }
        }
    }

    /**
     * Verifies contiguous paint-bucket containment using a bounded BFS flood from [nx, ny].
     * Stops strictly at `-1` outline barriers and returns the matched region ID and filled pixel count.
     */
    fun traceContiguousFill(nx: Float, ny: Float): Pair<String, Int>? {
        if (!nx.isFinite() || !ny.isFinite()) return null
        if (nx < 0f || nx >= 1f || ny < 0f || ny >= 1f) return null
        val startX = (nx * size).toInt().coerceIn(0, size - 1)
        val startY = (ny * size).toInt().coerceIn(0, size - 1)
        val targetCode = mask[startY * size + startX]
        if (targetCode <= 0) return null

        val visited = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        var head = 0
        var tail = 0

        val startIdx = startY * size + startX
        visited[startIdx] = true
        queue[tail++] = startIdx

        while (head < tail) {
            val idx = queue[head++]
            val x = idx % size
            val y = idx / size

            if (x > 0) {
                val n = idx - 1
                if (!visited[n] && mask[n] == targetCode) {
                    visited[n] = true
                    queue[tail++] = n
                }
            }
            if (x + 1 < size) {
                val n = idx + 1
                if (!visited[n] && mask[n] == targetCode) {
                    visited[n] = true
                    queue[tail++] = n
                }
            }
            if (y > 0) {
                val n = idx - size
                if (!visited[n] && mask[n] == targetCode) {
                    visited[n] = true
                    queue[tail++] = n
                }
            }
            if (y + 1 < size) {
                val n = idx + size
                if (!visited[n] && mask[n] == targetCode) {
                    visited[n] = true
                    queue[tail++] = n
                }
            }
        }

        val regionId = regionIds.getOrNull(targetCode - 1) ?: return null
        return regionId to tail
    }

    companion object {
        const val DEFAULT_MASK_SIZE = 512
        const val COVERAGE_GRID_MAX_SIZE = 160
        const val DEFAULT_BRUSH_COVERAGE_THRESHOLD = 0.80f
        private const val WHITE_ARGB = -1
        private const val TOUCHED_MULTIPLE_REGIONS = -2
        private const val CHECKPOINT_INTERVAL = 16
        private const val MAX_CHECKPOINTS = 32
        private const val MAX_PRE_CLEAR_SNAPSHOTS = ColoringEngine.MAX_CLEAR_HISTORY_SNAPSHOTS
        internal const val MAX_CACHED_MASKS = 4

        private data class MaskCacheKey(
            val illustrationId: String,
            val size: Int
        )

        private class CachedMaskEntry(
            val illustrationRef: WeakReference<ColoringIllustration>,
            val mask: RegionMask
        )

        private val maskCacheLock = Any()
        private val maskCache = object : LinkedHashMap<MaskCacheKey, CachedMaskEntry>(
            MAX_CACHED_MASKS + 1,
            0.75f,
            true
        ) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<MaskCacheKey, CachedMaskEntry>?): Boolean {
                return size > MAX_CACHED_MASKS
            }
        }

        internal val cachedMaskHitCount = AtomicLong(0L)
        internal val cachedMaskMissCount = AtomicLong(0L)

        internal fun cachedMaskCount(): Int = synchronized(maskCacheLock) { maskCache.size }

        internal fun clearMaskCache() {
            synchronized(maskCacheLock) {
                maskCache.clear()
            }
            cachedMaskHitCount.set(0L)
            cachedMaskMissCount.set(0L)
        }

        private fun packPainted(src: BooleanArray): LongArray {
            val words = (src.size + 63) ushr 6
            val packed = LongArray(words)
            for (i in src.indices) {
                if (src[i]) {
                    val wordIdx = i ushr 6
                    packed[wordIdx] = packed[wordIdx] or (1L shl (i and 63))
                }
            }
            return packed
        }

        private fun unpackPainted(packed: LongArray, dst: BooleanArray) {
            dst.fill(false)
            val len = dst.size
            for (wordIdx in packed.indices) {
                var word = packed[wordIdx]
                if (word == 0L) continue
                val base = wordIdx shl 6
                while (word != 0L) {
                    val bit = word.countTrailingZeroBits()
                    val idx = base + bit
                    if (idx < len) {
                        dst[idx] = true
                    }
                    word = word and (word - 1L)
                }
            }
        }

        suspend fun buildAsync(
            illustration: ColoringIllustration,
            size: Int = DEFAULT_MASK_SIZE
        ): RegionMask = withContext(Dispatchers.Default) {
            buildSync(illustration, size)
        }

        fun buildSync(
            illustration: ColoringIllustration,
            size: Int = DEFAULT_MASK_SIZE
        ): RegionMask {
            val cacheKey = MaskCacheKey(illustration.id, size)
            synchronized(maskCacheLock) {
                val entry = maskCache[cacheKey]
                if (entry != null && entry.illustrationRef.get() === illustration) {
                    cachedMaskHitCount.incrementAndGet()
                    return entry.mask
                }
            }
            cachedMaskMissCount.incrementAndGet()

            val built = rasterizeMask(illustration, size)
            synchronized(maskCacheLock) {
                maskCache[cacheKey] = CachedMaskEntry(
                    illustrationRef = WeakReference(illustration),
                    mask = built
                )
            }
            return built
        }

        private fun rasterizeMask(
            illustration: ColoringIllustration,
            size: Int
        ): RegionMask {
            val regions = illustration.regions
            var alreadySorted = true
            for (i in 1 until regions.size) {
                if (regions[i].zOrder < regions[i - 1].zOrder) {
                    alreadySorted = false
                    break
                }
            }
            val sortedRegions = if (alreadySorted) regions else regions.sortedBy { it.zOrder }
            val regionIds = ArrayList<String>(sortedRegions.size)
            val fillableIds = HashSet<String>(sortedRegions.size)
            for (i in sortedRegions.indices) {
                val region = sortedRegions[i]
                regionIds.add(region.id)
                if (region.isFillable) {
                    fillableIds.add(region.id)
                }
            }
            val baseMask = IntArray(size * size)
            val invSize = 1f / size.toFloat()

            // Pass 1: Painter's-order rasterization into normalized region codes
            for (idx in sortedRegions.indices) {
                val region = sortedRegions[idx]
                val code = if (region.isFillable) idx + 1 else -1
                val bounds = computeNormalizedBounds(region.geometry)
                val hitTester = region.geometry.toHitTester()
                val minX = max(0, floor(bounds.left * size).toInt() - 1)
                val maxX = min(size - 1, ceil(bounds.right * size).toInt() + 1)
                val minY = max(0, floor(bounds.top * size).toInt() - 1)
                val maxY = min(size - 1, ceil(bounds.bottom * size).toInt() + 1)

                for (py in minY..maxY) {
                    val ny = (py + 0.5f) * invSize
                    val rowOffset = py * size
                    for (px in minX..maxX) {
                        val nx = (px + 0.5f) * invSize
                        if (hitTester.contains(nx, ny)) {
                            baseMask[rowOffset + px] = code
                        }
                    }
                }
            }

            // Pass 2: Collect boundary pixel indices read-only, then dilate `-1` outline barriers
            // directly in place into baseMask (avoids allocating a duplicate 1 MB IntArray copy).
            val halfOutline = max(1f, illustration.outlineStrokeFraction * size * 0.50f)
            val halfOutlineInt = ceil(halfOutline).toInt()
            val halfOutlineSq = halfOutline * halfOutline

            var borderIndices = IntArray((size * 8).coerceAtLeast(64))
            var borderCount = 0
            for (py in 0 until size) {
                val rowOffset = py * size
                for (px in 0 until size) {
                    val centerCode = baseMask[rowOffset + px]
                    val leftCode = if (px > 0) baseMask[rowOffset + px - 1] else 0
                    val topCode = if (py > 0) baseMask[rowOffset - size + px] else 0
                    if (centerCode != leftCode || centerCode != topCode) {
                        if (borderCount == borderIndices.size) {
                            borderIndices = borderIndices.copyOf(borderIndices.size * 2)
                        }
                        borderIndices[borderCount++] = rowOffset + px
                    }
                }
            }

            for (i in 0 until borderCount) {
                val idx = borderIndices[i]
                val px = idx % size
                val py = idx / size
                val bx0 = max(0, px - halfOutlineInt)
                val bx1 = min(size - 1, px + halfOutlineInt)
                val by0 = max(0, py - halfOutlineInt)
                val by1 = min(size - 1, py + halfOutlineInt)
                for (by in by0..by1) {
                    val dy = (by - py).toFloat()
                    val bRow = by * size
                    for (bx in bx0..bx1) {
                        val dx = (bx - px).toFloat()
                        if (dx * dx + dy * dy <= halfOutlineSq) {
                            baseMask[bRow + bx] = -1
                        }
                    }
                }
            }

            return RegionMask(
                illustrationId = illustration.id,
                size = size,
                regionIds = regionIds,
                mask = baseMask,
                fillableIds = fillableIds,
                fixedAccents = illustration.fixedAccents
            )
        }

        private data class NormBounds(
            val left: Float,
            val top: Float,
            val right: Float,
            val bottom: Float
        )

        private fun computeNormalizedBounds(geometry: RegionGeometry): NormBounds {
            return when (geometry) {
                is RegionGeometry.Circle -> NormBounds(
                    left = geometry.cx - geometry.radius,
                    top = geometry.cy - geometry.radius,
                    right = geometry.cx + geometry.radius,
                    bottom = geometry.cy + geometry.radius
                )
                is RegionGeometry.Oval -> NormBounds(
                    left = geometry.left,
                    top = geometry.top,
                    right = geometry.right,
                    bottom = geometry.bottom
                )
                is RegionGeometry.Polygon -> {
                    if (geometry.points.isEmpty()) NormBounds(0f, 0f, 0f, 0f)
                    else {
                        var l = 1f
                        var t = 1f
                        var r = 0f
                        var b = 0f
                        for ((x, y) in geometry.points) {
                            if (x < l) l = x
                            if (x > r) r = x
                            if (y < t) t = y
                            if (y > b) b = y
                        }
                        NormBounds(l, t, r, b)
                    }
                }
                is RegionGeometry.ScallopedCircle -> NormBounds(
                    left = geometry.cx - geometry.outerRadius,
                    top = geometry.cy - geometry.outerRadius,
                    right = geometry.cx + geometry.outerRadius,
                    bottom = geometry.cy + geometry.outerRadius
                )
                is RegionGeometry.ClosedCurve -> {
                    var l = geometry.start.first
                    var r = geometry.start.first
                    var t = geometry.start.second
                    var b = geometry.start.second
                    fun expand(x: Float, y: Float) {
                        if (x < l) l = x
                        if (x > r) r = x
                        if (y < t) t = y
                        if (y > b) b = y
                    }
                    for (seg in geometry.segments) {
                        when (seg) {
                            is CurveSegment.LineTo -> expand(seg.x, seg.y)
                            is CurveSegment.QuadTo -> {
                                expand(seg.cx, seg.cy)
                                expand(seg.x, seg.y)
                            }
                            is CurveSegment.CubicTo -> {
                                expand(seg.c1x, seg.c1y)
                                expand(seg.c2x, seg.c2y)
                                expand(seg.x, seg.y)
                            }
                        }
                    }
                    NormBounds(l, t, r, b)
                }
            }
        }
    }
}
