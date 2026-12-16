package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.ThemeStyle

/**
 * Theme-aware completion visual shown when all lectures for today have finished.
 * Renders a softly illuminating icon for the Gents theme, and the animated study
 * companion mascot for the Ladies and Dynamic (Classic) themes.
 */
@Composable
fun EndOfDayCompanion(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val isGents = LocalTimeThemePalette.current.style == ThemeStyle.GENTS
    if (isGents) {
        IlluminatingEndOfDayIcon(
            reducedMotion = reducedMotion,
            modifier = modifier,
            size = size
        )
    } else {
        ClassicEndOfDayMascot(
            reducedMotion = reducedMotion,
            modifier = modifier,
            size = size
        )
    }
}

@Composable
private fun IlluminatingEndOfDayIcon(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val perf = LocalDevicePerformance.current
    val accent = AppStatusColors.Success
    val animatePulse = !reducedMotion && perf.allowDecorativeInfiniteAnim

    val pulseAlpha: Float = if (animatePulse) {
        val infinite = rememberInfiniteTransition(label = "eod_glow_pulse")
        val anim by infinite.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "eod_glow_alpha"
        )
        anim
    } else {
        0.9f
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRadius = (minDim * 0.48f).coerceAtLeast(1f)

            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to accent.copy(alpha = 0.34f * pulseAlpha),
                        0.55f to accent.copy(alpha = 0.14f * pulseAlpha),
                        1f to Color.Transparent
                    ),
                    center = center,
                    radius = outerRadius
                ),
                radius = outerRadius,
                center = center
            )

            drawCircle(
                color = accent.copy(alpha = 0.14f + 0.04f * pulseAlpha),
                radius = minDim * 0.28f,
                center = center
            )
        }
        Icon(
            imageVector = Icons.Rounded.TaskAlt,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(size * 0.38f)
        )
    }
}

@Composable
private fun ClassicEndOfDayMascot(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current
    val animateLoop = !reducedMotion && perf.allowDecorativeInfiniteAnim

    val bobbing: Float
    val sparklePulse: Float
    val waveAngle: Float
    if (animateLoop) {
        val infinite = rememberInfiniteTransition(label = "eod_mascot_loop")
        val bobAnim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bobbing"
        )
        val sparkleAnim by infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sparkle_pulse"
        )
        val waveAnim by infinite.animateFloat(
            initialValue = -10f,
            targetValue = 14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wave"
        )
        bobbing = bobAnim
        sparklePulse = sparkleAnim
        waveAngle = waveAnim
    } else {
        bobbing = 0.5f
        sparklePulse = 0.85f
        waveAngle = 4f
    }

    val primaryColor = palette.primary
    val accentGold = Color(0xFFFFD166)
    val mintColor = Color(0xFF00B894)
    val cheekPink = Color(0xFFFF8FA3)
    val inkDark = Color(0xFF2D3436)

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val bobOffset = (bobbing - 0.5f) * h * 0.06f

        // Soft ambient radial aura
        val auraRadius = (w * 0.48f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to primaryColor.copy(alpha = 0.28f * sparklePulse),
                    0.58f to mintColor.copy(alpha = 0.12f * sparklePulse),
                    1f to Color.Transparent
                ),
                center = Offset(cx, cy + bobOffset * 0.4f),
                radius = auraRadius
            ),
            radius = auraRadius,
            center = Offset(cx, cy + bobOffset * 0.4f)
        )

        // Four decorative 4-point sparkles
        drawEndOfDaySparkle(
            center = Offset(0.16f * w, 0.24f * h),
            radius = 0.052f * w * (0.85f + 0.15f * sparklePulse),
            color = accentGold.copy(alpha = 0.9f * sparklePulse)
        )
        drawEndOfDaySparkle(
            center = Offset(0.85f * w, 0.22f * h),
            radius = 0.044f * w * (0.8f + 0.2f * sparklePulse),
            color = mintColor.copy(alpha = 0.85f * sparklePulse)
        )
        drawEndOfDaySparkle(
            center = Offset(0.82f * w, 0.78f * h),
            radius = 0.036f * w * (0.82f + 0.18f * sparklePulse),
            color = accentGold.copy(alpha = 0.78f * sparklePulse)
        )
        drawEndOfDaySparkle(
            center = Offset(0.15f * w, 0.74f * h),
            radius = 0.038f * w * (0.8f + 0.2f * sparklePulse),
            color = primaryColor.copy(alpha = 0.65f * sparklePulse)
        )

        val bodyW = 0.48f * w
        val bodyH = 0.44f * h
        val bodyLeft = cx - bodyW / 2f
        val bodyTop = 0.38f * h + bobOffset
        val armStroke = 0.052f * w

        // Resting left arm
        val leftShoulder = Offset(bodyLeft + 0.02f * w, bodyTop + bodyH * 0.48f)
        val leftArmPath = Path().apply {
            moveTo(leftShoulder.x, leftShoulder.y)
            quadraticTo(
                leftShoulder.x - 0.09f * w,
                leftShoulder.y + 0.04f * h,
                leftShoulder.x - 0.08f * w,
                leftShoulder.y + 0.13f * h
            )
        }
        drawPath(
            path = leftArmPath,
            color = primaryColor.copy(alpha = 0.9f),
            style = Stroke(width = armStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Waving right arm with tiny gold dot
        val rightShoulder = Offset(bodyLeft + bodyW - 0.02f * w, bodyTop + bodyH * 0.46f)
        rotate(degrees = waveAngle, pivot = rightShoulder) {
            val rightHand = Offset(rightShoulder.x + 0.11f * w, rightShoulder.y - 0.13f * h)
            val rightArmPath = Path().apply {
                moveTo(rightShoulder.x, rightShoulder.y)
                quadraticTo(
                    rightShoulder.x + 0.09f * w,
                    rightShoulder.y - 0.02f * h,
                    rightHand.x,
                    rightHand.y
                )
            }
            drawPath(
                path = rightArmPath,
                color = primaryColor,
                style = Stroke(width = armStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(
                color = accentGold,
                radius = 0.024f * w,
                center = Offset(rightHand.x + 0.01f * w, rightHand.y - 0.028f * h)
            )
        }

        // Rounded study buddy body
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(primaryColor, primaryColor.copy(alpha = 0.82f)),
                startY = bodyTop,
                endY = bodyTop + bodyH
            ),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(0.16f * w, 0.16f * w)
        )

        // White inner face badge
        val faceW = 0.37f * w
        val faceH = 0.27f * h
        val faceLeft = cx - faceW / 2f
        val faceTop = bodyTop + (bodyH - faceH) * 0.44f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.94f),
            topLeft = Offset(faceLeft, faceTop),
            size = Size(faceW, faceH),
            cornerRadius = CornerRadius(0.10f * w, 0.10f * w)
        )

        // Rosy cheeks
        val cheekY = faceTop + faceH * 0.62f
        drawCircle(
            color = cheekPink.copy(alpha = 0.55f),
            radius = 0.034f * w,
            center = Offset(cx - 0.11f * w, cheekY)
        )
        drawCircle(
            color = cheekPink.copy(alpha = 0.55f),
            radius = 0.034f * w,
            center = Offset(cx + 0.11f * w, cheekY)
        )

        // Happy curved ^ ^ eyes and tiny smile
        val faceStroke = Stroke(width = 0.026f * w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val eyeY = faceTop + faceH * 0.44f
        val eyeHalfW = 0.036f * w
        val eyeArch = 0.032f * h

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
            val sy = faceTop + faceH * 0.64f
            moveTo(cx - 0.038f * w, sy)
            quadraticTo(cx, sy + 0.042f * h, cx + 0.038f * w, sy)
        }
        drawPath(leftEye, color = inkDark, style = faceStroke)
        drawPath(rightEye, color = inkDark, style = faceStroke)
        drawPath(smile, color = inkDark, style = faceStroke)

        // Graduation cap perched above body
        val capBandW = 0.30f * w
        val capBandH = 0.08f * h
        val capBandTop = bodyTop - 0.045f * h
        drawRoundRect(
            color = inkDark,
            topLeft = Offset(cx - capBandW / 2f, capBandTop),
            size = Size(capBandW, capBandH),
            cornerRadius = CornerRadius(0.03f * w, 0.03f * w)
        )

        val capCenterY = bodyTop - 0.085f * h
        val capDiamond = Path().apply {
            moveTo(cx, capCenterY - 0.085f * h)
            lineTo(cx + 0.25f * w, capCenterY)
            lineTo(cx, capCenterY + 0.075f * h)
            lineTo(cx - 0.25f * w, capCenterY)
            close()
        }
        drawPath(capDiamond, color = inkDark)

        // Swaying gold tassel
        val tasselPivot = Offset(cx + 0.20f * w, capCenterY + 0.015f * h)
        drawLine(
            color = accentGold,
            start = Offset(cx, capCenterY - 0.01f * h),
            end = tasselPivot,
            strokeWidth = 0.018f * w,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = accentGold,
            radius = 0.02f * w,
            center = Offset(cx, capCenterY - 0.01f * h)
        )
        rotate(degrees = waveAngle * 0.6f, pivot = tasselPivot) {
            val tasselEnd = Offset(tasselPivot.x + 0.02f * w, tasselPivot.y + 0.11f * h)
            drawLine(
                color = accentGold,
                start = tasselPivot,
                end = tasselEnd,
                strokeWidth = 0.02f * w,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = accentGold,
                radius = 0.024f * w,
                center = tasselEnd
            )
        }
    }
}

private fun DrawScope.drawEndOfDaySparkle(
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
