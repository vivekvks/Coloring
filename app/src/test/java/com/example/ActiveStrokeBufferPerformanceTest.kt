package com.example

import com.example.coloring.NormalizedPoint
import com.example.viewmodel.ActiveStrokeBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.management.ManagementFactory

/**
 * Pure-JVM tests and benchmarks for ActiveStrokeBuffer (P3 optimization).
 */
class ActiveStrokeBufferPerformanceTest {

    private fun samplePoints(count: Int): List<NormalizedPoint> {
        return List(count) { i ->
            val x = 0.10f + (i % 200) * 0.004f
            val y = 0.10f + (i / 200) * 0.005f
            NormalizedPoint(x, y)
        }
    }

    @Test
    fun shortStroke_andDetachedCommit_preserveExactPointsWithoutAliasing() {
        val buffer = ActiveStrokeBuffer()
        assertEquals(0, buffer.pointCount)
        assertFalse(buffer.snapshot.isActive)

        val p0 = NormalizedPoint(0.25f, 0.30f)
        val started = buffer.start("face", p0)
        assertEquals(1, started.pointCount)
        assertEquals("face", started.targetRegionId)
        assertTrue(started.isActive)

        // Single-point dab commit
        val dab = buffer.commitAndClear(requireTargetRegion = true)
        assertNotNull(dab)
        assertEquals("face", dab!!.targetRegionId)
        assertEquals(listOf(p0), dab.points)
        assertEquals(0, buffer.pointCount)
        assertNull(buffer.currentTargetRegionId)
        assertFalse(dab.clearedState.isActive)

        // Subsequent stroke must NOT mutate previously committed dab list
        buffer.start("mane", NormalizedPoint(0.5f, 0.5f))
        buffer.appendIfUnderLimit(NormalizedPoint(0.52f, 0.52f), 2500)
        assertEquals(listOf(p0), dab.points)
    }

    @Test
    fun max2500PointStroke_preservesEveryPointWithNoDropsOrDuplicates() {
        val buffer = ActiveStrokeBuffer()
        val input = samplePoints(3000)

        val s0 = buffer.start("belly", input[0])
        var lastVersion = s0.version
        for (i in 1 until input.size) {
            val res = buffer.appendIfUnderLimit(input[i], maxPoints = 2500)
            if (i < 2500) {
                assertNotNull("Point $i should have been appended", res)
                assertTrue("Version must strictly increase", res!!.version > lastVersion)
                assertEquals(i + 1, res.pointCount)
                lastVersion = res.version
            } else {
                assertNull("Point $i beyond 2500 cap must be rejected", res)
            }
        }

        // Verify readPoints exposes exact immutable sequence without copying
        buffer.readPoints { view ->
            assertEquals(2500, view.size)
            for (i in 0 until 2500) {
                assertEquals(input[i], view[i])
            }
            var threw = false
            try {
                @Suppress("UNCHECKED_CAST")
                (view as MutableList<NormalizedPoint>).add(NormalizedPoint(0f, 0f))
            } catch (_: UnsupportedOperationException) {
                threw = true
            }
            assertTrue("readPoints view must be unmodifiable", threw)
        }

        val committed = buffer.commitAndClear(requireTargetRegion = true)
        assertNotNull(committed)
        assertEquals(2500, committed!!.points.size)
        for (i in 0 until 2500) {
            assertEquals(input[i], committed.points[i])
        }
        assertEquals(0, buffer.pointCount)
    }

    @Test
    fun cancelAndInvalidCommit_clearTransientStateCleanly() {
        val buffer = ActiveStrokeBuffer()
        assertNull(buffer.clearIfActive())

        buffer.start(targetRegionId = null, initialPoint = NormalizedPoint(0.4f, 0.4f))
        buffer.appendIfUnderLimit(NormalizedPoint(0.41f, 0.41f), 2500)
        // Require target region (brush mode): must reject & clear buffer
        assertNull(buffer.commitAndClear(requireTargetRegion = true))
        assertEquals(0, buffer.pointCount)
        assertNull(buffer.currentTargetRegionId)

        // Start valid stroke and cancel
        buffer.start(targetRegionId = "ear_left", initialPoint = NormalizedPoint(0.28f, 0.14f))
        val cleared = buffer.clearIfActive()
        assertNotNull(cleared)
        assertEquals(0, cleared!!.pointCount)
        assertNull(cleared.targetRegionId)
        assertNull(buffer.clearIfActive())
    }

    @Test
    fun benchmark_2500PointStroke_bufferVsRepeatedListCopy() {
        val input = samplePoints(2500)
        val threadMx = ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean
        val tid = Thread.currentThread().id

        // Warm up JIT
        run {
            var copyList = listOf(input[0])
            for (i in 1 until 500) copyList = copyList + input[i]
            val warmBuf = ActiveStrokeBuffer()
            warmBuf.start("belly", input[0])
            for (i in 1 until 500) warmBuf.appendIfUnderLimit(input[i], 2500)
            warmBuf.commitAndClear(true)
        }

        // Baseline: repeated `current + point` (exact pre-P3 implementation)
        val baseAllocBefore = threadMx?.getThreadAllocatedBytes(tid) ?: -1L
        val tBaseStart = System.nanoTime()
        var baselineList = listOf(input[0])
        for (i in 1 until input.size) {
            baselineList = baselineList + input[i]
        }
        val baseMs = (System.nanoTime() - tBaseStart) / 1_000_000.0
        val baseAllocAfter = threadMx?.getThreadAllocatedBytes(tid) ?: -1L
        val baseAllocKb = if (baseAllocBefore >= 0 && baseAllocAfter >= 0) {
            (baseAllocAfter - baseAllocBefore) / 1024.0
        } else {
            -1.0
        }

        // Optimized: reusable ActiveStrokeBuffer + single detached commit copy
        val optAllocBefore = threadMx?.getThreadAllocatedBytes(tid) ?: -1L
        val tOptStart = System.nanoTime()
        val buffer = ActiveStrokeBuffer()
        buffer.start("belly", input[0])
        for (i in 1 until input.size) {
            buffer.appendIfUnderLimit(input[i], 2500)
        }
        val committed = buffer.commitAndClear(requireTargetRegion = true)!!
        val optMs = (System.nanoTime() - tOptStart) / 1_000_000.0
        val optAllocAfter = threadMx?.getThreadAllocatedBytes(tid) ?: -1L
        val optAllocKb = if (optAllocBefore >= 0 && optAllocAfter >= 0) {
            (optAllocAfter - optAllocBefore) / 1024.0
        } else {
            -1.0
        }

        assertEquals(baselineList, committed.points)

        val speedup = baseMs / optMs.coerceAtLeast(0.001)
        val allocSummary = if (baseAllocKb >= 0 && optAllocKb > 0) {
            String.format(
                "alloc baseline=%.1f KB vs buffer=%.1f KB (%.1fx less)",
                baseAllocKb,
                optAllocKb,
                baseAllocKb / optAllocKb
            )
        } else {
            "alloc tracking unavailable"
        }
        println(
            String.format(
                "BENCHMARK [2500-point stroke build+commit]: baseline=%.2f ms, buffer=%.2f ms (%.1fx); %s",
                baseMs,
                optMs,
                speedup,
                allocSummary
            )
        )

        assertTrue("Expected buffer ($optMs ms) faster than repeated list copy ($baseMs ms)", optMs < baseMs)
        if (baseAllocKb > 0 && optAllocKb > 0) {
            assertTrue("Expected buffer allocation ($optAllocKb KB) << baseline ($baseAllocKb KB)", optAllocKb < baseAllocKb / 10.0)
        }
    }
}
