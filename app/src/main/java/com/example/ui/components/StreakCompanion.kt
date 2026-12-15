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
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val FlameOuter = AppStatusColors.Flame
private val FlameMid = Color(0xFFFF9F1C)
private val FlameCore = AppStatusColors.Gold
private val FreezeIce = Color(0xFF4CC9F0)
private val MintSuccess = AppStatusColors.Success
private val CheekRose = Color(0xFFFF8FA3)

/**
 * Cute animated Compose Canvas streak buddy whose appearance evolves with streak milestones:
 * Day 1 (SPARK) -> Days 2..6 (FLAME) -> Days 7..13 (SCHOLAR) -> Days 14+ (CHAMPION).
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
    val perf = LocalDevicePerformance.current
    val allowInfinite = !reducedMotion && perf.allowDecorativeInfiniteAnim
    val bobPhase: Float
    val flickerScale: Float
    val sparklePulse: Float
    val swayDegrees: Float

    if (allowInfinite) {
        val infinite = rememberInfiniteTransition(label = "streak_mascot")
        val animBob by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bob"
        )
        val animFlicker by infinite.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "flicker"
        )
        val animSparkle by infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sparkle"
        )
        val animSway by infinite.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sway"
        )
        bobPhase = animBob
        flickerScale = animFlicker
        sparklePulse = animSparkle
        swayDegrees = animSway
    } else {
        bobPhase = 0.5f
        flickerScale = 1f
        sparklePulse = 0.85f
        swayDegrees = 0f
    }

    val animateBurst = celebrateBurst && !reducedMotion
    val burstProgress = remember { Animatable(if (animateBurst) 0f else 1f) }
    val popScale = remember { Animatable(if (animateBurst) 0.68f else 1f) }

    LaunchedEffect(celebrateBurst, reducedMotion) {
        if (animateBurst) {
            popScale.snapTo(0.68f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            burstProgress.snapTo(0f)
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = if (perf.isLowEndDevice) 650 else 1100, easing = FastOutSlowInEasing)
            )
        } else {
            popScale.snapTo(1f)
            burstProgress.snapTo(1f)
        }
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

    Canvas(
        modifier = modifier
            .size(size)
            .scale(popScale.value)
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val bobY = (bobPhase - 0.5f) * (h * 0.06f)
        val cy = h * 0.56f + bobY

        // Glowing warm halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    (if (isFrozenShielded) FreezeIce else FlameCore).copy(alpha = 0.34f * sparklePulse),
                    outerColor.copy(alpha = 0.14f * sparklePulse),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = w * 0.48f
            ),
            radius = w * 0.48f,
            center = Offset(cx, cy)
        )

        // Optional confetti ring on first-visit celebration
        if (celebrateBurst && burstProgress.value < 0.99f) {
            val t = burstProgress.value
            val confettiColors = listOf(FlameCore, FlameOuter, MintSuccess, FreezeIce, Color(0xFFA29BFE))
            for (i in 0 until 10) {
                val angle = (i * 36f) * (PI.toFloat() / 180f)
                val dist = w * (0.24f + 0.24f * t)
                val px = cx + cos(angle) * dist
                val py = cy + sin(angle) * dist
                val alpha = (1f - t).coerceIn(0f, 1f)
                drawCircle(
                    color = confettiColors[i % confettiColors.size].copy(alpha = alpha),
                    radius = w * (0.032f * (1f - t * 0.4f)),
                    center = Offset(px, py)
                )
            }
        }

        // Orbiting milestone sparkles
        val sparkleNodes = listOf(
            Triple(Offset(w * 0.18f, h * 0.26f - bobY * 0.4f), w * 0.048f, FlameCore),
            Triple(Offset(w * 0.84f, h * 0.24f + bobY * 0.4f), w * 0.056f, if (isFrozenShielded) FreezeIce else MintSuccess),
            Triple(Offset(w * 0.82f, h * 0.78f - bobY * 0.3f), w * 0.04f, FlameMid)
        )
        sparkleNodes.forEachIndexed { idx, (pos, baseR, color) ->
            val factor = if (idx % 2 == 0) sparklePulse else (1.35f - sparklePulse * 0.5f)
            val rad = baseR * factor
            val star = Path().apply {
                moveTo(pos.x, pos.y - rad)
                quadraticTo(pos.x, pos.y, pos.x + rad, pos.y)
                quadraticTo(pos.x, pos.y, pos.x, pos.y + rad)
                quadraticTo(pos.x, pos.y, pos.x - rad, pos.y)
                quadraticTo(pos.x, pos.y, pos.x, pos.y - rad)
                close()
            }
            drawPath(star, color = color.copy(alpha = 0.92f))
        }

        // Flame teardrop silhouette with gentle sway
        rotate(degrees = swayDegrees, pivot = Offset(cx, cy + h * 0.18f)) {
            val baseBottom = cy + h * 0.26f
            val bodyW = w * 0.31f * flickerScale
            val tipY = cy - h * (if (stage == StreakMilestoneStage.SPARK) 0.26f else 0.36f) * flickerScale

            val outerFlame = Path().apply {
                moveTo(cx, tipY)
                cubicTo(
                    cx + bodyW * 0.52f, cy - h * 0.14f,
                    cx + bodyW * 1.15f, cy + h * 0.04f,
                    cx + bodyW * 0.85f, cy + h * 0.18f
                )
                quadraticTo(cx + bodyW * 0.5f, baseBottom + h * 0.04f, cx, baseBottom)
                quadraticTo(cx - bodyW * 0.5f, baseBottom + h * 0.04f, cx - bodyW * 0.85f, cy + h * 0.18f)
                cubicTo(
                    cx - bodyW * 1.15f, cy + h * 0.04f,
                    cx - bodyW * 0.52f, cy - h * 0.14f,
                    cx, tipY
                )
                close()
            }
            drawPath(
                path = outerFlame,
                brush = Brush.verticalGradient(colors = listOf(innerColor, outerColor))
            )

            // Cozy inner flame glow
            val innerFlame = Path().apply {
                val iTip = cy - h * 0.16f
                val iW = bodyW * 0.66f
                moveTo(cx, iTip)
                cubicTo(
                    cx + iW * 0.55f, cy - h * 0.02f,
                    cx + iW * 0.9f, cy + h * 0.08f,
                    cx + iW * 0.6f, cy + h * 0.18f
                )
                quadraticTo(cx, baseBottom - h * 0.02f, cx - iW * 0.6f, cy + h * 0.18f)
                cubicTo(
                    cx - iW * 0.9f, cy + h * 0.08f,
                    cx - iW * 0.55f, cy - h * 0.02f,
                    cx, iTip
                )
                close()
            }
            drawPath(
                path = innerFlame,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.88f), FlameCore.copy(alpha = 0.92f))
                )
            )
        }

        // Cute waving little arms
        val armStroke = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
        drawLine(
            color = outerColor,
            start = Offset(cx - w * 0.22f, cy + h * 0.06f),
            end = Offset(cx - w * 0.31f, cy - h * 0.01f - bobY * 0.5f),
            strokeWidth = armStroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = outerColor,
            start = Offset(cx + w * 0.22f, cy + h * 0.06f),
            end = Offset(cx + w * 0.31f, cy - h * 0.03f + bobY * 0.5f),
            strokeWidth = armStroke.width,
            cap = StrokeCap.Round
        )

        // Rosy cheeks
        drawCircle(
            color = CheekRose.copy(alpha = 0.65f),
            radius = w * 0.036f,
            center = Offset(cx - w * 0.11f, cy + h * 0.085f)
        )
        drawCircle(
            color = CheekRose.copy(alpha = 0.65f),
            radius = w * 0.036f,
            center = Offset(cx + w * 0.11f, cy + h * 0.085f)
        )

        // Happy curved (^ ^) eyes + tiny smile
        val faceInk = Color(0xFF2D3436)
        val eyeStroke = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
        val eyeY = cy + h * 0.04f
        val eyeSpan = w * 0.038f
        drawPath(
            Path().apply {
                moveTo(cx - w * 0.088f - eyeSpan, eyeY)
                quadraticTo(cx - w * 0.088f, eyeY - eyeSpan * 1.15f, cx - w * 0.088f + eyeSpan, eyeY)
            },
            color = faceInk,
            style = eyeStroke
        )
        drawPath(
            Path().apply {
                moveTo(cx + w * 0.088f - eyeSpan, eyeY)
                quadraticTo(cx + w * 0.088f, eyeY - eyeSpan * 1.15f, cx + w * 0.088f + eyeSpan, eyeY)
            },
            color = faceInk,
            style = eyeStroke
        )
        drawPath(
            Path().apply {
                moveTo(cx - w * 0.045f, cy + h * 0.095f)
                quadraticTo(cx, cy + h * 0.145f, cx + w * 0.045f, cy + h * 0.095f)
            },
            color = faceInk,
            style = eyeStroke
        )

        // Milestone crown / grad cap for 7+ and 14+ days
        when (stage) {
            StreakMilestoneStage.SCHOLAR -> {
                val capY = cy - h * 0.30f
                val cap = Path().apply {
                    moveTo(cx, capY - h * 0.06f)
                    lineTo(cx + w * 0.15f, capY)
                    lineTo(cx, capY + h * 0.05f)
                    lineTo(cx - w * 0.15f, capY)
                    close()
                }
                drawPath(cap, color = faceInk)
                drawLine(
                    color = FlameCore,
                    start = Offset(cx + w * 0.12f, capY + h * 0.01f),
                    end = Offset(cx + w * 0.15f, capY + h * 0.09f),
                    strokeWidth = w * 0.022f,
                    cap = StrokeCap.Round
                )
            }
            StreakMilestoneStage.CHAMPION -> {
                val crownY = cy - h * 0.28f
                val crown = Path().apply {
                    moveTo(cx - w * 0.12f, crownY + h * 0.05f)
                    lineTo(cx - w * 0.14f, crownY - h * 0.05f)
                    lineTo(cx - w * 0.05f, crownY)
                    lineTo(cx, crownY - h * 0.08f)
                    lineTo(cx + w * 0.05f, crownY)
                    lineTo(cx + w * 0.14f, crownY - h * 0.05f)
                    lineTo(cx + w * 0.12f, crownY + h * 0.05f)
                    close()
                }
                drawPath(crown, color = FlameCore)
                drawCircle(color = FlameOuter, radius = w * 0.022f, center = Offset(cx, crownY - h * 0.08f))
            }
            else -> Unit
        }
    }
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

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * Non-blocking animated Dashboard streak banner card featuring the cute mascot,
 * streak count, 2-day freeze badge, and Mon-Sun 7-day strip.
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

    val containerColor = if (savedByFreeze) {
        FreezeIce.copy(alpha = 0.14f)
    } else {
        palette.cardBackground
    }
    val borderBrush = if (savedByFreeze) {
        Brush.linearGradient(listOf(FreezeIce.copy(alpha = 0.7f), palette.primary.copy(alpha = 0.35f)))
    } else {
        Brush.linearGradient(listOf(FlameOuter.copy(alpha = 0.45f), FlameCore.copy(alpha = 0.25f)))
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
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(
                            (if (savedByFreeze) FreezeIce else FlameOuter).copy(alpha = 0.12f)
                        ),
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

    val containerColor = if (savedByFreeze) {
        FreezeIce.copy(alpha = 0.14f)
    } else {
        palette.cardBackground
    }
    val borderBrush = if (savedByFreeze) {
        Brush.linearGradient(listOf(FreezeIce.copy(alpha = 0.7f), palette.primary.copy(alpha = 0.35f)))
    } else {
        Brush.linearGradient(listOf(FlameOuter.copy(alpha = 0.45f), FlameCore.copy(alpha = 0.25f)))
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

    Dialog(onDismissRequest = onDismiss) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(180)) + scaleIn(
                initialScale = if (reducedMotion) 1f else 0.88f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.surface),
                shape = RoundedCornerShape(AppRadii.xl),
                border = BorderStroke(
                    1.5.dp,
                    Brush.linearGradient(
                        listOf(
                            if (savedByFreeze) FreezeIce else FlameOuter,
                            FlameCore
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
