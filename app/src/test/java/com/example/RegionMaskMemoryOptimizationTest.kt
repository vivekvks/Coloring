package com.example

import com.example.coloring.BabyDinosaurIllustration
import com.example.coloring.BabyElephantIllustration
import com.example.coloring.BabyLionIllustration
import com.example.coloring.BabyPandaIllustration
import com.example.coloring.BubblyWhaleIllustration
import com.example.coloring.ColoringEngine
import com.example.coloring.ColoringIllustration
import com.example.coloring.ColoringRegion
import com.example.coloring.IllustrationCatalog
import com.example.coloring.PaintOperation
import com.example.coloring.RegionGeometry
import com.example.coloring.RegionMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RegionMaskMemoryOptimizationTest {

    @Before
    fun setUp() {
        RegionMask.clearMaskCache()
    }

    @Test
    fun buildSync_reusesCachedImmutableMaskForSameIllustrationAndSize() {
        val leo = BabyLionIllustration.illustration
        val first = RegionMask.buildSync(leo, size = 256)
        val second = RegionMask.buildSync(leo, size = 256)

        assertSame(first, second)
        assertEquals(1L, RegionMask.cachedMaskMissCount.get())
        assertEquals(1L, RegionMask.cachedMaskHitCount.get())
        assertEquals(1, RegionMask.cachedMaskCount())

        // Different size caches independently
        val larger = RegionMask.buildSync(leo, size = 512)
        assertNotSame(first, larger)
        assertEquals(2L, RegionMask.cachedMaskMissCount.get())
        assertEquals(2, RegionMask.cachedMaskCount())
    }

    @Test
    fun maskCache_validatesIllustrationIdentityToPreventStaleIdCollisions() {
        val v1 = ColoringIllustration(
            id = "synthetic_id",
            title = "V1",
            regions = listOf(
                ColoringRegion(
                    id = "left_circle",
                    displayName = "Left",
                    geometry = RegionGeometry.Circle(0.30f, 0.50f, 0.18f),
                    zOrder = 0,
                    samplePoint = 0.30f to 0.50f
                )
            )
        )
        val v2 = ColoringIllustration(
            id = "synthetic_id",
            title = "V2",
            regions = listOf(
                ColoringRegion(
                    id = "right_circle",
                    displayName = "Right",
                    geometry = RegionGeometry.Circle(0.70f, 0.50f, 0.18f),
                    zOrder = 0,
                    samplePoint = 0.70f to 0.50f
                )
            )
        )

        val mask1 = RegionMask.buildSync(v1, size = 128)
        assertEquals("left_circle", mask1.lookupRegionId(0.30f, 0.50f))

        val mask2 = RegionMask.buildSync(v2, size = 128)
        assertNotSame(mask1, mask2)
        assertEquals("right_circle", mask2.lookupRegionId(0.70f, 0.50f))
        assertNull(mask2.lookupRegionId(0.30f, 0.50f))
    }

    @Test
    fun maskCache_enforcesBoundedLruEvictionAndKeepsRecentEntries() {
        val a = BabyLionIllustration.illustration
        val b = BabyPandaIllustration.illustration
        val c = BabyElephantIllustration.illustration
        val d = BabyDinosaurIllustration.illustration
        val e = BubblyWhaleIllustration.illustration

        val maskA = RegionMask.buildSync(a, size = 128)
        RegionMask.buildSync(b, size = 128)
        RegionMask.buildSync(c, size = 128)
        RegionMask.buildSync(d, size = 128)
        assertEquals(RegionMask.MAX_CACHED_MASKS, RegionMask.cachedMaskCount())

        // Touch A so B becomes least recently used
        assertSame(maskA, RegionMask.buildSync(a, size = 128))

        // Insert E -> evicts B, retains A, C, D, E
        RegionMask.buildSync(e, size = 128)
        assertEquals(RegionMask.MAX_CACHED_MASKS, RegionMask.cachedMaskCount())

        val hitsBefore = RegionMask.cachedMaskHitCount.get()
        assertSame(maskA, RegionMask.buildSync(a, size = 128))
        assertEquals(hitsBefore + 1L, RegionMask.cachedMaskHitCount.get())

        val missesBefore = RegionMask.cachedMaskMissCount.get()
        RegionMask.buildSync(b, size = 128)
        assertEquals(missesBefore + 1L, RegionMask.cachedMaskMissCount.get())
    }

    @Test
    fun sharedCachedMask_keepsCoverageTrackersCompletelyIsolated() {
        val leo = BabyLionIllustration.illustration
        val mask1 = RegionMask.buildSync(leo, size = 256)
        val mask2 = RegionMask.buildSync(leo, size = 256)
        assertSame(mask1, mask2)

        val trackerA = mask1.createCoverageTracker()
        val trackerB = mask2.createCoverageTracker()

        val coveredA = trackerA.sync(
            listOf(PaintOperation.Fill(opId = 1L, regionId = "mane", colorArgb = 0xFFFF7A2F.toInt()))
        )
        assertEquals(setOf("mane"), coveredA)
        assertTrue(trackerB.coveredRegionIds.isEmpty())
    }

    @Test
    fun inPlaceBorderSealing_preservesAllEighteenIllustrationsSamplePointsAndBarriers() {
        assertEquals(18, IllustrationCatalog.entries.size)
        for (entry in IllustrationCatalog.entries) {
            val mask = RegionMask.buildSync(entry.illustration, size = 256)
            for (region in entry.illustration.fillableRegions) {
                val (sx, sy) = region.samplePoint
                assertEquals(
                    "Region mismatch for ${entry.id}/${region.id}",
                    region.id,
                    mask.lookupRegionId(sx, sy)
                )
            }
            assertNull("Top-left corner should stay background for ${entry.id}", mask.lookupRegionId(0.01f, 0.01f))
            assertNull("Bottom-right corner should stay background for ${entry.id}", mask.lookupRegionId(0.99f, 0.99f))
        }
    }

    @Test
    fun preClearSnapshotCap_matchesClearHistoryLimitAndMaintainsExactCoverage() {
        val leo = BabyLionIllustration.illustration
        val mask = RegionMask.buildSync(leo, size = 256)
        val tracker = mask.createCoverageTracker()

        val regions = listOf("mane", "face", "body", "belly")
        val cycles = regions.mapIndexed { idx, id ->
            listOf(PaintOperation.Fill(opId = idx + 1L, regionId = id, colorArgb = 0xFFFF7A2F.toInt()))
        }

        // Push 4 clears -> pre-clear snapshot cap is aligned with ColoringEngine.MAX_CLEAR_HISTORY_SNAPSHOTS (3)
        for (ops in cycles) {
            tracker.sync(ops)
            tracker.clearAndSnapshot()
        }

        // The 3 most recent clears restore instantaneously from preClearSnapshots
        for (idx in listOf(3, 2, 1)) {
            val before = tracker.preClearRestoreCount
            val restored = tracker.sync(cycles[idx])
            assertEquals(setOf(regions[idx]), restored)
            assertEquals(before + 1, tracker.preClearRestoreCount)
            tracker.sync(emptyList())
        }

        // Verify the cap constant matches M2
        assertEquals(3, ColoringEngine.MAX_CLEAR_HISTORY_SNAPSHOTS)

        // Oldest clear (idx 0) was evicted from preClearSnapshots and must not hit the snapshot cache
        val preClearsBefore = tracker.preClearRestoreCount
        val incrementalBefore = tracker.incrementalOpCount
        val restoredOldest = tracker.sync(cycles[0])
        assertEquals(setOf(regions[0]), restoredOldest)
        assertEquals(preClearsBefore, tracker.preClearRestoreCount)
        assertEquals(incrementalBefore + cycles[0].size, tracker.incrementalOpCount)
    }
}
