package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import java.util.Calendar

/**
 * Interactive Obsidian & Gold Smart Plan card that replaces the old post-class silhouette.
 * Distinguishes clearly between:
 *  - [isFreeDay] == false: All scheduled classes for today have ended
 *  - [isFreeDay] == true: No classes were scheduled for today (empty timetable day)
 *
 * Captures the exact finger press coordinate in root space so the Smart Plan portal
 * expands pixel-accurately from where the user tapped (falling back to the golden petal
 * orb center for accessibility/TalkBack activations).
 */
@Composable
fun DashboardSmartPlanCard(
    displayName: String,
    isFreeDay: Boolean,
    completedTodayCount: Int,
    nextDayLine: String?,
    weakSubjectHint: String?,
    isSw: Boolean,
    reducedMotion: Boolean,
    onOpenSmartPlan: (originCenter: Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    var cardRootOffset by remember { mutableStateOf(Offset.Zero) }
    var orbCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var lastPressInRoot by remember { mutableStateOf<Offset?>(null) }
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }

    val timeGreeting = remember(hour, displayName, isSw) {
        when {
            hour in 5..11 -> if (isSw) "Asubuhi njema, $displayName" else "Good morning, $displayName"
            hour in 12..16 -> if (isSw) "Mchana mwema, $displayName" else "Good afternoon, $displayName"
            hour in 17..20 -> if (isSw) "Jioni njema, $displayName" else "Good evening, $displayName"
            else -> if (isSw) "Usiku mwema, $displayName" else "Quiet night, $displayName"
        }
    }

    val badgeLabel = when {
        isFreeDay && isSw -> "SIKU HURU"
        isFreeDay -> "FREE DAY"
        isSw -> "VIPINDI VIMEISHA"
        else -> "CLASSES ENDED"
    }

    val contextMessage = when {
        !weakSubjectHint.isNullOrBlank() -> weakSubjectHint
        isFreeDay && isSw -> "Hakuna vipindi leo — tumia muda huu kupanga malengo yako ya masomo."
        isFreeDay -> "No classes scheduled today — turn open hours into calm study progress."
        isSw -> "Hongera kwa vipindi $completedTodayCount vya leo. Endelea na malengo yako kwenye Smart Plan."
        else -> "Finished $completedTodayCount class(es) today. Ready for a focused revision step?"
    }

    val ctaLabel = if (isSw) "Fungua Smart Plan" else "Open Smart Plan"

    val cardBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF14110B),
            Color(0xFF1D180F),
            Color(0xFF120F0A)
        )
    )

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(1.dp, SmartPlanGoldTokens.MetallicGold.copy(alpha = 0.32f)),
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                cardRootOffset = coords.positionInRoot()
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val down = event.changes.firstOrNull { it.pressed }
                        if (down != null) {
                            lastPressInRoot = cardRootOffset + down.position
                        }
                    }
                }
            }
            .clip(RoundedCornerShape(AppRadii.lg))
            .background(cardBrush)
            .clickable {
                val origin = lastPressInRoot
                    ?: orbCenterInRoot.takeIf { it.x > 0f && it.y > 0f }
                    ?: cardRootOffset
                lastPressInRoot = null
                onOpenSmartPlan(origin)
            }
            .testTag(if (isFreeDay) "smart_plan_card_free_day" else "smart_plan_card_post_class")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = badgeLabel,
                        accentColor = if (isFreeDay) SmartPlanGoldTokens.MetallicGold else AppStatusColors.Success,
                        filled = true,
                        contentColor = if (isFreeDay) SmartPlanGoldTokens.ObsidianDeep else Color.White
                    )
                    Text(
                        text = timeGreeting,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDF8E8),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = contextMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD6CBB0),
                        lineHeight = 19.sp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Layered rotating golden petal orb inspired by reference screenshot
                SmartPlanOrb(
                    size = 92.dp,
                    reducedMotion = reducedMotion,
                    animateContinuously = true,
                    intensity = 1.08f,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        val p = coords.positionInRoot()
                        orbCenterInRoot = Offset(p.x + coords.size.width / 2f, p.y + coords.size.height / 2f)
                    }
                )
            }

            if (!nextDayLine.isNullOrBlank()) {
                Surface(
                    color = Color.White.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    border = BorderStroke(0.8.dp, SmartPlanGoldTokens.Champagne.copy(alpha = 0.18f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = nextDayLine,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFEDE2C4),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SmartPlanGoldTokens.Champagne
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = ctaLabel,
                    tint = SmartPlanGoldTokens.Champagne,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
