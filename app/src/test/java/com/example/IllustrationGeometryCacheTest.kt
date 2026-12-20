package com.example

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import com.example.coloring.BabyLionIllustration
import com.example.coloring.CachedIllustrationGeometry
import com.example.coloring.ColoringIllustration
import com.example.coloring.ColoringRegion
import com.example.coloring.IllustrationCatalog
import com.example.coloring.IllustrationGeometryCache
import com.example.coloring.RegionGeometry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/**
 * Robolectric verification suite for P4 (IllustrationGeometryCache):
 * - Canonical 1024x1024 geometry + Matrix scaling parity across all 18 illustrations
 * - Square sizes: 512x512, 900x900, 1080x1080
 * - Non-square fallback parity (including Circle & ScallopedCircle)
 * - Bounds and rasterized containment parity vs direct exact PathOps
 * - Cache reuse with zero extra Path.combine() calls on repeated resizes
 * - Immutability of canonical cached Paths and published collections
 * - Async cancellation and LRU eviction safety
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IllustrationGeometryCacheTest {

    @Before
    fun setUp() {
        IllustrationGeometryCache.resetStatsAndCacheForTesting()
    }

    private fun assertBoundsClose(
        label: String,
        expected: Path,
        actual: Path,
        tolPx: Float = 1.5f
    ) {
        val eb = expected.getBounds()
        val ab = actual.getBounds()
        assertTrue("$label left mismatch: expected=${eb.left}, actual=${ab.left}", abs(eb.left - ab.left) <= tolPx)
        assertTrue("$label top mismatch: expected=${eb.top}, actual=${ab.top}", abs(eb.top - ab.top) <= tolPx)
        assertTrue("$label right mismatch: expected=${eb.right}, actual=${ab.right}", abs(eb.right - ab.right) <= tolPx)
        assertTrue("$label bottom mismatch: expected=${eb.bottom}, actual=${ab.bottom}", abs(eb.bottom - ab.bottom) <= tolPx)
    }

    private fun assertRasterContainmentParity(
        label: String,
        expected: Path,
        actual: Path,
        width: Int,
        height: Int,
        sampleSize: Int = 96
    ) {
        val sx = sampleSize.toFloat() / width.toFloat()
        val sy = sampleSize.toFloat() / height.toFloat()
        val expectedBmp = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)
        val actualBmp = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)
        val paint = AndroidPaint().apply {
            isAntiAlias = false
            color = AndroidColor.BLACK
            style = AndroidPaint.Style.FILL
        }

        AndroidCanvas(expectedBmp).apply {
            scale(sx, sy)
            drawPath(expected.asAndroidPath(), paint)
        }
        AndroidCanvas(actualBmp).apply {
            scale(sx, sy)
            drawPath(actual.asAndroidPath(), paint)
        }

        val total = sampleSize * sampleSize
        var mismatched = 0
        for (y in 0 until sampleSize) {
            for (x in 0 until sampleSize) {
                val ea = AndroidColor.alpha(expectedBmp.getPixel(x, y)) > 0
                val aa = AndroidColor.alpha(actualBmp.getPixel(x, y)) > 0
                if (ea != aa) mismatched++
            }
        }
        expectedBmp.recycle()
        actualBmp.recycle()

        val mismatchRatio = mismatched.toFloat() / total.toFloat()
        assertTrue(
            "$label containment mismatch too high: $mismatched / $total (${mismatchRatio * 100f}%)",
            mismatchRatio <= 0.01f
        )
    }

    private fun assertGeometryParity(
        label: String,
        expected: CachedIllustrationGeometry,
        actual: CachedIllustrationGeometry
    ) {
        assertEquals("$label illustrationId", expected.illustrationId, actual.illustrationId)
        assertEquals("$label width", expected.width, actual.width)
        assertEquals("$label height", expected.height, actual.height)
        assertEquals("$label region count", expected.regionPaths.size, actual.regionPaths.size)
        assertEquals("$label decor count", expected.decorPaths.size, actual.decorPaths.size)
        assertEquals("$label visibleClip keys", expected.visibleClipPaths.keys, actual.visibleClipPaths.keys)

        for (i in expected.regionPaths.indices) {
            val (eReg, ePath) = expected.regionPaths[i]
            val (aReg, aPath) = actual.regionPaths[i]
            assertEquals("$label region[$i].id", eReg.id, aReg.id)
            assertBoundsClose("$label region[${eReg.id}]", ePath, aPath)
        }

        for (i in expected.decorPaths.indices) {
            assertBoundsClose("$label decor[$i]", expected.decorPaths[i].second, actual.decorPaths[i].second)
        }

        for ((id, eClip) in expected.visibleClipPaths) {
            val aClip = actual.visibleClipPaths[id]
            assertNotNull("$label missing visibleClip[$id]", aClip)
            assertBoundsClose("$label visibleClip[$id]", eClip, aClip!!)
            assertRasterContainmentParity(
                "$label visibleClip[$id]",
                eClip,
                aClip,
                expected.width,
                expected.height
            )
        }

        val expectedAllFillable = expected.allFillableClipPath
        if (expectedAllFillable == null) {
            assertNull("$label expected null allFillableClipPath", actual.allFillableClipPath)
        } else {
            val actualAllFillable = actual.allFillableClipPath
            assertNotNull("$label missing allFillableClipPath", actualAllFillable)
            assertBoundsClose("$label allFillableClipPath", expectedAllFillable, actualAllFillable!!)
            assertRasterContainmentParity(
                "$label allFillableClipPath",
                expectedAllFillable,
                actualAllFillable,
                expected.width,
                expected.height
            )
        }
    }

    @Test
    fun all18Illustrations_matchDirectPathOpsAcross512_900_1080_withZeroExtraCombinesOnResize() {
        val sizes = listOf(512, 900, 1080)
        assertEquals(18, IllustrationCatalog.entries.size)

        for (entry in IllustrationCatalog.entries) {
            val illustration = entry.illustration
            IllustrationGeometryCache.resetStatsAndCacheForTesting()

            // Build first square size (populates canonical cache once)
            val firstActual = IllustrationGeometryCache.getOrBuildSync(illustration, sizes.first(), sizes.first())!!
            assertTrue(firstActual.matches(illustration.id, sizes.first(), sizes.first()))
            assertEquals(1L, IllustrationGeometryCache.canonicalCacheMissCount.get())
            assertEquals(0L, IllustrationGeometryCache.canonicalCacheHitCount.get())
            val combinesAfterFirstBuild = IllustrationGeometryCache.pathCombineCallCount.get()
            assertTrue(
                "${illustration.id} should execute Path.combine once during canonical build",
                combinesAfterFirstBuild > 0L
            )

            // Reference direct build (reset stats snapshot separately)
            val firstRef = IllustrationGeometryCache.buildExactGeometry(illustration, sizes.first(), sizes.first())
            assertGeometryParity("${illustration.id}@${sizes.first()}", firstRef, firstActual)

            // Verify remaining square sizes reuse canonical cache with 0 extra Path.combine() calls
            for (sz in sizes.drop(1)) {
                val combinesBefore = IllustrationGeometryCache.pathCombineCallCount.get()
                val resizedActual = IllustrationGeometryCache.getOrBuildSync(illustration, sz, sz)!!
                val combinesAfter = IllustrationGeometryCache.pathCombineCallCount.get()
                assertTrue(resizedActual.matches(illustration.id, sz, sz))
                assertEquals(
                    "${illustration.id}@$sz must NOT call Path.combine() on square resize",
                    combinesBefore,
                    combinesAfter
                )
                val resizedRef = IllustrationGeometryCache.buildExactGeometry(illustration, sz, sz)
                assertGeometryParity("${illustration.id}@$sz", resizedRef, resizedActual)
            }
            assertEquals(2L, IllustrationGeometryCache.canonicalCacheHitCount.get())
            assertEquals(1L, IllustrationGeometryCache.canonicalCacheMissCount.get())
            assertEquals(0L, IllustrationGeometryCache.nonSquareFallbackCount.get())
        }
    }

    @Test
    fun nonSquareFallback_matchesExactDirectBuildForCircleAndScallopedCircle() {
        val custom = ColoringIllustration(
            id = "test_shapes",
            title = "Test Shapes",
            regions = listOf(
                ColoringRegion(
                    id = "scallop_base",
                    displayName = "Scallop",
                    geometry = RegionGeometry.ScallopedCircle(
                        cx = 0.5f,
                        cy = 0.5f,
                        innerRadius = 0.25f,
                        outerRadius = 0.36f,
                        scallops = 10
                    ),
                    zOrder = 1,
                    samplePoint = 0.5f to 0.5f
                ),
                ColoringRegion(
                    id = "circle_overlay",
                    displayName = "Circle",
                    geometry = RegionGeometry.Circle(cx = 0.5f, cy = 0.5f, radius = 0.16f),
                    zOrder = 2,
                    samplePoint = 0.5f to 0.5f
                )
            )
        )

        for ((w, h) in listOf(800 to 480, 500 to 900, 900 to 900)) {
            val actual = IllustrationGeometryCache.getOrBuildSync(custom, w, h)!!
            val expected = IllustrationGeometryCache.buildExactGeometry(custom, w, h)
            assertTrue(actual.matches(custom.id, w, h))
            assertFalse(actual.matches(custom.id, w + 1, h))
            assertFalse(actual.matches("other_id", w, h))
            assertGeometryParity("custom@${w}x$h", expected, actual)
        }
        assertEquals(2L, IllustrationGeometryCache.nonSquareFallbackCount.get())
        assertEquals(1L, IllustrationGeometryCache.canonicalCacheMissCount.get())
    }

    @Test
    fun canonicalPaths_areNotMutatedWhenCallerMutatesReturnedCopies() {
        val illustration = BabyLionIllustration.illustration
        val first = IllustrationGeometryCache.getOrBuildSync(illustration, 512, 512)!!
        val expected900 = IllustrationGeometryCache.buildExactGeometry(illustration, 900, 900)

        // Mutate every returned Path destructively
        first.regionPaths.forEach { (_, p) -> p.reset() }
        first.decorPaths.forEach { (_, p) -> p.reset() }
        first.visibleClipPaths.values.forEach { it.reset() }
        first.allFillableClipPath?.reset()

        val second = IllustrationGeometryCache.getOrBuildSync(illustration, 900, 900)!!
        assertNotSame(first.regionPaths[0].second, second.regionPaths[0].second)
        assertNotSame(first.allFillableClipPath, second.allFillableClipPath)
        assertGeometryParity("postMutation@900", expected900, second)

        // Published collection wrappers must reject mutation attempts
        var threwList = false
        try {
            @Suppress("UNCHECKED_CAST")
            (second.regionPaths as MutableList<Pair<ColoringRegion, Path>>).clear()
        } catch (_: UnsupportedOperationException) {
            threwList = true
        }
        assertTrue("Published regionPaths must be unmodifiable", threwList)
    }

    @Test
    fun repeatedSquareResizes_zeroCombineCallsAndLruCacheRemainsBounded() {
        val lion = BabyLionIllustration.illustration
        val g1 = IllustrationGeometryCache.getOrBuildSync(lion, 512, 512)!!
        val combinesAfterColdBuild = IllustrationGeometryCache.pathCombineCallCount.get()

        // Rapid resize sequence back and forth
        val resizeSequence = listOf(900, 1080, 720, 512, 1080, 640, 900, 512)
        for (sz in resizeSequence) {
            val g = IllustrationGeometryCache.getOrBuildSync(lion, sz, sz)!!
            assertTrue(g.matches(lion.id, sz, sz))
            assertNotSame(g1.allFillableClipPath, g.allFillableClipPath)
        }
        assertEquals(
            "Repeated square resizes must invoke 0 extra Path.combine() calls",
            combinesAfterColdBuild,
            IllustrationGeometryCache.pathCombineCallCount.get()
        )
        assertEquals(resizeSequence.size.toLong(), IllustrationGeometryCache.canonicalCacheHitCount.get())

        // Touch 10 distinct illustrations to verify bounded LRU eviction (max 6)
        IllustrationCatalog.entries.take(10).forEach { entry ->
            IllustrationGeometryCache.getOrBuildSync(entry.illustration, 512, 512)
        }
        assertTrue(
            "Canonical cache must stay bounded <= 6 entries, was ${IllustrationGeometryCache.cacheSizeForTesting()}",
            IllustrationGeometryCache.cacheSizeForTesting() <= 6
        )
    }

    @Test
    fun asyncCancellation_abortsCleanlyWithoutCorruptingCache(): Unit = runBlocking {
        val lion = BabyLionIllustration.illustration
        var caughtCancellation = false
        val job: Job = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                // Cancel coroutine immediately so getOrBuildAsync aborts via ensureActive()
                cancel()
                IllustrationGeometryCache.getOrBuildAsync(lion, 1080, 1080)
            } catch (_: CancellationException) {
                caughtCancellation = true
            }
        }
        job.cancelAndJoin()
        assertTrue(caughtCancellation)
        assertEquals(0, IllustrationGeometryCache.cacheSizeForTesting())

        // Subsequent normal async build must succeed cleanly
        val built = IllustrationGeometryCache.getOrBuildAsync(lion, 1080, 1080)
        assertNotNull(built)
        assertTrue(built!!.matches(lion.id, 1080, 1080))
        assertEquals(1, IllustrationGeometryCache.cacheSizeForTesting())

        // Invalid dimensions safely return null
        assertNull(IllustrationGeometryCache.getOrBuildAsync(lion, 0, 512))
        assertNull(IllustrationGeometryCache.getOrBuildAsync(lion, 512, -1))
    }
}
