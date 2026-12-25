package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.*
import com.example.ui.components.SmartPlanGoldTokens
import com.example.ui.components.SmartPlanOrb
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlin.math.roundToInt

fun statusAccentColor(status: SubjectStatus): Color = when (status) {
    SubjectStatus.WEAK -> Color(0xFFE05A47)
    SubjectStatus.NEEDS_ATTENTION -> SmartPlanGoldTokens.MetallicGold
    SubjectStatus.INSUFFICIENT_DATA -> Color(0xFF8C94A0)
    SubjectStatus.ON_TRACK -> Color(0xFF3E9E8C)
    SubjectStatus.STRONG -> AppStatusColors.Success
}

@Composable
fun SmartPlanHeroOrbCard(
    analysis: SubjectAnalysisSummary,
    headline: String,
    subtitle: String,
    peakHourLabel: String,
    isSw: Boolean,
    reducedMotion: Boolean,
    onOpenThresholds: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgBrush = Brush.linearGradient(
        colors = listOf(Color(0xFF14110B), Color(0xFF1E1910), Color(0xFF110E09))
    )

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(1.dp, SmartPlanGoldTokens.MetallicGold.copy(alpha = 0.34f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.lg))
            .background(bgBrush)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isSw) "MPANGO WAKO BINAFSI" else "PERSONALIZED STUDY PLAN",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = SmartPlanGoldTokens.Champagne
                    )
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDF8E8),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD6CBB0)
                    )
                }
                Spacer(Modifier.width(12.dp))
                SmartPlanOrb(
                    size = 86.dp,
                    reducedMotion = reducedMotion,
                    intensity = 1.1f
                )
            }

            if (analysis.profiles.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroMetricChip(
                        value = "${analysis.weakCount}",
                        label = if (isSw) "Dhaifu" else "Weak",
                        accent = statusAccentColor(SubjectStatus.WEAK),
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricChip(
                        value = "${analysis.needsAttentionCount}",
                        label = if (isSw) "Umakini" else "Attention",
                        accent = statusAccentColor(SubjectStatus.NEEDS_ATTENTION),
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricChip(
                        value = "${analysis.strongCount}",
                        label = if (isSw) "Imara" else "Strong",
                        accent = statusAccentColor(SubjectStatus.STRONG),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = SmartPlanGoldTokens.Champagne.copy(alpha = 0.14f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = SmartPlanGoldTokens.Champagne,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = peakHourLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE8DEC4),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onOpenThresholds,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_open_thresholds")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = if (isSw) "Weka viwango" else "Thresholds",
                        tint = SmartPlanGoldTokens.Champagne,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isSw) "Viwango" else "Rules",
                        color = SmartPlanGoldTokens.Champagne,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricChip(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.06f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD6CBB0),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PrioritySubjectCard(
    profile: SubjectPerformanceProfile,
    isSw: Boolean,
    onAdjust: () -> Unit,
    onStartFocus: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val accent = statusAccentColor(profile.status)
    val trendIcon = when (profile.trend) {
        SubjectTrend.IMPROVING -> Icons.AutoMirrored.Rounded.TrendingUp
        SubjectTrend.DECLINING -> Icons.AutoMirrored.Rounded.TrendingDown
        SubjectTrend.STEADY -> Icons.AutoMirrored.Rounded.TrendingFlat
        SubjectTrend.NOT_ENOUGH_DATA -> Icons.Rounded.HourglassEmpty
    }

    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(
            width = if (profile.isConfirmedWeak) 1.2.dp else 1.dp,
            color = if (profile.isConfirmedWeak) accent.copy(alpha = 0.55f) else palette.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_subject_${profile.subjectKey}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (profile.isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (isSw) "Imebandikwa" else "Pinned",
                                tint = SmartPlanGoldTokens.MetallicGold,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = profile.displayTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isSw) profile.status.labelSw else profile.status.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = trendIcon,
                                contentDescription = if (isSw) profile.trend.labelSw else profile.trend.labelEn,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isSw) profile.trend.labelSw else profile.trend.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = profile.weightedAveragePercent?.let { "${it.roundToInt()}%" } ?: "—",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent
                    )
                    Text(
                        text = if (isSw) "${profile.gradedCount} alama" else "${profile.gradedCount} graded",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            if (profile.categoryBreakdown.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    profile.categoryBreakdown.forEach { cat ->
                        val catPct = cat.weightedPercent?.let { "${it.roundToInt()}%" } ?: "—"
                        val catLabel = if (isSw) cat.category.labelSw else cat.category.labelEn
                        Surface(
                            color = palette.background.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.6.dp, palette.cardBorder)
                        ) {
                            Text(
                                text = "$catLabel: $catPct",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = if (isSw) profile.recommendationSw else profile.recommendationEn,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                lineHeight = 18.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSw) {
                        "Lengo: dk ${profile.recommendedMinutes}/siku${if (profile.isManuallyAdjusted) " • Binafsi" else ""}"
                    } else {
                        "Suggested: ${profile.recommendedMinutes} min/day${if (profile.isManuallyAdjusted) " • Manual" else ""}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onAdjust,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_adjust_${profile.subjectKey}")
                    ) {
                        Text(if (isSw) "Rekebisha" else "Adjust", color = palette.textSecondary)
                    }
                    FilledTonalButton(
                        onClick = onStartFocus,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (isSw) "Focus" else "Focus")
                    }
                }
            }
        }
    }
}

@Composable
fun RevisionProgressObjectivesCard(
    focusMinutesToday: Int,
    targetMinutes: Int,
    objectives: List<SmartDailyObjective>,
    isSw: Boolean,
    onToggleObjective: (String) -> Unit,
    onDeleteObjective: (String) -> Unit,
    onAddObjective: (String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    var newObjectiveText by remember { mutableStateOf("") }
    val safeTarget = targetMinutes.coerceAtLeast(30)
    val progress = (focusMinutesToday.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f)
    val doneCount = objectives.count { it.isCompleted }

    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSw) "Maendeleo ya Marudio" else "Revision Progress",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "$focusMinutesToday / $safeTarget min",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SmartPlanGoldTokens.MetallicGold
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                color = SmartPlanGoldTokens.MetallicGold,
                trackColor = palette.cardBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
            )

            if (objectives.isNotEmpty()) {
                Text(
                    text = if (isSw) {
                        "Malengo ya leo ($doneCount/${objectives.size})"
                    } else {
                        "Daily objectives ($doneCount/${objectives.size})"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
                objectives.forEach { obj ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleObjective(obj.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = obj.isCompleted,
                            onCheckedChange = { onToggleObjective(obj.id) },
                            modifier = Modifier.testTag("smart_obj_check_${obj.id}")
                        )
                        Text(
                            text = obj.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (obj.isCompleted) palette.textSecondary else palette.textPrimary,
                            textDecoration = if (obj.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { onDeleteObjective(obj.id) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isSw) "Ondoa" else "Remove",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = newObjectiveText,
                    onValueChange = { newObjectiveText = it },
                    placeholder = {
                        Text(if (isSw) "Ongeza lengo la leo..." else "Add a study objective...")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("smart_add_objective_input")
                )
                FilledIconButton(
                    onClick = {
                        val trimmed = newObjectiveText.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddObjective(trimmed)
                            newObjectiveText = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("smart_add_objective_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (isSw) "Ongeza" else "Add"
                    )
                }
            }
        }
    }
}

@Composable
fun ThresholdSettingsDialog(
    initial: SmartPlanThresholds,
    isSw: Boolean,
    onDismiss: () -> Unit,
    onSave: (SmartPlanThresholds) -> Unit
) {
    var weakPct by remember { mutableFloatStateOf(initial.weakThresholdPercent.toFloat()) }
    var attentionPct by remember { mutableFloatStateOf(initial.attentionCeilingPercent.toFloat()) }
    var minAssessments by remember { mutableIntStateOf(initial.minGradedAssessments) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isSw) "Viwango vya Tathmini" else "Performance Rules",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = if (isSw) {
                        "Somo halitaitwa dhaifu kwa tathmini moja pekee. Alama zinazokosekana hazihesabiwi kama sifuri."
                    } else {
                        "Subjects are never flagged weak from one assessment. Missing marks are never treated as zero."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                Column {
                    Text(
                        text = if (isSw) "Dhaifu chini ya ${weakPct.roundToInt()}%" else "Weak below ${weakPct.roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = weakPct,
                        onValueChange = {
                            weakPct = it
                            if (attentionPct < it + 5f) attentionPct = (it + 10f).coerceAtMost(85f)
                        },
                        valueRange = 20f..65f
                    )
                }
                Column {
                    Text(
                        text = if (isSw) {
                            "Inahitaji umakini: ${weakPct.roundToInt()}–${(attentionPct.roundToInt() - 1).coerceAtLeast(weakPct.roundToInt())}%"
                        } else {
                            "Needs attention: ${weakPct.roundToInt()}–${(attentionPct.roundToInt() - 1).coerceAtLeast(weakPct.roundToInt())}%"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = attentionPct,
                        onValueChange = { attentionPct = it.coerceAtLeast(weakPct + 5f) },
                        valueRange = 30f..85f
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isSw) "Kiwango cha chini cha tathmini" else "Min graded assessments",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { minAssessments = (minAssessments - 1).coerceAtLeast(2) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
                        }
                        Text(
                            text = "$minAssessments",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { minAssessments = (minAssessments + 1).coerceAtMost(5) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        SmartPlanThresholds(
                            weakThresholdPercent = weakPct.roundToInt().toDouble(),
                            attentionCeilingPercent = attentionPct.roundToInt().toDouble(),
                            strongThresholdPercent = 75.0,
                            minGradedAssessments = minAssessments
                        )
                    )
                }
            ) {
                Text(if (isSw) "Hifadhi" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isSw) "Ghairi" else "Cancel")
            }
        }
    )
}

@Composable
fun ManualOverrideDialog(
    profile: SubjectPerformanceProfile,
    current: ManualSubjectOverride?,
    isSw: Boolean,
    onDismiss: () -> Unit,
    onSave: (ManualSubjectOverride?) -> Unit
) {
    var pinned by remember { mutableStateOf(current?.isPinned == true) }
    var minutes by remember { mutableIntStateOf(current?.customMinutes ?: profile.recommendedMinutes) }
    var boost by remember { mutableIntStateOf(current?.priorityBoost ?: 0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = profile.displayTitle,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isSw) "Bandika juu" else "Pin to top",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
                Column {
                    Text(
                        text = if (isSw) "Dakika za marudio kwa siku: $minutes" else "Daily revision minutes: $minutes",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = minutes.toFloat(),
                        onValueChange = { minutes = ((it.roundToInt() + 7) / 15) * 15 },
                        valueRange = 15f..180f
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(
                        -1 to (if (isSw) "Chini" else "Lower"),
                        0 to (if (isSw) "Kawaida" else "Auto"),
                        1 to (if (isSw) "Juu" else "Boost")
                    ).forEach { (value, label) ->
                        FilterChip(
                            selected = boost == value,
                            onClick = { boost = value },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ManualSubjectOverride(
                            subjectKey = profile.subjectKey,
                            customMinutes = minutes.coerceIn(15, 240),
                            isPinned = pinned,
                            priorityBoost = boost
                        )
                    )
                }
            ) {
                Text(if (isSw) "Hifadhi" else "Save")
            }
        },
        dismissButton = {
            Row {
                if (current != null) {
                    TextButton(onClick = { onSave(null) }) {
                        Text(if (isSw) "Rejesha" else "Reset")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(if (isSw) "Ghairi" else "Cancel")
                }
            }
        }
    )
}
