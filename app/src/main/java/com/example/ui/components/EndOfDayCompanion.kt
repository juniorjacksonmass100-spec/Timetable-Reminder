package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cute looping Compose Canvas study buddy shown when all lectures for today have finished.
 * Honors reducedMotion and low-end device tier by freezing phase cleanly when needed.
 */
@Composable
fun EndOfDayCompanion(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current
    val animateLoop = !reducedMotion && perf.allowDecorativeInfiniteAnim

    val floatPhase: Float
    val sparklePulse: Float
    val waveAngle: Float

    if (animateLoop) {
        val transition = rememberInfiniteTransition(label = "end_of_day_companion")
        val animFloat by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bobbing"
        )
        val animPulse by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sparkle_pulse"
        )
        val animWave by transition.animateFloat(
            initialValue = -10f,
            targetValue = 14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wave"
        )
        floatPhase = animFloat
        sparklePulse = animPulse
        waveAngle = animWave
    } else {
        floatPhase = 0.5f
        sparklePulse = 0.85f
        waveAngle = 4f
    }

    val primaryColor = palette.primary
    val accentGold = Color(0xFFFFD166)
    val mintColor = Color(0xFF00B894)
    val cheekPink = Color(0xFFFF8FA3)

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val bobOffset = (floatPhase - 0.5f) * (h * 0.08f)
        val cy = h * 0.54f + bobOffset

        // Soft glowing aura behind the mascot
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.28f * sparklePulse),
                    mintColor.copy(alpha = 0.12f * sparklePulse),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = w * 0.48f
            ),
            radius = w * 0.48f,
            center = Offset(cx, cy)
        )

        // Orbiting celebration stars & sparkles
        val starPositions = listOf(
            Triple(Offset(w * 0.16f, h * 0.24f - bobOffset * 0.5f), w * 0.055f, accentGold),
            Triple(Offset(w * 0.85f, h * 0.22f + bobOffset * 0.4f), w * 0.065f, mintColor),
            Triple(Offset(w * 0.82f, h * 0.78f - bobOffset * 0.3f), w * 0.045f, accentGold),
            Triple(Offset(w * 0.15f, h * 0.74f + bobOffset * 0.3f), w * 0.042f, primaryColor.copy(alpha = 0.85f))
        )
        starPositions.forEachIndexed { idx, (pos, r, starColor) ->
            val scale = if (idx % 2 == 0) sparklePulse else (1.35f - sparklePulse * 0.5f)
            val rad = r * scale
            // 4-point sparkle
            val path = Path().apply {
                moveTo(pos.x, pos.y - rad)
                quadraticTo(pos.x, pos.y, pos.x + rad, pos.y)
                quadraticTo(pos.x, pos.y, pos.x, pos.y + rad)
                quadraticTo(pos.x, pos.y, pos.x - rad, pos.y)
                quadraticTo(pos.x, pos.y, pos.x, pos.y - rad)
                close()
            }
            drawPath(path = path, color = starColor.copy(alpha = 0.9f))
        }

        // Mascot cute waving little arm on the right
        val armPivot = Offset(cx + w * 0.21f, cy + h * 0.03f)
        rotate(degrees = waveAngle, pivot = armPivot) {
            drawLine(
                color = primaryColor,
                start = armPivot,
                end = Offset(armPivot.x + w * 0.11f, armPivot.y - h * 0.12f),
                strokeWidth = w * 0.075f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = accentGold,
                radius = w * 0.042f,
                center = Offset(armPivot.x + w * 0.12f, armPivot.y - h * 0.13f)
            )
        }

        // Mascot left resting arm
        drawLine(
            color = primaryColor,
            start = Offset(cx - w * 0.21f, cy + h * 0.04f),
            end = Offset(cx - w * 0.30f, cy + h * 0.13f),
            strokeWidth = w * 0.075f,
            cap = StrokeCap.Round
        )

        // Cute rounded book/cloud character body
        val bodyWidth = w * 0.48f
        val bodyHeight = h * 0.44f
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(primaryColor, primaryColor.copy(alpha = 0.82f))
            ),
            topLeft = Offset(cx - bodyWidth / 2f, cy - bodyHeight / 2f),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
        )

        // Cozy inner face badge
        val faceWidth = w * 0.37f
        val faceHeight = h * 0.27f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.94f),
            topLeft = Offset(cx - faceWidth / 2f, cy - faceHeight * 0.56f),
            size = Size(faceWidth, faceHeight),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
        )

        // Rosy cheeks
        drawCircle(
            color = cheekPink.copy(alpha = 0.55f),
            radius = w * 0.034f,
            center = Offset(cx - w * 0.11f, cy + h * 0.015f)
        )
        drawCircle(
            color = cheekPink.copy(alpha = 0.55f),
            radius = w * 0.034f,
            center = Offset(cx + w * 0.11f, cy + h * 0.015f)
        )

        // Happy curved (^ ^) eyes
        val eyeY = cy - h * 0.03f
        val eyeRadius = w * 0.04f
        val leftEyePath = Path().apply {
            moveTo(cx - w * 0.095f - eyeRadius, eyeY)
            quadraticTo(cx - w * 0.095f, eyeY - eyeRadius * 1.1f, cx - w * 0.095f + eyeRadius, eyeY)
        }
        val rightEyePath = Path().apply {
            moveTo(cx + w * 0.095f - eyeRadius, eyeY)
            quadraticTo(cx + w * 0.095f, eyeY - eyeRadius * 1.1f, cx + w * 0.095f + eyeRadius, eyeY)
        }
        val eyeStroke = Stroke(width = w * 0.026f, cap = StrokeCap.Round)
        drawPath(leftEyePath, color = Color(0xFF2D3436), style = eyeStroke)
        drawPath(rightEyePath, color = Color(0xFF2D3436), style = eyeStroke)

        // Happy little smile
        val smilePath = Path().apply {
            moveTo(cx - w * 0.045f, cy + h * 0.02f)
            quadraticTo(cx, cy + h * 0.068f, cx + w * 0.045f, cy + h * 0.02f)
        }
        drawPath(smilePath, color = Color(0xFF2D3436), style = eyeStroke)

        // Little celebratory graduation cap perched on top
        val capTopY = cy - bodyHeight / 2f - h * 0.055f
        val capPath = Path().apply {
            moveTo(cx, capTopY - h * 0.07f)
            lineTo(cx + w * 0.18f, capTopY)
            lineTo(cx, capTopY + h * 0.06f)
            lineTo(cx - w * 0.18f, capTopY)
            close()
        }
        drawPath(capPath, color = Color(0xFF2D3436))
        // Tassel
        val tasselAngle = (waveAngle * 0.6f) * (PI.toFloat() / 180f)
        val tasselStart = Offset(cx + w * 0.15f, capTopY + h * 0.01f)
        val tasselEnd = Offset(
            tasselStart.x + sin(tasselAngle) * w * 0.05f,
            tasselStart.y + cos(tasselAngle) * h * 0.09f
        )
        drawLine(
            color = accentGold,
            start = tasselStart,
            end = tasselEnd,
            strokeWidth = w * 0.022f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = accentGold,
            radius = w * 0.024f,
            center = tasselEnd
        )
    }
}
