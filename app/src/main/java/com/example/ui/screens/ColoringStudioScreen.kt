package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.coloring.BrushSizePreset
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringIllustration
import com.example.coloring.ColoringPalette
import com.example.coloring.ColoringTool
import com.example.coloring.IllustrationCatalog
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import com.example.coloring.StudioUxRules
import com.example.coloring.ViewportState
import com.example.coloring.ViewportTransform
import com.example.coloring.CachedIllustrationGeometry
import com.example.coloring.CommittedPaintBitmapCache
import com.example.coloring.IllustrationGeometryCache
import com.example.coloring.buildSmoothStrokePath
import com.example.ui.components.AnimatedForestBackdrop
import com.example.ui.components.CatalogIllustrationArtwork
import com.example.ui.components.CharacterEyesBlinkLayer
import com.example.ui.components.StaticFloatState
import com.example.ui.components.StudioCharacterMotionState
import com.example.ui.components.StudioSparkleOverlay
import com.example.ui.components.Tactile3DButton
import com.example.ui.components.computeStudioCharacterLayerTransform
import com.example.ui.components.rememberIsScreenResumed
import com.example.ui.components.rememberStudioCharacterMotion
import com.example.ui.theme.BerryCoral
import com.example.ui.theme.BerryCoralShadow
import com.example.ui.theme.CreamCloud
import com.example.ui.theme.ForestLeafAccessible
import com.example.ui.theme.ForestLeafDeep
import com.example.ui.theme.ForestLeafGreen
import com.example.ui.theme.ForestLeafShadow
import com.example.ui.theme.LavenderDream
import com.example.ui.theme.LeoOrange
import com.example.ui.theme.LeoOrangeLight
import com.example.ui.theme.LeoOrangeShadow
import com.example.ui.theme.SkyLagoon
import com.example.ui.theme.SkyLagoonDeep
import com.example.ui.theme.SkyLagoonLight
import com.example.ui.theme.SkyLagoonShadow
import com.example.ui.theme.SoftParchment
import com.example.ui.theme.SunbeamGold
import com.example.ui.theme.SunbeamGoldIcon
import com.example.ui.theme.SunbeamGoldLight
import com.example.ui.theme.SunbeamGoldShadow
import com.example.ui.theme.WarmCocoa
import com.example.ui.theme.WarmCocoaMuted
import com.example.ui.theme.WhiteHighlight
import com.example.viewmodel.ColoringStudioUiState
import com.example.viewmodel.ColoringStudioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val OutlineInkColor = Color(0xFF1F1715)

private val ConfettiColors = listOf(
    SunbeamGold,
    BerryCoral,
    SkyLagoon,
    ForestLeafGreen,
    LavenderDream,
    LeoOrange
)

private val CelebrationHaloColors = listOf(
    SunbeamGold.copy(alpha = 0.36f),
    Color.Transparent
)

@Composable
fun ColoringStudioScreen(
    studioViewModel: ColoringStudioViewModel,
    hapticsEnabled: Boolean,
    isMusicEnabled: Boolean = true,
    isSoundEnabled: Boolean = true,
    onBackClick: () -> Unit,
    onToggleMusic: () -> Unit = {},
    onToggleSound: () -> Unit = {},
    onPlayTapSound: () -> Unit,
    onPlayColorSelectSound: (Int) -> Unit = { onPlayTapSound() },
    onPlayBrushSound: () -> Unit = {},
    onPlayEraserSound: () -> Unit = {},
    onPlayBucketSound: () -> Unit,
    onPlayUndoSound: () -> Unit = { onPlayTapSound() },
    onPlayRedoSound: () -> Unit = { onPlayTapSound() },
    onPlayRegionCompleteSound: (Boolean) -> Unit = {},
    onPlaySaveSound: () -> Unit,
    onPlayCelebrationSound: () -> Unit
) {
    val uiState by studioViewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val isScreenResumed = rememberIsScreenResumed()
    val hasCharacter = remember(uiState.illustration.id) {
        IllustrationCatalog.hasCharacter(uiState.illustration.id)
    }
    val isActivelyPainting by studioViewModel.isActivelyPainting.collectAsStateWithLifecycle()
    val characterMotion = rememberStudioCharacterMotion(
        isScreenActive = isScreenResumed,
        isLoading = uiState.isLoading || !uiState.isMaskReady,
        hasCharacter = hasCharacter,
        isActivelyPainting = isActivelyPainting,
        reactionEvent = uiState.lastRegionReaction,
        completionBurstId = uiState.completionBurstId
    )
    var canvasPixelSize by remember { mutableStateOf(IntSize.Zero) }
    var showSavedBanner by remember { mutableStateOf(false) }
    var showSaveErrorBanner by remember { mutableStateOf(false) }
    var clearConfirmArmed by remember { mutableStateOf(false) }

    val hasCanvasContent = uiState.document.regionColors.isNotEmpty() ||
        uiState.document.strokes.isNotEmpty() ||
        uiState.document.effectivePaintOperations().isNotEmpty()

    LaunchedEffect(uiState.saveConfirmationCount) {
        if (uiState.saveConfirmationCount > 0) {
            showSaveErrorBanner = false
            showSavedBanner = true
            delay(1800)
            showSavedBanner = false
        }
    }

    LaunchedEffect(uiState.saveErrorCount) {
        if (uiState.saveErrorCount > 0) {
            showSavedBanner = false
            showSaveErrorBanner = true
            delay(2600)
            showSaveErrorBanner = false
        }
    }

    LaunchedEffect(clearConfirmArmed, hasCanvasContent) {
        if (!hasCanvasContent && clearConfirmArmed) {
            clearConfirmArmed = false
        } else if (clearConfirmArmed) {
            delay(StudioUxRules.CLEAR_ARM_TIMEOUT_MS)
            clearConfirmArmed = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                studioViewModel.onStrokeCancel()
                studioViewModel.saveArtwork(explicitFeedback = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            studioViewModel.onStrokeCancel()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var exitTriggered by remember { mutableStateOf(false) }
    val handleExit: () -> Unit = {
        if (!exitTriggered) {
            exitTriggered = true
            studioViewModel.onStrokeCancel()
            studioViewModel.saveArtwork(
                explicitFeedback = false,
                onFinished = { onBackClick() }
            )
        }
    }

    BackHandler(onBack = handleExit)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("coloring_studio_screen"),
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedForestBackdrop(scrimAlpha = 0.24f, animate = false)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .align(Alignment.Center)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Studio Action Bar
                StudioTopBar(
                    uiState = uiState,
                    hapticsEnabled = hapticsEnabled,
                    onBackClick = handleExit,
                    onUndoClick = {
                        clearConfirmArmed = false
                        studioViewModel.undo(onUndoSound = onPlayUndoSound)
                    },
                    onRedoClick = {
                        clearConfirmArmed = false
                        studioViewModel.redo(onRedoSound = onPlayRedoSound)
                    },
                    onSaveClick = {
                        clearConfirmArmed = false
                        studioViewModel.saveArtwork(
                            explicitFeedback = true,
                            onSavedSound = onPlaySaveSound
                        )
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Zoom, Audio Toggles & Clear Strip
                StudioUtilityBar(
                    viewport = uiState.viewport,
                    hasCanvasContent = hasCanvasContent,
                    clearConfirmArmed = clearConfirmArmed,
                    isMusicEnabled = isMusicEnabled,
                    isSoundEnabled = isSoundEnabled,
                    hapticsEnabled = hapticsEnabled,
                    onZoomIn = {
                        clearConfirmArmed = false
                        onPlayTapSound()
                        studioViewModel.zoomIn(
                            canvasPixelSize.width.toFloat(),
                            canvasPixelSize.height.toFloat()
                        )
                    },
                    onZoomOut = {
                        clearConfirmArmed = false
                        onPlayTapSound()
                        studioViewModel.zoomOut(
                            canvasPixelSize.width.toFloat(),
                            canvasPixelSize.height.toFloat()
                        )
                    },
                    onResetZoom = {
                        clearConfirmArmed = false
                        if (StudioUxRules.canResetViewport(uiState.viewport)) {
                            onPlayTapSound()
                            studioViewModel.resetZoom()
                        }
                    },
                    onToggleMusic = onToggleMusic,
                    onToggleSound = onToggleSound,
                    onClear = {
                        when (StudioUxRules.nextClearAction(clearConfirmArmed, hasCanvasContent)) {
                            StudioUxRules.ClearActionOutcome.IGNORED -> Unit
                            StudioUxRules.ClearActionOutcome.ARMED -> {
                                onPlayTapSound()
                                clearConfirmArmed = true
                            }
                            StudioUxRules.ClearActionOutcome.CLEAR_CONFIRMED -> {
                                clearConfirmArmed = false
                                studioViewModel.clearCanvas(onClearedSound = onPlayUndoSound)
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Central Tactile White Coloring Artboard
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val boardSide = min(maxWidth.value, maxHeight.value).dp
                    val readActiveStrokePoints = remember(studioViewModel) {
                        { block: (List<NormalizedPoint>) -> Unit ->
                            studioViewModel.readActiveStrokePoints(block)
                        }
                    }
                    ColoringArtboardCard(
                        uiState = uiState,
                        activeStrokeFlow = studioViewModel.activeStrokeState,
                        readActiveStrokePoints = readActiveStrokePoints,
                        hasCharacter = hasCharacter,
                        characterMotion = characterMotion,
                        modifier = Modifier
                            .size(boardSide)
                            .testTag("coloring_canvas_board"),
                        onCanvasMeasured = { canvasPixelSize = it },
                        onBucketTap = { nx, ny ->
                            clearConfirmArmed = false
                            studioViewModel.onBucketTap(
                                nx = nx,
                                ny = ny,
                                onFilledSound = onPlayBucketSound,
                                onRegionCompletedSound = { onPlayRegionCompleteSound(hasCharacter) },
                                onCompletedSound = onPlayCelebrationSound
                            )
                        },
                        onStrokeStart = { nx, ny ->
                            clearConfirmArmed = false
                            studioViewModel.onStrokeStart(
                                nx = nx,
                                ny = ny,
                                onBrushSound = onPlayBrushSound,
                                onEraserSound = onPlayEraserSound
                            )
                        },
                        onStrokeMove = { nx, ny ->
                            studioViewModel.onStrokeMove(
                                nx = nx,
                                ny = ny,
                                onBrushSound = onPlayBrushSound,
                                onEraserSound = onPlayEraserSound
                            )
                        },
                        onStrokeEnd = {
                            studioViewModel.onStrokeEnd(
                                onRegionCompletedSound = { onPlayRegionCompleteSound(hasCharacter) },
                                onCompletedSound = onPlayCelebrationSound
                            )
                        },
                        onStrokeCancel = { studioViewModel.onStrokeCancel() },
                        onGestureTransform = { cx, cy, panX, panY, zoom, w, h ->
                            studioViewModel.onGestureTransform(cx, cy, panX, panY, zoom, w, h)
                        }
                    )

                    // Floating Save Confirmation Pill
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showSavedBanner,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ForestLeafShadow,
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .testTag("save_toast")
                                .semantics { liveRegion = LiveRegionMode.Polite }
                                .border(2.dp, WhiteHighlight, RoundedCornerShape(50))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = WhiteHighlight,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.studio_saved_toast),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WhiteHighlight
                                )
                            }
                        }
                    }

                    // Floating Save Error Pill
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showSaveErrorBanner && !showSavedBanner,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BerryCoralShadow,
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .testTag("save_error_toast")
                                .semantics { liveRegion = LiveRegionMode.Polite }
                                .border(2.dp, WhiteHighlight, RoundedCornerShape(50))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = WhiteHighlight,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.studio_save_error_toast),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WhiteHighlight
                                )
                            }
                        }
                    }

                    // Floating Confirm Clear Pill (non-blocking two-tap safety)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = clearConfirmArmed && hasCanvasContent && !showSavedBanner && !showSaveErrorBanner,
                        enter = fadeIn() + scaleIn(initialScale = 0.9f),
                        exit = fadeOut() + scaleOut(targetScale = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BerryCoralShadow,
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .testTag("clear_confirm_pill")
                                .semantics { liveRegion = LiveRegionMode.Polite }
                                .border(2.dp, WhiteHighlight, RoundedCornerShape(50))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = WhiteHighlight,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.studio_clear_confirm_hint),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WhiteHighlight
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom Tool & Color Palette Dock
                StudioBottomDock(
                    selectedTool = uiState.selectedTool,
                    selectedColor = uiState.selectedColor,
                    brushSize = uiState.brushSize,
                    hapticsEnabled = hapticsEnabled,
                    onSelectTool = { tool ->
                        clearConfirmArmed = false
                        if (uiState.selectedTool != tool) {
                            onPlayTapSound()
                            studioViewModel.selectTool(tool)
                        }
                    },
                    onSelectBrushSize = { preset ->
                        clearConfirmArmed = false
                        if (uiState.brushSize != preset) {
                            onPlayTapSound()
                            studioViewModel.selectBrushSize(preset)
                        }
                    },
                    onSelectColor = { swatchIndex, color ->
                        clearConfirmArmed = false
                        if (uiState.selectedColor != color || uiState.selectedTool == ColoringTool.ERASER) {
                            onPlayColorSelectSound(swatchIndex)
                        }
                        studioViewModel.selectColor(color)
                    }
                )
            }
        }
    }

    if (uiState.showCompletionDialog) {
        CompletionCelebrationDialog(
            illustrationId = uiState.illustration.id,
            illustrationTitle = uiState.illustration.title,
            hapticsEnabled = hapticsEnabled,
            isScreenActive = isScreenResumed,
            onKeepColoring = {
                onPlayTapSound()
                studioViewModel.dismissCompletionDialog()
            },
            onSaveAndDone = {
                studioViewModel.dismissCompletionDialog()
                handleExit()
            }
        )
    }
}

@Composable
private fun StudioTopBar(
    uiState: ColoringStudioUiState,
    hapticsEnabled: Boolean,
    onBackClick: () -> Unit,
    onUndoClick: () -> Unit,
    onRedoClick: () -> Unit,
    onSaveClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StudioCircleActionButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(id = R.string.cd_back),
            enabled = true,
            topColor = CreamCloud,
            bottomColor = Color(0xFFFFE5AE),
            lipColor = Color(0xFFC99545),
            hapticsEnabled = hapticsEnabled,
            testTag = "back_button",
            onClick = onBackClick
        )

        // Progress Star Pill with gentle pop when a region is colored
        val progressPillScale = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(uiState.filledRegionCount) {
            if (uiState.filledRegionCount > 0) {
                progressPillScale.snapTo(1f)
                progressPillScale.animateTo(
                    targetValue = 1.09f,
                    animationSpec = tween(durationMillis = 120)
                )
                progressPillScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                )
            }
        }
        val isPageDone = uiState.isCompleted
        val progressPillCd = if (isPageDone) {
            stringResource(id = R.string.studio_progress_done_cd, uiState.totalFillableCount)
        } else {
            stringResource(
                id = R.string.studio_progress_cd,
                uiState.filledRegionCount,
                uiState.totalFillableCount
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = CreamCloud.copy(alpha = 0.96f),
            shadowElevation = 6.dp,
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    val s = progressPillScale.value
                    scaleX = s
                    scaleY = s
                }
                .testTag("studio_progress_pill")
                .semantics(mergeDescendants = true) {
                    contentDescription = progressPillCd
                }
                .border(2.5.dp, if (isPageDone) ForestLeafShadow else SunbeamGold, RoundedCornerShape(50))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                Icon(
                    imageVector = if (isPageDone) Icons.Rounded.Check else Icons.Rounded.Star,
                    contentDescription = null,
                    tint = if (isPageDone) ForestLeafShadow else SunbeamGoldIcon,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(
                        id = R.string.studio_progress_format,
                        uiState.filledRegionCount,
                        uiState.totalFillableCount
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmCocoa,
                    maxLines = 1
                )
            }
        }

        StudioCircleActionButton(
            icon = Icons.AutoMirrored.Rounded.Undo,
            contentDescription = stringResource(id = R.string.studio_undo),
            enabled = uiState.document.canUndo,
            topColor = SkyLagoonLight,
            bottomColor = SkyLagoon,
            lipColor = SkyLagoonShadow,
            iconTint = if (uiState.document.canUndo) WarmCocoa else WarmCocoa.copy(alpha = 0.60f),
            hapticsEnabled = hapticsEnabled,
            testTag = "undo_button",
            onClick = onUndoClick
        )

        StudioCircleActionButton(
            icon = Icons.AutoMirrored.Rounded.Redo,
            contentDescription = stringResource(id = R.string.studio_redo),
            enabled = uiState.document.canRedo,
            topColor = SkyLagoonLight,
            bottomColor = SkyLagoon,
            lipColor = SkyLagoonShadow,
            iconTint = if (uiState.document.canRedo) WarmCocoa else WarmCocoa.copy(alpha = 0.60f),
            hapticsEnabled = hapticsEnabled,
            testTag = "redo_button",
            onClick = onRedoClick
        )

        StudioCircleActionButton(
            icon = Icons.Rounded.Save,
            contentDescription = stringResource(id = R.string.studio_save),
            enabled = !uiState.isSaving,
            topColor = ForestLeafAccessible,
            bottomColor = ForestLeafShadow,
            lipColor = ForestLeafDeep,
            iconTint = WhiteHighlight,
            hapticsEnabled = hapticsEnabled,
            testTag = "save_button",
            onClick = onSaveClick
        )
    }
}

@Composable
private fun StudioUtilityBar(
    viewport: ViewportState,
    hasCanvasContent: Boolean,
    clearConfirmArmed: Boolean,
    isMusicEnabled: Boolean,
    isSoundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onResetZoom: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSound: () -> Unit,
    onClear: () -> Unit
) {
    val canReset = StudioUxRules.canResetViewport(viewport)
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SmallPillButton(
                icon = Icons.Rounded.ZoomOut,
                contentDescription = stringResource(id = R.string.studio_zoom_out),
                enabled = viewport.scale > ViewportState.MIN_SCALE + 0.02f,
                hapticsEnabled = hapticsEnabled,
                testTag = "zoom_out_button",
                onClick = onZoomOut
            )

            Surface(
                shape = RoundedCornerShape(50),
                color = if (canReset) SkyLagoonLight.copy(alpha = 0.96f) else CreamCloud.copy(alpha = 0.78f),
                shadowElevation = if (canReset) 5.dp else 2.dp,
                modifier = Modifier
                    .testTag("zoom_reset_button")
                    .semantics(mergeDescendants = true) {}
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .border(
                        width = 2.dp,
                        color = if (canReset) SkyLagoonShadow.copy(alpha = 0.85f) else WhiteHighlight.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(50)
                    )
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = canReset, role = Role.Button, onClick = onResetZoom)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = stringResource(
                            id = if (canReset) R.string.studio_zoom_reset else R.string.studio_zoom_fit_cd
                        ),
                        tint = if (canReset) WarmCocoa else WarmCocoa.copy(alpha = 0.72f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    val pct = (viewport.scale * 100f).roundToInt()
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (canReset) WarmCocoa else WarmCocoa.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
            }

            SmallPillButton(
                icon = Icons.Rounded.ZoomIn,
                contentDescription = stringResource(id = R.string.studio_zoom_in),
                enabled = viewport.scale < ViewportState.MAX_SCALE - 0.02f,
                hapticsEnabled = hapticsEnabled,
                testTag = "zoom_in_button",
                onClick = onZoomIn
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SmallPillButton(
                icon = if (isMusicEnabled) {
                    Icons.Rounded.MusicNote
                } else {
                    Icons.Rounded.MusicOff
                },
                contentDescription = stringResource(
                    id = if (isMusicEnabled) {
                        R.string.cd_music_on
                    } else {
                        R.string.cd_music_off
                    }
                ),
                enabled = true,
                isActiveVisual = isMusicEnabled,
                activeIconTint = SkyLagoonDeep,
                activeBorderColor = SkyLagoonShadow.copy(alpha = 0.85f),
                hapticsEnabled = hapticsEnabled,
                testTag = "studio_music_toggle_button",
                onClick = onToggleMusic
            )

            SmallPillButton(
                icon = if (isSoundEnabled) {
                    Icons.AutoMirrored.Rounded.VolumeUp
                } else {
                    Icons.AutoMirrored.Rounded.VolumeOff
                },
                contentDescription = stringResource(
                    id = if (isSoundEnabled) {
                        R.string.cd_sound_on
                    } else {
                        R.string.cd_sound_off
                    }
                ),
                enabled = true,
                isActiveVisual = isSoundEnabled,
                activeIconTint = ForestLeafShadow,
                activeBorderColor = ForestLeafShadow.copy(alpha = 0.80f),
                hapticsEnabled = hapticsEnabled,
                testTag = "studio_sound_toggle_button",
                onClick = onToggleSound
            )

            SmallPillButton(
                icon = if (clearConfirmArmed && hasCanvasContent) {
                    Icons.Rounded.Check
                } else {
                    Icons.Rounded.Refresh
                },
                contentDescription = stringResource(
                    id = if (clearConfirmArmed && hasCanvasContent) {
                        R.string.studio_clear_confirm_cd
                    } else {
                        R.string.studio_clear
                    }
                ),
                enabled = hasCanvasContent,
                isActiveVisual = hasCanvasContent,
                activeIconTint = if (clearConfirmArmed) WhiteHighlight else WarmCocoa,
                activeBorderColor = if (clearConfirmArmed) WhiteHighlight else WhiteHighlight,
                containerColorOverride = if (clearConfirmArmed && hasCanvasContent) BerryCoralShadow else null,
                hapticsEnabled = hapticsEnabled,
                testTag = "clear_canvas_button",
                onClick = onClear
            )
        }
    }
}

@Composable
private fun ColoringArtboardCard(
    uiState: ColoringStudioUiState,
    activeStrokeFlow: StateFlow<com.example.viewmodel.ActiveStrokeState>,
    readActiveStrokePoints: ((List<NormalizedPoint>) -> Unit) -> Unit,
    hasCharacter: Boolean,
    characterMotion: StudioCharacterMotionState,
    modifier: Modifier = Modifier,
    onCanvasMeasured: (IntSize) -> Unit,
    onBucketTap: (Float, Float) -> Unit,
    onStrokeStart: (Float, Float) -> Unit,
    onStrokeMove: (Float, Float) -> Unit,
    onStrokeEnd: () -> Unit,
    onStrokeCancel: () -> Unit,
    onGestureTransform: (Float, Float, Float, Float, Float, Float, Float) -> Unit
) {
    val artShape = RoundedCornerShape(28.dp)
    val viewConfig = LocalViewConfiguration.current

    val currentTool by rememberUpdatedState(uiState.selectedTool)
    val currentViewport by rememberUpdatedState(uiState.viewport)
    val currentIsLoading by rememberUpdatedState(uiState.isLoading || !uiState.isMaskReady)
    val currentOnBucketTap by rememberUpdatedState(onBucketTap)
    val currentOnStrokeStart by rememberUpdatedState(onStrokeStart)
    val currentOnStrokeMove by rememberUpdatedState(onStrokeMove)
    val currentOnStrokeEnd by rememberUpdatedState(onStrokeEnd)
    val currentOnStrokeCancel by rememberUpdatedState(onStrokeCancel)
    val currentOnGesture by rememberUpdatedState(onGestureTransform)

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val currentCanvasSize by rememberUpdatedState(canvasSize)

    Box(modifier = modifier.padding(bottom = 5.dp)) {
        // 3D Artboard Drop Lip
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 5.dp)
                .shadow(12.dp, artShape)
                .clip(artShape)
                .background(Color(0xFFCBBBA0))
        )

        val artBorderColor = if (uiState.selectedTool == ColoringTool.ERASER) {
            BerryCoral.copy(alpha = 0.85f)
        } else {
            CreamCloud
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .shadow(6.dp, artShape)
                .clip(artShape)
                .background(Color.White)
                .border(if (uiState.selectedTool == ColoringTool.ERASER) 3.5.dp else 3.dp, artBorderColor, artShape)
                .onSizeChanged { newSize ->
                    canvasSize = newSize
                    onCanvasMeasured(newSize)
                }
                .pointerInput(Unit) {
                    val touchSlop = viewConfig.touchSlop
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        if (currentIsLoading) {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                            return@awaitEachGesture
                        }
                        val startPos = firstDown.position
                        var movedPastSlop = false
                        var movedPastStrokeThreshold = false
                        var isMultiTouch = false
                        var strokeStarted = false
                        var pendingStartPt: NormalizedPoint? = null
                        var lastSinglePos = startPos
                        val strokeStartThreshold = touchSlop * StudioUxRules.STROKE_DRAG_SLOP_FACTOR

                        val w = currentCanvasSize.width.toFloat()
                        val h = currentCanvasSize.height.toFloat()

                        if (currentTool == ColoringTool.BRUSH || currentTool == ColoringTool.ERASER) {
                            pendingStartPt = ViewportTransform.screenToNormalizedClamped(
                                screenX = startPos.x,
                                screenY = startPos.y,
                                canvasWidth = w,
                                canvasHeight = h,
                                viewport = currentViewport
                            )
                        }

                        try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val activePointers = event.changes.filter { it.pressed }

                            if (activePointers.size >= 2) {
                                if (!isMultiTouch) {
                                    isMultiTouch = true
                                    val action = StudioUxRules.resolveBrushGestureAction(
                                        activePointerCount = activePointers.size,
                                        isMultiTouch = true,
                                        strokeStarted = strokeStarted,
                                        movedPastDragThreshold = movedPastStrokeThreshold,
                                        hasPendingStart = pendingStartPt != null
                                    )
                                    if (action == StudioUxRules.BrushGestureAction.CANCEL_FOR_GESTURE) {
                                        if (strokeStarted) {
                                            currentOnStrokeCancel()
                                            strokeStarted = false
                                        }
                                        pendingStartPt = null
                                    }
                                }
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val cw = currentCanvasSize.width.toFloat()
                                val ch = currentCanvasSize.height.toFloat()
                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                    currentOnGesture(
                                        centroid.x,
                                        centroid.y,
                                        panChange.x,
                                        panChange.y,
                                        zoomChange,
                                        cw,
                                        ch
                                    )
                                }
                                event.changes.forEach { it.consume() }
                            } else if (activePointers.size == 1 && !isMultiTouch) {
                                val change = activePointers.first()
                                lastSinglePos = change.position
                                val distFromStart = hypot(
                                    change.position.x - startPos.x,
                                    change.position.y - startPos.y
                                )
                                if (distFromStart > touchSlop) {
                                    movedPastSlop = true
                                }
                                if (distFromStart > strokeStartThreshold) {
                                    movedPastStrokeThreshold = true
                                }

                                val cw = currentCanvasSize.width.toFloat()
                                val ch = currentCanvasSize.height.toFloat()
                                if (currentTool == ColoringTool.BRUSH || currentTool == ColoringTool.ERASER) {
                                    val action = StudioUxRules.resolveBrushGestureAction(
                                        activePointerCount = activePointers.size,
                                        isMultiTouch = false,
                                        strokeStarted = strokeStarted,
                                        movedPastDragThreshold = movedPastStrokeThreshold,
                                        hasPendingStart = pendingStartPt != null
                                    )
                                    if (action == StudioUxRules.BrushGestureAction.START_DRAG) {
                                        val startPt = pendingStartPt
                                        pendingStartPt = null
                                        if (startPt != null) {
                                            currentOnStrokeStart(startPt.x, startPt.y)
                                            strokeStarted = true
                                        }
                                    }
                                    if (change.positionChanged() && strokeStarted) {
                                        ViewportTransform.screenToNormalizedClamped(
                                            screenX = change.position.x,
                                            screenY = change.position.y,
                                            canvasWidth = cw,
                                            canvasHeight = ch,
                                            viewport = currentViewport
                                        )?.let { pt ->
                                            currentOnStrokeMove(pt.x, pt.y)
                                        }
                                        change.consume()
                                    }
                                } else if (currentTool == ColoringTool.BUCKET && movedPastSlop && currentViewport.isZoomed) {
                                    val panDelta = change.position - change.previousPosition
                                    if (panDelta != Offset.Zero) {
                                        currentOnGesture(
                                            change.position.x,
                                            change.position.y,
                                            panDelta.x,
                                            panDelta.y,
                                            1f,
                                            cw,
                                            ch
                                        )
                                        change.consume()
                                    }
                                }
                            } else if (activePointers.isEmpty()) {
                                val upPos = event.changes.firstOrNull()?.position ?: lastSinglePos
                                val cw = currentCanvasSize.width.toFloat()
                                val ch = currentCanvasSize.height.toFloat()
                                if (!isMultiTouch && !currentIsLoading) {
                                    if (currentTool == ColoringTool.BUCKET && !movedPastSlop) {
                                        ViewportTransform.screenToNormalizedOrNull(
                                            screenX = upPos.x,
                                            screenY = upPos.y,
                                            canvasWidth = cw,
                                            canvasHeight = ch,
                                            viewport = currentViewport
                                        )?.let { pt ->
                                            currentOnBucketTap(pt.x, pt.y)
                                        }
                                    } else if (strokeStarted) {
                                        currentOnStrokeEnd()
                                        strokeStarted = false
                                    } else {
                                        val releaseAction = StudioUxRules.resolveBrushGestureAction(
                                            activePointerCount = 0,
                                            isMultiTouch = false,
                                            strokeStarted = false,
                                            movedPastDragThreshold = movedPastStrokeThreshold,
                                            hasPendingStart = pendingStartPt != null
                                        )
                                        val dabPt = pendingStartPt
                                        pendingStartPt = null
                                        if (releaseAction == StudioUxRules.BrushGestureAction.COMMIT_SINGLE_DAB && dabPt != null) {
                                            currentOnStrokeStart(dabPt.x, dabPt.y)
                                            currentOnStrokeEnd()
                                        }
                                    }
                                } else {
                                    pendingStartPt = null
                                    if (strokeStarted) {
                                        currentOnStrokeCancel()
                                        strokeStarted = false
                                    }
                                }
                                break
                            }
                        }
                        } finally {
                            if (strokeStarted) {
                                currentOnStrokeCancel()
                                strokeStarted = false
                            }
                        }
                    }
                }
        ) {
            // Zoom & Pan Transformed Art Layers + Living Character Motion
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = uiState.viewport.scale
                        scaleY = uiState.viewport.scale
                        translationX = uiState.viewport.panX
                        translationY = uiState.viewport.panY
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0.5f, 0.85f)
                            val transform = computeStudioCharacterLayerTransform(
                                hasCharacter = hasCharacter,
                                breath = characterMotion.breathState.value,
                                paintingEngage = characterMotion.paintingEngageState.value,
                                paintingWiggle = characterMotion.paintingWiggleState.value,
                                happy = characterMotion.happyReactionState.value,
                                isCelebrating = characterMotion.isCelebratingProvider(),
                                celebrationProgress = characterMotion.celebrationProgressState.value
                            )
                            scaleX = transform.scaleX
                            scaleY = transform.scaleY
                            translationY = transform.translationYDp * density
                            rotationZ = transform.rotationZ
                        }
                ) {
                    val effectiveOperations = remember(uiState.document) {
                        uiState.document.effectivePaintOperations()
                    }
                    val visibleRegionFillColors = remember(uiState.document.regionColors, uiState.coloredRegionIds) {
                        uiState.document.regionColors.filterKeys { it in uiState.coloredRegionIds }
                    }
                    IllustrationLayeredCanvas(
                        illustration = uiState.illustration,
                        paintOperations = effectiveOperations,
                        activeStrokeFlow = activeStrokeFlow,
                        readActiveStrokePoints = readActiveStrokePoints,
                        activeTool = uiState.selectedTool,
                        activeColor = uiState.selectedColor,
                        activeBrushRadius = uiState.brushSize.normalizedRadius,
                        canvasPixelSize = canvasSize,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (hasCharacter) {
                        CharacterEyesBlinkLayer(
                            illustration = uiState.illustration,
                            regionColors = visibleRegionFillColors,
                            canvasWidth = canvasSize.width.toFloat(),
                            canvasHeight = canvasSize.height.toFloat(),
                            blinkState = characterMotion.blinkState,
                            happyReactionState = characterMotion.happyReactionState,
                            celebrationState = characterMotion.celebrationProgressState,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                StudioSparkleOverlay(
                    motion = characterMotion,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (uiState.isLoading || !uiState.isMaskReady) {
                val loadingCd = stringResource(id = R.string.studio_loading_cd)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("studio_loading_indicator")
                        .semantics {
                            contentDescription = loadingCd
                            liveRegion = LiveRegionMode.Polite
                        }
                        .background(Color.White)
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent().changes.forEach { it.consume() }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LeoOrangeShadow)
                }
            }
        }
    }
}

@Composable
private fun IllustrationLayeredCanvas(
    illustration: ColoringIllustration,
    paintOperations: List<PaintOperation>,
    activeStrokeFlow: StateFlow<com.example.viewmodel.ActiveStrokeState>,
    readActiveStrokePoints: ((List<NormalizedPoint>) -> Unit) -> Unit,
    activeTool: ColoringTool,
    activeColor: Color,
    activeBrushRadius: Float,
    canvasPixelSize: IntSize,
    modifier: Modifier = Modifier
) {
    var cachedGeometry by remember { mutableStateOf<CachedIllustrationGeometry?>(null) }

    LaunchedEffect(illustration, canvasPixelSize) {
        val w = canvasPixelSize.width
        val h = canvasPixelSize.height
        if (w <= 0 || h <= 0) {
            cachedGeometry = null
            return@LaunchedEffect
        }
        val current = cachedGeometry
        if (current != null && current.matches(illustration.id, w, h)) {
            return@LaunchedEffect
        }
        // Clear mismatched geometry immediately so stale size/illustration paths are never drawn.
        cachedGeometry = null
        val built = IllustrationGeometryCache.getOrBuildAsync(
            illustration = illustration,
            width = w,
            height = h
        )
        // LaunchedEffect cancels automatically if illustration/size changes or on dispose.
        cachedGeometry = built
    }

    val matchingGeometry = cachedGeometry?.takeIf {
        it.matches(illustration.id, canvasPixelSize.width, canvasPixelSize.height)
    }

    Box(modifier = modifier) {
        // Layer 1: Clean Paper Base (never altered by Eraser)
        PaperBaseLayer(
            cachedGeometry = matchingGeometry,
            modifier = Modifier.fillMaxSize()
        )

        // Layer 2: Dedicated Offscreen User Paint Layer (Bucket Fills + Brush Strokes + Eraser)
        // CompositingStrategy.Offscreen ensures BlendMode.Clear erases BOTH bucket fills and brush strokes
        // cleanly back to white paper without affecting black outlines or fixed accents above.
        UserPaintLayer(
            illustration = illustration,
            cachedGeometry = matchingGeometry,
            paintOperations = paintOperations,
            activeStrokeFlow = activeStrokeFlow,
            readActiveStrokePoints = readActiveStrokePoints,
            activeTool = activeTool,
            activeColor = activeColor,
            activeBrushRadius = activeBrushRadius,
            modifier = Modifier.fillMaxSize()
        )

        // Layer 3: Crisp Black Line-Art Outlines & Fixed Accents Always On Top
        OutlinesAndAccentsLayer(
            illustration = illustration,
            cachedGeometry = matchingGeometry,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun PaperBaseLayer(
    cachedGeometry: CachedIllustrationGeometry?,
    modifier: Modifier = Modifier
) {
    val whiteArgb = remember { Color.White.toArgb() }
    Canvas(modifier = modifier) {
        drawRect(color = Color.White)
        val geometry = cachedGeometry ?: return@Canvas
        for ((region, path) in geometry.regionPaths) {
            if (region.defaultColorArgb != whiteArgb) {
                drawPath(path = path, color = Color(region.defaultColorArgb))
            }
        }
    }
}

@Composable
private fun UserPaintLayer(
    illustration: ColoringIllustration,
    cachedGeometry: CachedIllustrationGeometry?,
    paintOperations: List<PaintOperation>,
    activeStrokeFlow: StateFlow<com.example.viewmodel.ActiveStrokeState>,
    readActiveStrokePoints: ((List<NormalizedPoint>) -> Unit) -> Unit,
    activeTool: ColoringTool,
    activeColor: Color,
    activeBrushRadius: Float,
    modifier: Modifier = Modifier
) {
    // Keep State wrappers un-delegated and read .value/.intValue strictly inside Canvas DrawScope
    // so pointer movements and async replay swaps invalidate only the draw phase, never recomposition.
    val activeStrokeState = activeStrokeFlow.collectAsStateWithLifecycle()
    val replayScope = rememberCoroutineScope()
    val committedCache = remember { CommittedPaintBitmapCache() }
    val replayTick = remember { mutableIntStateOf(0) }
    val activePath = remember { Path() }

    DisposableEffect(committedCache) {
        onDispose {
            committedCache.dispose()
        }
    }

    Canvas(
        modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        // Subscribe draw phase to async bitmap replay completions.
        replayTick.intValue
        val drawWidth = size.width.roundToInt()
        val drawHeight = size.height.roundToInt()
        val validGeometry = cachedGeometry?.takeIf {
            it.matches(illustration.id, drawWidth, drawHeight)
        } ?: return@Canvas

        val committedBitmap = committedCache.ensureSynced(
            illustration = illustration,
            operations = paintOperations,
            width = drawWidth,
            height = drawHeight,
            geometry = validGeometry,
            replayScope = replayScope,
            onAsyncBitmapReady = { replayTick.intValue++ }
        )
        if (committedBitmap != null) {
            drawImage(image = committedBitmap)
        }

        val activeStroke = activeStrokeState.value
        if (activeStroke.pointCount > 0) {
            val isEraser = activeTool == ColoringTool.ERASER
            val strokeWidthPx = activeBrushRadius * 2f * size.minDimension
            val drawColor = if (isEraser) Color.Black else activeColor
            val blendMode = if (isEraser) BlendMode.Clear else BlendMode.SrcOver
            val activeTargetRegionId = activeStroke.targetRegionId

            fun drawActiveGeometry() {
                readActiveStrokePoints { points ->
                    if (points.isEmpty()) return@readActiveStrokePoints
                    if (points.size == 1) {
                        val pt = points[0]
                        drawCircle(
                            color = drawColor,
                            radius = strokeWidthPx * 0.5f,
                            center = Offset(pt.x * size.width, pt.y * size.height),
                            blendMode = blendMode
                        )
                    } else {
                        buildSmoothStrokePath(activePath, points, size.width, size.height)
                        drawPath(
                            path = activePath,
                            color = drawColor,
                            style = Stroke(
                                width = strokeWidthPx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            ),
                            blendMode = blendMode
                        )
                    }
                }
            }

            if (isEraser) {
                drawActiveGeometry()
            } else {
                val clipPath = if (activeTargetRegionId != null) {
                    validGeometry.visibleClipPaths[activeTargetRegionId]
                } else {
                    validGeometry.allFillableClipPath
                }
                if (clipPath != null) {
                    clipPath(clipPath) {
                        drawActiveGeometry()
                    }
                }
            }
        }
    }
}

@Composable
private fun OutlinesAndAccentsLayer(
    illustration: ColoringIllustration,
    cachedGeometry: CachedIllustrationGeometry?,
    modifier: Modifier = Modifier
) {
    key(illustration, cachedGeometry) {
        Box(
            modifier = modifier.drawWithCache {
                val geometry = cachedGeometry ?: return@drawWithCache onDrawBehind {}
                val minDim = size.minDimension
                val outlineWidthPx = (illustration.outlineStrokeFraction * minDim).coerceAtLeast(2.5f)
                val outlineStyle = Stroke(
                    width = outlineWidthPx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                val decorEntries = geometry.decorPaths.map { (decor, path) ->
                    path to Stroke(
                        width = (decor.strokeWidthFraction * minDim).coerceAtLeast(2f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                }
                val accentEntries = illustration.fixedAccents.map { accent ->
                    Triple(
                        Color(accent.colorArgb),
                        accent.radius * minDim,
                        Offset(accent.cx * size.width, accent.cy * size.height)
                    )
                }

                onDrawBehind {
                    for ((_, path) in geometry.regionPaths) {
                        drawPath(
                            path = path,
                            color = OutlineInkColor,
                            style = outlineStyle
                        )
                    }
                    for ((path, stroke) in decorEntries) {
                        drawPath(
                            path = path,
                            color = OutlineInkColor,
                            style = stroke
                        )
                    }
                    for ((color, radius, center) in accentEntries) {
                        drawCircle(
                            color = color,
                            radius = radius,
                            center = center
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun StudioBottomDock(
    selectedTool: ColoringTool,
    selectedColor: Color,
    brushSize: BrushSizePreset,
    hapticsEnabled: Boolean,
    onSelectTool: (ColoringTool) -> Unit,
    onSelectBrushSize: (BrushSizePreset) -> Unit,
    onSelectColor: (Int, Color) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = CreamCloud.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(2.5.dp, WhiteHighlight, RoundedCornerShape(26.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Tool Selector + Brush Size Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ToolButton(
                    icon = Icons.Rounded.Brush,
                    label = stringResource(id = R.string.studio_tool_brush),
                    isSelected = selectedTool == ColoringTool.BRUSH,
                    accentTop = LeoOrangeLight,
                    accentBottom = LeoOrange,
                    accentLip = LeoOrangeShadow,
                    hapticsEnabled = hapticsEnabled,
                    testTag = "tool_brush",
                    onClick = { onSelectTool(ColoringTool.BRUSH) },
                    modifier = Modifier.weight(1f)
                )
                ToolButton(
                    icon = Icons.Rounded.FormatColorFill,
                    label = stringResource(id = R.string.studio_tool_bucket),
                    isSelected = selectedTool == ColoringTool.BUCKET,
                    accentTop = SunbeamGoldLight,
                    accentBottom = SunbeamGold,
                    accentLip = SunbeamGoldShadow,
                    hapticsEnabled = hapticsEnabled,
                    testTag = "tool_bucket",
                    onClick = { onSelectTool(ColoringTool.BUCKET) },
                    modifier = Modifier.weight(1f)
                )
                ToolButton(
                    icon = Icons.Rounded.AutoFixNormal,
                    label = stringResource(id = R.string.studio_tool_eraser),
                    isSelected = selectedTool == ColoringTool.ERASER,
                    accentTop = Color(0xFFFFB3C8),
                    accentBottom = BerryCoral,
                    accentLip = Color(0xFFC82857),
                    hapticsEnabled = hapticsEnabled,
                    testTag = "tool_eraser",
                    onClick = { onSelectTool(ColoringTool.ERASER) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Context-aware middle row (stable 48.dp height so canvas never jumps when switching tools)
            val selectedColorName = remember(selectedColor) {
                ColoringPalette.colors.firstOrNull { it.second == selectedColor }?.first.orEmpty()
            }
            if (selectedTool == ColoringTool.BUCKET) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("active_color_pill")
                        .clip(RoundedCornerShape(16.dp))
                        .background(SoftParchment)
                        .border(1.5.dp, Color(0xFFE0D2B4), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(selectedColor)
                            .border(2.dp, WarmCocoa.copy(alpha = 0.55f), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedColorName.isNotEmpty()) {
                            selectedColorName
                        } else {
                            stringResource(id = R.string.studio_tool_bucket)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmCocoa,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "• ${stringResource(id = R.string.studio_bucket_hint)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmCocoaMuted,
                        maxLines = 1
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    BrushSizePreset.entries.forEach { preset ->
                        val isSelected = brushSize == preset
                        val tag = "brush_size_${preset.name.lowercase()}"
                        val sizeCd = stringResource(
                            id = when (preset) {
                                BrushSizePreset.SMALL -> if (selectedTool == ColoringTool.ERASER) R.string.cd_eraser_size_small else R.string.cd_brush_size_small
                                BrushSizePreset.MEDIUM -> if (selectedTool == ColoringTool.ERASER) R.string.cd_eraser_size_medium else R.string.cd_brush_size_medium
                                BrushSizePreset.LARGE -> if (selectedTool == ColoringTool.ERASER) R.string.cd_eraser_size_large else R.string.cd_brush_size_large
                            }
                        )
                        Box(
                            modifier = Modifier
                                .testTag(tag)
                                .semantics {
                                    selected = isSelected
                                    contentDescription = sizeCd
                                }
                                .sizeIn(minWidth = 54.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    when {
                                        isSelected && selectedTool == ColoringTool.ERASER -> Color(0xFFFFE1EA)
                                        isSelected -> SkyLagoonLight
                                        else -> SoftParchment
                                    }
                                )
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.5.dp,
                                    color = when {
                                        isSelected && selectedTool == ColoringTool.ERASER -> BerryCoral
                                        isSelected -> SkyLagoonShadow
                                        else -> Color(0xFFE0D2B4)
                                    },
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable(
                                    role = Role.Button,
                                    onClick = { onSelectBrushSize(preset) }
                                )
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (selectedTool == ColoringTool.ERASER) {
                                    Box(
                                        modifier = Modifier
                                            .size(preset.previewDotDp.dp)
                                            .clip(CircleShape)
                                            .background(WhiteHighlight)
                                            .border(2.dp, BerryCoral, CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(preset.previewDotDp.dp)
                                            .clip(CircleShape)
                                            .background(selectedColor)
                                            .border(1.5.dp, WarmCocoa.copy(alpha = 0.4f), CircleShape)
                                    )
                                }
                                Text(
                                    text = preset.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WarmCocoa,
                                    modifier = Modifier.clearAndSetSemantics {}
                                )
                            }
                        }
                    }

                    if (selectedTool == ColoringTool.ERASER) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .testTag("eraser_active_pill")
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFFFFE1EA))
                                .border(1.5.dp, BerryCoral.copy(alpha = 0.7f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixNormal,
                                contentDescription = null,
                                tint = BerryCoralShadow,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.studio_eraser_active),
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmCocoa,
                                maxLines = 1
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .testTag("active_color_pill")
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(selectedColor)
                                .border(2.5.dp, WarmCocoa.copy(alpha = 0.75f), CircleShape)
                                .semantics {
                                    contentDescription = selectedColorName
                                }
                        )
                    }
                }
            }

            // Vibrant Pastel Crayon/Paint Swatches Palette
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("color_palette_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                itemsIndexed(ColoringPalette.colors) { index, (name, color) ->
                    val isSelected = selectedColor == color && selectedTool != ColoringTool.ERASER
                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "swatch_scale"
                    )
                    val checkTint = remember(color) {
                        if (StudioUxRules.usesDarkCheckmark(color.toArgb())) WarmCocoa else WhiteHighlight
                    }
                    Box(
                        modifier = Modifier
                            .testTag("color_swatch_$index")
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(CircleShape)
                            .semantics {
                                contentDescription = name
                                selected = isSelected
                            }
                            .clickable(
                                role = Role.Button,
                                onClick = { onSelectColor(index, color) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 42.dp else 36.dp)
                                .shadow(if (isSelected) 6.dp else 3.dp, CircleShape)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 3.dp else 2.dp,
                                    color = if (isSelected) WarmCocoa else WhiteHighlight,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = checkTint,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    accentTop: Color,
    accentBottom: Color,
    accentLip: Color,
    hapticsEnabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val pressY by animateDpAsState(
        targetValue = if (isPressed || isSelected) 3.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "tool_press"
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .padding(bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .clip(shape)
                .background(if (isSelected) accentLip else Color(0xFFD5C6A8))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 48.dp)
                .offset(y = pressY)
                .testTag(testTag)
                .semantics { selected = isSelected }
                .clip(shape)
                .background(
                    if (isSelected) {
                        Brush.verticalGradient(listOf(accentTop, accentBottom))
                    } else {
                        Brush.verticalGradient(listOf(WhiteHighlight, SoftParchment))
                    }
                )
                .border(
                    width = if (isSelected) 2.5.dp else 2.dp,
                    color = if (isSelected) accentLip.copy(alpha = 0.85f) else Color(0xFFE5D8BC),
                    shape = shape
                )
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
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = WarmCocoa,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = WarmCocoa,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StudioCircleActionButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    topColor: Color,
    bottomColor: Color,
    lipColor: Color,
    hapticsEnabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    iconTint: Color = WarmCocoa
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val pressY by animateDpAsState(
        targetValue = if (isPressed && enabled) 3.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "circle_action_y"
    )

    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .padding(bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .offset(y = 4.dp)
                .shadow(5.dp, CircleShape)
                .clip(CircleShape)
                .background(if (enabled) lipColor else Color(0xFFB3A997))
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .offset(y = pressY)
                .testTag(testTag)
                .clip(CircleShape)
                .background(
                    if (enabled) {
                        Brush.verticalGradient(listOf(topColor, bottomColor))
                    } else {
                        Brush.verticalGradient(listOf(Color(0xFFEDE6D8), Color(0xFFD8D0C0)))
                    }
                )
                .border(2.dp, WhiteHighlight.copy(alpha = 0.88f), CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    enabled = enabled,
                    role = Role.Button,
                    onClick = {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onClick()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
private fun SmallPillButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    isActiveVisual: Boolean = enabled,
    activeIconTint: Color = WarmCocoa,
    activeBorderColor: Color = WhiteHighlight,
    containerColorOverride: Color? = null
) {
    val haptic = LocalHapticFeedback.current
    val showActive = enabled && isActiveVisual
    Surface(
        shape = CircleShape,
        color = when {
            containerColorOverride != null -> containerColorOverride
            showActive -> CreamCloud.copy(alpha = 0.95f)
            else -> CreamCloud.copy(alpha = 0.65f)
        },
        shadowElevation = if (showActive) 4.dp else 1.dp,
        modifier = Modifier
            .testTag(testTag)
            .size(48.dp)
            .border(
                width = 2.dp,
                color = if (showActive) activeBorderColor else WhiteHighlight.copy(alpha = 0.72f),
                shape = CircleShape
            )
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = when {
                    !enabled -> WarmCocoa.copy(alpha = 0.55f)
                    isActiveVisual -> activeIconTint
                    else -> WarmCocoa.copy(alpha = 0.65f)
                },
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun CompletionCelebrationDialog(
    illustrationId: String?,
    illustrationTitle: String,
    hapticsEnabled: Boolean,
    isScreenActive: Boolean,
    onKeepColoring: () -> Unit,
    onSaveAndDone: () -> Unit
) {
    val celebrationEntry = remember(illustrationId) {
        IllustrationCatalog.resolveCelebrationEntry(illustrationId)
    }
    val displayTitle = illustrationTitle.ifBlank { celebrationEntry.displayName }
    val cardEnterScale = remember { androidx.compose.animation.core.Animatable(0.86f) }
    val starScales = remember {
        List(3) { androidx.compose.animation.core.Animatable(0f) }
    }
    LaunchedEffect(Unit) {
        cardEnterScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    LaunchedEffect(Unit) {
        starScales.forEachIndexed { idx, anim ->
            delay(if (idx == 0) 90L else 110L)
            anim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val confettiPhaseState: androidx.compose.runtime.State<Float>
    val mascotBounceState: androidx.compose.runtime.State<Float>
    val mascotSwayState: androidx.compose.runtime.State<Float>
    if (isScreenActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "confetti_loop")
        confettiPhaseState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "confetti_phase"
        )
        mascotBounceState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 720, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "celebration_leo_bounce"
        )
        mascotSwayState = infiniteTransition.animateFloat(
            initialValue = -3.2f,
            targetValue = 3.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "celebration_leo_sway"
        )
    } else {
        confettiPhaseState = remember { StaticFloatState(0f) }
        mascotBounceState = remember { StaticFloatState(0f) }
        mascotSwayState = remember { StaticFloatState(0f) }
    }

    val starPath = remember { Path() }

    Dialog(onDismissRequest = onKeepColoring) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val s = cardEnterScale.value
                    scaleX = s
                    scaleY = s
                }
                .testTag("completion_celebration"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = CreamCloud,
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(3.dp, WhiteHighlight, RoundedCornerShape(32.dp))
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Animated Confetti & Twinkling Stars Canvas inside the celebration card
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val phase = confettiPhaseState.value
                        for (i in 0 until 20) {
                            val seedX = ((i * 73) % 100) / 100f
                            val yProg = (phase + (i * 0.13f)) % 1f
                            val x = size.width * seedX + sin(yProg * 2f * PI.toFloat() + i) * 14f
                            val y = size.height * yProg
                            val color = ConfettiColors[i % ConfettiColors.size].copy(alpha = 0.72f)
                            if (i % 3 == 0) {
                                val r = (6 + (i % 3)).dp.toPx() * 0.65f
                                starPath.reset()
                                starPath.moveTo(x, y - r)
                                starPath.quadraticTo(x, y, x + r, y)
                                starPath.quadraticTo(x, y, x, y + r)
                                starPath.quadraticTo(x, y, x - r, y)
                                starPath.quadraticTo(x, y, x, y - r)
                                starPath.close()
                                drawPath(path = starPath, color = color)
                            } else {
                                drawCircle(
                                    color = color,
                                    radius = (5 + (i % 4)).dp.toPx() * 0.55f,
                                    center = Offset(x, y)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(134.dp)
                                    .drawWithCache {
                                        val haloCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                                        val baseRadius = (size.minDimension * 0.50f).coerceAtLeast(1f)
                                        val haloBrush = Brush.radialGradient(
                                            colors = CelebrationHaloColors,
                                            center = haloCenter,
                                            radius = baseRadius
                                        )
                                        onDrawBehind {
                                            val pulse = 0.92f + mascotBounceState.value * 0.10f
                                            scale(scaleX = pulse, scaleY = pulse, pivot = haloCenter) {
                                                drawCircle(
                                                    brush = haloBrush,
                                                    radius = baseRadius,
                                                    center = haloCenter
                                                )
                                            }
                                        }
                                    }
                            )
                            CatalogIllustrationArtwork(
                                entry = celebrationEntry,
                                contentDescription = stringResource(
                                    id = R.string.cd_completion_artwork,
                                    celebrationEntry.displayName
                                ),
                                boldOutlines = true,
                                modifier = Modifier
                                    .testTag("completion_celebration_artwork")
                                    .size(124.dp)
                                    .graphicsLayer {
                                        val b = mascotBounceState.value
                                        translationY = -b * 8.dp.toPx()
                                        rotationZ = mascotSwayState.value
                                        val s = 1f + b * 0.05f
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .padding(4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // 3-Star Reward Row with staggered spring pop-in
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("completion_stars_row")
                        ) {
                            starScales.forEachIndexed { idx, scaleAnim ->
                                val starSize = if (idx == 1) 40.dp else 32.dp
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = SunbeamGoldIcon,
                                    modifier = Modifier
                                        .size(starSize)
                                        .offset(y = if (idx == 1) (-4).dp else 0.dp)
                                        .graphicsLayer {
                                            val s = scaleAnim.value
                                            scaleX = s
                                            scaleY = s
                                        }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SunbeamGoldLight.copy(alpha = 0.72f),
                            modifier = Modifier.border(1.5.dp, SunbeamGold, RoundedCornerShape(50))
                        ) {
                            Text(
                                text = stringResource(id = R.string.studio_completion_stars_earned),
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmCocoa,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = stringResource(id = R.string.studio_completion_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = WarmCocoa,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .testTag("completion_title")
                                .semantics {
                                    heading()
                                    liveRegion = LiveRegionMode.Polite
                                }
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = stringResource(id = R.string.studio_completion_body, displayTitle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = WarmCocoaMuted,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Tactile3DButton(
                            onClick = onSaveAndDone,
                            topColor = ForestLeafAccessible,
                            bottomColor = ForestLeafShadow,
                            lipColor = ForestLeafDeep,
                            showShimmer = true,
                            hapticsEnabled = hapticsEnabled,
                            testTag = "completion_done_button",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.studio_completion_done),
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = 16.sp,
                                color = WhiteHighlight
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Tactile3DButton(
                            onClick = onKeepColoring,
                            topColor = SunbeamGoldLight,
                            bottomColor = SunbeamGold,
                            lipColor = SunbeamGoldShadow,
                            hapticsEnabled = hapticsEnabled,
                            testTag = "completion_keep_button",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(55.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.studio_completion_keep),
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = 15.sp,
                                color = WarmCocoa
                            )
                        }
                    }
                }
            }
        }
    }
}
