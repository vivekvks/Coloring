package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ProgressionTracker
import com.example.data.WorldCategory
import com.example.ui.components.AnimatedForestBackdrop
import com.example.ui.components.CartoonIconPillButton
import com.example.ui.components.CategoryWorldCard
import com.example.ui.components.ColorJoyLogo
import com.example.ui.components.LeoMascotView
import com.example.ui.components.Tactile3DButton
import com.example.ui.theme.CreamCloud
import com.example.ui.theme.ForestLeafAccessible
import com.example.ui.theme.ForestLeafDeep
import com.example.ui.theme.ForestLeafShadow
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.SkyLagoonDeep
import com.example.ui.theme.SunbeamGold
import com.example.ui.theme.SunbeamGoldIcon
import com.example.ui.theme.WarmCocoa
import com.example.ui.theme.WhiteHighlight
import com.example.viewmodel.ColorJoyUiState

@Composable
fun HomeScreen(
    uiState: ColorJoyUiState,
    onPlayClick: () -> Unit,
    onCategoryClick: (WorldCategory) -> Unit,
    onSettingsClick: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSound: () -> Unit,
    onLeoClick: () -> Unit
) {
    val settings = uiState.settings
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
            AnimatedForestBackdrop(scrimAlpha = 0.08f)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Game HUD: Clean Glossy 3D Audio, Live Progress & Settings Orbs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CartoonIconPillButton(
                            icon = if (settings.isMusicEnabled) {
                                Icons.Rounded.MusicNote
                            } else {
                                Icons.Rounded.MusicOff
                            },
                            contentDescription = stringResource(
                                id = if (settings.isMusicEnabled) {
                                    R.string.cd_music_on
                                } else {
                                    R.string.cd_music_off
                                }
                            ),
                            isActive = settings.isMusicEnabled,
                            iconTint = if (settings.isMusicEnabled) SkyLagoonDeep else WarmCocoa,
                            hapticsEnabled = settings.hapticsEnabled,
                            testTag = "music_toggle_button",
                            onClick = onToggleMusic
                        )

                        CartoonIconPillButton(
                            icon = if (settings.isSoundEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = stringResource(
                                id = if (settings.isSoundEnabled) {
                                    R.string.cd_sound_on
                                } else {
                                    R.string.cd_sound_off
                                }
                            ),
                            isActive = settings.isSoundEnabled,
                            iconTint = if (settings.isSoundEnabled) ForestLeafShadow else WarmCocoa,
                            hapticsEnabled = settings.hapticsEnabled,
                            testTag = "sound_toggle_button",
                            onClick = onToggleSound
                        )
                    }

                    if (overallProgress.hasStarted) {
                        val starsCd = stringResource(
                            id = R.string.world_cd_stars,
                            overallProgress.earnedStars,
                            overallProgress.maxStars
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CreamCloud.copy(alpha = 0.94f),
                            shadowElevation = 5.dp,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(horizontal = 6.dp)
                                .testTag("home_progress_summary")
                                .semantics(mergeDescendants = true) {
                                    contentDescription = starsCd
                                }
                                .border(
                                    width = 2.dp,
                                    color = if (overallProgress.isAllCompleted) ForestLeafShadow else SunbeamGold,
                                    shape = RoundedCornerShape(50)
                                )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = SunbeamGoldIcon,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${overallProgress.earnedStars}/${overallProgress.maxStars}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmCocoa,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    CartoonIconPillButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(id = R.string.cd_settings),
                        isActive = true,
                        iconTint = WarmCocoa,
                        hapticsEnabled = settings.hapticsEnabled,
                        testTag = "settings_button",
                        onClick = onSettingsClick
                    )
                }

                // 1. ColorJoy Adventures Logo
                ColorJoyLogo()

                // 2. Leo the Lion Hero Stage (commanding center presence)
                LeoMascotView(
                    greetingText = stringResource(id = uiState.leoGreetingRes),
                    bounceTrigger = uiState.leoBounceTrigger,
                    onLeoClick = onLeoClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                // 4. Hero Tactile PLAY Button with Glossy Light Sweep & Leaf Accents
                Tactile3DButton(
                    onClick = onPlayClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .height(72.dp),
                    topColor = ForestLeafAccessible,
                    bottomColor = ForestLeafShadow,
                    lipColor = ForestLeafDeep,
                    cornerRadius = 32.dp,
                    lipHeight = 8.dp,
                    showShimmer = true,
                    showLeafAccents = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    testTag = "play_button"
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = WhiteHighlight,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.play_button),
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            letterSpacing = 1.8.sp,
                            color = WhiteHighlight,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 5-8. Storybook World Portal Dock (Animals, Dinosaurs, Ocean, Fantasy)
                val worlds = uiState.worlds
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CategoryWorldCard(
                            world = worlds[0],
                            onClick = { onCategoryClick(worlds[0]) },
                            hapticsEnabled = settings.hapticsEnabled,
                            progress = worldSummariesByWorld[worlds[0]],
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 78.dp, max = 96.dp)
                        )
                        CategoryWorldCard(
                            world = worlds[1],
                            onClick = { onCategoryClick(worlds[1]) },
                            hapticsEnabled = settings.hapticsEnabled,
                            progress = worldSummariesByWorld[worlds[1]],
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 78.dp, max = 96.dp)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CategoryWorldCard(
                            world = worlds[2],
                            onClick = { onCategoryClick(worlds[2]) },
                            hapticsEnabled = settings.hapticsEnabled,
                            progress = worldSummariesByWorld[worlds[2]],
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 78.dp, max = 96.dp)
                        )
                        CategoryWorldCard(
                            world = worlds[3],
                            onClick = { onCategoryClick(worlds[3]) },
                            hapticsEnabled = settings.hapticsEnabled,
                            progress = worldSummariesByWorld[worlds[3]],
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 78.dp, max = 96.dp)
                        )
                    }
                }
            }
        }
    }
}
