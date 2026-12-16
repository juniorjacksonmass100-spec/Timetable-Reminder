package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.AppStreakPrefs
import com.example.data.AppStreakState
import com.example.data.StreakDayStatus
import com.example.data.StreakMilestoneStage
import com.example.data.StreakVisitOutcome
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.ThemeStyle
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val FlameOuter = AppStatusColors.Flame
private val FlameMid = Color(0xFFFF9F1C)
private val FlameCore = AppStatusColors.Gold
private val CheekRose = Color(0xFFFF8FA3)
private val FreezeIce = Color(0xFF4CC9F0)
private val MintSuccess = AppStatusColors.Success

/**
 * Theme-aware streak milestone badge:
 * Day 1 (SPARK) -> Days 2..6 (FLAME) -> Days 7..13 (SCHOLAR) -> Days 14+ (CHAMPION).
 * Renders a softly illuminating vector icon for the Gents theme and the animated
 * expressive flame mascot for the Ladies and Dynamic (Classic) themes.
 */
@Composable
fun StreakMascotCanvas(
    stage: StreakMilestoneStage,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    celebrateBurst: Boolean = false,
    isFrozenShielded: Boolean = false
) {
    val isGents = LocalTimeThemePalette.current.style == ThemeStyle.GENTS
    if (isGents) {
        IlluminatingStreakIcon(
            stage = stage,
            reducedMotion = reducedMotion,
            modifier = modifier,
            size = size,
            celebrateBurst = celebrateBurst,
            isFrozenShielded = isFrozenShielded
        )
    } else {
        ClassicStreakMascotCanvas(
            stage = stage,
            reducedMotion = reducedMotion,
            modifier = modifier,
            size = size,
            celebrateBurst = celebrateBurst,
            isFrozenShielded = isFrozenShielded
        )
    }
}

@Composable
private fun IlluminatingStreakIcon(
    stage: StreakMilestoneStage,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    celebrateBurst: Boolean = false,
    isFrozenShielded: Boolean = false
) {
    val perf = LocalDevicePerformance.current
    val animateBurst = celebrateBurst && !reducedMotion
    val animatePulse = !reducedMotion && perf.allowDecorativeInfiniteAnim
    val popScale = remember { Animatable(if (animateBurst) 0.92f else 1f) }

    LaunchedEffect(celebrateBurst, reducedMotion) {
        if (animateBurst) {
            popScale.snapTo(0.92f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        } else {
            popScale.snapTo(1f)
        }
    }

    val pulseAlpha: Float = if (animatePulse) {
        val infinite = rememberInfiniteTransition(label = "streak_glow_pulse")
        val anim by infinite.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "streak_glow_alpha"
        )
        anim
    } else {
        0.9f
    }

    val accentColor = when {
        isFrozenShielded -> Color(0xFF0096C7)
        stage == StreakMilestoneStage.CHAMPION -> Color(0xFFF59E0B)
        else -> FlameOuter
    }
    val glowCore = if (isFrozenShielded) FreezeIce else FlameCore
    val iconVector = when {
        isFrozenShielded -> Icons.Rounded.AcUnit
        stage == StreakMilestoneStage.CHAMPION -> Icons.Rounded.WorkspacePremium
        stage == StreakMilestoneStage.SCHOLAR -> Icons.Rounded.School
        else -> Icons.Rounded.LocalFireDepartment
    }

    Box(
        modifier = modifier
            .size(size)
            .scale(popScale.value),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRadius = (minDim * 0.48f).coerceAtLeast(1f)

            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to glowCore.copy(alpha = 0.34f * pulseAlpha),
                        0.55f to accentColor.copy(alpha = 0.14f * pulseAlpha),
                        1f to Color.Transparent
                    ),
                    center = center,
                    radius = outerRadius
                ),
                radius = outerRadius,
                center = center
            )

            drawCircle(
                color = accentColor.copy(alpha = 0.14f + 0.04f * pulseAlpha),
                radius = minDim * 0.30f,
                center = center
            )
        }
        Icon(
            imageVector = iconVector,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

@Composable
private fun ClassicStreakMascotCanvas(
    stage: StreakMilestoneStage,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    celebrateBurst: Boolean = false,
    isFrozenShielded: Boolean = false
) {
    val perf = LocalDevicePerformance.current
    val animateLoop = !reducedMotion && perf.allowDecorativeInfiniteAnim
    val animateBurst = celebrateBurst && !reducedMotion

    val popScale = remember { Animatable(if (animateBurst) 0.68f else 1f) }
    val burstProgress = remember { Animatable(0f) }

    LaunchedEffect(celebrateBurst, reducedMotion) {
        if (animateBurst) {
            popScale.snapTo(0.68f)
            burstProgress.snapTo(0f)
            launch {
                popScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                burstProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = if (perf.isLowEndDevice) 650 else 1100,
                        easing = FastOutSlowInEasing
                    )
                )
            }
        } else {
            popScale.snapTo(1f)
            burstProgress.snapTo(0f)
        }
    }

    val bob: Float
    val flicker: Float
    val sparkle: Float
    val sway: Float
    if (animateLoop) {
        val infinite = rememberInfiniteTransition(label = "streak_mascot_loop")
        val bobAnim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bob"
        )
        val flickerAnim by infinite.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "flicker"
        )
        val sparkleAnim by infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sparkle"
        )
        val swayAnim by infinite.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sway"
        )
        bob = bobAnim
        flicker = flickerAnim
        sparkle = sparkleAnim
        sway = swayAnim
    } else {
        bob = 0.5f
        flicker = 1f
        sparkle = 0.85f
        sway = 0f
    }

    val outerColor = when {
        isFrozenShielded -> Color(0xFF0096C7)
        stage == StreakMilestoneStage.CHAMPION -> Color(0xFFFF5E3A)
        stage == StreakMilestoneStage.SPARK -> Color(0xFFFF8C42)
        else -> FlameOuter
    }
    val innerColor = when {
        isFrozenShielded -> FreezeIce
        stage == StreakMilestoneStage.CHAMPION -> Color(0xFFFFE066)
        else -> FlameMid
    }
    val inkDark = Color(0xFF2D3436)
    val burstColors = listOf(FlameCore, FlameOuter, MintSuccess, FreezeIce, CheekRose)

    Canvas(
        modifier = modifier
            .size(size)
            .scale(popScale.value)
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val bobY = (bob - 0.5f) * h * 0.06f

        // Warm radial halo
        val haloRadius = (w * 0.48f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to innerColor.copy(alpha = 0.30f * sparkle),
                    0.55f to outerColor.copy(alpha = 0.12f * sparkle),
                    1f to Color.Transparent
                ),
                center = Offset(cx, cy + h * 0.04f + bobY * 0.4f),
                radius = haloRadius
            ),
            radius = haloRadius,
            center = Offset(cx, cy + h * 0.04f + bobY * 0.4f)
        )

        // 10-dot celebration confetti burst
        val bp = burstProgress.value
        if (bp in 0.01f..0.99f) {
            val alpha = (1f - bp).coerceIn(0f, 1f)
            for (i in 0 until 10) {
                val angleRad = (i * 36.0 - 90.0) * PI / 180.0
                val dist = w * (0.20f + 0.28f * bp)
                val px = cx + (cos(angleRad) * dist).toFloat()
                val py = cy + (sin(angleRad) * dist).toFloat()
                drawCircle(
                    color = burstColors[i % burstColors.size].copy(alpha = alpha),
                    radius = w * (if (i % 2 == 0) 0.032f else 0.022f) * (1f - bp * 0.35f),
                    center = Offset(px, py)
                )
            }
        }

        // Three 4-point sparkles
        drawStreakSparkle(
            center = Offset(0.16f * w, 0.28f * h),
            radius = 0.048f * w * (0.85f + 0.15f * sparkle),
            color = FlameCore.copy(alpha = 0.9f * sparkle)
        )
        drawStreakSparkle(
            center = Offset(0.84f * w, 0.24f * h),
            radius = 0.042f * w * (0.8f + 0.2f * sparkle),
            color = (if (isFrozenShielded) FreezeIce else outerColor).copy(alpha = 0.85f * sparkle)
        )
        drawStreakSparkle(
            center = Offset(0.83f * w, 0.72f * h),
            radius = 0.034f * w * (0.82f + 0.18f * sparkle),
            color = FlameCore.copy(alpha = 0.75f * sparkle)
        )

        val hasHeadgear = stage == StreakMilestoneStage.SCHOLAR || stage == StreakMilestoneStage.CHAMPION
        val tipY = (if (hasHeadgear) 0.36f * h else 0.26f * h) + bobY
        val baseY = 0.84f * h + bobY
        val flameHalfW = (if (stage == StreakMilestoneStage.SPARK) 0.25f else 0.28f) * w * flicker
        val bodyMidY = (tipY + baseY) * 0.56f

        rotate(degrees = sway * 0.6f, pivot = Offset(cx, baseY - 0.10f * h)) {
            // Waving little arms
            val armStroke = Stroke(width = 0.045f * w, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val leftShoulder = Offset(cx - flameHalfW * 0.86f, bodyMidY + 0.03f * h)
            rotate(degrees = -sway * 1.6f, pivot = leftShoulder) {
                val leftArm = Path().apply {
                    moveTo(leftShoulder.x, leftShoulder.y)
                    quadraticTo(
                        leftShoulder.x - 0.08f * w,
                        leftShoulder.y - 0.02f * h,
                        leftShoulder.x - 0.09f * w,
                        leftShoulder.y - 0.10f * h
                    )
                }
                drawPath(leftArm, color = outerColor, style = armStroke)
            }
            val rightShoulder = Offset(cx + flameHalfW * 0.86f, bodyMidY + 0.03f * h)
            rotate(degrees = sway * 1.8f, pivot = rightShoulder) {
                val rightArm = Path().apply {
                    moveTo(rightShoulder.x, rightShoulder.y)
                    quadraticTo(
                        rightShoulder.x + 0.08f * w,
                        rightShoulder.y - 0.02f * h,
                        rightShoulder.x + 0.09f * w,
                        rightShoulder.y - 0.10f * h
                    )
                }
                drawPath(rightArm, color = outerColor, style = armStroke)
            }

            // Outer cubic-bezier teardrop flame
            val outerFlame = Path().apply {
                moveTo(cx, tipY)
                cubicTo(
                    cx + flameHalfW * 0.62f, tipY + (baseY - tipY) * 0.24f,
                    cx + flameHalfW * 1.18f, tipY + (baseY - tipY) * 0.64f,
                    cx, baseY
                )
                cubicTo(
                    cx - flameHalfW * 1.18f, tipY + (baseY - tipY) * 0.64f,
                    cx - flameHalfW * 0.62f, tipY + (baseY - tipY) * 0.24f,
                    cx, tipY
                )
                close()
            }
            drawPath(
                path = outerFlame,
                brush = Brush.verticalGradient(
                    colors = listOf(outerColor, innerColor),
                    startY = tipY,
                    endY = baseY
                )
            )

            // Inner glowing teardrop flame
            val innerTipY = tipY + (baseY - tipY) * 0.30f
            val innerBaseY = baseY - 0.035f * h
            val innerHalfW = flameHalfW * 0.64f
            val innerFlame = Path().apply {
                moveTo(cx, innerTipY)
                cubicTo(
                    cx + innerHalfW * 0.65f, innerTipY + (innerBaseY - innerTipY) * 0.26f,
                    cx + innerHalfW * 1.15f, innerTipY + (innerBaseY - innerTipY) * 0.68f,
                    cx, innerBaseY
                )
                cubicTo(
                    cx - innerHalfW * 1.15f, innerTipY + (innerBaseY - innerTipY) * 0.68f,
                    cx - innerHalfW * 0.65f, innerTipY + (innerBaseY - innerTipY) * 0.26f,
                    cx, innerTipY
                )
                close()
            }
            drawPath(
                path = innerFlame,
                brush = Brush.verticalGradient(
                    colors = listOf(innerColor, if (isFrozenShielded) Color.White.copy(alpha = 0.85f) else FlameCore),
                    startY = innerTipY,
                    endY = innerBaseY
                )
            )

            // Rosy cheeks
            val faceCenterY = bodyMidY + 0.055f * h
            drawCircle(
                color = CheekRose.copy(alpha = 0.62f),
                radius = 0.036f * w,
                center = Offset(cx - 0.11f * w, faceCenterY + 0.025f * h)
            )
            drawCircle(
                color = CheekRose.copy(alpha = 0.62f),
                radius = 0.036f * w,
                center = Offset(cx + 0.11f * w, faceCenterY + 0.025f * h)
            )

            // Happy ^ ^ eyes and smile
            val faceStroke = Stroke(width = 0.028f * w, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val eyeY = faceCenterY - 0.015f * h
            val eyeHalfW = 0.034f * w
            val eyeArch = 0.030f * h
            val leftEye = Path().apply {
                val ex = cx - 0.072f * w
                moveTo(ex - eyeHalfW, eyeY)
                quadraticTo(ex, eyeY - eyeArch, ex + eyeHalfW, eyeY)
            }
            val rightEye = Path().apply {
                val ex = cx + 0.072f * w
                moveTo(ex - eyeHalfW, eyeY)
                quadraticTo(ex, eyeY - eyeArch, ex + eyeHalfW, eyeY)
            }
            val smile = Path().apply {
                val sy = faceCenterY + 0.028f * h
                moveTo(cx - 0.038f * w, sy)
                quadraticTo(cx, sy + 0.042f * h, cx + 0.038f * w, sy)
            }
            drawPath(leftEye, color = inkDark, style = faceStroke)
            drawPath(rightEye, color = inkDark, style = faceStroke)
            drawPath(smile, color = inkDark, style = faceStroke)

            // Milestone headgear
            when (stage) {
                StreakMilestoneStage.SCHOLAR -> {
                    val capTop = tipY - 0.075f * h
                    drawRoundRect(
                        color = inkDark,
                        topLeft = Offset(cx - 0.12f * w, tipY - 0.045f * h),
                        size = Size(0.24f * w, 0.075f * h),
                        cornerRadius = CornerRadius(0.025f * w, 0.025f * w)
                    )
                    val mortarboard = Path().apply {
                        moveTo(cx, capTop - 0.075f * h)
                        lineTo(cx + 0.21f * w, capTop)
                        lineTo(cx, capTop + 0.065f * h)
                        lineTo(cx - 0.21f * w, capTop)
                        close()
                    }
                    drawPath(mortarboard, color = inkDark)
                    drawLine(
                        color = FlameCore,
                        start = Offset(cx + 0.16f * w, capTop + 0.015f * h),
                        end = Offset(cx + 0.18f * w, capTop + 0.11f * h),
                        strokeWidth = 0.02f * w,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = FlameCore,
                        radius = 0.022f * w,
                        center = Offset(cx + 0.18f * w, capTop + 0.11f * h)
                    )
                }
                StreakMilestoneStage.CHAMPION -> {
                    val crownBaseY = tipY + 0.015f * h
                    val crownPath = Path().apply {
                        moveTo(cx - 0.16f * w, crownBaseY)
                        lineTo(cx - 0.19f * w, crownBaseY - 0.13f * h)
                        lineTo(cx - 0.07f * w, crownBaseY - 0.07f * h)
                        lineTo(cx, crownBaseY - 0.17f * h)
                        lineTo(cx + 0.07f * w, crownBaseY - 0.07f * h)
                        lineTo(cx + 0.19f * w, crownBaseY - 0.13f * h)
                        lineTo(cx + 0.16f * w, crownBaseY)
                        close()
                    }
                    drawPath(
                        path = crownPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFFFE066), FlameMid),
                            startY = crownBaseY - 0.17f * h,
                            endY = crownBaseY
                        )
                    )
                    drawCircle(
                        color = FlameOuter,
                        radius = 0.024f * w,
                        center = Offset(cx, crownBaseY - 0.17f * h)
                    )
                }
                else -> Unit
            }
        }
    }
}

private fun DrawScope.drawStreakSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    if (radius <= 0.5f) return
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}

/**
 * Compact 7-day Mon..Sun visual check-in strip showing visited, frozen, today, and upcoming days.
 */
@Composable
fun StreakWeekStrip(
    streakState: AppStreakState,
    todayStr: String = AppStreakPrefs.todayDateStr(),
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val weekDays = remember(streakState.visitedDates, streakState.frozenDates, todayStr) {
        AppStreakPrefs.buildCurrentWeekDays(streakState, todayStr)
    }
    val dayShortLabels = listOf(
        strings.monShort.take(1),
        strings.tueShort.take(1),
        strings.wedShort.take(1),
        strings.thuShort.take(1),
        strings.friShort.take(1),
        strings.satShort.take(1),
        strings.sunShort.take(1)
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        weekDays.forEachIndexed { idx, day ->
            val label = dayShortLabels.getOrElse(idx) { "" }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = if (day.status == StreakDayStatus.TODAY_VISITED) FontWeight.Bold else FontWeight.Medium,
                    color = if (day.status == StreakDayStatus.TODAY_VISITED) FlameOuter else palette.textSecondary
                )
                val (bgColor, borderColor, iconTint) = when (day.status) {
                    StreakDayStatus.TODAY_VISITED -> Triple(FlameOuter, FlameCore, Color.White)
                    StreakDayStatus.VISITED -> Triple(MintSuccess, MintSuccess, Color.White)
                    StreakDayStatus.FROZEN -> Triple(FreezeIce.copy(alpha = 0.22f), FreezeIce, FreezeIce)
                    StreakDayStatus.MISSED -> Triple(palette.surfaceVariant.copy(alpha = 0.45f), palette.cardBorder.copy(alpha = 0.2f), palette.textSecondary)
                    StreakDayStatus.FUTURE -> Triple(Color.Transparent, palette.cardBorder.copy(alpha = 0.35f), palette.textSecondary)
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(bgColor)
                        .border(
                            width = if (day.status == StreakDayStatus.TODAY_VISITED) 2.dp else 1.dp,
                            color = borderColor,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when (day.status) {
                        StreakDayStatus.TODAY_VISITED -> Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(15.dp)
                        )
                        StreakDayStatus.VISITED -> Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(15.dp)
                        )
                        StreakDayStatus.FROZEN -> Icon(
                            imageVector = Icons.Rounded.AcUnit,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(14.dp)
                        )
                        StreakDayStatus.MISSED -> Text(
                            text = "·",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = iconTint
                        )
                        StreakDayStatus.FUTURE -> Unit
                    }
                }
            }
        }
    }
}

/**
 * Non-blocking Dashboard streak banner card featuring the milestone badge,
 * streak count, 2-day freeze pill, and Mon-Sun 7-day strip.
 */
@Composable
fun DailyStreakBannerCard(
    streakState: AppStreakState,
    latestOutcome: StreakVisitOutcome?,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val streakDays = streakState.currentStreak.coerceAtLeast(1)
    val savedByFreeze = (latestOutcome?.freezesConsumedToday ?: 0) > 0
    val earnedFreeze = latestOutcome?.freezeEarnedToday == true
    val wasReset = latestOutcome?.wasStreakReset == true

    val subtitleText = when {
        savedByFreeze -> strings.appStreakSavedByFreeze(latestOutcome!!.freezesConsumedToday)
        earnedFreeze -> strings.appStreakEarnedFreeze(streakState.freezeCount, streakState.maxFreezes)
        wasReset -> strings.appStreakFreshStartSub(latestOutcome!!.previousStreakBeforeReset)
        streakDays == 1 -> strings.appStreakDayOneWelcome
        streakState.freezeCount >= streakState.maxFreezes -> strings.appStreakMaxFreezeSub
        else -> strings.appStreakKeepGoingSub(streakState.daysUntilNextFreeze())
    }

    val isGents = palette.style == ThemeStyle.GENTS
    val containerColor = if (savedByFreeze) {
        FreezeIce.copy(alpha = 0.14f)
    } else {
        palette.cardBackground
    }
    val borderBrush = if (savedByFreeze) {
        Brush.linearGradient(
            listOf(
                FreezeIce.copy(alpha = if (isGents) 0.48f else 0.7f),
                palette.primary.copy(alpha = if (isGents) 0.22f else 0.35f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                FlameOuter.copy(alpha = if (isGents) 0.30f else 0.45f),
                FlameCore.copy(alpha = if (isGents) 0.14f else 0.25f)
            )
        )
    }
    val cardDescription = "${strings.appStreakDayCount(streakDays)}. $subtitleText"

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(1.1.dp, borderBrush),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.lg))
            .clickable(onClick = onClick)
            .semantics { contentDescription = cardDescription }
            .testTag("dashboard_streak_banner_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isGents) {
                    StreakMascotCanvas(
                        stage = streakState.stage,
                        reducedMotion = reducedMotion,
                        size = 56.dp,
                        celebrateBurst = latestOutcome?.isFirstVisitToday == true,
                        isFrozenShielded = savedByFreeze
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background((if (savedByFreeze) FreezeIce else FlameOuter).copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        StreakMascotCanvas(
                            stage = streakState.stage,
                            reducedMotion = reducedMotion,
                            size = 54.dp,
                            celebrateBurst = latestOutcome?.isFirstVisitToday == true,
                            isFrozenShielded = savedByFreeze
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (wasReset) strings.appStreakFreshStartTitle else strings.appStreakDayCount(streakDays),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = palette.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = stageLabel(streakState.stage, strings),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitleText,
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                        lineHeight = 16.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = FreezeIce.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, FreezeIce.copy(alpha = 0.45f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AcUnit,
                            contentDescription = null,
                            tint = if (streakState.freezeCount > 0) FreezeIce else palette.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${streakState.freezeCount}/${streakState.maxFreezes}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (streakState.freezeCount > 0) FreezeIce else palette.textSecondary
                        )
                    }
                }
            }

            StreakWeekStrip(streakState = streakState)
        }
    }
}

/**
 * Slim single-row Home streak bar (~58dp) with animated mascot, streak count,
 * and 2-day freeze pill. Tapping opens StreakDetailsDialog.
 */
@Composable
fun CompactStreakBar(
    streakState: AppStreakState,
    latestOutcome: StreakVisitOutcome?,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val streakDays = streakState.currentStreak.coerceAtLeast(1)
    val savedByFreeze = (latestOutcome?.freezesConsumedToday ?: 0) > 0
    val wasReset = latestOutcome?.wasStreakReset == true

    val compactHint = when {
        savedByFreeze -> strings.appStreakSavedByFreeze(latestOutcome!!.freezesConsumedToday)
        streakState.freezeCount >= streakState.maxFreezes -> "${stageLabel(streakState.stage, strings)} • ${strings.appStreakMaxFreezeSub}"
        else -> "${stageLabel(streakState.stage, strings)} • ${strings.appStreakNextFreezeHint(streakState.daysUntilNextFreeze())}"
    }

    val isGents = palette.style == ThemeStyle.GENTS
    val containerColor = if (savedByFreeze) {
        FreezeIce.copy(alpha = 0.14f)
    } else {
        palette.cardBackground
    }
    val borderBrush = if (savedByFreeze) {
        Brush.linearGradient(
            listOf(
                FreezeIce.copy(alpha = if (isGents) 0.48f else 0.7f),
                palette.primary.copy(alpha = if (isGents) 0.22f else 0.35f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                FlameOuter.copy(alpha = if (isGents) 0.30f else 0.45f),
                FlameCore.copy(alpha = if (isGents) 0.14f else 0.25f)
            )
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(1.dp, borderBrush),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(AppRadii.lg))
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "${strings.appStreakDayCount(streakDays)}. $compactHint"
            }
            .testTag("dashboard_streak_compact_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (isGents) {
                StreakMascotCanvas(
                    stage = streakState.stage,
                    reducedMotion = reducedMotion,
                    size = 42.dp,
                    celebrateBurst = latestOutcome?.isFirstVisitToday == true,
                    isFrozenShielded = savedByFreeze
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background((if (savedByFreeze) FreezeIce else FlameOuter).copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    StreakMascotCanvas(
                        stage = streakState.stage,
                        reducedMotion = reducedMotion,
                        size = 36.dp,
                        celebrateBurst = latestOutcome?.isFirstVisitToday == true,
                        isFrozenShielded = savedByFreeze
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (wasReset) {
                        strings.appStreakFreshStartTitle
                    } else {
                        strings.appStreakDayCount(streakDays)
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = compactHint,
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                color = FreezeIce.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, FreezeIce.copy(alpha = 0.45f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AcUnit,
                        contentDescription = null,
                        tint = if (streakState.freezeCount > 0) FreezeIce else palette.textSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${streakState.freezeCount}/${streakState.maxFreezes}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (streakState.freezeCount > 0) FreezeIce else palette.textSecondary
                    )
                }
            }
        }
    }
}

/**
 * Cute first-visit-of-the-day pop-up celebration dialog with animated mascot burst,
 * 7-day strip, and 2-day Streak Freeze status.
 */
@Composable
fun DailyStreakCelebrationDialog(
    outcome: StreakVisitOutcome,
    reducedMotion: Boolean,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val state = outcome.state
    val savedByFreeze = outcome.freezesConsumedToday > 0

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val headline = when {
        savedByFreeze -> strings.appStreakDayCount(state.currentStreak)
        outcome.wasStreakReset -> strings.appStreakFreshStartTitle
        else -> strings.appStreakDayCount(state.currentStreak)
    }
    val bodyMessage = when {
        savedByFreeze -> strings.appStreakSavedByFreeze(outcome.freezesConsumedToday)
        outcome.freezeEarnedToday -> strings.appStreakEarnedFreeze(state.freezeCount, state.maxFreezes)
        outcome.wasStreakReset -> strings.appStreakFreshStartSub(outcome.previousStreakBeforeReset)
        state.currentStreak <= 1 -> strings.appStreakDayOneWelcome
        state.freezeCount >= state.maxFreezes -> strings.appStreakMaxFreezeSub
        else -> strings.appStreakKeepGoingSub(state.daysUntilNextFreeze())
    }

    val isGents = palette.style == ThemeStyle.GENTS

    Dialog(onDismissRequest = onDismiss) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(180)) + scaleIn(
                initialScale = if (reducedMotion) 1f else 0.90f,
                animationSpec = if (isGents || reducedMotion) {
                    tween(durationMillis = 220, easing = FastOutSlowInEasing)
                } else {
                    spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                }
            )
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.surface),
                shape = RoundedCornerShape(AppRadii.xl),
                border = BorderStroke(
                    if (isGents) 1.dp else 1.5.dp,
                    Brush.linearGradient(
                        listOf(
                            (if (savedByFreeze) FreezeIce else FlameOuter).copy(alpha = if (isGents) 0.5f else 1f),
                            FlameCore.copy(alpha = if (isGents) 0.28f else 1f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .testTag("streak_celebration_dialog")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    StreakMascotCanvas(
                        stage = state.stage,
                        reducedMotion = reducedMotion,
                        size = 108.dp,
                        celebrateBurst = true,
                        isFrozenShielded = savedByFreeze
                    )

                    Text(
                        text = headline,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = bodyMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )

                    if (outcome.freezeEarnedToday || savedByFreeze) {
                        Surface(
                            color = FreezeIce.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, FreezeIce.copy(alpha = 0.5f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = if (outcome.freezeEarnedToday) Icons.Rounded.Shield else Icons.Rounded.AcUnit,
                                    contentDescription = null,
                                    tint = FreezeIce,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (outcome.freezeEarnedToday) {
                                        strings.appStreakEarnedFreeze(state.freezeCount, state.maxFreezes)
                                    } else {
                                        strings.appStreakFreezesPill(state.freezeCount, state.maxFreezes)
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FreezeIce,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Surface(
                        color = palette.cardBackground,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            StreakWeekStrip(streakState = state)
                            HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.25f))
                            StreakSummaryMetricsRow(state = state, strings = strings)
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (savedByFreeze) Color(0xFF0096C7) else FlameOuter
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("streak_celebration_dismiss_button")
                    ) {
                        Text(
                            text = strings.appStreakCelebrationBtn,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive milestone & Streak Freeze breakdown dialog opened when tapping the Dashboard card.
 */
@Composable
fun StreakDetailsDialog(
    streakState: AppStreakState,
    reducedMotion: Boolean,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = palette.surface),
            shape = RoundedCornerShape(AppRadii.xl),
            border = BorderStroke(1.dp, palette.cardStrokeBrush),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("streak_details_dialog")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                StreakMascotCanvas(
                    stage = streakState.stage,
                    reducedMotion = reducedMotion,
                    size = 92.dp
                )

                Text(
                    text = strings.appStreakDetailsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )

                Surface(
                    color = FlameOuter.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(AppRadii.sm)
                ) {
                    Text(
                        text = "${stageLabel(streakState.stage, strings)} • ${strings.appStreakDayCount(streakState.currentStreak.coerceAtLeast(1))}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = FlameOuter,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Surface(
                    color = palette.cardBackground,
                    shape = RoundedCornerShape(AppRadii.md),
                    border = BorderStroke(1.dp, palette.cardStrokeBrush),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        StreakWeekStrip(streakState = streakState)
                        HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.25f))
                        StreakSummaryMetricsRow(state = streakState, strings = strings)
                    }
                }

                Surface(
                    color = FreezeIce.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(AppRadii.md),
                    border = BorderStroke(1.dp, FreezeIce.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AcUnit,
                                    contentDescription = null,
                                    tint = FreezeIce,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.appStreakFreezeRuleTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                            }
                            Text(
                                text = "${streakState.freezeCount}/${streakState.maxFreezes}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = FreezeIce
                            )
                        }
                        Text(
                            text = strings.appStreakFreezeRuleDesc,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = palette.textSecondary,
                            lineHeight = 16.sp
                        )
                        if (streakState.freezeCount < streakState.maxFreezes) {
                            Text(
                                text = strings.appStreakNextFreezeHint(streakState.daysUntilNextFreeze()),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary
                            )
                        }
                    }
                }

                GradientPrimaryButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("streak_details_close_button")
                ) {
                    Text(
                        text = strings.close,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StreakSummaryMetricsRow(
    state: AppStreakState,
    strings: AppStrings
) {
    val palette = LocalTimeThemePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        StreakStatCell(
            value = "${state.currentStreak}d",
            label = strings.appStreakStatCurrent,
            accent = FlameOuter,
            labelColor = palette.textSecondary
        )
        StreakStatCell(
            value = "${state.bestStreak}d",
            label = strings.appStreakStatBest,
            accent = palette.primary,
            labelColor = palette.textSecondary
        )
        StreakStatCell(
            value = "${state.totalVisitDays}",
            label = strings.appStreakStatTotal,
            accent = MintSuccess,
            labelColor = palette.textSecondary
        )
    }
}

@Composable
private fun StreakStatCell(
    value: String,
    label: String,
    accent: Color,
    labelColor: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = labelColor
        )
    }
}

private fun stageLabel(stage: StreakMilestoneStage, strings: AppStrings): String {
    return when (stage) {
        StreakMilestoneStage.SPARK -> strings.appStreakStageSpark
        StreakMilestoneStage.FLAME -> strings.appStreakStageFlame
        StreakMilestoneStage.SCHOLAR -> strings.appStreakStageScholar
        StreakMilestoneStage.CHAMPION -> strings.appStreakStageChampion
    }
}
