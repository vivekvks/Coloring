package com.example.coloring

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * Shared smooth-stroke quadratic Bézier builder used by both offscreen bitmap replay
 * and live active-stroke rendering.
 */
internal fun buildSmoothStrokePath(
    path: Path,
    points: List<NormalizedPoint>,
    canvasWidth: Float,
    canvasHeight: Float
) {
    path.reset()
    if (points.isEmpty()) return
    val p0 = points[0]
    path.moveTo(p0.x * canvasWidth, p0.y * canvasHeight)
    for (i in 1 until points.size) {
        val prev = points[i - 1]
        val curr = points[i]
        val prevX = prev.x * canvasWidth
        val prevY = prev.y * canvasHeight
        val currX = curr.x * canvasWidth
        val currY = curr.y * canvasHeight
        val midX = (prevX + currX) * 0.5f
        val midY = (prevY + currY) * 0.5f
        path.quadraticTo(prevX, prevY, midX, midY)
    }
    val last = points.last()
    path.lineTo(last.x * canvasWidth, last.y * canvasHeight)
}

/**
 * Stateless renderer that replays [operations] in strict chronological order onto a newly
 * allocated software [ImageBitmap] using caller-isolated [Paint] and [Path] instances.
 * Safe to invoke on a background worker provided [geometry] is worker-confined.
 */
private fun createSoftwareImageBitmap(width: Int, height: Int): ImageBitmap =
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).asImageBitmap()

internal fun replayOperationsToBitmap(
    operations: List<PaintOperation>,
    width: Int,
    height: Int,
    geometry: CachedIllustrationGeometry,
    checkCancellation: () -> Unit = {}
): ImageBitmap {
    checkCancellation()
    val targetBitmap = createSoftwareImageBitmap(width, height)
    val targetCanvas = ComposeCanvas(targetBitmap)
    val renderer = PaintOperationRenderer()
    val w = width.toFloat()
    val h = height.toFloat()
    val minDim = min(w, h)
    renderer.clear(targetCanvas, w, h)
    for (op in operations) {
        checkCancellation()
        renderer.drawOperation(targetCanvas, op, w, h, minDim, geometry)
    }
    checkCancellation()
    return targetBitmap
}

private class PaintOperationRenderer {
    private val reusablePath = Path()
    private val whiteArgb = Color.White.toArgb()
    private val fillPaint = Paint().apply {
        isAntiAlias = true
        style = PaintingStyle.Fill
    }
    private val strokePaint = Paint().apply {
        isAntiAlias = true
        strokeCap = StrokeCap.Round
        strokeJoin = StrokeJoin.Round
    }
    private val clearPaint = Paint().apply {
        blendMode = BlendMode.Clear
    }

    fun clear(canvas: ComposeCanvas, width: Float, height: Float) {
        canvas.drawRect(0f, 0f, width, height, clearPaint)
    }

    fun drawOperation(
        canvas: ComposeCanvas,
        operation: PaintOperation,
        width: Float,
        height: Float,
        minDim: Float,
        geometry: CachedIllustrationGeometry
    ) {
        when (operation) {
            is PaintOperation.Fill -> {
                val clipPath = geometry.visibleClipPaths[operation.regionId] ?: return
                if (operation.colorArgb == whiteArgb) {
                    fillPaint.color = Color.Black
                    fillPaint.blendMode = BlendMode.Clear
                } else {
                    fillPaint.color = Color(operation.colorArgb)
                    fillPaint.blendMode = BlendMode.SrcOver
                }
                canvas.drawPath(clipPath, fillPaint)
            }
            is PaintOperation.Stroke -> {
                drawStroke(canvas, operation.stroke, width, height, minDim, geometry)
            }
        }
    }

    private fun drawStroke(
        canvas: ComposeCanvas,
        stroke: BrushStroke,
        width: Float,
        height: Float,
        minDim: Float,
        geometry: CachedIllustrationGeometry
    ) {
        val points = stroke.points
        if (points.isEmpty()) return
        val strokeWidthPx = stroke.normalizedRadius * 2f * minDim
        strokePaint.color = if (stroke.isEraser) Color.Black else Color(stroke.colorArgb)
        strokePaint.blendMode = if (stroke.isEraser) BlendMode.Clear else BlendMode.SrcOver

        if (!stroke.isEraser) {
            val clipPath = if (stroke.targetRegionId != null) {
                geometry.visibleClipPaths[stroke.targetRegionId] ?: return
            } else {
                geometry.allFillableClipPath ?: return
            }
            canvas.save()
            canvas.clipPath(clipPath)
            try {
                drawStrokeGeometry(canvas, points, width, height, strokeWidthPx)
            } finally {
                canvas.restore()
            }
        } else {
            drawStrokeGeometry(canvas, points, width, height, strokeWidthPx)
        }
    }

    private fun drawStrokeGeometry(
        canvas: ComposeCanvas,
        points: List<NormalizedPoint>,
        width: Float,
        height: Float,
        strokeWidthPx: Float
    ) {
        if (points.size == 1) {
            strokePaint.style = PaintingStyle.Fill
            val pt = points[0]
            canvas.drawCircle(
                center = Offset(pt.x * width, pt.y * height),
                radius = strokeWidthPx * 0.5f,
                paint = strokePaint
            )
            return
        }

        strokePaint.style = PaintingStyle.Stroke
        strokePaint.strokeWidth = strokeWidthPx
        buildSmoothStrokePath(reusablePath, points, width, height)
        canvas.drawPath(reusablePath, strokePaint)
    }
}

/**
 * Manages the offscreen committed paint bitmap for Coloring Studio (P6).
 *
 * Strategy:
 * - Single-op exact appends remain synchronous and incremental on Main.
 * - Short non-incremental rebuilds (<= [syncReplayOpLimit]) run synchronously on Main.
 * - Large non-incremental rebuilds (> [syncReplayOpLimit]) run off Main on a serialized
 *   worker using fresh worker-local [CachedIllustrationGeometry] paths from
 *   [IllustrationGeometryCache] and swap atomically with revision validation.
 */
internal class CommittedPaintBitmapCache(
    private val syncReplayOpLimit: Int = DEFAULT_SYNC_REPLAY_OP_LIMIT,
    private val replayDispatcher: CoroutineDispatcher = defaultReplayDispatcher,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) {
    private var bitmap: ImageBitmap? = null
    private var canvas: ComposeCanvas? = null
    private var cachedIllustrationId: String? = null
    private var cachedWidth: Int = 0
    private var cachedHeight: Int = 0
    private var cachedGeometryRef: CachedIllustrationGeometry? = null
    private var syncedOperations: List<PaintOperation> = emptyList()
    private val mainRenderer = PaintOperationRenderer()

    private var requestRevision: Long = 0L
    private var pendingReplayJob: Job? = null
    private var pendingIllustrationId: String? = null
    private var pendingWidth: Int = 0
    private var pendingHeight: Int = 0
    private var pendingOperations: List<PaintOperation> = emptyList()
    private var isDisposed: Boolean = false

    // Lightweight counters for tests and diagnostics
    var syncIncrementalAppendCount: Int = 0
        private set
    var syncFullReplayCount: Int = 0
        private set
    var asyncReplayStartedCount: Int = 0
        private set
    var asyncReplayCommittedCount: Int = 0
        private set
    var asyncReplayDiscardedCount: Int = 0
        private set
    var asyncReplayCancelledCount: Int = 0
        private set

    fun ensureSynced(
        illustration: ColoringIllustration,
        operations: List<PaintOperation>,
        width: Int,
        height: Int,
        geometry: CachedIllustrationGeometry,
        replayScope: CoroutineScope? = null,
        onAsyncBitmapReady: () -> Unit = {}
    ): ImageBitmap? {
        if (isDisposed || width <= 0 || height <= 0 || operations.isEmpty()) {
            cancelPendingReplay()
            if (operations.isEmpty() && bitmap != null) {
                releaseBitmapOnly()
            }
            cachedIllustrationId = if (operations.isEmpty()) illustration.id else null
            cachedGeometryRef = geometry
            syncedOperations = operations
            return null
        }

        val illustrationChanged = illustration.id != cachedIllustrationId
        val sizeChanged = width != cachedWidth || height != cachedHeight || bitmap == null || canvas == null
        val geometryChanged = geometry !== cachedGeometryRef

        // Fast path 0: current displayed bitmap already matches requested state exactly.
        if (!illustrationChanged && !sizeChanged && !geometryChanged &&
            isIdenticalContent(operations, syncedOperations)
        ) {
            cancelPendingReplay()
            syncedOperations = operations
            return bitmap
        }

        // Fast path 1: single appended op on the exact same bitmap/geometry (no replay in flight).
        val isExactIncrementalAppend =
            !illustrationChanged &&
                !sizeChanged &&
                !geometryChanged &&
                pendingReplayJob?.isActive != true &&
                syncedOperations.isNotEmpty() &&
                operations.size == syncedOperations.size + 1 &&
                isSamePrefix(operations, syncedOperations)

        if (isExactIncrementalAppend) {
            val targetCanvas = canvas
            if (targetCanvas != null) {
                val w = width.toFloat()
                val h = height.toFloat()
                mainRenderer.drawOperation(targetCanvas, operations.last(), w, h, min(w, h), geometry)
                syncedOperations = operations
                syncIncrementalAppendCount++
                return bitmap
            }
        }

        // Small non-incremental rebuilds run synchronously on Main (zero flicker, no async overhead).
        val shouldOffload = replayScope != null && operations.size > syncReplayOpLimit
        if (!shouldOffload) {
            cancelPendingReplay()
            if (sizeChanged || illustrationChanged) {
                releaseBitmapOnly()
                val newBitmap = createSoftwareImageBitmap(width, height)
                bitmap = newBitmap
                canvas = ComposeCanvas(newBitmap)
            }
            val targetCanvas = canvas ?: return null
            val w = width.toFloat()
            val h = height.toFloat()
            val minDim = min(w, h)
            mainRenderer.clear(targetCanvas, w, h)
            for (op in operations) {
                mainRenderer.drawOperation(targetCanvas, op, w, h, minDim, geometry)
            }
            cachedIllustrationId = illustration.id
            cachedWidth = width
            cachedHeight = height
            cachedGeometryRef = geometry
            syncedOperations = operations
            syncFullReplayCount++
            return bitmap
        }

        // Large non-incremental rebuild (> syncReplayOpLimit): offload to serialized worker.
        val isSamePendingRequest =
            pendingReplayJob?.isActive == true &&
                pendingIllustrationId == illustration.id &&
                pendingWidth == width &&
                pendingHeight == height &&
                isIdenticalContent(operations, pendingOperations)

        if (isSamePendingRequest) {
            return if (!illustrationChanged && !sizeChanged) bitmap else null
        }

        cancelPendingReplay()
        // On size or illustration change, drop the old bitmap before allocating replacement
        // so mismatched pixels are never drawn and peak memory stays bounded.
        if (sizeChanged || illustrationChanged) {
            releaseBitmapOnly()
        }

        val myRevision = ++requestRevision
        val opsSnapshot = ArrayList(operations)
        pendingIllustrationId = illustration.id
        pendingWidth = width
        pendingHeight = height
        pendingOperations = opsSnapshot
        asyncReplayStartedCount++

        val job = replayScope.launch(mainDispatcher) {
            val rendered: ImageBitmap? = try {
                withContext(replayDispatcher) {
                    val ctx = coroutineContext
                    // Copy fresh worker-local paths from canonical cache to avoid sharing
                    // native Path instances across threads.
                    val workerGeometry = IllustrationGeometryCache.getOrBuildSync(
                        illustration = illustration,
                        width = width,
                        height = height
                    ) ?: return@withContext null
                    replayOperationsToBitmap(
                        operations = opsSnapshot,
                        width = width,
                        height = height,
                        geometry = workerGeometry,
                        checkCancellation = { ctx.ensureActive() }
                    )
                }
            } catch (_: CancellationException) {
                return@launch
            }

            if (isDisposed || myRevision != requestRevision || rendered == null) {
                asyncReplayDiscardedCount++
                return@launch
            }

            // Atomic swap on Main; never manually recycle old ImageBitmap while RenderThread
            // may still reference the prior frame.
            bitmap = rendered
            canvas = ComposeCanvas(rendered)
            cachedIllustrationId = illustration.id
            cachedWidth = width
            cachedHeight = height
            cachedGeometryRef = geometry
            syncedOperations = opsSnapshot
            pendingReplayJob = null
            pendingIllustrationId = null
            pendingWidth = 0
            pendingHeight = 0
            pendingOperations = emptyList()
            asyncReplayCommittedCount++
            onAsyncBitmapReady()
        }
        pendingReplayJob = job

        return if (!illustrationChanged && !sizeChanged) bitmap else null
    }

    private fun cancelPendingReplay() {
        val job = pendingReplayJob
        if (job != null) {
            if (job.isActive) {
                asyncReplayCancelledCount++
            }
            job.cancel()
        }
        pendingReplayJob = null
        pendingIllustrationId = null
        pendingWidth = 0
        pendingHeight = 0
        pendingOperations = emptyList()
        requestRevision++
    }

    private fun releaseBitmapOnly() {
        bitmap = null
        canvas = null
        cachedIllustrationId = null
        cachedWidth = 0
        cachedHeight = 0
        cachedGeometryRef = null
        syncedOperations = emptyList()
    }

    fun release() {
        cancelPendingReplay()
        releaseBitmapOnly()
    }

    fun dispose() {
        isDisposed = true
        release()
    }

    internal fun currentBitmapForTesting(): ImageBitmap? = bitmap
    internal fun isReplayInFlightForTesting(): Boolean = pendingReplayJob?.isActive == true

    companion object {
        const val DEFAULT_SYNC_REPLAY_OP_LIMIT: Int = 24

        @OptIn(ExperimentalCoroutinesApi::class)
        private val defaultReplayDispatcher: CoroutineDispatcher =
            Dispatchers.Default.limitedParallelism(1)

        /**
         * Prefix comparison hardened against legacy operations that carry opId == 0L.
         */
        internal fun isSamePrefix(
            longer: List<PaintOperation>,
            prefix: List<PaintOperation>
        ): Boolean {
            if (longer.size < prefix.size) return false
            for (i in prefix.indices) {
                val a = longer[i]
                val b = prefix[i]
                val same = if (a.opId > 0L && b.opId > 0L) {
                    a.opId == b.opId
                } else {
                    a === b || a == b
                }
                if (!same) return false
            }
            return true
        }

        internal fun isIdenticalContent(
            first: List<PaintOperation>,
            second: List<PaintOperation>
        ): Boolean {
            if (first === second) return true
            if (first.size != second.size) return false
            return isSamePrefix(first, second)
        }
    }
}
