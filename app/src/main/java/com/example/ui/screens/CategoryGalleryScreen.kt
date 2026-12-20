package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.coloring.IllustrationCatalog
import com.example.data.ArtworkSyncBus
import com.example.data.ColoringPagePreview
import com.example.data.PageProgressInfo
import com.example.data.PageProgressStatus
import com.example.data.ProgressionTracker
import com.example.data.WorldCategory
import com.example.ui.components.AnimatedForestBackdrop
import com.example.ui.components.CartoonIconPillButton
import com.example.ui.components.GalleryMotifArtwork
import com.example.ui.components.Tactile3DButton
import com.example.ui.theme.CreamCloud
import com.example.ui.theme.ForestLeafAccessible
import com.example.ui.theme.ForestLeafDeep
import com.example.ui.theme.ForestLeafGreen
import com.example.ui.theme.ForestLeafShadow
import com.example.ui.theme.SkyLagoonLight
import com.example.ui.theme.SunbeamGold
import com.example.ui.theme.SunbeamGoldIcon
import com.example.ui.theme.WarmCocoa
import com.example.ui.theme.WarmCocoaMuted
import com.example.ui.theme.WhiteHighlight
import com.example.viewmodel.ColorJoyUiState

@Composable
fun CategoryGalleryScreen(
    selectedWorld: WorldCategory,
    uiState: ColorJoyUiState,
    onBackClick: () -> Unit,
    onSwitchWorld: (WorldCategory) -> Unit,
    onSettingsClick: () -> Unit,
    onPageSelected: () -> Unit,
    onOpenColoringPage: (String) -> Unit = {}
) {
    val hapticsEnabled = uiState.settings.hapticsEnabled
    var previewedPage by remember { mutableStateOf<ColoringPagePreview?>(null) }
    val liveBusSummary by ArtworkSyncBus.latestSummary.collectAsStateWithLifecycle()
    val pageInfos = remember(selectedWorld, uiState.artworkProgressById, liveBusSummary) {
        ProgressionTracker.pagesProgressForWorld(
            world = selectedWorld,
            progressById = uiState.artworkProgressById,
            liveBusSummary = liveBusSummary
        )
    }
    val worldSummary = remember(selectedWorld, uiState.artworkProgressById, liveBusSummary) {
        ProgressionTracker.worldProgress(
            world = selectedWorld,
            progressById = uiState.artworkProgressById,
            liveBusSummary = liveBusSummary
        )
    }
    val overallByWorld = remember(uiState.worlds, uiState.artworkProgressById, liveBusSummary) {
        ProgressionTracker.overallProgress(
            progressById = uiState.artworkProgressById,
            liveBusSummary = liveBusSummary,
            worlds = uiState.worlds
        ).worldSummaries.associateBy { it.world }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedForestBackdrop(scrimAlpha = 0.24f)

            // Soft world-tinted atmosphere veil
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(selectedWorld.screenBackdropTint.copy(alpha = 0.20f))
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.Center)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CartoonIconPillButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_back),
                        hapticsEnabled = hapticsEnabled,
                        testTag = "back_button",
                        onClick = onBackClick
                    )

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CreamCloud.copy(alpha = 0.96f),
                            shadowElevation = 8.dp,
                            modifier = Modifier.border(
                                2.5.dp,
                                selectedWorld.accentBadgeColor,
                                RoundedCornerShape(50)
                            )
                        ) {
                            Text(
                                text = stringResource(id = selectedWorld.titleRes),
                                style = MaterialTheme.typography.titleLarge,
                                color = WarmCocoa,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .testTag("gallery_title")
                                    .padding(horizontal = 18.dp, vertical = 8.dp)
                            )
                        }
                    }

                    CartoonIconPillButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(id = R.string.cd_settings),
                        hapticsEnabled = hapticsEnabled,
                        testTag = "gallery_settings_button",
                        onClick = onSettingsClick
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick World Switcher Chips
                val chipListState = rememberLazyListState()
                LaunchedEffect(selectedWorld) {
                    val idx = uiState.worlds.indexOf(selectedWorld)
                    if (idx >= 0) {
                        chipListState.animateScrollToItem(idx)
                    }
                }
                LazyRow(
                    state = chipListState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gallery_chip_row")
                ) {
                    items(uiState.worlds, key = { it.id }) { world ->
                        val isSelected = world == selectedWorld
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) world.badgeContainerColor else CreamCloud.copy(alpha = 0.94f),
                            shadowElevation = if (isSelected) 7.dp else 3.dp,
                            modifier = Modifier
                                .testTag("gallery_chip_${world.id}")
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .semantics { selected = isSelected }
                                .border(
                                    width = 2.dp,
                                    color = if (isSelected) WhiteHighlight else world.cardBottomColor,
                                    shape = RoundedCornerShape(50)
                                )
                                .clip(RoundedCornerShape(50))
                                .clickable(role = Role.Tab) {
                                    if (!isSelected) {
                                        onSwitchWorld(world)
                                    }
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                if (overallByWorld[world]?.isCompleted == true) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = if (isSelected) WhiteHighlight else ForestLeafShadow,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = stringResource(id = world.titleRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) WhiteHighlight else WarmCocoa
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Tactile 3D World Showcase Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(y = 5.dp)
                            .shadow(8.dp, RoundedCornerShape(26.dp))
                            .clip(RoundedCornerShape(26.dp))
                            .background(selectedWorld.lipShadowColor)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(selectedWorld.cardTopColor, selectedWorld.cardBottomColor)
                                )
                            )
                            .border(2.5.dp, WhiteHighlight, RoundedCornerShape(26.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .shadow(5.dp, CircleShape)
                                .clip(CircleShape)
                                .background(WhiteHighlight.copy(alpha = 0.85f))
                                .border(2.dp, WhiteHighlight, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = selectedWorld.illustrationRes),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${stringResource(id = selectedWorld.titleRes)} World",
                                style = MaterialTheme.typography.titleLarge,
                                color = WarmCocoa
                            )
                            Text(
                                text = selectedWorld.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarmCocoa,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val galleryWorldProgressCd = if (!worldSummary.isCompleted) {
                                    stringResource(
                                        id = R.string.world_progress_cd,
                                        worldSummary.completedPages,
                                        worldSummary.totalPages
                                    )
                                } else {
                                    null
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (worldSummary.isCompleted) {
                                        ForestLeafShadow
                                    } else {
                                        selectedWorld.badgeContainerColor
                                    },
                                    modifier = Modifier
                                        .testTag("gallery_world_progress")
                                        .semantics(mergeDescendants = true) {
                                            if (galleryWorldProgressCd != null) {
                                                contentDescription = galleryWorldProgressCd
                                            }
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    ) {
                                        if (worldSummary.isCompleted) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = WhiteHighlight,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                        }
                                        Text(
                                            text = if (worldSummary.isCompleted) {
                                                stringResource(
                                                    id = R.string.gallery_world_all_done,
                                                    worldSummary.totalPages
                                                )
                                            } else {
                                                stringResource(
                                                    id = R.string.gallery_world_progress,
                                                    worldSummary.completedPages,
                                                    worldSummary.totalPages
                                                )
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WhiteHighlight,
                                            maxLines = 1
                                        )
                                    }
                                }
                                val worldStarsCd = stringResource(
                                    id = R.string.world_cd_stars,
                                    worldSummary.earnedStars,
                                    worldSummary.maxStars
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = WhiteHighlight.copy(alpha = 0.88f),
                                    modifier = Modifier
                                        .testTag("gallery_world_stars")
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = worldStarsCd
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = if (worldSummary.earnedStars > 0) {
                                                SunbeamGoldIcon
                                            } else {
                                                WarmCocoaMuted.copy(alpha = 0.55f)
                                            },
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "${worldSummary.earnedStars}/${worldSummary.maxStars}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarmCocoa,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Rich 3D Storybook Coloring Page Grid (explicit state for reliable scroll restore)
                val gridState = rememberLazyGridState()
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("gallery_grid"),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(pageInfos, key = { it.page.id }) { info ->
                        ColoringPageCard(
                            info = info,
                            hapticsEnabled = hapticsEnabled,
                            showGuides = uiState.settings.showGuidesEnabled,
                            onClick = {
                                if (IllustrationCatalog.findEntryById(info.page.id) != null) {
                                    onOpenColoringPage(info.page.id)
                                } else {
                                    onPageSelected()
                                    previewedPage = info.page
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    previewedPage?.let { page ->
        PageMilestonePreviewDialog(
            page = page,
            hapticsEnabled = hapticsEnabled,
            onDismiss = { previewedPage = null }
        )
    }
}

@Composable
private fun ColoringPageCard(
    info: PageProgressInfo,
    hapticsEnabled: Boolean,
    showGuides: Boolean,
    onClick: () -> Unit
) {
    val page = info.page
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val pressOffset by animateDpAsState(
        targetValue = if (isPressed) 4.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "page_press_y"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "page_press_scale"
    )

    val shape = RoundedCornerShape(26.dp)

    Box(
        modifier = Modifier
            .testTag("gallery_page_${page.id}")
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(bottom = 6.dp)
    ) {
        // 3D Bottom Lip Shadow
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 6.dp)
                .shadow(8.dp, shape)
                .clip(shape)
                .background(page.world.lipShadowColor)
        )

        val cardBorderColor = when (info.status) {
            PageProgressStatus.COMPLETED -> ForestLeafGreen.copy(alpha = 0.72f)
            PageProgressStatus.IN_PROGRESS -> SunbeamGold.copy(alpha = 0.85f)
            PageProgressStatus.NOT_STARTED -> WhiteHighlight
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = pressOffset)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(WhiteHighlight, CreamCloud)
                    )
                )
                .border(2.5.dp, cardBorderColor, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onClick()
                    }
                )
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Illustrated Storybook Window with Soft Radial Vignette & Depth
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.06f)
                    .shadow(3.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                page.world.cardTopColor.copy(alpha = 0.65f),
                                page.world.cardBottomColor.copy(alpha = 0.85f)
                            )
                        )
                    )
                    .border(2.dp, WhiteHighlight, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                // Glossy window highlight at top
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.75f)
                        .padding(top = 4.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(WhiteHighlight.copy(alpha = 0.45f))
                )

                GalleryMotifArtwork(
                    motif = page.motif,
                    title = page.title,
                    accentColor = page.accentColor,
                    boldOutlines = showGuides,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize()
                )

                if (page.totalRegions > 0) {
                    val pageProgressCd = stringResource(
                        id = R.string.gallery_progress_cd,
                        info.filledCount,
                        page.totalRegions
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = WhiteHighlight.copy(alpha = 0.92f),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "${info.filledCount}/${page.totalRegions}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmCocoa,
                            modifier = Modifier
                                .testTag("gallery_progress_${page.id}")
                                .semantics { contentDescription = pageProgressCd }
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                when (info.status) {
                    PageProgressStatus.COMPLETED,
                    PageProgressStatus.IN_PROGRESS -> {
                        val isDone = info.status == PageProgressStatus.COMPLETED
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isDone) ForestLeafShadow else SunbeamGold,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .testTag("gallery_badge_${page.id}")
                                .semantics(mergeDescendants = true) {}
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = WhiteHighlight,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                }
                                Text(
                                    text = stringResource(
                                        id = if (isDone) {
                                            R.string.gallery_badge_completed
                                        } else {
                                            R.string.gallery_badge_in_progress
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDone) WhiteHighlight else WarmCocoa,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    PageProgressStatus.NOT_STARTED -> {
                        if (info.isRecommendedNext) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SkyLagoonLight.copy(alpha = 0.96f),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .testTag("gallery_next_${page.id}")
                                    .semantics(mergeDescendants = true) {}
                            ) {
                                Text(
                                    text = stringResource(id = R.string.gallery_badge_next),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmCocoa,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = page.title,
                style = MaterialTheme.typography.titleMedium,
                color = WarmCocoa,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(5.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = page.world.cardTopColor,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = page.difficulty,
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmCocoa,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                val starsCd = stringResource(id = R.string.gallery_cd_stars, info.earnedStars)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .testTag("gallery_stars_${page.id}")
                        .semantics(mergeDescendants = true) {
                            contentDescription = starsCd
                        }
                ) {
                    repeat(ProgressionTracker.MAX_STARS_PER_PAGE) { index ->
                        val filled = index < info.earnedStars
                        Icon(
                            imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = null,
                            tint = if (filled) SunbeamGoldIcon else WarmCocoaMuted.copy(alpha = 0.55f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PageMilestonePreviewDialog(
    page: ColoringPagePreview,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = CreamCloud,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gallery_preview_dialog")
                .border(3.dp, WhiteHighlight, RoundedCornerShape(32.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(144.dp)
                        .shadow(6.dp, RoundedCornerShape(26.dp))
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(page.world.cardTopColor, page.world.cardBottomColor)
                            )
                        )
                        .border(2.5.dp, WhiteHighlight, RoundedCornerShape(26.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    GalleryMotifArtwork(
                        motif = page.motif,
                        title = page.title,
                        accentColor = page.accentColor,
                        boldOutlines = true,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = page.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = WarmCocoa,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(id = R.string.preview_modal_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = WarmCocoaMuted,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                Tactile3DButton(
                    onClick = onDismiss,
                    topColor = ForestLeafAccessible,
                    bottomColor = ForestLeafShadow,
                    lipColor = ForestLeafDeep,
                    showShimmer = true,
                    hapticsEnabled = hapticsEnabled,
                    testTag = "preview_modal_close",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = null,
                            tint = WhiteHighlight,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.preview_modal_cta),
                            style = MaterialTheme.typography.labelLarge,
                            color = WhiteHighlight
                        )
                    }
                }
            }
        }
    }
}
