package com.example

import com.example.coloring.IllustrationCatalog
import com.example.data.ArtworkProgressSummary
import com.example.data.PageProgressStatus
import com.example.data.ProgressionTracker
import com.example.data.WorldCategory
import com.example.data.WorldsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests covering progression state, star aggregation, world/gallery consistency,
 * recommendation order, live-bus synchronization, and completed-page replay invariants
 * across all 18 playable illustrations.
 */
class ProgressionTrackerTest {

    private val allPages by lazy {
        WorldCategory.entries.flatMap { WorldsRepository.pagesForWorld(it) }
    }

    @Test
    fun newPlayerDefaultState_allEighteenPagesNotStartedAndZeroStarsAcrossAllWorlds() {
        assertEquals(18, allPages.size)
        val overall = ProgressionTracker.overallProgress(emptyMap())

        assertEquals(18, overall.totalPages)
        assertEquals(0, overall.completedPages)
        assertEquals(0, overall.inProgressPages)
        assertEquals(18, overall.notStartedPages)
        assertEquals(0, overall.earnedStars)
        assertEquals(54, overall.maxStars)
        assertFalse(overall.hasStarted)
        assertFalse(overall.isAllCompleted)
        assertEquals(WorldCategory.ANIMALS, overall.recommendedNextWorld)

        val expectedPageCounts = mapOf(
            WorldCategory.ANIMALS to 5,
            WorldCategory.DINOSAURS to 5,
            WorldCategory.OCEAN to 4,
            WorldCategory.FANTASY to 4
        )
        overall.worldSummaries.forEach { ws ->
            val expectedCount = expectedPageCounts.getValue(ws.world)
            assertEquals(expectedCount, ws.totalPages)
            assertEquals(0, ws.completedPages)
            assertEquals(0, ws.inProgressPages)
            assertEquals(expectedCount, ws.notStartedPages)
            assertEquals(0, ws.earnedStars)
            assertEquals(expectedCount * 3, ws.maxStars)
            assertFalse(ws.hasStarted)
            assertFalse(ws.isCompleted)
            assertNotNull(ws.recommendedNextPageId)

            val pageInfos = ProgressionTracker.pagesProgressForWorld(ws.world, emptyMap())
            assertEquals(expectedCount, pageInfos.size)
            assertEquals(1, pageInfos.count { it.isRecommendedNext })
            assertEquals(ws.recommendedNextPageId, pageInfos.first().page.id)
            pageInfos.forEach { info ->
                assertEquals(PageProgressStatus.NOT_STARTED, info.status)
                assertEquals(0, info.earnedStars)
                assertEquals(0, info.filledCount)
                assertEquals(0, info.page.starsEarned)
            }
        }
    }

    @Test
    fun partialColoring_isInProgressNeverThreeStarsAndMatchesRepositoryThresholds() {
        allPages.forEach { page ->
            val half = (page.totalRegions / 2).coerceAtLeast(1)

            // 1 filled region (unless half == 1) -> IN_PROGRESS, 1 star
            val startedSummary = ArtworkProgressSummary(
                illustrationId = page.id,
                filledCount = 1,
                strokeCount = 0,
                isCompleted = false,
                lastEditedTimestamp = 100L
            )
            val startedInfo = ProgressionTracker.pagesProgressForWorld(
                page.world,
                mapOf(page.id to startedSummary)
            ).first { it.page.id == page.id }
            assertEquals(PageProgressStatus.IN_PROGRESS, startedInfo.status)
            assertEquals(WorldsRepository.computeEarnedStars(page, startedSummary), startedInfo.earnedStars)
            assertTrue("Partial ${page.id} must earn < 3 stars", startedInfo.earnedStars in 1..2)

            // Half filled -> IN_PROGRESS, 2 stars
            val halfSummary = ArtworkProgressSummary(
                illustrationId = page.id,
                filledCount = half,
                strokeCount = 2,
                isCompleted = false,
                lastEditedTimestamp = 200L
            )
            val halfInfo = ProgressionTracker.pagesProgressForWorld(
                page.world,
                mapOf(page.id to halfSummary)
            ).first { it.page.id == page.id }
            assertEquals(PageProgressStatus.IN_PROGRESS, halfInfo.status)
            assertEquals(2, halfInfo.earnedStars)

            // All regions except 1 -> still IN_PROGRESS, strictly < 3 stars
            val almostDoneSummary = ArtworkProgressSummary(
                illustrationId = page.id,
                filledCount = page.totalRegions - 1,
                strokeCount = 5,
                isCompleted = false,
                lastEditedTimestamp = 300L
            )
            val almostInfo = ProgressionTracker.pagesProgressForWorld(
                page.world,
                mapOf(page.id to almostDoneSummary)
            ).first { it.page.id == page.id }
            assertEquals(PageProgressStatus.IN_PROGRESS, almostInfo.status)
            assertEquals(2, almostInfo.earnedStars)
            assertEquals(page.totalRegions - 1, almostInfo.filledCount)

            // Completed -> COMPLETED, 3 stars
            val doneSummary = ArtworkProgressSummary(
                illustrationId = page.id,
                filledCount = page.totalRegions,
                strokeCount = 5,
                isCompleted = true,
                lastEditedTimestamp = 400L
            )
            val doneInfo = ProgressionTracker.pagesProgressForWorld(
                page.world,
                mapOf(page.id to doneSummary)
            ).first { it.page.id == page.id }
            assertEquals(PageProgressStatus.COMPLETED, doneInfo.status)
            assertEquals(3, doneInfo.earnedStars)
            assertEquals(page.totalRegions, doneInfo.filledCount)
        }
    }

    @Test
    fun recommendations_preferInProgressOverNotStartedAndClearWhenAllEighteenCompleted() {
        // Start dino_stego (in-progress) and complete animals_leo
        val progress = mapOf(
            "animals_leo" to ArtworkProgressSummary("animals_leo", 14, 0, true, 100L),
            "dino_stego" to ArtworkProgressSummary("dino_stego", 3, 1, false, 200L)
        )
        val overall = ProgressionTracker.overallProgress(progress)
        assertEquals(1, overall.completedPages)
        assertEquals(1, overall.inProgressPages)
        assertEquals(16, overall.notStartedPages)
        assertEquals(4, overall.earnedStars) // 3 (leo) + 1 (stego)
        assertTrue(overall.hasStarted)
        assertFalse(overall.isAllCompleted)
        // Prefers world with active IN_PROGRESS page
        assertEquals(WorldCategory.DINOSAURS, overall.recommendedNextWorld)

        // Inside Dinosaurs, dino_stego is recommended next rather than dino_baby
        val dinoInfos = ProgressionTracker.pagesProgressForWorld(WorldCategory.DINOSAURS, progress)
        assertEquals("dino_stego", dinoInfos.first { it.isRecommendedNext }.page.id)

        // Inside Animals, animals_leo is completed so animals_panda becomes next
        val animalInfos = ProgressionTracker.pagesProgressForWorld(WorldCategory.ANIMALS, progress)
        assertEquals("animals_panda", animalInfos.first { it.isRecommendedNext }.page.id)

        // Completing every page in all 4 worlds yields 18/18, 54/54, and no next recommendation
        val allDone = allPages.associate { page ->
            page.id to ArtworkProgressSummary(page.id, page.totalRegions, 0, true, 500L)
        }
        val completedOverall = ProgressionTracker.overallProgress(allDone)
        assertEquals(18, completedOverall.completedPages)
        assertEquals(0, completedOverall.inProgressPages)
        assertEquals(0, completedOverall.notStartedPages)
        assertEquals(54, completedOverall.earnedStars)
        assertEquals(54, completedOverall.maxStars)
        assertTrue(completedOverall.isAllCompleted)
        assertNull(completedOverall.recommendedNextWorld)
        completedOverall.worldSummaries.forEach { ws ->
            assertTrue(ws.isCompleted)
            assertEquals(ws.maxStars, ws.earnedStars)
            assertNull(ws.recommendedNextPageId)
        }
    }

    @Test
    fun liveBusSync_prefersNewerTimestampAndIgnoresStaleSummary() {
        val pageId = "ocean_whale"
        val diskNewer = ArtworkProgressSummary(pageId, 10, 2, true, 5000L)
        val busStale = ArtworkProgressSummary(pageId, 3, 1, false, 4000L)
        val busNewer = ArtworkProgressSummary(pageId, 10, 4, true, 6000L)

        assertEquals(
            diskNewer,
            ProgressionTracker.resolveLatestSummary(pageId, mapOf(pageId to diskNewer), busStale)
        )
        assertEquals(
            busNewer,
            ProgressionTracker.resolveLatestSummary(pageId, mapOf(pageId to diskNewer), busNewer)
        )

        // World progress uses liveBusSummary identically to gallery cards
        val worldWithBus = ProgressionTracker.worldProgress(
            world = WorldCategory.OCEAN,
            progressById = mapOf(pageId to diskNewer),
            liveBusSummary = busStale
        )
        assertEquals(1, worldWithBus.completedPages)
        assertEquals(3, worldWithBus.earnedStars)
    }

    @Test
    fun completedPageReplay_reopeningAndRecompletingPreservesStarsAndUniqueCelebrationArtwork() {
        allPages.forEach { page ->
            val firstCompletion = ArtworkProgressSummary(page.id, page.totalRegions, 2, true, 1000L)
            val replayedEditStillComplete = ArtworkProgressSummary(page.id, page.totalRegions, 4, true, 2000L)

            val firstInfo = ProgressionTracker.pagesProgressForWorld(
                page.world,
                mapOf(page.id to firstCompletion)
            ).first { it.page.id == page.id }
            val replayedInfo = ProgressionTracker.pagesProgressForWorld(
                page.world,
                mapOf(page.id to replayedEditStillComplete)
            ).first { it.page.id == page.id }

            // Replaying a completed page never loses stars or duplicates reward beyond 3
            assertEquals(3, firstInfo.earnedStars)
            assertEquals(3, replayedInfo.earnedStars)
            assertEquals(PageProgressStatus.COMPLETED, replayedInfo.status)

            // Celebration resolves strictly to this exact illustration
            val celebration = IllustrationCatalog.resolveCelebrationEntry(page.id)
            assertEquals(page.id, celebration.id)
            assertEquals(page.title, celebration.displayName)
        }
    }

    @Test
    fun filledCount_isClampedSafelyToTotalRegionsWhenSummaryExceedsCatalogCount() {
        val page = allPages.first { it.id == "ocean_starfish" }
        val oversized = ArtworkProgressSummary(page.id, filledCount = 999, strokeCount = 0, isCompleted = true, lastEditedTimestamp = 100L)
        val info = ProgressionTracker.pagesProgressForWorld(
            page.world,
            mapOf(page.id to oversized)
        ).first { it.page.id == page.id }

        assertEquals(page.totalRegions, info.filledCount)
        assertEquals(3, info.earnedStars)
        assertEquals(PageProgressStatus.COMPLETED, info.status)
    }
}
