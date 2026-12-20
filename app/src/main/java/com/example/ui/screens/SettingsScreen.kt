package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.AnimatedForestBackdrop
import com.example.ui.components.CartoonIconPillButton
import com.example.ui.components.Tactile3DButton
import com.example.ui.theme.BerryCoralDeep
import com.example.ui.theme.BerryCoralShadow
import com.example.ui.theme.CreamCloud
import com.example.ui.theme.ForestLeafShadow
import com.example.ui.theme.LavenderDreamShadow
import com.example.ui.theme.LeoOrangeShadow
import com.example.ui.theme.SkyLagoonDeep
import com.example.ui.theme.SunbeamGoldLight
import com.example.ui.theme.WarmCocoa
import com.example.ui.theme.WarmCocoaMuted
import com.example.ui.theme.WhiteHighlight
import com.example.viewmodel.ColorJoyUiState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: ColorJoyUiState,
    onBackClick: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSound: () -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onSoundVolumeChange: (Float) -> Unit,
    onMusicVolumeChangeFinished: (Float) -> Unit = onMusicVolumeChange,
    onSoundVolumeChangeFinished: (Float) -> Unit = onSoundVolumeChange,
    onTestSoundClick: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleGuides: () -> Unit,
    onResetDefaults: () -> Unit
) {
    val settings = uiState.settings

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedForestBackdrop(scrimAlpha = 0.28f)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .align(Alignment.Center)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CartoonIconPillButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_back),
                        hapticsEnabled = settings.hapticsEnabled,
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
                            shadowElevation = 6.dp,
                            modifier = Modifier.border(2.dp, WhiteHighlight, RoundedCornerShape(50))
                        ) {
                            Text(
                                text = stringResource(id = R.string.settings_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = WarmCocoa,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .testTag("settings_title")
                                    .padding(horizontal = 18.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.size(50.dp))
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("settings_scroll")
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Music Control Card
                    SettingsToggleCard(
                        icon = Icons.Rounded.MusicNote,
                        iconBg = SkyLagoonDeep,
                        title = stringResource(id = R.string.settings_music),
                        subtitle = stringResource(id = R.string.settings_music_desc),
                        checked = settings.isMusicEnabled,
                        switchTag = "settings_music_switch",
                        onCheckedChange = { onToggleMusic() },
                        extraContent = {
                            VolumeSliderRow(
                                label = stringResource(id = R.string.settings_volume),
                                sliderContentDescription = "${stringResource(id = R.string.settings_music)} ${stringResource(id = R.string.settings_volume)}",
                                value = settings.musicVolume,
                                enabled = settings.isMusicEnabled,
                                accentColor = SkyLagoonDeep,
                                sliderTag = "settings_music_slider",
                                onValueChange = onMusicVolumeChange,
                                onValueChangeFinished = onMusicVolumeChangeFinished
                            )
                        }
                    )

                    // Sound Effects Control Card
                    SettingsToggleCard(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        iconBg = ForestLeafShadow,
                        title = stringResource(id = R.string.settings_sound),
                        subtitle = stringResource(id = R.string.settings_sound_desc),
                        checked = settings.isSoundEnabled,
                        switchTag = "settings_sound_switch",
                        onCheckedChange = { onToggleSound() },
                        extraContent = {
                            VolumeSliderRow(
                                label = stringResource(id = R.string.settings_volume),
                                sliderContentDescription = "${stringResource(id = R.string.settings_sound)} ${stringResource(id = R.string.settings_volume)}",
                                value = settings.soundVolume,
                                enabled = settings.isSoundEnabled,
                                accentColor = ForestLeafShadow,
                                sliderTag = "settings_sound_slider",
                                onValueChange = onSoundVolumeChange,
                                onValueChangeFinished = onSoundVolumeChangeFinished
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Tactile3DButton(
                                onClick = onTestSoundClick,
                                topColor = if (settings.isSoundEnabled) SkyLagoonDeep else Color(0xFFD5CCB9),
                                bottomColor = if (settings.isSoundEnabled) Color(0xFF045687) else Color(0xFFB8AE9C),
                                lipColor = if (settings.isSoundEnabled) Color(0xFF023E61) else Color(0xFF8C8270),
                                cornerRadius = 18.dp,
                                lipHeight = 4.dp,
                                hapticsEnabled = settings.hapticsEnabled,
                                enabled = settings.isSoundEnabled,
                                testTag = "settings_test_sound_button",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        id = if (settings.isSoundEnabled) {
                                            R.string.settings_test_sound
                                        } else {
                                            R.string.settings_test_sound_off
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (settings.isSoundEnabled) WhiteHighlight else WarmCocoa
                                )
                            }
                        }
                    )

                    // Haptics Toggle Card
                    SettingsToggleCard(
                        icon = Icons.Rounded.Vibration,
                        iconBg = LeoOrangeShadow,
                        title = stringResource(id = R.string.settings_haptics),
                        subtitle = stringResource(id = R.string.settings_haptics_desc),
                        checked = settings.hapticsEnabled,
                        switchTag = "settings_haptics_switch",
                        onCheckedChange = { onToggleHaptics() }
                    )

                    // Coloring Guides Toggle Card
                    SettingsToggleCard(
                        icon = Icons.Rounded.Brush,
                        iconBg = LavenderDreamShadow,
                        title = stringResource(id = R.string.settings_guides),
                        subtitle = stringResource(id = R.string.settings_guides_desc),
                        checked = settings.showGuidesEnabled,
                        switchTag = "settings_guides_switch",
                        onCheckedChange = { onToggleGuides() }
                    )

                    // Reset Defaults Button
                    Tactile3DButton(
                        onClick = onResetDefaults,
                        topColor = BerryCoralShadow,
                        bottomColor = BerryCoralDeep,
                        lipColor = Color(0xFF7C0E2D),
                        cornerRadius = 22.dp,
                        lipHeight = 5.dp,
                        hapticsEnabled = settings.hapticsEnabled,
                        testTag = "settings_reset_button",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = WhiteHighlight,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.settings_reset),
                                style = MaterialTheme.typography.labelLarge,
                                color = WhiteHighlight
                            )
                        }
                    }

                    // About ColorJoy Card with Leo
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = CreamCloud.copy(alpha = 0.96f),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, WhiteHighlight, RoundedCornerShape(24.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(SunbeamGoldLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_leo_mascot),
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
                                    text = stringResource(id = R.string.settings_about_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WarmCocoa
                                )
                                Text(
                                    text = stringResource(id = R.string.settings_about_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarmCocoaMuted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleCard(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    switchTag: String,
    onCheckedChange: (Boolean) -> Unit,
    extraContent: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CreamCloud.copy(alpha = 0.96f),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, WhiteHighlight, RoundedCornerShape(24.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = WhiteHighlight,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmCocoa
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarmCocoaMuted
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier
                        .testTag(switchTag)
                        .semantics { contentDescription = title },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = WhiteHighlight,
                        checkedTrackColor = ForestLeafShadow,
                        uncheckedThumbColor = WhiteHighlight,
                        uncheckedTrackColor = WarmCocoaMuted.copy(alpha = 0.55f)
                    )
                )
            }

            if (extraContent != null) {
                Spacer(modifier = Modifier.height(10.dp))
                extraContent()
            }
        }
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    sliderContentDescription: String,
    value: Float,
    enabled: Boolean,
    accentColor: Color,
    sliderTag: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit = onValueChange
) {
    var dragValue by remember { mutableFloatStateOf(value) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(value, isDragging) {
        if (!isDragging) {
            dragValue = value
        }
    }

    val displayValue = if (isDragging) dragValue else value

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label ${(displayValue * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) WarmCocoa else WarmCocoaMuted,
            maxLines = 1,
            modifier = Modifier
                .widthIn(min = 88.dp)
                .padding(end = 4.dp)
        )
        val interactionSource = remember { MutableInteractionSource() }
        val sliderColors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = accentColor.copy(alpha = 0.32f)
        )
        @OptIn(ExperimentalMaterial3Api::class)
        Slider(
            value = displayValue,
            onValueChange = { next ->
                isDragging = true
                dragValue = next
                onValueChange(next)
            },
            onValueChangeFinished = {
                val finalValue = dragValue
                isDragging = false
                onValueChangeFinished(finalValue)
            },
            enabled = enabled,
            interactionSource = interactionSource,
            colors = sliderColors,
            thumb = {
                Box(
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SliderDefaults.Thumb(
                        interactionSource = interactionSource,
                        colors = sliderColors,
                        enabled = enabled
                    )
                }
            },
            modifier = Modifier
                .weight(1f)
                .testTag(sliderTag)
                .semantics { contentDescription = sliderContentDescription }
        )
    }
}
