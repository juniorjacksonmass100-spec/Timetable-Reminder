package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.GpaAssessmentItem
import com.example.domain.TcuGpaCalculator
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.rememberAppHaptics
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/**
 * Editable UI row wrapper with a stable UUID so deleting/reordering rows
 * never mixes up active text field buffers.
 */
class EditableSourceRow(
    val key: String = UUID.randomUUID().toString(),
    val label: String,
    val weightText: String,
    val scoreText: String
) {
    fun toAssessmentItem(): GpaAssessmentItem {
        val weight = weightText.trim().toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
        val score = scoreText.trim().toDoubleOrNull()?.coerceIn(0.0, 100.0)
        return GpaAssessmentItem(
            label = label.trim(),
            weightPercent = weight,
            scoreObtained = score
        )
    }

    companion object {
        private fun fmt(value: Double): String =
            String.format(Locale.US, "%.1f", value).removeSuffix(".0")

        fun fromAssessment(item: GpaAssessmentItem): EditableSourceRow = EditableSourceRow(
            label = item.label,
            weightText = if (item.weightPercent > 0.0) fmt(item.weightPercent) else "",
            scoreText = item.scoreObtained?.let { fmt(it) }.orEmpty()
        )
    }
}

private val QuickAddSourcePresetsEn = listOf(
    "Test 1" to "10",
    "Midterm" to "20",
    "Group Work" to "10",
    "Lab" to "10",
    "Quiz" to "5",
    "Presentation" to "5"
)

private val QuickAddSourcePresetsSw = listOf(
    "Testi 1" to "10",
    "Jaribio Kuu" to "20",
    "Kazi ya Kikundi" to "10",
    "Maabara" to "10",
    "Quiz" to "5",
    "Uwasilishaji" to "5"
)

private fun fmtNum(v: Double): String =
    String.format(Locale.US, "%.1f", v).removeSuffix(".0")

/**
 * Reusable editor for coursework mark sources (in percentage).
 * Starter items (Individual Assignments & Tutorials at 10% each) are never locked:
 * students can edit names/weights/scores, delete any source, and add custom sources.
 */
@Composable
fun CourseworkSourcesEditor(
    rows: List<EditableSourceRow>,
    cwWeightTarget: Double,
    isSw: Boolean,
    tagPrefix: String,
    onRowsChange: (List<EditableSourceRow>) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val haptics = rememberAppHaptics()

    val allocated = rows.sumOf { it.weightText.trim().toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0 }
    val diff = cwWeightTarget - allocated
    val isBalanced = rows.isNotEmpty() && abs(diff) < 0.05
    val isOver = allocated > cwWeightTarget + 0.05
    val showWarning = rows.isNotEmpty() && abs(diff) >= 0.05

    val badgeColor = when {
        isBalanced -> AppStatusColors.Success
        isOver -> AppStatusColors.Danger
        rows.isEmpty() -> palette.textSecondary
        else -> AppStatusColors.Warning
    }

    val quickPresets = if (isSw) QuickAddSourcePresetsSw else QuickAddSourcePresetsEn

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (isSw) "Vyanzo vya Alama za CW (%)" else "Coursework Mark Sources (%)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = badgeColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(AppRadii.full)
            ) {
                Text(
                    text = "${fmtNum(allocated)} / ${fmtNum(cwWeightTarget)}%",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        if (showWarning) {
            Surface(
                color = (if (isOver) AppStatusColors.Danger else AppStatusColors.Warning).copy(alpha = 0.12f),
                shape = RoundedCornerShape(AppRadii.sm),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_weight_warning")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = if (isOver) AppStatusColors.Danger else AppStatusColors.Warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isOver) {
                            if (isSw) "Jumla imezidi CW kwa ${fmtNum(allocated - cwWeightTarget)}% (${fmtNum(allocated)}% > ${fmtNum(cwWeightTarget)}%)."
                            else "Total exceeds CW% by ${fmtNum(allocated - cwWeightTarget)}% (${fmtNum(allocated)}% > ${fmtNum(cwWeightTarget)}%)."
                        } else {
                            if (isSw) "Umegawa ${fmtNum(allocated)}% ya ${fmtNum(cwWeightTarget)}% CW (${fmtNum(diff)}% imebaki)."
                            else "Allocated ${fmtNum(allocated)}% of ${fmtNum(cwWeightTarget)}% CW (${fmtNum(diff)}% left)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textPrimary
                    )
                }
            }
        }

        if (rows.isEmpty()) {
            Surface(
                color = palette.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(AppRadii.md),
                border = BorderStroke(0.5.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isSw) "Hakuna vyanzo. Bonyeza + kuongeza chanzo chochote cha alama."
                    else "No coursework sources yet. Tap a chip or + Add Source below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEachIndexed { idx, row ->
                    key(row.key) {
                        Surface(
                            color = palette.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(AppRadii.md),
                            border = BorderStroke(0.6.dp, palette.cardBorder.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${tagPrefix}_source_row_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = row.label,
                                        onValueChange = { nextLabel ->
                                            onRowsChange(
                                                rows.map {
                                                    if (it.key == row.key) {
                                                        EditableSourceRow(it.key, nextLabel, it.weightText, it.scoreText)
                                                    } else it
                                                }
                                            )
                                        },
                                        label = { Text(if (isSw) "Jina" else "Source") },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium,
                                        colors = premiumOutlinedFieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("${tagPrefix}_source_label_$idx")
                                    )
                                    IconButton(
                                        onClick = {
                                            haptics.tick()
                                            onRowsChange(rows.filterNot { it.key == row.key })
                                        },
                                        modifier = Modifier.testTag("${tagPrefix}_delete_source_$idx")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = if (isSw) "Futa chanzo" else "Delete source",
                                            tint = AppStatusColors.Danger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = row.weightText,
                                        onValueChange = { nextWeight ->
                                            onRowsChange(
                                                rows.map {
                                                    if (it.key == row.key) {
                                                        EditableSourceRow(it.key, it.label, nextWeight, it.scoreText)
                                                    } else it
                                                }
                                            )
                                        },
                                        label = { Text(if (isSw) "Uzito %" else "Weight %") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        colors = premiumOutlinedFieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("${tagPrefix}_source_weight_$idx")
                                    )
                                    OutlinedTextField(
                                        value = row.scoreText,
                                        onValueChange = { nextScore ->
                                            onRowsChange(
                                                rows.map {
                                                    if (it.key == row.key) {
                                                        EditableSourceRow(it.key, it.label, it.weightText, nextScore)
                                                    } else it
                                                }
                                            )
                                        },
                                        label = { Text(if (isSw) "Alama (hiari)" else "Score (opt)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        colors = premiumOutlinedFieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("${tagPrefix}_source_score_$idx")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick-add preset chips + custom add button
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            items(quickPresets, key = { it.first }) { (presetName, presetWeight) ->
                AssistChip(
                    onClick = {
                        haptics.tick()
                        onRowsChange(
                            rows + EditableSourceRow(
                                label = presetName,
                                weightText = presetWeight,
                                scoreText = ""
                            )
                        )
                    },
                    label = { Text("+ $presetName", fontSize = 11.sp) },
                    modifier = Modifier.testTag("${tagPrefix}_quick_add_${presetName.lowercase().replace(" ", "_")}")
                )
            }
        }

        OutlinedButton(
            onClick = {
                haptics.tick()
                onRowsChange(
                    rows + EditableSourceRow(
                        label = "",
                        weightText = "10",
                        scoreText = ""
                    )
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_add_source_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isSw) "Ongeza Chanzo Kingine" else "Add Custom Source")
        }

        val itemsList = rows.map { it.toAssessmentItem() }
        val scoredTotal = TcuGpaCalculator.totalScoredFromSources(itemsList)
        val gradedWeight = TcuGpaCalculator.totalGradedWeightFromSources(itemsList)
        if (scoredTotal != null) {
            Text(
                text = if (isSw) "Alama zilizokokotolewa: ${fmtNum(scoredTotal)} / ${fmtNum(gradedWeight)}% zilizopimwa"
                else "Auto-calculated CW: ${fmtNum(scoredTotal)} earned across ${fmtNum(gradedWeight)}% graded",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary
            )
        }
    }
}
