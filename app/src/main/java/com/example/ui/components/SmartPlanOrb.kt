package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalDevicePerformance
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Obsidian Gold palette inspired by the layered golden petal orb reference
object SmartPlanGoldTokens {
    val CoreBright = Color(0xFFFFFAD1)
    val Champagne = Color(0xFFF5D77F)
    val MetallicGold = Color(0xFFE5B93C)
    val DeepAmber = Color(0xFFC08E22)
    val SoftOliveGold = Color(0xFF8C7A33)
    val ObsidianDeep = Color(0xFF0C0B09)
    val ObsidianGlass = Color(0xFF171410)
}

/**
 * Pure motion policy for the Smart Plan golden petal orb.
 * Continuous motion runs on all devices (including lower-end hardware) whenever requested
 * by the surface, pausing strictly when the user enables Reduced Motion.
 */
object SmartPlanOrbPolicy {
    fun shouldAnimate(animateContinuously: Boolean, reducedMotion: Boolean): Boolean =
        animateContinuously && !reducedMotion
}

/**
 * Pure coordinate compensation helper mapping a root-space press point into the local
 * coordinate space of the portal overlay (accounting for status bar, cutouts, and tablet rails).
 */
object SmartPlanPortalMath {
    fun resolveLocalOrigin(
        originInRootX: Float?,
        originInRootY: Float?,
        overlayRootX: Float,
        overlayRootY: Float,
        overlayWidth: Float,
        overlayHeight: Float
    ): Pair<Float, Float> {
        val hasValidOrigin = originInRootX != null && originInRootY != null &&
            originInRootX.isFinite() && originInRootY.isFinite() &&
            originInRootX > 0f && originInRootY > 0f
        if (!hasValidOrigin || overlayWidth <= 0f || overlayHeight <= 0f) {
            return (overlayWidth / 2f) to (overlayHeight * 0.32f)
        }
        val localX = (originInRootX!! - overlayRootX).coerceIn(0f, overlayWidth)
        val localY = (originInRootY!! - overlayRootY).coerceIn(0f, overlayHeight)
        return localX to localY
    }
}

/**
 * Layered rotating golden petal orb rendered with lightweight Compose Canvas + graphicsLayer.
 * Inspired by translucent overlapping organic golden lobes glowing over an obsidian backdrop.
 * When [animateContinuously] is true, smoothly rotates on all phones unless [reducedMotion] is on.
 */
@Composable
fun SmartPlanOrb(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    reducedMotion: Boolean = false,
    animateContinuously: Boolean = true,
    intensity: Float = 1f
) {
    val animate = SmartPlanOrbPolicy.shouldAnimate(
        animateContinuously = animateContinuously,
        reducedMotion = reducedMotion
    )

    val rotationPhase: Float
    val breathePhase: Float
    if (animate) {
        val infinite = rememberInfiniteTransition(label = "smart_plan_orb")
        val rot by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7_500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_rotation"
        )
        val breathe by infinite.animateFloat(
            initialValue = 0.93f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2_600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_breathe"
        )
        rotationPhase = rot
        breathePhase = breathe
    } else {
        rotationPhase = 22f
        breathePhase = 1f
    }

    val safeIntensity = intensity.coerceIn(0.4f, 1.4f)

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (animate) {
                    scaleX = breathePhase
                    scaleY = breathePhase
                }
            }
    ) {
        val minDim = this.size.minDimension
        if (minDim <= 1f) return@Canvas
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val outerR = minDim * 0.49f

        // 1. Soft atmospheric outer gold halo
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to SmartPlanGoldTokens.Champagne.copy(alpha = (0.34f * safeIntensity).coerceAtMost(0.55f)),
                    0.48f to SmartPlanGoldTokens.MetallicGold.copy(alpha = (0.14f * safeIntensity).coerceAtMost(0.28f)),
                    1f to Color.Transparent
                ),
                center = center,
                radius = outerR
            ),
            radius = outerR,
            center = center
        )

        // 2. Five overlapping translucent organic golden petals (distinct counter-rotation)
        val petalSpecs = listOf(
            PetalSpec(angleOffset = 0f, speed = 1f, widthRatio = 0.64f, heightRatio = 0.44f, alpha = 0.30f, color = SmartPlanGoldTokens.SoftOliveGold),
            PetalSpec(angleOffset = 68f, speed = -1f, widthRatio = 0.58f, heightRatio = 0.40f, alpha = 0.34f, color = SmartPlanGoldTokens.DeepAmber),
            PetalSpec(angleOffset = 142f, speed = 1f, widthRatio = 0.62f, heightRatio = 0.36f, alpha = 0.36f, color = SmartPlanGoldTokens.MetallicGold),
            PetalSpec(angleOffset = 218f, speed = -1f, widthRatio = 0.54f, heightRatio = 0.42f, alpha = 0.40f, color = SmartPlanGoldTokens.Champagne),
            PetalSpec(angleOffset = 296f, speed = 1f, widthRatio = 0.50f, heightRatio = 0.34f, alpha = 0.34f, color = SmartPlanGoldTokens.CoreBright)
        )

        petalSpecs.forEach { spec ->
            val deg = spec.angleOffset + rotationPhase * spec.speed
            drawOrganicGoldenPetal(
                center = center,
                radius = minDim * 0.43f,
                widthRatio = spec.widthRatio,
                heightRatio = spec.heightRatio,
                rotationDegrees = deg,
                tint = spec.color,
                alpha = (spec.alpha * safeIntensity).coerceAtMost(0.62f)
            )
        }

        // 3. Three delicate orbiting golden shimmer dots for unmistakable continuous motion
        if (minDim >= 56f) {
            val orbitR = minDim * 0.38f
            for (i in 0 until 3) {
                val a = (rotationPhase + i * 120f) * (PI / 180.0)
                val gx = center.x + cos(a).toFloat() * orbitR
                val gy = center.y + sin(a).toFloat() * orbitR
                drawCircle(
                    color = SmartPlanGoldTokens.CoreBright.copy(alpha = 0.78f),
                    radius = (minDim * 0.022f).coerceAtLeast(1.5f),
                    center = Offset(gx, gy)
                )
            }
        }

        // 4. Luminous warm core bloom matching the attached orb reference
        val coreR = minDim * 0.28f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to SmartPlanGoldTokens.CoreBright.copy(alpha = (0.96f * safeIntensity).coerceAtMost(1f)),
                    0.36f to SmartPlanGoldTokens.Champagne.copy(alpha = (0.72f * safeIntensity).coerceAtMost(0.92f)),
                    0.74f to SmartPlanGoldTokens.MetallicGold.copy(alpha = 0.24f),
                    1f to Color.Transparent
                ),
                center = center,
                radius = coreR
            ),
            radius = coreR,
            center = center
        )
    }
}

private data class PetalSpec(
    val angleOffset: Float,
    val speed: Float,
    val widthRatio: Float,
    val heightRatio: Float,
    val alpha: Float,
    val color: Color
)

private fun DrawScope.drawOrganicGoldenPetal(
    center: Offset,
    radius: Float,
    widthRatio: Float,
    heightRatio: Float,
    rotationDegrees: Float,
    tint: Color,
    alpha: Float
) {
    val rw = radius * widthRatio
    val rh = radius * heightRatio
    val offsetX = radius * 0.16f
    val path = Path().apply {
        moveTo(center.x - rw * 0.55f + offsetX, center.y - rh * 0.85f)
        cubicTo(
            center.x + rw * 0.85f + offsetX, center.y - rh * 1.12f,
            center.x + rw * 1.25f + offsetX, center.y + rh * 0.15f,
            center.x + rw * 0.42f + offsetX, center.y + rh * 0.96f
        )
        cubicTo(
            center.x - rw * 0.28f + offsetX, center.y + rh * 1.18f,
            center.x - rw * 1.05f + offsetX, center.y + rh * 0.35f,
            center.x - rw * 0.55f + offsetX, center.y - rh * 0.85f
        )
        close()
    }
    rotate(degrees = rotationDegrees, pivot = center) {
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(
                    tint.copy(alpha = alpha * 0.45f),
                    SmartPlanGoldTokens.Champagne.copy(alpha = alpha),
                    tint.copy(alpha = alpha * 0.28f)
                ),
                start = Offset(center.x - rw, center.y - rh),
                end = Offset(center.x + rw, center.y + rh)
            )
        )
        drawPath(
            path = path,
            color = SmartPlanGoldTokens.CoreBright.copy(alpha = alpha * 0.38f),
            style = Stroke(width = 1.dp.toPx().coerceAtLeast(1f))
        )
    }
}

/**
 * Dedicated Smart Plan icon button for the Dashboard header.
 * Plays a premium, non-blocking entrance animation (scale-up, golden aura glow,
 * subtle particle light-trail burst) ONLY on the user's first successful sign-in,
 * then settles into a gentle breathing state.
 */
@Composable
fun SmartPlanIconButton(
    shouldPlayEntrance: Boolean,
    reducedMotion: Boolean,
    contentDescriptionLabel: String,
    onEntranceStarted: () -> Unit,
    onClick: (originCenter: Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val perf = LocalDevicePerformance.current
    val allowMotion = !reducedMotion && !perf.isLowEndDevice
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    var originCenter by remember { mutableStateOf(Offset.Zero) }
    var lastPressInRoot by remember { mutableStateOf<Offset?>(null) }
    var entrancePlayedLocally by remember { mutableStateOf(false) }

    val scaleAnim = remember { Animatable(if (shouldPlayEntrance && allowMotion) 0.52f else 1f) }
    val glowAnim = remember { Animatable(if (shouldPlayEntrance && allowMotion) 1f else 0f) }
    val particleProgress = remember { Animatable(if (shouldPlayEntrance && allowMotion) 0f else 1f) }

    LaunchedEffect(shouldPlayEntrance) {
        if (shouldPlayEntrance && !entrancePlayedLocally) {
            entrancePlayedLocally = true
            onEntranceStarted()
            if (allowMotion) {
                scaleAnim.animateTo(
                    targetValue = 1.16f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow)
                )
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                )
            } else {
                scaleAnim.snapTo(1f)
            }
        }
    }

    LaunchedEffect(shouldPlayEntrance, allowMotion) {
        if (shouldPlayEntrance && allowMotion) {
            particleProgress.snapTo(0f)
            glowAnim.snapTo(1f)
            particleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1_150, easing = FastOutSlowInEasing)
            )
            glowAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                rootOffset = pos
                originCenter = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val down = event.changes.firstOrNull { it.pressed }
                        if (down != null) {
                            lastPressInRoot = rootOffset + down.position
                        }
                    }
                }
            }
            .semantics { contentDescription = contentDescriptionLabel }
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClick = {
                    val exact = lastPressInRoot ?: originCenter
                    lastPressInRoot = null
                    onClick(exact)
                }
            )
            .testTag("dashboard_smart_plan_icon"),
        contentAlignment = Alignment.Center
    ) {
        // First sign-in golden particle trail & aura ring (non-blocking)
        if (allowMotion && (glowAnim.value > 0.01f || particleProgress.value < 0.99f)) {
            Canvas(modifier = Modifier.size(64.dp)) {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                val p = particleProgress.value
                val g = glowAnim.value
                val ringR = this.size.minDimension * (0.32f + p * 0.28f)
                drawCircle(
                    color = SmartPlanGoldTokens.Champagne.copy(alpha = (1f - p) * 0.55f),
                    radius = ringR,
                    center = c,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            SmartPlanGoldTokens.MetallicGold.copy(alpha = g * 0.34f),
                            Color.Transparent
                        ),
                        center = c,
                        radius = this.size.minDimension * 0.55f
                    ),
                    radius = this.size.minDimension * 0.55f,
                    center = c
                )
                // 8 golden light-trail particles radiating gently outward
                val count = 8
                for (i in 0 until count) {
                    val angle = (i * (360f / count) + p * 38f) * (PI / 180.0)
                    val dist = (14f + p * 24f).dp.toPx()
                    val px = c.x + cos(angle).toFloat() * dist
                    val py = c.y + sin(angle).toFloat() * dist
                    val prevDist = (8f + p * 18f).dp.toPx()
                    val tx = c.x + cos(angle).toFloat() * prevDist
                    val ty = c.y + sin(angle).toFloat() * prevDist
                    val alpha = (1f - p).coerceIn(0f, 1f) * 0.9f
                    drawLine(
                        color = SmartPlanGoldTokens.CoreBright.copy(alpha = alpha * 0.55f),
                        start = Offset(tx, ty),
                        end = Offset(px, py),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = SmartPlanGoldTokens.Champagne.copy(alpha = alpha),
                        radius = (2.6f * (1f - p * 0.35f)).dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }
        }

        // Obsidian medallion backdrop framing the golden petal orb
        Box(
            modifier = Modifier
                .size(40.dp)
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                }
                .clip(CircleShape)
                .background(SmartPlanGoldTokens.ObsidianDeep),
            contentAlignment = Alignment.Center
        ) {
            SmartPlanOrb(
                size = 38.dp,
                reducedMotion = reducedMotion,
                animateContinuously = false,
                intensity = if (glowAnim.value > 0.05f) 1.25f else 0.98f
            )
        }
    }
}

/**
 * Lightweight 3-stage opening transition overlay for Smart Plan:
 *  - Stage 1: Golden Portal expanding from tap origin center
 *  - Stage 2: Layered Glass Expansion across the screen
 *  - Stage 3: Golden Particle Reveal fading cleanly away to expose Smart Plan content
 *
 * Non-blocking (tap skips cleanly) and auto-disables particles for reduced motion / low-end devices.
 */
@Composable
fun SmartPlanPortalOverlay(
    launchOrigin: Offset?,
    reducedMotion: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val perf = LocalDevicePerformance.current
    val useFullPortal = !reducedMotion && !perf.isLowEndDevice
    var overlayRootOffset by remember { mutableStateOf(Offset.Zero) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        if (!useFullPortal) {
            progress.animateTo(1f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
            onFinished()
        } else {
            progress.animateTo(1f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
            delay(20L)
            onFinished()
        }
    }

    val p = progress.value
    val fadeOut = if (p > 0.64f) ((1f - p) / 0.36f).coerceIn(0f, 1f) else 1f

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayRootOffset = coords.positionInRoot()
            }
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onFinished
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val (ox, oy) = SmartPlanPortalMath.resolveLocalOrigin(
                originInRootX = launchOrigin?.x,
                originInRootY = launchOrigin?.y,
                overlayRootX = overlayRootOffset.x,
                overlayRootY = overlayRootOffset.y,
                overlayWidth = w,
                overlayHeight = h
            )
            val origin = Offset(ox, oy)
            val maxCornerDist = maxOf(
                hypot(origin.x, origin.y),
                hypot(w - origin.x, origin.y),
                hypot(origin.x, h - origin.y),
                hypot(w - origin.x, h - origin.y)
            )

            if (!useFullPortal) {
                // Fast clean fade for reduced motion / low-end devices
                drawRect(
                    color = SmartPlanGoldTokens.ObsidianDeep.copy(alpha = (1f - p) * 0.42f),
                    size = Size(w, h)
                )
                return@Canvas
            }

            // Stage 0: Quick golden glow pulse right beneath the exact pressed spot (0.0 -> 0.24)
            if (p <= 0.28f) {
                val pulseT = (p / 0.24f).coerceIn(0f, 1f)
                val pulseRadius = (22f + pulseT * 78f).dp.toPx()
                val pulseAlpha = (1f - pulseT * 0.72f) * 0.88f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to SmartPlanGoldTokens.CoreBright.copy(alpha = pulseAlpha),
                            0.45f to SmartPlanGoldTokens.Champagne.copy(alpha = pulseAlpha * 0.65f),
                            1f to Color.Transparent
                        ),
                        center = origin,
                        radius = pulseRadius
                    ),
                    radius = pulseRadius,
                    center = origin
                )
                drawCircle(
                    color = SmartPlanGoldTokens.CoreBright.copy(alpha = (1f - pulseT) * 0.9f),
                    radius = (16f + pulseT * 62f).dp.toPx(),
                    center = origin,
                    style = Stroke(width = (3f - pulseT * 1.6f).dp.toPx())
                )
            }

            // Stage 1: Golden Portal ring expanding from exact tap origin (0.12 -> 0.60)
            val portalT = ((p - 0.12f) / 0.48f).coerceIn(0f, 1f)
            if (portalT > 0f) {
                val portalR = maxCornerDist * (0.05f + portalT * 1.05f)

                // Stage 2: Translucent Obsidian Glass expansion layer (0.18 -> 0.82)
                val glassT = ((p - 0.18f) / 0.64f).coerceIn(0f, 1f)
                val glassAlpha = (1f - glassT * 0.82f) * fadeOut * 0.64f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to SmartPlanGoldTokens.ObsidianGlass.copy(alpha = glassAlpha * 0.48f),
                            0.68f to SmartPlanGoldTokens.ObsidianDeep.copy(alpha = glassAlpha),
                            1f to Color.Transparent
                        ),
                        center = origin,
                        radius = portalR.coerceAtLeast(1f)
                    ),
                    radius = portalR.coerceAtLeast(1f),
                    center = origin
                )

                // Golden portal rim light
                val rimAlpha = ((1f - portalT * 0.62f) * fadeOut * 0.78f).coerceIn(0f, 0.85f)
                if (rimAlpha > 0.02f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.84f to Color.Transparent,
                                0.94f to SmartPlanGoldTokens.Champagne.copy(alpha = rimAlpha),
                                1f to SmartPlanGoldTokens.MetallicGold.copy(alpha = rimAlpha * 0.34f)
                            ),
                            center = origin,
                            radius = portalR.coerceAtLeast(2f)
                        ),
                        radius = portalR.coerceAtLeast(2f),
                        center = origin
                    )
                }
            }

            // Stage 3: Golden Particle Reveal drifting outward from exact tap origin (0.30 -> 1.0)
            val partT = ((p - 0.30f) / 0.70f).coerceIn(0f, 1f)
            if (partT > 0f && partT < 1f) {
                val particleCount = 16
                val alpha = (1f - partT) * 0.88f
                for (i in 0 until particleCount) {
                    val baseAngle = (i * (360f / particleCount) + partT * 26f) * (PI / 180.0)
                    val radiusFactor = 0.16f + (i % 4) * 0.09f
                    val dist = maxCornerDist * (radiusFactor + partT * 0.44f)
                    val px = origin.x + cos(baseAngle).toFloat() * dist
                    val py = origin.y + sin(baseAngle).toFloat() * dist
                    val tailDist = (dist - (18f + partT * 28f).dp.toPx()).coerceAtLeast(0f)
                    val tx = origin.x + cos(baseAngle).toFloat() * tailDist
                    val ty = origin.y + sin(baseAngle).toFloat() * tailDist
                    drawLine(
                        color = SmartPlanGoldTokens.Champagne.copy(alpha = alpha * 0.50f),
                        start = Offset(tx, ty),
                        end = Offset(px, py),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = if (i % 3 == 0) SmartPlanGoldTokens.CoreBright.copy(alpha = alpha)
                        else SmartPlanGoldTokens.MetallicGold.copy(alpha = alpha * 0.9f),
                        radius = ((if (i % 2 == 0) 3.2f else 2.2f) * (1f - partT * 0.4f)).dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}
