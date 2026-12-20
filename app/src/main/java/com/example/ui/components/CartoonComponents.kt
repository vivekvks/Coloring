package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.WorldCategory
import com.example.ui.theme.BerryCoral
import com.example.ui.theme.CreamCloud
import com.example.ui.theme.ForestCanopyDark
import com.example.ui.theme.ForestLeafAccessible
import com.example.ui.theme.ForestLeafDeep
import com.example.ui.theme.ForestLeafGreen
import com.example.ui.theme.ForestLeafShadow
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.LavenderDream
import com.example.ui.theme.LeoOrange
import com.example.ui.theme.SkyLagoon
import com.example.ui.theme.SunbeamGold
import com.example.ui.theme.SunbeamGoldIcon
import com.example.ui.theme.SunbeamGoldLight
import com.example.ui.theme.WarmCocoa
import com.example.ui.theme.WhiteHighlight
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class FireflySeed(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val phase: Float,
    val speed: Float,
    val color: Color
)

private val ForestFireflySeeds = listOf(
    FireflySeed(0.12f, 0.20f, 4.5f, 0.2f, 1.0f, SunbeamGoldLight),
    FireflySeed(0.86f, 0.18f, 3.8f, 1.4f, 1.3f, SunbeamGoldLight),
    FireflySeed(0.20f, 0.44f, 5.2f, 2.7f, 0.8f, Color(0xFFFFF4B8)),
    FireflySeed(0.80f, 0.38f, 4.0f, 3.5f, 1.1f, SunbeamGoldLight),
    FireflySeed(0.11f, 0.62f, 3.6f, 4.8f, 1.4f, Color(0xFFB9F6CA)),
    FireflySeed(0.89f, 0.56f, 4.8f, 0.9f, 0.9f, SunbeamGoldLight),
    FireflySeed(0.52f, 0.26f, 3.4f, 5.1f, 1.2f, Color(0xFFFFF4B8))
)

private val ShimmerGradientColors = listOf(
    Color.Transparent,
    WhiteHighlight.copy(alpha = 0.28f),
    Color.Transparent
)

private val TopSpecularCapsuleBrush = Brush.verticalGradient(
    listOf(
        WhiteHighlight.copy(alpha = 0.42f),
        WhiteHighlight.copy(alpha = 0.08f)
    )
)

private val LogoHaloBrush = Brush.radialGradient(
    colors = listOf(
        CreamCloud.copy(alpha = 0.65f),
        SunbeamGoldLight.copy(alpha = 0.20f),
        Color.Transparent
    )
)

private val LogoRibbonBrush = Brush.verticalGradient(
    listOf(Color(0xFFFFD166), Color(0xFFF59B1B), Color(0xFFD9720C))
)

private val LogoWoodLipColor = Color(0xFF7D3506)
private val LogoWoodBorderColor = Color(0xFF9C470D)
private val LogoWoodGrainColor = Color(0xFFFFEAA0).copy(alpha = 0.34f)
private val LogoRibbonShape = RoundedCornerShape(14.dp)

private val LeafOutlineColor = Color(0xFF155D30)
private val LeafDarkColor = Color(0xFF1E8440)
private val LeafMidColor = Color(0xFF36BF58)
private val LeafHighlightColor = Color(0xFF7BF062)

private val LogoLetters = listOf(
    'C' to BerryCoral,
    'o' to LeoOrange,
    'l' to SunbeamGold,
    'o' to ForestLeafGreen,
    'r' to SkyLagoon,
    'J' to LavenderDream,
    'o' to BerryCoral,
    'y' to LeoOrange
)

private val LeoHaloColors = listOf(
    SunbeamGoldLight.copy(alpha = 0.50f),
    CreamCloud.copy(alpha = 0.22f),
    Color.Transparent
)

private val LeoSunRimColors = listOf(
    SunbeamGoldLight.copy(alpha = 0.44f),
    Color(0xFFFFE484).copy(alpha = 0.14f),
    Color.Transparent
)

private val LeoShadowColors = listOf(
    ForestCanopyDark.copy(alpha = 0.46f),
    ForestCanopyDark.copy(alpha = 0.20f),
    Color.Transparent
)

private val LeoFootShadowColors = listOf(
    ForestCanopyDark.copy(alpha = 0.56f),
    ForestCanopyDark.copy(alpha = 0.0f)
)

private val LeoSparkleColors = listOf(
    BerryCoral,
    SunbeamGold,
    SkyLagoon,
    LavenderDream
)

private val LeoSpeechBubbleShape = RoundedCornerShape(
    topStart = 22.dp,
    topEnd = 22.dp,
    bottomEnd = 22.dp,
    bottomStart = 18.dp
)

private val LeoSpeechBubbleFillColor = CreamCloud.copy(alpha = 0.97f)

private fun DrawScope.drawCartoonLeaf(
    tip: Offset,
    base: Offset,
    width: Float,
    leafPath: Path,
    flipCurve: Float = 1f
) {
    val dx = tip.x - base.x
    val dy = tip.y - base.y
    val px = -dy
    val py = dx
    val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val nx = (px / len) * width * flipCurve
    val ny = (py / len) * width * flipCurve

    leafPath.reset()
    leafPath.moveTo(base.x, base.y)
    leafPath.cubicTo(
        base.x + dx * 0.28f + nx * 1.1f,
        base.y + dy * 0.28f + ny * 1.1f,
        base.x + dx * 0.72f + nx * 0.8f,
        base.y + dy * 0.72f + ny * 0.8f,
        tip.x,
        tip.y
    )
    leafPath.cubicTo(
        base.x + dx * 0.72f - nx * 0.55f,
        base.y + dy * 0.72f - ny * 0.55f,
        base.x + dx * 0.25f - nx * 0.75f,
        base.y + dy * 0.25f - ny * 0.75f,
        base.x,
        base.y
    )
    leafPath.close()

    drawPath(
        path = leafPath,
        color = LeafMidColor
    )
    drawPath(
        path = leafPath,
        color = LeafOutlineColor,
        style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
    )
    // Bright upper edge highlight vein
    drawLine(
        color = LeafHighlightColor.copy(alpha = 0.7f),
        start = Offset(base.x + dx * 0.16f + nx * 0.25f, base.y + dy * 0.16f + ny * 0.25f),
        end = Offset(base.x + dx * 0.68f + nx * 0.16f, base.y + dy * 0.68f + ny * 0.16f),
        strokeWidth = 1.8.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Central leaf vein
    drawLine(
        color = LeafDarkColor.copy(alpha = 0.65f),
        start = base,
        end = Offset(base.x + dx * 0.80f, base.y + dy * 0.80f),
        strokeWidth = 1.3.dp.toPx(),
        cap = StrokeCap.Round
    )
}

@Composable
private fun LeafSprigCanvas(
    pointingRight: Boolean,
    modifier: Modifier = Modifier
) {
    val leafPath = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val dir = if (pointingRight) 1f else -1f
        val baseX = if (pointingRight) w * 0.08f else w * 0.92f
        val lowerTip = Offset(baseX + dir * w * 0.68f, h * 0.84f)
        val upperTip = Offset(baseX + dir * w * 0.88f, h * 0.20f)
        drawCartoonLeaf(
            tip = lowerTip,
            base = Offset(baseX, h * 0.58f),
            width = h * 0.24f,
            leafPath = leafPath,
            flipCurve = -dir
        )
        drawCartoonLeaf(
            tip = upperTip,
            base = Offset(baseX, h * 0.52f),
            width = h * 0.27f,
            leafPath = leafPath,
            flipCurve = dir
        )
    }
}

@Composable
fun AnimatedForestBackdrop(
    modifier: Modifier = Modifier,
    scrimAlpha: Float = 0.14f,
    animate: Boolean = true
) {
    val isResumed = rememberIsScreenResumed()
    val isAnimating = animate && isResumed

    val driftProgressState: State<Float>
    val canopyBreathState: State<Float>
    if (isAnimating) {
        val infiniteTransition = rememberInfiniteTransition(label = "forest_ambience")
        driftProgressState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "firefly_drift"
        )
        canopyBreathState = infiniteTransition.animateFloat(
            initialValue = 1.01f,
            targetValue = 1.045f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "canopy_breath"
        )
    } else {
        driftProgressState = remember { StaticFloatState(0f) }
        canopyBreathState = remember { StaticFloatState(1.01f) }
    }

    val scrimBrush = remember(scrimAlpha) {
        Brush.verticalGradient(
            0.0f to ForestCanopyDark.copy(alpha = 0.28f),
            0.26f to Color.Transparent,
            0.58f to ForestCanopyDark.copy(alpha = scrimAlpha),
            1.0f to ForestCanopyDark.copy(alpha = 0.46f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (isAnimating) "forest_backdrop_animated" else "forest_backdrop_static")
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_forest_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = canopyBreathState.value
                    scaleX = scale
                    scaleY = scale
                }
        )

        // Atmospheric canopy & foreground vignette for crisp depth and UI legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBrush)
        )

        // Drifting enchanted golden forest fireflies
        Canvas(modifier = Modifier.fillMaxSize()) {
            val driftProgress = driftProgressState.value
            for (seed in ForestFireflySeeds) {
                val angle = driftProgress * seed.speed + seed.phase
                val cx = size.width * seed.xFraction + cos(angle) * 18.dp.toPx()
                val cy = size.height * seed.yFraction + sin(angle * 1.3f) * 14.dp.toPx()
                val twinkle = 0.42f + 0.58f * ((sin(angle * 2f) + 1f) * 0.5f)
                val baseRadius = seed.radiusDp.dp.toPx()
                val center = Offset(cx, cy)

                drawCircle(
                    color = seed.color.copy(alpha = 0.28f * twinkle),
                    radius = baseRadius * 3.0f,
                    center = center
                )
                drawCircle(
                    color = WhiteHighlight.copy(alpha = 0.90f * twinkle),
                    radius = baseRadius,
                    center = center
                )
            }
        }
    }
}

@Composable
fun Tactile3DButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    topColor: Color = ForestLeafAccessible,
    bottomColor: Color = ForestLeafShadow,
    lipColor: Color = ForestLeafDeep,
    cornerRadius: Dp = 28.dp,
    lipHeight: Dp = 7.dp,
    showShimmer: Boolean = false,
    showLeafAccents: Boolean = false,
    hapticsEnabled: Boolean = true,
    enabled: Boolean = true,
    testTag: String? = null,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val pressOffsetState = animateDpAsState(
        targetValue = if (isPressed) lipHeight - 1.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "btn_press_offset"
    )
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "btn_press_scale"
    )

    val isResumed = rememberIsScreenResumed()
    val shouldShowShimmer = showShimmer && enabled && isResumed
    val shimmerOffsetState: State<Float>? = if (shouldShowShimmer) {
        val shimmerTransition = rememberInfiniteTransition(label = "btn_shimmer")
        shimmerTransition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, delayMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer_x"
        )
    } else {
        null
    }

    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val faceBrush = remember(topColor, bottomColor) {
        Brush.verticalGradient(colors = listOf(topColor, bottomColor))
    }

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = WhiteHighlight),
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            )
            .padding(bottom = lipHeight)
    ) {
        if (showLeafAccents) {
            LeafSprigCanvas(
                pointingRight = false,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (-14).dp, y = 2.dp)
                    .size(width = 30.dp, height = 34.dp)
            )
            LeafSprigCanvas(
                pointingRight = true,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 14.dp, y = 2.dp)
                    .size(width = 30.dp, height = 34.dp)
            )
        }

        // 3D Extruded Bottom Lip Shadow
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = lipHeight)
                .shadow(elevation = 10.dp, shape = shape, clip = false)
                .clip(shape)
                .background(if (enabled) lipColor else lipColor.copy(alpha = 0.5f))
        )

        // Tactile Candy Face
        val faceModifier = Modifier
            .matchParentSize()
            .offset { IntOffset(0, pressOffsetState.value.roundToPx()) }
            .clip(shape)
            .background(faceBrush)
            .border(
                width = 2.5.dp,
                color = WhiteHighlight.copy(alpha = 0.65f),
                shape = shape
            )

        Box(
            modifier = faceModifier,
            contentAlignment = Alignment.Center
        ) {
            if (shimmerOffsetState != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("tactile_button_shimmer")
                        .drawWithCache {
                            val bandWidth = size.width * 0.28f
                            val bandSize = Size(bandWidth, size.height)
                            val shimmerBrush = Brush.linearGradient(
                                colors = ShimmerGradientColors,
                                start = Offset.Zero,
                                end = Offset(bandWidth, size.height)
                            )
                            onDrawBehind {
                                val xStart = size.width * shimmerOffsetState.value - bandWidth
                                translate(left = xStart) {
                                    drawRect(
                                        brush = shimmerBrush,
                                        topLeft = Offset.Zero,
                                        size = bandSize
                                    )
                                }
                            }
                        }
                )
            }

            // Glossy top specular capsule
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.86f)
                    .padding(top = 5.dp)
                    .height(9.dp)
                    .clip(CircleShape)
                    .background(TopSpecularCapsuleBrush)
            )
            content()
        }
    }
}

@Composable
fun CartoonIconPillButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    activeTopColor: Color = CreamCloud,
    activeBottomColor: Color = Color(0xFFFFE5AE),
    lipColor: Color = Color(0xFFC99545),
    iconTint: Color = WarmCocoa,
    badgeText: String? = null,
    hapticsEnabled: Boolean = true,
    testTag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pill_scale"
    )
    val pressYState = animateDpAsState(
        targetValue = if (isPressed) 3.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pill_y"
    )

    val topBg = if (isActive) activeTopColor else Color(0xFFEDE6D8)
    val bottomBg = if (isActive) activeBottomColor else Color(0xFFD0C6B2)
    val currentLip = if (isActive) lipColor else Color(0xFF9C917D)
    val currentTint = if (isActive) iconTint else WarmCocoa.copy(alpha = 0.65f)
    val pillBrush = remember(topBg, bottomBg) { Brush.verticalGradient(listOf(topBg, bottomBg)) }

    val pillShape = if (badgeText == null) CircleShape else remember { RoundedCornerShape(20.dp) }

    Box(
        modifier = modifier
            .sizeIn(minWidth = 50.dp, minHeight = 50.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .padding(bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .shadow(6.dp, pillShape)
                .clip(pillShape)
                .background(currentLip)
        )
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 50.dp, minHeight = 50.dp)
                .offset { IntOffset(0, pressYState.value.roundToPx()) }
                .let { if (testTag != null) it.testTag(testTag) else it }
                .clip(pillShape)
                .background(pillBrush)
                .border(2.dp, WhiteHighlight.copy(alpha = 0.88f), pillShape)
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
                .padding(horizontal = if (badgeText != null) 14.dp else 12.dp),
            contentAlignment = Alignment.Center
        ) {
            // Specular highlight dot on top edge
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .width(if (badgeText != null) 34.dp else 20.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(WhiteHighlight.copy(alpha = 0.55f))
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = currentTint,
                    modifier = Modifier.size(25.dp)
                )
                if (badgeText != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = currentTint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ColorJoyLogo(
    modifier: Modifier = Modifier
) {
    val isResumed = rememberIsScreenResumed()
    val starPulseState: State<Float> = if (isResumed) {
        val infiniteTransition = rememberInfiniteTransition(label = "logo_sparkle")
        infiniteTransition.animateFloat(
            initialValue = 0.86f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "logo_star_pulse"
        )
    } else {
        remember { StaticFloatState(1f) }
    }

    val appTitle = stringResource(id = R.string.app_name)
    Column(
        modifier = modifier
            .testTag("app_logo")
            .clearAndSetSemantics {
                contentDescription = appTitle
                heading()
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.testTag(
                if (isResumed) "logo_ambient_active" else "logo_ambient_paused"
            ),
            contentAlignment = Alignment.Center
        ) {
            // Soft luminous halo behind title
            Box(
                modifier = Modifier
                    .width(300.dp)
                    .height(60.dp)
                    .background(
                        brush = LogoHaloBrush,
                        shape = CircleShape
                    )
            )

            // Multi-colored 3D extruded cartoon wordmark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                LogoLetters.forEachIndexed { idx, (ch, color) ->
                    val tilt = if (idx % 2 == 0) -3.5f else 3.5f
                    val yHop = if (idx % 2 == 0) (-1).dp else 1.dp
                    val letterText = ch.toString()
                    Box(
                        modifier = Modifier
                            .offset(y = yHop)
                            .graphicsLayer { rotationZ = tilt }
                            .padding(horizontal = 0.5.dp)
                    ) {
                        // Deep cocoa 3D drop extrusion
                        Text(
                            text = letterText,
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 42.sp,
                            color = WarmCocoa,
                            modifier = Modifier.offset(x = 1.5.dp, y = 3.5.dp)
                        )
                        // Cream outer sticker stroke
                        Text(
                            text = letterText,
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 42.sp,
                            color = WhiteHighlight,
                            modifier = Modifier.offset(x = (-1.2).dp, y = (-1.2).dp)
                        )
                        // Candy front face
                        Text(
                            text = letterText,
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 42.sp,
                            color = color
                        )
                    }
                }
            }
        }

        // Tactile Carved-Wood ADVENTURES Banner with Sprouting Green Side Leaves
        Box(
            modifier = Modifier.offset(y = (-8).dp),
            contentAlignment = Alignment.Center
        ) {
            // Left and right cartoon foliage sprigs behind the wooden plank
            LeafSprigCanvas(
                pointingRight = false,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (-22).dp, y = 2.dp)
                    .size(width = 34.dp, height = 32.dp)
            )
            LeafSprigCanvas(
                pointingRight = true,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 22.dp, y = 2.dp)
                    .size(width = 34.dp, height = 32.dp)
            )

            // Deep walnut 3D drop extrusion
            Box(
                modifier = Modifier
                    .offset(y = 3.5.dp)
                    .clip(LogoRibbonShape)
                    .background(LogoWoodLipColor)
                    .border(1.5.dp, LogoWoodLipColor, LogoRibbonShape)
                    .padding(horizontal = 22.dp, vertical = 5.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.logo_adventures),
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 2.4.sp,
                    color = Color.Transparent
                )
            }

            // Wooden plank front face with subtle carved grain highlights
            Row(
                modifier = Modifier
                    .shadow(7.dp, LogoRibbonShape)
                    .clip(LogoRibbonShape)
                    .background(LogoRibbonBrush)
                    .drawWithCache {
                        val grainStroke = 1.4.dp.toPx()
                        onDrawBehind {
                            drawLine(
                                color = LogoWoodGrainColor,
                                start = Offset(size.width * 0.08f, size.height * 0.24f),
                                end = Offset(size.width * 0.92f, size.height * 0.24f),
                                strokeWidth = grainStroke,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = LogoWoodLipColor.copy(alpha = 0.22f),
                                start = Offset(size.width * 0.14f, size.height * 0.78f),
                                end = Offset(size.width * 0.86f, size.height * 0.78f),
                                strokeWidth = grainStroke,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    .border(2.dp, LogoWoodBorderColor, LogoRibbonShape)
                    .padding(horizontal = 20.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SparkleStarCanvas(
                    color = WarmCocoa,
                    modifier = Modifier
                        .size(13.dp)
                        .graphicsLayer {
                            val s = starPulseState.value
                            scaleX = s
                            scaleY = s
                        }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.logo_adventures),
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 2.4.sp,
                    color = WarmCocoa
                )
                Spacer(modifier = Modifier.width(8.dp))
                SparkleStarCanvas(
                    color = WarmCocoa,
                    modifier = Modifier
                        .size(13.dp)
                        .graphicsLayer {
                            val s = starPulseState.value
                            scaleX = s
                            scaleY = s
                        }
                )
            }
        }
    }
}

@Composable
fun SparkleStarCanvas(
    color: Color,
    modifier: Modifier = Modifier
) {
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        path.reset()
        path.moveTo(cx, 0f)
        path.quadraticBezierTo(cx, cy, w, cy)
        path.quadraticBezierTo(cx, cy, cx, h)
        path.quadraticBezierTo(cx, cy, 0f, cy)
        path.quadraticBezierTo(cx, cy, cx, 0f)
        path.close()
        drawPath(path = path, color = color)
    }
}

@Composable
fun LeoMascotView(
    greetingText: String,
    bounceTrigger: Int,
    onLeoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isResumed = rememberIsScreenResumed()
    val idleBobYState: State<Float>
    val idleSwayDegState: State<Float>
    val haloPulseState: State<Float>
    val sparkleOrbitState: State<Float>
    if (isResumed) {
        val infiniteTransition = rememberInfiniteTransition(label = "leo_idle")
        idleBobYState = infiniteTransition.animateFloat(
            initialValue = -6f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "leo_bob"
        )
        idleSwayDegState = infiniteTransition.animateFloat(
            initialValue = -1.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "leo_sway"
        )
        haloPulseState = infiniteTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "leo_halo"
        )
        sparkleOrbitState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "leo_sparkles"
        )
    } else {
        idleBobYState = remember { StaticFloatState(0f) }
        idleSwayDegState = remember { StaticFloatState(0f) }
        haloPulseState = remember { StaticFloatState(1f) }
        sparkleOrbitState = remember { StaticFloatState(0f) }
    }

    var isJumping by remember { mutableStateOf(false) }
    LaunchedEffect(bounceTrigger) {
        if (bounceTrigger > 0) {
            isJumping = true
            delay(280)
            isJumping = false
        }
    }

    val tapBounceScaleState = animateFloatAsState(
        targetValue = if (isJumping) 1.08f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "leo_tap_scale"
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val compactHeight = maxHeight < 210.dp

        // Warm sunbeam rim glow + dual-layer grounded paw shadows + paintbrush magic motes
        // Brushes are cached once per size and scaled via draw transform (zero per-frame allocations).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(if (isResumed) "leo_ambient_active" else "leo_ambient_paused")
                .drawWithCache {
                    val haloCenter = Offset(size.width * 0.50f, size.height * 0.52f)
                    val baseHaloRadius = (size.minDimension * 0.52f).coerceAtLeast(1f)
                    val haloBrush = Brush.radialGradient(
                        colors = LeoHaloColors,
                        center = haloCenter,
                        radius = baseHaloRadius
                    )

                    // Upper-left sunlight rim bloom aligned with the enchanted forest sun rays
                    val rimCenter = Offset(size.width * 0.34f, size.height * 0.28f)
                    val rimRadius = (size.minDimension * 0.44f).coerceAtLeast(1f)
                    val rimBrush = Brush.radialGradient(
                        colors = LeoSunRimColors,
                        center = rimCenter,
                        radius = rimRadius
                    )

                    // Soft ambient ground shadow pool beneath Leo
                    val shadowW = (size.minDimension * 0.60f).coerceAtLeast(1f)
                    val shadowH = 22.dp.toPx()
                    val shadowCenter = Offset(size.width * 0.50f, size.height - 13.dp.toPx())
                    val shadowTopLeft = Offset(shadowCenter.x - shadowW / 2f, shadowCenter.y - shadowH / 2f)
                    val shadowSize = Size(shadowW, shadowH)
                    val shadowBrush = Brush.radialGradient(
                        colors = LeoShadowColors,
                        center = shadowCenter,
                        radius = shadowW * 0.56f
                    )

                    // Crisp dual paw contact shadows anchoring Leo's left and right feet
                    val footY = size.height - 11.dp.toPx()
                    val footSpanX = (size.minDimension * 0.145f).coerceAtLeast(1f)
                    val footW = (size.minDimension * 0.22f).coerceAtLeast(1f)
                    val footH = 11.dp.toPx()
                    val leftFootCenter = Offset(size.width * 0.49f - footSpanX, footY)
                    val rightFootCenter = Offset(size.width * 0.49f + footSpanX, footY)
                    val leftFootBrush = Brush.radialGradient(
                        colors = LeoFootShadowColors,
                        center = leftFootCenter,
                        radius = footW * 0.56f
                    )
                    val rightFootBrush = Brush.radialGradient(
                        colors = LeoFootShadowColors,
                        center = rightFootCenter,
                        radius = footW * 0.56f
                    )
                    val footSize = Size(footW, footH)

                    onDrawBehind {
                        // Sunbeam backlighting separating Leo cleanly from the forest canopy
                        drawCircle(
                            brush = rimBrush,
                            radius = rimRadius,
                            center = rimCenter
                        )

                        val haloPulse = haloPulseState.value
                        scale(scaleX = haloPulse, scaleY = haloPulse, pivot = haloCenter) {
                            drawCircle(
                                brush = haloBrush,
                                radius = baseHaloRadius,
                                center = haloCenter
                            )
                        }

                        // Ground shadows tighten and darken when Leo settles down, soften when he rises
                        val heightFactor = ((idleBobYState.value - (-6f)) / 11f).coerceIn(0f, 1f)
                        val ambientScale = 0.88f + heightFactor * 0.16f
                        scale(scaleX = ambientScale, scaleY = 1f, pivot = shadowCenter) {
                            drawOval(
                                brush = shadowBrush,
                                topLeft = shadowTopLeft,
                                size = shadowSize
                            )
                        }
                        val contactScale = 0.86f + heightFactor * 0.14f
                        scale(scaleX = contactScale, scaleY = contactScale, pivot = leftFootCenter) {
                            drawOval(
                                brush = leftFootBrush,
                                topLeft = Offset(leftFootCenter.x - footW / 2f, leftFootCenter.y - footH / 2f),
                                size = footSize
                            )
                        }
                        scale(scaleX = contactScale, scaleY = contactScale, pivot = rightFootCenter) {
                            drawOval(
                                brush = rightFootBrush,
                                topLeft = Offset(rightFootCenter.x - footW / 2f, rightFootCenter.y - footH / 2f),
                                size = footSize
                            )
                        }

                        // Rainbow paint sparkles around Leo's brush side
                        val sparkleOrbit = sparkleOrbitState.value
                        val originX = size.width * 0.20f
                        val originY = size.height * 0.36f
                        val ampX = 20.dp.toPx()
                        val ampY = 24.dp.toPx()
                        for (idx in LeoSparkleColors.indices) {
                            val col = LeoSparkleColors[idx]
                            val phase = sparkleOrbit + idx * 1.55f
                            val sx = originX + cos(phase) * ampX
                            val sy = originY + sin(phase * 1.2f) * ampY
                            val r = (3.5f + 1.5f * sin(phase)).dp.toPx()
                            val pt = Offset(sx, sy)
                            drawCircle(color = col.copy(alpha = 0.72f), radius = r, center = pt)
                            drawCircle(color = WhiteHighlight.copy(alpha = 0.85f), radius = r * 0.45f, center = pt)
                        }
                    }
                }
        )

        // Hero Leo 3D Mascot layered independently over the enchanted forest path
        val leoTapLabel = stringResource(id = R.string.cd_leo_tap_label)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("leo_mascot")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClickLabel = leoTapLabel,
                    onClick = onLeoClick
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_leo_mascot),
                contentDescription = stringResource(id = R.string.cd_leo_mascot),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = if (compactHeight) 14.dp else 20.dp,
                        bottom = 10.dp
                    )
                    .graphicsLayer {
                        val bob = idleBobYState.value
                        // Subtle breathing squash-and-stretch anchored near Leo's planted paws
                        val breath = (bob / 11f) * 0.018f
                        transformOrigin = TransformOrigin(0.5f, 0.94f)
                        translationY = bob.dp.toPx()
                        rotationZ = idleSwayDegState.value
                        val bounce = tapBounceScaleState.value
                        scaleX = bounce * (1f + breath * 0.6f)
                        scaleY = bounce * (1f - breath)
                    }
            )
        }

        // Floating Speech Bubble with pointed tail anchored at Top-End toward Leo
        val tailPath = remember { Path() }
        val tailFillPath = remember { Path() }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 0.dp, end = 4.dp, bottom = 10.dp)
                .widthIn(max = 178.dp)
        ) {
            Surface(
                shape = LeoSpeechBubbleShape,
                color = LeoSpeechBubbleFillColor,
                shadowElevation = 8.dp,
                modifier = Modifier.border(
                    width = 2.dp,
                    color = SunbeamGold,
                    shape = LeoSpeechBubbleShape
                )
            ) {
                AnimatedContent(
                    targetState = greetingText,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "leo_speech"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        color = WarmCocoa,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            // Speech pointer tail drawn over the border seam for a unified cartoon bubble
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = 24.dp, y = 9.dp)
                    .size(width = 20.dp, height = 14.dp)
            ) {
                val w = size.width
                val h = size.height
                tailPath.reset()
                tailPath.moveTo(w * 0.14f, 1.5.dp.toPx())
                tailPath.lineTo(w * 0.10f, h * 0.96f)
                tailPath.lineTo(w * 0.88f, 1.5.dp.toPx())

                tailFillPath.reset()
                tailFillPath.moveTo(w * 0.14f, -1.5.dp.toPx())
                tailFillPath.lineTo(w * 0.10f, h * 0.92f)
                tailFillPath.lineTo(w * 0.88f, -1.5.dp.toPx())
                tailFillPath.close()

                drawPath(path = tailFillPath, color = LeoSpeechBubbleFillColor)
                drawPath(
                    path = tailPath,
                    color = SunbeamGold,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
fun CategoryWorldCard(
    world: WorldCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
    progress: com.example.data.WorldProgressSummary? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val pressOffsetState = animateDpAsState(
        targetValue = if (isPressed) 4.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "cat_press_y"
    )
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "cat_press_scale"
    )

    val shape = remember { RoundedCornerShape(24.dp) }
    val cardBrush = remember(world.cardTopColor, world.cardBottomColor) {
        Brush.verticalGradient(listOf(world.cardTopColor, world.cardBottomColor))
    }
    val medallionBrush = remember(world.cardTopColor) {
        Brush.radialGradient(listOf(WhiteHighlight, world.cardTopColor))
    }

    Box(
        modifier = modifier
            .testTag("category_${world.id}")
            .sizeIn(minWidth = 48.dp, minHeight = 76.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .padding(top = 6.dp, bottom = 5.dp)
    ) {
        // 3D Bottom Lip Shadow
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 5.dp)
                .shadow(8.dp, shape)
                .clip(shape)
                .background(world.lipShadowColor)
        )

        // Tactile Pastel Game Tile Face
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset { IntOffset(0, pressOffsetState.value.roundToPx()) }
                .clip(shape)
                .background(cardBrush)
                .border(2.dp, WhiteHighlight.copy(alpha = 0.88f), shape)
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
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            // Glossy top sheen highlight
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.75f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(WhiteHighlight.copy(alpha = 0.42f))
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular 3D Porthole Medallion for character
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(medallionBrush)
                        .border(2.dp, WhiteHighlight, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = world.illustrationRes),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(id = world.titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmCocoa,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    if (progress != null && progress.hasStarted) {
                        val isDone = progress.isCompleted
                        val starsCd = stringResource(
                            id = R.string.world_cd_stars,
                            progress.earnedStars,
                            progress.maxStars
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isDone) ForestLeafShadow else WhiteHighlight.copy(alpha = 0.88f),
                            modifier = Modifier
                                .testTag("home_world_progress_${world.id}")
                                .semantics(mergeDescendants = true) {
                                    if (!isDone) {
                                        contentDescription = starsCd
                                    }
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                if (isDone) {
                                    Text(
                                        text = stringResource(id = R.string.gallery_badge_completed),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WhiteHighlight,
                                        maxLines = 1
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = SunbeamGoldIcon,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "${progress.earnedStars}/${progress.maxStars}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarmCocoa,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(34.dp)
                                .clip(CircleShape)
                                .background(world.accentBadgeColor.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }
    }
}
