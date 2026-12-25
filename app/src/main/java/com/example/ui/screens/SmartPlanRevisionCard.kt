package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DailyRevisionProgressSnapshot
import com.example.domain.ResolvedDailyObjective
import com.example.domain.SubjectFocusProgress
import com.example.ui.components.SmartPlanGoldTokens
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette

@Composable
fun RevisionProgressObjectivesCard(
    progressSnapshot: DailyRevisionProgressSnapshot,
    isSw: Boolean,
    reducedMotion: Boolean,
    onFocusGeneralStudy: () -> Unit,
    onFocusSubject: (courseCode: String, courseName: String) -> Unit,
    onToggleObjective: (String) -> Unit,
    onDeleteObjective: (String) -> Unit,
    onAddObjective: (String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    var newObjectiveText by remember { mutableStateOf("") }
    val safeTarget = progressSnapshot.totalTargetMinutes.coerceAtLeast(30)
    val overallTarget = progressSnapshot.overallProgressFraction
    val animatedOverall by animateFloatAsState(
        targetValue = overallTarget,
        animationSpec = if (reducedMotion) tween(0) else tween(320, easing = FastOutSlowInEasing),
        label = "overall_revision_progress"
    )
    val overallColor = if (progressSnapshot.isDailyTargetMet) {
        AppStatusColors.Success
    } else {
        SmartPlanGoldTokens.MetallicGold
    }
    val doneCount = progressSnapshot.completedObjectivesCount
    val resolvedObjectives = progressSnapshot.resolvedObjectives

    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_revision_progress_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header with "Synced with Focus" indicator and live total
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isSw) "Maendeleo ya Marudio" else "Revision Progress",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Surface(
                        color = SmartPlanGoldTokens.MetallicGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(0.6.dp, SmartPlanGoldTokens.MetallicGold.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("smart_focus_synced_badge")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = if (isSw) "Imeunganishwa na Focus" else "Synced with Focus",
                                tint = SmartPlanGoldTokens.MetallicGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isSw) "IMEUNGANISHWA NA FOCUS" else "SYNCED WITH FOCUS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SmartPlanGoldTokens.MetallicGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (progressSnapshot.isDailyTargetMet) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = if (isSw) "Lengo limefikiwa" else "Daily target met",
                            tint = AppStatusColors.Success,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "${progressSnapshot.totalFocusedMinutes} / $safeTarget min",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = overallColor,
                        modifier = Modifier.testTag("smart_revision_total_minutes")
                    )
                }
            }

            // Overall progress bar
            LinearProgressIndicator(
                progress = { animatedOverall },
                color = overallColor,
                trackColor = palette.cardBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(CircleShape)
            )

            if (progressSnapshot.totalFocusedMinutes == 0) {
                Text(
                    text = if (isSw) {
                        "Kamilisha kipindi cha Focus ili maendeleo haya yasasishwe kiotomatiki."
                    } else {
                        "Complete a Focus session to update your revision progress automatically."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.7f))

            // Dedicated General Study progress bar
            GeneralStudyProgressRow(
                generalMinutes = progressSnapshot.generalStudyMinutes,
                dailyTargetMinutes = safeTarget,
                isSw = isSw,
                reducedMotion = reducedMotion,
                onFocusGeneralStudy = onFocusGeneralStudy
            )

            // Per-subject Focus progress bars (priority subjects + any extra studied subjects today)
            if (progressSnapshot.subjectProgress.isNotEmpty()) {
                progressSnapshot.subjectProgress.forEach { subj ->
                    SubjectFocusProgressRow(
                        progress = subj,
                        isSw = isSw,
                        reducedMotion = reducedMotion,
                        onFocus = { onFocusSubject(subj.courseCode, subj.courseName) }
                    )
                }
            }

            HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.7f))

            // Daily objectives (subject objectives auto-synced; custom objectives manually checkable)
            if (resolvedObjectives.isNotEmpty()) {
                Text(
                    text = if (isSw) {
                        "Malengo ya leo ($doneCount/${resolvedObjectives.size})"
                    } else {
                        "Daily objectives ($doneCount/${resolvedObjectives.size})"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
                resolvedObjectives.forEach { resolved ->
                    DailyObjectiveRow(
                        resolved = resolved,
                        isSw = isSw,
                        onToggleCustom = { onToggleObjective(resolved.objective.id) },
                        onFocusLinkedSubject = {
                            onFocusSubject(resolved.courseCode, resolved.courseName)
                        },
                        onDelete = { onDeleteObjective(resolved.objective.id) }
                    )
                }
            }

            // Custom objective input
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = newObjectiveText,
                    onValueChange = { newObjectiveText = it },
                    placeholder = {
                        Text(if (isSw) "Ongeza lengo binafsi..." else "Add a custom objective...")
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
private fun GeneralStudyProgressRow(
    generalMinutes: Int,
    dailyTargetMinutes: Int,
    isSw: Boolean,
    reducedMotion: Boolean,
    onFocusGeneralStudy: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val targetFraction = (generalMinutes.toFloat() / dailyTargetMinutes.coerceAtLeast(30).toFloat())
        .coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (reducedMotion) tween(0) else tween(280, easing = FastOutSlowInEasing),
        label = "general_study_progress"
    )
    val accent = if (generalMinutes > 0) SmartPlanGoldTokens.Champagne else palette.textSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_general_study_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SmartPlanGoldTokens.MetallicGold.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoStories,
                contentDescription = if (isSw) "Masomo ya Jumla" else "General Study",
                tint = SmartPlanGoldTokens.MetallicGold,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSw) "Masomo ya Jumla" else "General Study",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "$generalMinutes min",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.testTag("smart_general_study_minutes")
                )
            }
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = SmartPlanGoldTokens.MetallicGold,
                trackColor = palette.cardBorder.copy(alpha = 0.8f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )
        }
        TextButton(
            onClick = onFocusGeneralStudy,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("smart_focus_general_study")
        ) {
            Text(
                text = if (isSw) "Focus" else "Focus",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SubjectFocusProgressRow(
    progress: SubjectFocusProgress,
    isSw: Boolean,
    reducedMotion: Boolean,
    onFocus: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.progressFraction,
        animationSpec = if (reducedMotion) tween(0) else tween(280, easing = FastOutSlowInEasing),
        label = "subject_progress_${progress.subjectKey}"
    )
    val accent: Color = if (progress.isTargetMet) {
        AppStatusColors.Success
    } else {
        statusAccentColor(progress.status)
    }
    val minutesLabel = if (progress.hasExplicitTarget) {
        "${progress.focusedMinutes} / ${progress.targetMinutes} min"
    } else {
        "${progress.focusedMinutes} min"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_subject_progress_${progress.subjectKey}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (progress.isTargetMet) Icons.Rounded.CheckCircle else Icons.Rounded.Timer,
                contentDescription = if (progress.isTargetMet) {
                    if (isSw) "Lengo limefikiwa" else "Target met"
                } else {
                    progress.displayTitle
                },
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = progress.displayTitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = minutesLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (progress.focusedMinutes > 0 || progress.isTargetMet) accent else palette.textSecondary
                )
            }
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = accent,
                trackColor = palette.cardBorder.copy(alpha = 0.8f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )
        }
        TextButton(
            onClick = onFocus,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("smart_focus_subject_${progress.subjectKey}")
        ) {
            Text(
                text = if (isSw) "Focus" else "Focus",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DailyObjectiveRow(
    resolved: ResolvedDailyObjective,
    isSw: Boolean,
    onToggleCustom: () -> Unit,
    onFocusLinkedSubject: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val obj = resolved.objective
    val done = resolved.effectiveCompleted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                if (resolved.isSyncedFromFocus) {
                    onFocusLinkedSubject()
                } else {
                    onToggleCustom()
                }
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (resolved.isSyncedFromFocus) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("smart_obj_sync_${obj.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (done) {
                        if (isSw) "Imekamilika kupitia Focus" else "Completed via Focus"
                    } else {
                        if (isSw) "Inafuatiliwa na Focus" else "Tracked via Focus"
                    },
                    tint = if (done) AppStatusColors.Success else SmartPlanGoldTokens.MetallicGold,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            Checkbox(
                checked = done,
                onCheckedChange = { onToggleCustom() },
                modifier = Modifier.testTag("smart_obj_check_${obj.id}")
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = obj.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (done) palette.textSecondary else palette.textPrimary,
                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (resolved.isSyncedFromFocus) {
                val target = resolved.targetMinutes
                val caption = when {
                    done && isSw -> "Imekamilika kupitia Focus (${resolved.focusedMinutes} min)"
                    done -> "Completed via Focus (${resolved.focusedMinutes} min)"
                    target != null && isSw -> "${resolved.focusedMinutes} / $target min kupitia Focus"
                    target != null -> "${resolved.focusedMinutes} / $target min via Focus"
                    isSw -> "Inafuatiliwa na Focus"
                    else -> "Tracked via Focus"
                }
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (done) AppStatusColors.Success else SmartPlanGoldTokens.MetallicGold
                )
            }
        }

        IconButton(
            onClick = onDelete,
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
