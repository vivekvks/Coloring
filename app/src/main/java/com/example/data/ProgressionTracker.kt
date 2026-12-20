package com.example.data

import androidx.compose.runtime.Immutable
import java.util.Collections

enum class PageProgressStatus {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED
}

@Immutable
data class PageProgressInfo(
    val page: ColoringPagePreview,
    val summary: ArtworkProgressSummary?,
    val status: PageProgressStatus,
    val earnedStars: Int,
    val filledCount: Int,
    val isRecommendedNext: Boolean
)

@Immutable
data class WorldProgressSummary(
    val world: WorldCategory,
    val totalPages: Int,
    val completedPages: Int,
    val inProgressPages: Int,
    val notStartedPages: Int,
    val earnedStars: Int,
    val maxStars: Int,
    val recommendedNextPageId: String?
) {
    val isCompleted: Boolean
        get() = totalPages > 0 && completedPages >= totalPages

    val hasStarted: Boolean
        get() = completedPages > 0 || inProgressPages > 0 || earnedStars > 0
}

data class OverallProgressSummary(
    val totalPages: Int,
    val completedPages: Int,
    val inProgressPages: Int,
    val notStartedPages: Int,
    val earnedStars: Int,
    val maxStars: Int,
    val recommendedNextWorld: WorldCategory?,
    val worldSummaries: List<WorldProgressSummary>
) {
    val isAllCompleted: Boolean
        get() = totalPages > 0 && completedPages >= totalPages

    val hasStarted: Boolean
        get() = completedPages > 0 || inProgressPages > 0 || earnedStars > 0
}

/**
 * Pure-Kotlin progression aggregator derived strictly from [WorldsRepository]
 * and persisted [ArtworkProgressSummary] records (single source of truth).
 */
object ProgressionTracker {

    const val MAX_STARS_PER_PAGE = 3

    fun resolveLatestSummary(
        illustrationId: String,
        progressById: Map<String, ArtworkProgressSummary>,
        liveBusSummary: ArtworkProgressSummary?
    ): ArtworkProgressSummary? {
        val stateSummary = progressById[illustrationId]
        val busForPage = liveBusSummary?.takeIf { it.illustrationId == illustrationId }
        return when {
            busForPage != null &&
                (stateSummary == null || busForPage.lastEditedTimestamp >= stateSummary.lastEditedTimestamp) -> {
                busForPage
            }
            else -> stateSummary
        }
    }

    fun pageStatus(summary: ArtworkProgressSummary?): PageProgressStatus {
        return when {
            summary?.isCompleted == true -> PageProgressStatus.COMPLETED
            summary?.hasWork == true -> PageProgressStatus.IN_PROGRESS
            else -> PageProgressStatus.NOT_STARTED
        }
    }

    fun pagesProgressForWorld(
        world: WorldCategory,
        progressById: Map<String, ArtworkProgressSummary>,
        liveBusSummary: ArtworkProgressSummary? = null
    ): List<PageProgressInfo> {
        val pages = WorldsRepository.pagesForWorld(world)
        val rawInfos = pages.map { page ->
            val summary = resolveLatestSummary(page.id, progressById, liveBusSummary)
            val status = pageStatus(summary)
            val earnedStars = WorldsRepository.computeEarnedStars(page, summary)
            val filledCount = if (page.totalRegions > 0) {
                (summary?.filledCount ?: 0).coerceIn(0, page.totalRegions)
            } else {
                0
            }
            PageProgressInfo(
                page = page,
                summary = summary,
                status = status,
                earnedStars = earnedStars,
                filledCount = filledCount,
                isRecommendedNext = false
            )
        }
        val recommendedId = pickRecommendedNextPageId(rawInfos)
        if (recommendedId == null) return rawInfos
        return rawInfos.map { info ->
            if (info.page.id == recommendedId) info.copy(isRecommendedNext = true) else info
        }
    }

    fun worldProgress(
        world: WorldCategory,
        progressById: Map<String, ArtworkProgressSummary>,
        liveBusSummary: ArtworkProgressSummary? = null
    ): WorldProgressSummary {
        val pageInfos = pagesProgressForWorld(world, progressById, liveBusSummary)
        var completed = 0
        var inProgress = 0
        var notStarted = 0
        var earnedStars = 0
        var recommendedId: String? = null
        for (info in pageInfos) {
            when (info.status) {
                PageProgressStatus.COMPLETED -> completed++
                PageProgressStatus.IN_PROGRESS -> inProgress++
                PageProgressStatus.NOT_STARTED -> notStarted++
            }
            earnedStars += info.earnedStars
            if (info.isRecommendedNext) {
                recommendedId = info.page.id
            }
        }
        return WorldProgressSummary(
            world = world,
            totalPages = pageInfos.size,
            completedPages = completed,
            inProgressPages = inProgress,
            notStartedPages = notStarted,
            earnedStars = earnedStars,
            maxStars = pageInfos.size * MAX_STARS_PER_PAGE,
            recommendedNextPageId = recommendedId
        )
    }

    fun overallProgress(
        progressById: Map<String, ArtworkProgressSummary>,
        liveBusSummary: ArtworkProgressSummary? = null,
        worlds: List<WorldCategory> = WorldsRepository.allWorlds
    ): OverallProgressSummary {
        val worldSummaries = worlds.map { world ->
            worldProgress(world, progressById, liveBusSummary)
        }
        val recommendedWorld = worldSummaries.firstOrNull { it.inProgressPages > 0 }?.world
            ?: worldSummaries.firstOrNull { it.notStartedPages > 0 }?.world
        return OverallProgressSummary(
            totalPages = worldSummaries.sumOf { it.totalPages },
            completedPages = worldSummaries.sumOf { it.completedPages },
            inProgressPages = worldSummaries.sumOf { it.inProgressPages },
            notStartedPages = worldSummaries.sumOf { it.notStartedPages },
            earnedStars = worldSummaries.sumOf { it.earnedStars },
            maxStars = worldSummaries.sumOf { it.maxStars },
            recommendedNextWorld = recommendedWorld,
            worldSummaries = Collections.unmodifiableList(worldSummaries)
        )
    }

    private fun pickRecommendedNextPageId(infos: List<PageProgressInfo>): String? {
        return infos.firstOrNull { it.status == PageProgressStatus.IN_PROGRESS }?.page?.id
            ?: infos.firstOrNull { it.status == PageProgressStatus.NOT_STARTED }?.page?.id
    }
}
