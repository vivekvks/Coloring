package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.coloring.ColoringIllustration
import com.example.coloring.RegionGeometry
import com.example.coloring.toComposePath
import com.example.ui.theme.BerryCoral
import com.example.ui.theme.ForestLeafGreen
import com.example.ui.theme.LavenderDream
import com.example.ui.theme.LeoOrange
import com.example.ui.theme.SkyLagoon
import com.example.ui.theme.SunbeamGold
import com.example.ui.theme.WhiteHighlight
import com.example.viewmodel.RegionReactionEvent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val BlinkOutlineColor = Color(0xFF1F1715)
private val SoftBlushColor = Color(0xFFFF8FA3)

/**
 * Observes the current LifecycleOwner and tracks whether the screen is actively resumed.
 * Ensures infinite ambient animations pause automatically when the Studio is backgrounded or paused.
 */
@Composable
fun rememberIsScreenResumed(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return isResumed
}

internal class StaticFloatState(override val value: Float) : State<Float>

data class StudioCharacterLayerTransform(
    val scaleX: Float,
    val scaleY: Float,
    val translationYDp: Float,
    val rotationZ: Float
) {
    companion object {
        val Identity = StudioCharacterLayerTransform(
            scaleX = 1f,
            scaleY = 1f,
            translationYDp = 0f,
            rotationZ = 0f
        )
    }
}

fun computeStudioCharacterLayerTransform(
    hasCharacter: Boolean,
    breath: Float,
    paintingEngage: Float,
    paintingWiggle: Float,
    happy: Float,
    isCelebrating: Boolean,
    celebrationProgress: Float
): StudioCharacterLayerTransform {
    if (!hasCharacter) return StudioCharacterLayerTransform.Identity

    val clampedBreath = breath.coerceIn(0f, 1f)
    val engage = paintingEngage.coerceIn(0f, 1f)
    val wiggle = paintingWiggle.coerceIn(-1f, 1f)
    val clampedHappy = happy.coerceIn(0f, 1f)
    val celebT = celebrationProgress.coerceIn(0f, 1f)

    // Keep breathing smooth and continuous during active painting rather than freezing/snapping
    val smoothBreath = clampedBreath * (1f - engage * 0.35f)
    val paintTilt = engage * wiggle * 0.75f
    val paintLift = engage * (1f - wiggle * wiggle) * 1.3f
    val paintStretch = engage * wiggle * 0.003f

    val celebWave = if (isCelebrating) {
        sin(celebT * PI.toFloat() * 2f).coerceAtLeast(0f) * (1f - celebT * 0.4f)
    } else {
        0f
    }

    return StudioCharacterLayerTransform(
        scaleX = 1f + smoothBreath * 0.007f + paintStretch + clampedHappy * 0.025f + celebWave * 0.045f,
        scaleY = 1f + smoothBreath * 0.011f - paintStretch + clampedHappy * 0.032f + celebWave * 0.055f,
        translationYDp = -smoothBreath * 1.8f - paintLift - clampedHappy * 5.5f - celebWave * 10f,
        rotationZ = paintTilt +
            clampedHappy * sin(clampedHappy * PI.toFloat()) * 1.4f +
            if (isCelebrating) sin(celebT * PI.toFloat() * 4f) * 2.2f * (1f - celebT) else 0f
    )
}

@Stable
class StudioCharacterMotionState(
    val breathState: State<Float>,
    val blinkState: State<Float>,
    val paintingEngageState: State<Float>,
    val paintingWiggleState: State<Float>,
    val happyReactionState: State<Float>,
    val sparkleProgressState: State<Float>,
    val celebrationProgressState: State<Float>,
    val activeReactionProvider: () -> RegionReactionEvent?,
    val isCelebratingProvider: () -> Boolean
)

@Composable
private fun rememberStudioAmbientStates(active: Boolean): Triple<State<Float>, State<Float>, State<Float>> {
    if (!active) {
        return remember {
            Triple(StaticFloatState(0f), StaticFloatState(0f), StaticFloatState(0f))
        }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "studio_character_ambient")
    val breath = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "character_breath"
    )
    // Natural organic blink schedule (~3.6s single blink, ~7.2s double flutter)
    val blink = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 8200
                0f at 0
                0f at 3500
                1f at 3610 using FastOutLinearInEasing
                0f at 3770 using LinearOutSlowInEasing
                0f at 7150
                1f at 7250 using FastOutLinearInEasing
                0f at 7390 using LinearOutSlowInEasing
                0f at 7510
                0.92f at 7610 using FastOutLinearInEasing
                0f at 7760 using LinearOutSlowInEasing
                0f at 8200
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "character_blink"
    )
    val wiggle = infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "character_paint_wiggle"
    )
    return remember(breath, blink, wiggle) { Triple(breath, blink, wiggle) }
}

@Composable
fun rememberStudioCharacterMotion(
    isScreenActive: Boolean,
    isLoading: Boolean,
    hasCharacter: Boolean,
    isActivelyPainting: Boolean,
    reactionEvent: RegionReactionEvent?,
    completionBurstId: Long
): StudioCharacterMotionState {
    val characterAmbientActive = isScreenActive && !isLoading && hasCharacter
    val (breathState, blinkState, wiggleState) = rememberStudioAmbientStates(active = characterAmbientActive)

    val paintingEngageAnim = remember { Animatable(0f) }
    val happyBounceAnim = remember { Animatable(0f) }
    val sparkleAnim = remember { Animatable(0f) }
    val celebrationAnim = remember { Animatable(0f) }
    var displayedReaction by remember { mutableStateOf<RegionReactionEvent?>(null) }
    var isCelebratingBurst by remember { mutableStateOf(false) }

    LaunchedEffect(isActivelyPainting, characterAmbientActive) {
        if (!characterAmbientActive) {
            paintingEngageAnim.snapTo(0f)
            return@LaunchedEffect
        }
        if (isActivelyPainting) {
            paintingEngageAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            )
        } else {
            paintingEngageAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }

    LaunchedEffect(reactionEvent?.eventId, isScreenActive, hasCharacter) {
        if (!isScreenActive || reactionEvent == null) return@LaunchedEffect
        displayedReaction = reactionEvent
        sparkleAnim.snapTo(0f)
        if (!hasCharacter) {
            happyBounceAnim.snapTo(0f)
            return@LaunchedEffect
        }
        happyBounceAnim.snapTo(0f)
        // Quick joyful bounce while sparkle particles bloom
        happyBounceAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
        )
        happyBounceAnim.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    LaunchedEffect(reactionEvent?.eventId, isScreenActive) {
        if (!isScreenActive || reactionEvent == null) return@LaunchedEffect
        sparkleAnim.snapTo(0f)
        sparkleAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing)
        )
        if (displayedReaction?.eventId == reactionEvent.eventId) {
            displayedReaction = null
        }
    }

    LaunchedEffect(completionBurstId, isScreenActive) {
        if (!isScreenActive || completionBurstId <= 0L) return@LaunchedEffect
        isCelebratingBurst = true
        celebrationAnim.snapTo(0f)
        celebrationAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1350, easing = FastOutSlowInEasing)
        )
        isCelebratingBurst = false
    }

    return remember(
        breathState,
        blinkState,
        paintingEngageAnim,
        wiggleState,
        happyBounceAnim,
        sparkleAnim,
        celebrationAnim
    ) {
        StudioCharacterMotionState(
            breathState = breathState,
            blinkState = blinkState,
            paintingEngageState = paintingEngageAnim.asState(),
            paintingWiggleState = wiggleState,
            happyReactionState = happyBounceAnim.asState(),
            sparkleProgressState = sparkleAnim.asState(),
            celebrationProgressState = celebrationAnim.asState(),
            activeReactionProvider = { displayedReaction },
            isCelebratingProvider = { isCelebratingBurst }
        )
    }
}

private data class EyeRenderSpec(
    val regionId: String,
    val bounds: Rect,
    val path: Path,
    val lidColorRegionId: String,
    val outlineStrokeFraction: Float
)

/**
 * Lightweight eyelid blinking & happy-eye-crinkle overlay clipped strictly inside each eye region.
 * Matches the surrounding face, head, or panda eye-patch color dynamically and reads animated
 * state only during draw, incurring zero Compose recompositions.
 */
@Composable
fun CharacterEyesBlinkLayer(
    illustration: ColoringIllustration,
    regionColors: Map<String, Int>,
    canvasWidth: Float,
    canvasHeight: Float,
    blinkState: State<Float>,
    happyReactionState: State<Float>,
    celebrationState: State<Float>,
    modifier: Modifier = Modifier
) {
    val eyeSpecs = remember(illustration, canvasWidth, canvasHeight) {
        if (canvasWidth <= 0f || canvasHeight <= 0f) {
            emptyList()
        } else {
            val minDim = min(canvasWidth, canvasHeight)
            val regionIds = illustration.regions.map { it.id }.toSet()
            listOf("eye_left", "eye_right").mapNotNull { eyeId ->
                val region = illustration.regions.firstOrNull { it.id == eyeId } ?: return@mapNotNull null
                val path = region.geometry.toComposePath(canvasWidth, canvasHeight)
                val bounds = when (val g = region.geometry) {
                    is RegionGeometry.Circle -> {
                        val r = g.radius * minDim
                        val cx = g.cx * canvasWidth
                        val cy = g.cy * canvasHeight
                        Rect(cx - r, cy - r, cx + r, cy + r)
                    }
                    is RegionGeometry.Oval -> Rect(
                        g.left * canvasWidth,
                        g.top * canvasHeight,
                        g.right * canvasWidth,
                        g.bottom * canvasHeight
                    )
                    else -> path.getBounds()
                }
                val lidSourceId = when {
                    eyeId == "eye_left" && "eye_patch_left" in regionIds -> "eye_patch_left"
                    eyeId == "eye_right" && "eye_patch_right" in regionIds -> "eye_patch_right"
                    "face" in regionIds -> "face"
                    "head" in regionIds -> "head"
                    "star_body" in regionIds -> "star_body"
                    "body" in regionIds -> "body"
                    else -> eyeId
                }
                EyeRenderSpec(
                    regionId = eyeId,
                    bounds = bounds,
                    path = path,
                    lidColorRegionId = lidSourceId,
                    outlineStrokeFraction = illustration.outlineStrokeFraction
                )
            }
        }
    }

    val eyelidStrokePath = remember { Path() }
    val whiteArgb = remember { Color.White.toArgb() }

    Canvas(modifier = modifier) {
        if (eyeSpecs.isEmpty()) return@Canvas
        val idleBlink = blinkState.value.coerceIn(0f, 1f)
        val happyAmount = happyReactionState.value.coerceIn(0f, 1f)
        val celebProgress = celebrationState.value.coerceIn(0f, 1f)
        val celebPulse = if (celebProgress > 0f && celebProgress < 0.7f) {
            sin((celebProgress / 0.7f) * PI).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        val happyBlink = (happyAmount * 0.96f).coerceAtLeast(celebPulse * 0.96f)
        val effectiveBlink = maxOf(idleBlink, happyBlink)
        if (effectiveBlink <= 0.02f) return@Canvas

        val isHappyCrinkle = happyBlink > idleBlink && happyBlink > 0.35f
        val minDim = size.minDimension

        for (spec in eyeSpecs) {
            val lidArgb = regionColors[spec.lidColorRegionId] ?: whiteArgb
            val lidColor = Color(lidArgb)
            val b = spec.bounds
            val eyeW = b.width
            val eyeH = b.height
            val strokeW = (spec.outlineStrokeFraction * minDim * 0.85f).coerceAtLeast(2f)

            clipPath(spec.path) {
                val lidDrop = (eyeH + strokeW) * effectiveBlink
                drawRect(
                    color = lidColor,
                    topLeft = Offset(b.left - 2f, b.top - 2f),
                    size = androidx.compose.ui.geometry.Size(eyeW + 4f, lidDrop + 2f)
                )

                val lashY = b.top + lidDrop.coerceIn(0f, eyeH)
                val curveOffset = if (isHappyCrinkle) {
                    -eyeH * 0.24f * effectiveBlink
                } else {
                    eyeH * 0.14f * effectiveBlink
                }
                eyelidStrokePath.reset()
                eyelidStrokePath.moveTo(b.left + eyeW * 0.10f, lashY)
                eyelidStrokePath.quadraticTo(
                    b.left + eyeW * 0.50f,
                    (lashY + curveOffset).coerceIn(b.top, b.bottom),
                    b.right - eyeW * 0.10f,
                    lashY
                )
                drawPath(
                    path = eyelidStrokePath,
                    color = BlinkOutlineColor,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

private data class SparkleSeed(
    val angleRad: Float,
    val radiusFactor: Float,
    val sizeDp: Float,
    val isStar: Boolean,
    val colorOffset: Int
)

private val RegionSparkleSeeds: List<SparkleSeed> = List(12) { idx ->
    val angle = (idx * (2.0 * PI) / 12.0 + (idx % 2) * 0.18).toFloat()
    SparkleSeed(
        angleRad = angle,
        radiusFactor = 0.075f + (idx % 3) * 0.032f,
        sizeDp = 5.5f + (idx % 3) * 2.2f,
        isStar = idx % 2 == 0,
        colorOffset = idx
    )
}

private val CelebrationBurstSeeds: List<SparkleSeed> = List(22) { idx ->
    val angle = (idx * (2.0 * PI) / 22.0 + (idx % 3) * 0.12).toFloat()
    SparkleSeed(
        angleRad = angle,
        radiusFactor = 0.18f + (idx % 4) * 0.085f,
        sizeDp = 7.5f + (idx % 4) * 2.4f,
        isStar = idx % 3 != 2,
        colorOffset = idx
    )
}

private val SparklePalette = listOf(
    SunbeamGold,
    LeoOrange,
    SkyLagoon,
    BerryCoral,
    ForestLeafGreen,
    LavenderDream
)

/**
 * Draws gentle, zero-allocation sparkle particles around newly filled regions and during
 * illustration completion celebrations.
 */
@Composable
fun StudioSparkleOverlay(
    motion: StudioCharacterMotionState,
    modifier: Modifier = Modifier
) {
    val starPath = remember { Path() }

    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        if (minDim <= 0f) return@Canvas

        // 1. Subtle Sparkle Particles around a successfully colored region
        val reaction = motion.activeReactionProvider()
        val sparkleT = motion.sparkleProgressState.value
        if (reaction != null && sparkleT in 0.005f..0.995f) {
            val originX = (reaction.anchorX * size.width).coerceIn(minDim * 0.08f, size.width - minDim * 0.08f)
            val originY = (reaction.anchorY * size.height).coerceIn(minDim * 0.08f, size.height - minDim * 0.08f)
            val reactionTint = Color(reaction.colorArgb)
            val alpha = (sin(sparkleT * PI).toFloat()).coerceIn(0f, 1f) * 0.92f

            // Soft expanding pastel ripple ring
            val ringRadius = minDim * (0.025f + sparkleT * 0.085f)
            drawCircle(
                color = reactionTint.copy(alpha = alpha * 0.28f),
                radius = ringRadius,
                center = Offset(originX, originY),
                style = Stroke(width = (3f * density * (1f - sparkleT * 0.5f)).coerceAtLeast(1.5f))
            )

            // Warm subtle cheek/joy glow + orbiting stars
            for (seed in RegionSparkleSeeds) {
                val dist = minDim * seed.radiusFactor * (0.28f + sparkleT * 0.95f)
                val sx = originX + cos(seed.angleRad) * dist
                val sy = originY + sin(seed.angleRad) * dist - sparkleT * minDim * 0.025f
                val particleColor = when (seed.colorOffset % 3) {
                    0 -> reactionTint
                    1 -> SunbeamGold
                    else -> WhiteHighlight
                }.copy(alpha = alpha)
                val radiusPx = seed.sizeDp * density * (0.55f + sin(sparkleT * PI).toFloat() * 0.65f)

                if (seed.isStar) {
                    drawFourPointSparkle(starPath, sx, sy, radiusPx, particleColor)
                } else {
                    drawCircle(
                        color = particleColor,
                        radius = radiusPx * 0.42f,
                        center = Offset(sx, sy)
                    )
                }
            }
        }

        // 2. Joyful Full-Canvas Star & Confetti Burst upon Illustration Completion
        val celebT = motion.celebrationProgressState.value
        if (motion.isCelebratingProvider() && celebT in 0.005f..0.995f) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.48f
            val alpha = ((1f - celebT) * 1.25f).coerceIn(0f, 1f) * sin(min(celebT * 2.5f, 1f) * (PI / 2.0)).toFloat()

            // Soft golden congratulatory aura behind character
            drawCircle(
                color = SunbeamGold.copy(alpha = alpha * 0.16f),
                radius = minDim * (0.24f + celebT * 0.24f),
                center = Offset(cx, cy)
            )
            drawCircle(
                color = SoftBlushColor.copy(alpha = alpha * 0.12f),
                radius = minDim * (0.18f + celebT * 0.18f),
                center = Offset(cx, cy)
            )

            for (seed in CelebrationBurstSeeds) {
                val dist = minDim * seed.radiusFactor * (0.25f + celebT * 1.05f)
                val sx = cx + cos(seed.angleRad) * dist
                val sy = cy + sin(seed.angleRad) * dist - celebT * minDim * 0.03f
                val color = SparklePalette[seed.colorOffset % SparklePalette.size].copy(alpha = alpha)
                val r = seed.sizeDp * density * (0.7f + sin(celebT * PI).toFloat() * 0.55f)
                if (seed.isStar) {
                    drawFourPointSparkle(starPath, sx, sy, r, color)
                } else {
                    drawCircle(color = color, radius = r * 0.48f, center = Offset(sx, sy))
                }
            }
        }
    }
}

private fun DrawScope.drawFourPointSparkle(
    reusablePath: Path,
    cx: Float,
    cy: Float,
    radius: Float,
    color: Color
) {
    reusablePath.reset()
    reusablePath.moveTo(cx, cy - radius)
    reusablePath.quadraticTo(cx, cy, cx + radius, cy)
    reusablePath.quadraticTo(cx, cy, cx, cy + radius)
    reusablePath.quadraticTo(cx, cy, cx - radius, cy)
    reusablePath.quadraticTo(cx, cy, cx, cy - radius)
    reusablePath.close()
    drawPath(path = reusablePath, color = color)
}
