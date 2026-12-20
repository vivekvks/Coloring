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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ProgressionTracker
import com.example.data.WorldCategory
import com.example.data.WorldProgressSummary
import com.example.ui.components.AnimatedForestBackdrop
import com.example.ui.components.CartoonIconPillButton
import com.example.ui.theme.CreamCloud
import com.example.ui.theme.ForestLeafShadow
import com.example.ui.theme.SkyLagoonLight
import com.example.ui.theme.SunbeamGold
import com.example.ui.theme.SunbeamGoldIcon
import com.example.ui.theme.SunbeamGoldLight
import com.example.ui.theme.WarmCocoa
import com.example.ui.theme.WarmCocoaMuted
import com.example.ui.theme.WhiteHighlight
import com.example.viewmodel.ColorJoyUiState

@Composable
fun WorldSelectionScreen(
    uiState: ColorJoyUiState,
    onBackClick: () -> Unit,
    onWorldClick: (WorldCategory) -> Unit,
    onSettingsClick: () -> Unit
) {
    val hapticsEnabled = uiState.settings.hapticsEnabled
    val overallProgress = remember(uiState.worlds, uiState.artworkProgressById) {
        ProgressionTracker.overallProgress(
            progressById = uiState.artworkProgressById,
            worlds = uiState.worlds
        )
    }
    val worldSummariesByWorld = remember(overallProgress) {
        overallProgress.worldSummaries.associateBy { it.world }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedForestBackdrop(scrimAlpha = 0.24f)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .align(Alignment.Center)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                // Top Header Bar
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
                            color = CreamCloud.copy(alpha = 0.94f),
                            shadowElevation = 6.dp,
                            modifier = Modifier.border(2.dp, WhiteHighlight, RoundedCornerShape(50))
                        ) {
                            Text(
                                text = stringResource(id = R.string.world_select_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = WarmCocoa,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .testTag("world_select_title")
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }

                    CartoonIconPillButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(id = R.string.cd_settings),
                        hapticsEnabled = hapticsEnabled,
                        testTag = "world_settings_button",
                        onClick = onSettingsClick
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val worldListState = androidx.compose.foundation.lazy.rememberLazyListState()
                LazyColumn(
                    state = worldListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("world_list"),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 3D Storybook World Map Diorama Hero
                    item {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            shadowElevation = 10.dp,
                            color = CreamCloud,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(3.dp, WhiteHighlight, RoundedCornerShape(28.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_world_map_banner),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = CreamCloud.copy(alpha = 0.92f),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 10.dp)
                                        .border(1.5.dp, SunbeamGold, RoundedCornerShape(50))
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.world_select_subtitle),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = WarmCocoa,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Overall Star & Page Progress Summary Pill
                    item {
                        val overallPagesCd = if (overallProgress.isAllCompleted) {
                            stringResource(id = R.string.world_badge_all_complete)
                        } else {
                            stringResource(
                                id = R.string.world_progress_cd,
                                overallProgress.completedPages,
                                overallProgress.totalPages
                            )
                        }
                        val overallCd = stringResource(
                            id = R.string.world_overall_progress_cd,
                            overallProgress.earnedStars,
                            overallProgress.maxStars,
                            overallPagesCd
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (overallProgress.isAllCompleted) {
                                ForestLeafShadow
                            } else {
                                CreamCloud.copy(alpha = 0.96f)
                            },
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("world_overall_progress")
                                .semantics(mergeDescendants = true) {
                                    contentDescription = overallCd
                                }
                                .border(
                                    width = 2.dp,
                                    color = if (overallProgress.isAllCompleted) WhiteHighlight else SunbeamGold,
                                    shape = RoundedCornerShape(50)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (overallProgress.isAllCompleted) SunbeamGoldLight else SunbeamGoldIcon,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        id = R.string.world_overall_stars,
                                        overallProgress.earnedStars,
                                        overallProgress.maxStars
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (overallProgress.isAllCompleted) WhiteHighlight else WarmCocoa,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (overallProgress.isAllCompleted) {
                                        WhiteHighlight.copy(alpha = 0.25f)
                                    } else {
                                        SunbeamGold.copy(alpha = 0.24f)
                                    }
                                ) {
                                    Text(
                                        text = if (overallProgress.isAllCompleted) {
                                            stringResource(id = R.string.world_badge_all_complete)
                                        } else {
                                            stringResource(
                                                id = R.string.world_overall_pages_done,
                                                overallProgress.completedPages,
                                                overallProgress.totalPages
                                            )
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (overallProgress.isAllCompleted) WhiteHighlight else WarmCocoa,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    items(uiState.worlds, key = { it.id }) { world ->
                        val worldProgress = worldSummariesByWorld[world]
                        WorldTrailCard(
                            world = world,
                            progress = worldProgress,
                            isRecommendedNext = overallProgress.hasStarted &&
                                overallProgress.recommendedNextWorld == world &&
                                worldProgress?.isCompleted != true,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { onWorldClick(world) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorldTrailCard(
    world: WorldCategory,
    progress: WorldProgressSummary?,
    isRecommendedNext: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val pressOffset by animateDpAsState(
        targetValue = if (isPressed) 4.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "world_card_y"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "world_card_scale"
    )

    val shape = RoundedCornerShape(26.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("world_card_${world.id}")
            .sizeIn(minHeight = 96.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(bottom = 6.dp)
    ) {
        // 3D Bottom Shadow Lip
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 6.dp)
                .shadow(8.dp, shape)
                .clip(shape)
                .background(world.lipShadowColor)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = pressOffset)
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        listOf(world.cardTopColor, world.cardBottomColor)
                    )
                )
                .border(2.5.dp, WhiteHighlight.copy(alpha = 0.88f), shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = WhiteHighlight),
                    role = Role.Button,
                    onClick = {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onClick()
                    }
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .shadow(5.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(WhiteHighlight, world.cardTopColor)
                        )
                    )
                    .border(2.dp, WhiteHighlight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = world.illustrationRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = world.titleRes),
                    style = MaterialTheme.typography.headlineMedium,
                    color = WarmCocoa,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = world.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmCocoa,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val totalPages = progress?.totalPages ?: 0
                    val completedPages = progress?.completedPages ?: 0
                    val earnedStars = progress?.earnedStars ?: 0
                    val maxStars = progress?.maxStars ?: (totalPages * ProgressionTracker.MAX_STARS_PER_PAGE)
                    val isWorldDone = progress?.isCompleted == true
                    val hasWorldProgress = progress?.hasStarted == true

                    val worldProgressCd = if (!isWorldDone && hasWorldProgress) {
                        stringResource(id = R.string.world_progress_cd, completedPages, totalPages)
                    } else {
                        null
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isWorldDone) ForestLeafShadow else world.badgeContainerColor,
                        modifier = Modifier
                            .testTag("world_progress_${world.id}")
                            .semantics(mergeDescendants = true) {
                                if (worldProgressCd != null) {
                                    contentDescription = worldProgressCd
                                }
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            if (isWorldDone) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = WhiteHighlight,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            Text(
                                text = when {
                                    isWorldDone -> stringResource(id = R.string.world_badge_done)
                                    hasWorldProgress -> stringResource(
                                        id = R.string.world_overall_pages_done,
                                        completedPages,
                                        totalPages
                                    )
                                    else -> world.badgeTag
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = WhiteHighlight,
                                maxLines = 1
                            )
                        }
                    }

                    val starsCd = stringResource(id = R.string.world_cd_stars, earnedStars, maxStars)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = WhiteHighlight.copy(alpha = 0.86f),
                        modifier = Modifier
                            .testTag("world_stars_${world.id}")
                            .semantics(mergeDescendants = true) {
                                contentDescription = starsCd
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (earnedStars > 0) SunbeamGoldIcon else WarmCocoaMuted.copy(alpha = 0.55f),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "$earnedStars/$maxStars",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmCocoa,
                                maxLines = 1
                            )
                        }
                    }

                    if (isRecommendedNext) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SkyLagoonLight,
                            modifier = Modifier
                                .testTag("world_next_${world.id}")
                                .semantics(mergeDescendants = true) {}
                        ) {
                            Text(
                                text = stringResource(id = R.string.world_badge_next),
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmCocoa,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(world.badgeContainerColor)
                    .border(2.dp, WhiteHighlight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = WhiteHighlight,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
