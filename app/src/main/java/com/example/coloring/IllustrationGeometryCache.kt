package com.example.coloring

import android.graphics.Matrix as AndroidMatrix
import android.graphics.Path as AndroidPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Immutable, size-bound geometric path bundle for rendering and clipping a [ColoringIllustration].
 * All [Path] instances inside are strictly read-only after publication.
 */
internal data class CachedIllustrationGeometry(
    val illustrationId: String,
    val width: Int,
    val height: Int,
    val regionPaths: List<Pair<ColoringRegion, Path>>,
    val decorPaths: List<Pair<DecorativeStroke, Path>>,
    val visibleClipPaths: Map<String, Path>,
    val allFillableClipPath: Path?
) {
    fun matches(illustrationId: String, width: Int, height: Int): Boolean {
        return this.illustrationId == illustrationId &&
            this.width == width &&
            this.height == height
    }
}

/**
 * Caches Skia PathOps ([Path.combine]) results in canonical square coordinates (1024x1024)
 * per illustration and derives square display-size geometries via uniform Matrix scaling
 * of fresh [Path] copies. Non-square sizes fall back to exact (w, h) PathOps construction.
 *
 * Thread safety:
 * - All construction, Path.combine(), and copying run on a single serialized background
 *   dispatcher (or within a synchronized lock for synchronous test callers).
 * - Canonical cached [Path] instances are never mutated after creation and never exposed
 *   directly to callers.
 */
internal object IllustrationGeometryCache {

    const val CANONICAL_SIZE: Int = 1024
    private const val CANONICAL_SIZE_F: Float = CANONICAL_SIZE.toFloat()
    private const val MAX_CANONICAL_CACHE_ENTRIES: Int = 6

    @OptIn(ExperimentalCoroutinesApi::class)
    private val defaultGeometryDispatcher: CoroutineDispatcher =
        Dispatchers.Default.limitedParallelism(1)

    private class CanonicalGeometry(
        val sourceIllustration: ColoringIllustration,
        val regionPaths: List<Pair<ColoringRegion, Path>>,
        val decorPaths: List<Pair<DecorativeStroke, Path>>,
        val visibleClipPaths: Map<String, Path>,
        val allFillableClipPath: Path?
    )

    private val cacheLock = Any()
    private val canonicalCache = object : LinkedHashMap<String, CanonicalGeometry>(
        MAX_CANONICAL_CACHE_ENTRIES,
        0.75f,
        true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CanonicalGeometry>?
        ): Boolean = size > MAX_CANONICAL_CACHE_ENTRIES
    }

    val pathCombineCallCount = AtomicLong(0L)
    val canonicalCacheHitCount = AtomicLong(0L)
    val canonicalCacheMissCount = AtomicLong(0L)
    val nonSquareFallbackCount = AtomicLong(0L)

    fun resetStatsAndCacheForTesting() {
        synchronized(cacheLock) {
            canonicalCache.clear()
        }
        pathCombineCallCount.set(0L)
        canonicalCacheHitCount.set(0L)
        canonicalCacheMissCount.set(0L)
        nonSquareFallbackCount.set(0L)
    }

    fun cacheSizeForTesting(): Int = synchronized(cacheLock) { canonicalCache.size }

    suspend fun getOrBuildAsync(
        illustration: ColoringIllustration,
        width: Int,
        height: Int,
        dispatcher: CoroutineDispatcher = defaultGeometryDispatcher
    ): CachedIllustrationGeometry? {
        if (width <= 0 || height <= 0) return null
        return withContext(dispatcher) {
            val ctx = coroutineContext
            getOrBuildInternal(
                illustration = illustration,
                width = width,
                height = height,
                checkCancellation = { ctx.ensureActive() }
            )
        }
    }

    /**
     * Synchronous entry point intended for deterministic tests and pure-JVM/Robolectric callers.
     */
    internal fun getOrBuildSync(
        illustration: ColoringIllustration,
        width: Int,
        height: Int
    ): CachedIllustrationGeometry? {
        if (width <= 0 || height <= 0) return null
        return getOrBuildInternal(
            illustration = illustration,
            width = width,
            height = height,
            checkCancellation = {}
        )
    }

    private fun getOrBuildInternal(
        illustration: ColoringIllustration,
        width: Int,
        height: Int,
        checkCancellation: () -> Unit
    ): CachedIllustrationGeometry {
        checkCancellation()
        if (width != height) {
            nonSquareFallbackCount.incrementAndGet()
            return buildExactGeometry(
                illustration = illustration,
                width = width,
                height = height,
                checkCancellation = checkCancellation
            )
        }

        val canonical = getOrCreateCanonical(
            illustration = illustration,
            checkCancellation = checkCancellation
        )
        checkCancellation()
        return scaleCanonicalToSquare(
            canonical = canonical,
            targetSize = width,
            checkCancellation = checkCancellation
        )
    }

    private fun getOrCreateCanonical(
        illustration: ColoringIllustration,
        checkCancellation: () -> Unit
    ): CanonicalGeometry {
        synchronized(cacheLock) {
            val cached = canonicalCache[illustration.id]
            if (cached != null &&
                (cached.sourceIllustration === illustration || cached.sourceIllustration == illustration)
            ) {
                canonicalCacheHitCount.incrementAndGet()
                return cached
            }
        }

        canonicalCacheMissCount.incrementAndGet()
        val exact = buildExactGeometry(
            illustration = illustration,
            width = CANONICAL_SIZE,
            height = CANONICAL_SIZE,
            checkCancellation = checkCancellation
        )
        val built = CanonicalGeometry(
            sourceIllustration = illustration,
            regionPaths = exact.regionPaths,
            decorPaths = exact.decorPaths,
            visibleClipPaths = exact.visibleClipPaths,
            allFillableClipPath = exact.allFillableClipPath
        )

        checkCancellation()
        synchronized(cacheLock) {
            canonicalCache[illustration.id] = built
        }
        return built
    }

    private fun scaleCanonicalToSquare(
        canonical: CanonicalGeometry,
        targetSize: Int,
        checkCancellation: () -> Unit
    ): CachedIllustrationGeometry {
        val scale = targetSize.toFloat() / CANONICAL_SIZE_F
        val matrix = AndroidMatrix().apply {
            setScale(scale, scale)
        }

        // Hold cacheLock briefly while copying native SkPath data so canonical paths
        // are never read concurrently by multiple workers.
        val scaledRegions: ArrayList<Pair<ColoringRegion, Path>>
        val scaledDecors: ArrayList<Pair<DecorativeStroke, Path>>
        val scaledVisibleClips: LinkedHashMap<String, Path>
        val scaledAllFillable: Path?
        synchronized(cacheLock) {
            val copiedMap = IdentityHashMap<Path, Path>(canonical.regionPaths.size * 2)
            fun copyScaled(src: Path): Path {
                val existing = copiedMap[src]
                if (existing != null) return existing
                val cloned = AndroidPath(src.asAndroidPath())
                cloned.transform(matrix)
                val composePath = cloned.asComposePath()
                copiedMap[src] = composePath
                return composePath
            }

            scaledRegions = ArrayList(canonical.regionPaths.size)
            for ((region, path) in canonical.regionPaths) {
                checkCancellation()
                scaledRegions.add(region to copyScaled(path))
            }

            scaledDecors = ArrayList(canonical.decorPaths.size)
            for ((decor, path) in canonical.decorPaths) {
                checkCancellation()
                scaledDecors.add(decor to copyScaled(path))
            }

            scaledVisibleClips = LinkedHashMap(canonical.visibleClipPaths.size)
            for ((id, path) in canonical.visibleClipPaths) {
                checkCancellation()
                scaledVisibleClips[id] = copyScaled(path)
            }

            checkCancellation()
            scaledAllFillable = canonical.allFillableClipPath?.let { copyScaled(it) }
        }

        return CachedIllustrationGeometry(
            illustrationId = canonical.sourceIllustration.id,
            width = targetSize,
            height = targetSize,
            regionPaths = Collections.unmodifiableList(scaledRegions),
            decorPaths = Collections.unmodifiableList(scaledDecors),
            visibleClipPaths = Collections.unmodifiableMap(scaledVisibleClips),
            allFillableClipPath = scaledAllFillable
        )
    }

    /**
     * Exact direct PathOps construction matching the original pre-P4 algorithm.
     * Used for canonical 1024x1024 caching, non-square fallback, and test parity checks.
     */
    internal fun buildExactGeometry(
        illustration: ColoringIllustration,
        width: Int,
        height: Int,
        checkCancellation: () -> Unit = {}
    ): CachedIllustrationGeometry {
        val w = width.toFloat()
        val h = height.toFloat()
        val ordered = illustration.regions.sortedBy { it.zOrder }
        val regionPaths = ArrayList<Pair<ColoringRegion, Path>>(ordered.size)
        for (region in ordered) {
            checkCancellation()
            regionPaths.add(region to region.geometry.toComposePath(w, h))
        }
        val regionBounds = regionPaths.map { (_, path) -> path.getBounds() }
        val visibleClipPaths = LinkedHashMap<String, Path>(ordered.size)
        var combinedFillable: Path? = null

        for (i in ordered.indices) {
            checkCancellation()
            val (region, basePath) = regionPaths[i]
            val myBounds = regionBounds[i]
            var visible = basePath
            for (j in (i + 1) until ordered.size) {
                if (ordered[j].zOrder > region.zOrder && myBounds.overlaps(regionBounds[j])) {
                    checkCancellation()
                    pathCombineCallCount.incrementAndGet()
                    visible = Path.combine(PathOperation.Difference, visible, regionPaths[j].second)
                }
            }
            visibleClipPaths[region.id] = visible
            if (region.isFillable) {
                combinedFillable = if (combinedFillable == null) {
                    visible
                } else {
                    checkCancellation()
                    pathCombineCallCount.incrementAndGet()
                    Path.combine(PathOperation.Union, combinedFillable, visible)
                }
            }
        }

        val decorPaths = ArrayList<Pair<DecorativeStroke, Path>>(illustration.decorativeOutlines.size)
        for (decor in illustration.decorativeOutlines) {
            checkCancellation()
            decorPaths.add(decor to decor.toComposePath(w, h))
        }

        return CachedIllustrationGeometry(
            illustrationId = illustration.id,
            width = width,
            height = height,
            regionPaths = Collections.unmodifiableList(regionPaths),
            decorPaths = Collections.unmodifiableList(decorPaths),
            visibleClipPaths = Collections.unmodifiableMap(visibleClipPaths),
            allFillableClipPath = combinedFillable
        )
    }
}
