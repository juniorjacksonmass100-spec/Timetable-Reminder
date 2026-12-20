package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette

data class WeeklyReviewStats(
    val focusMinutes: Int,
    val focusSessions: Int,
    val completedTasks: Int,
    val habitCheckIns: Int,
    val streakDays: Int,
    val isMondayCatchUp: Boolean
)

/**
 * In-app Weekly Progress Check-In dialog displayed on Sunday (or Monday if missed on Sunday)
 * so students start every week with a clear snapshot of their consistency.
 */
@Composable
fun WeeklyProgressCheckInDialog(
    nickname: String,
    stats: WeeklyReviewStats,
    onOpenProgress: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"

    val heading = if (stats.isMondayCatchUp) {
        if (isSw) "Muhtasari wa Wiki (Jumatatu)" else "Weekly Check-In (Catch-Up)"
    } else {
        if (isSw) "Ukaguzi wa Maendeleo ya Wiki" else "Weekly Progress Check-In"
    }
    val subtitle = if (nickname.isNotBlank()) {
        if (isSw) "Habari $nickname! Hivi ndivyo wiki yako ilivyokwenda:" else "Hey $nickname, here's how your past 7 days looked:"
    } else {
        if (isSw) "Hivi ndivyo wiki yako iliyopita ilivyokwenda:" else "Here's a warm look at your past 7 days:"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            border = BorderStroke(1.dp, palette.cardBorder),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 440.dp)
                .testTag("weekly_progress_checkin_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(palette.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 19.sp
                )

                // 2x2 metric grid
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WeeklyStatTile(
                            icon = Icons.Rounded.Timer,
                            value = "${stats.focusMinutes}m",
                            label = if (isSw) "Umakini (${stats.focusSessions})" else "Focus (${stats.focusSessions})",
                            accent = palette.primary,
                            modifier = Modifier.weight(1f)
                        )
                        WeeklyStatTile(
                            icon = Icons.Rounded.CheckCircle,
                            value = "${stats.completedTasks}",
                            label = if (isSw) "Kazi zimekamilika" else "Tasks done",
                            accent = AppStatusColors.Success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WeeklyStatTile(
                            icon = Icons.Rounded.TrackChanges,
                            value = "${stats.habitCheckIns}",
                            label = if (isSw) "Tabia zimefanyika" else "Habit check-ins",
                            accent = palette.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        WeeklyStatTile(
                            icon = Icons.Rounded.LocalFireDepartment,
                            value = "${stats.streakDays}d",
                            label = if (isSw) "Mfululizo" else "Current streak",
                            accent = AppStatusColors.Warning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val encouragement = when {
                    stats.focusMinutes >= 120 || stats.completedTasks >= 5 ->
                        if (isSw) "Kazi nzuri sana wiki hii! Endelea na moto huo." else "Strong week! Carry that calm momentum into the week ahead."
                    stats.focusMinutes > 0 || stats.completedTasks > 0 || stats.habitCheckIns > 0 ->
                        if (isSw) "Hatua nzuri! Chagua lengo moja dogo la kuimarisha wiki hii." else "Solid start! Pick one small win to build on this week."
                    else ->
                        if (isSw) "Wiki mpya ni nafasi mpya. Anza na kipindi kimoja kifupi cha umakini." else "Fresh week, clean slate. Start with just one short focus session."
                }
                Text(
                    text = encouragement,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.accentText,
                    textAlign = TextAlign.Center
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenProgress,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(AppRadii.full),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("weekly_checkin_open_progress_button")
                    ) {
                        Text(
                            text = if (isSw) "Tazama Maendeleo Kamili" else "View Full Progress",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("weekly_checkin_dismiss_button")
                    ) {
                        Text(
                            text = if (isSw) "Sawa, Tuanze Wiki" else "Got it, Start Week",
                            color = palette.textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyStatTile(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = accent.copy(alpha = if (palette.isDark) 0.14f else 0.10f),
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}
