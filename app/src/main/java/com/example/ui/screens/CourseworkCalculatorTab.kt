package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TimetableItem
import com.example.domain.*
import com.example.ui.components.GlowingPillProgressBar
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.ModuleIdentitySelectorSection
import com.example.ui.components.TimetableModuleHelper
import com.example.ui.components.TimetableModulePickerSheet
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.rememberAppHaptics
import java.util.UUID

private val CwQuickCategories = listOf(
    "Individual Assignment" to (100.0 to 10.0),
    "Tutorial" to (100.0 to 10.0),
    "Test" to (100.0 to 10.0),
    "Midterm" to (100.0 to 20.0),
    "Group Work" to (100.0 to 10.0),
    "Lab" to (50.0 to 10.0),
    "Quiz" to (20.0 to 5.0)
)

@Composable
fun CourseworkCalculatorTab(
    records: List<CourseworkRecord>,
    timetables: List<TimetableItem>,
    streamLabel: String = "",
    requestedExpandId: String? = null,
    onConsumeExpandId: () -> Unit = {},
    isSw: Boolean,
    onRecordsChange: (List<CourseworkRecord>) -> Unit,
    onSendToActualGpa: (CourseworkRecord) -> Unit,
    onRequestAddRecord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val haptics = rememberAppHaptics()
    val bottomNavPadding = LocalBottomNavPadding.current
    val cardBorder = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.55f)) else null

    var expandedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(requestedExpandId) {
        if (requestedExpandId != null) {
            expandedId = requestedExpandId
            onConsumeExpandId()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 108.dp + bottomNavPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "cw_intro_banner") {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(AppRadii.xl),
                    border = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.6f)) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(palette.primaryContainer, palette.cardBackground)))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isSw) "Kikokotoo cha Coursework" else "Weighted Coursework Calculator",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.onPrimaryContainer
                        )
                        Text(
                            text = if (isSw) {
                                "Weka alama ulizopata na jumla ya mtihani (mf. 90/100) — app inakokotoa mchango kiotomatiki. Hakuna madaraja hapa; daraja hupatikana baada ya kujumlisha CW + UE kwenye Actual GPA."
                            } else {
                                "Enter obtained & max marks (e.g. 90/100) and assessment weight — contributions calculate automatically. Grades are derived only after CW + UE combine in Actual GPA."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    haptics.light()
                                    val uniqueMods = timetables
                                        .filter { it.courseCode.isNotBlank() || it.courseName.isNotBlank() }
                                        .distinctBy { it.courseCode.trim().uppercase().ifBlank { it.courseName.trim().uppercase() } }
                                    val existing = records.map { it.courseCode.trim().uppercase() }.toSet()
                                    val toAdd = uniqueMods.mapNotNull { mod ->
                                        val code = mod.courseCode.trim().uppercase()
                                        if (code.isNotBlank() && code in existing) return@mapNotNull null
                                        CourseworkRecord(
                                            courseCode = mod.courseCode.ifBlank { mod.courseName.take(10) },
                                            courseName = mod.courseName,
                                            maxCwMarks = 40.0,
                                            maxUeMarks = 60.0,
                                            components = listOf(
                                                AssessmentComponent(label = "Individual Assignment", maxMarks = 100.0, weight = 10.0),
                                                AssessmentComponent(label = "Tutorial", maxMarks = 100.0, weight = 10.0)
                                            )
                                        )
                                    }
                                    if (toAdd.isEmpty()) {
                                        Toast.makeText(
                                            context,
                                            if (isSw) "Hakuna masomo mapya kwenye ratiba." else "No new timetable courses to import.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        haptics.mediumSave()
                                        onRecordsChange(records + toAdd)
                                        if (expandedId == null) expandedId = toAdd.first().id
                                        Toast.makeText(
                                            context,
                                            if (isSw) "Masomo ${toAdd.size} yameingizwa." else "Imported ${toAdd.size} courses.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier.testTag("cw_import_timetable_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSw) "Ingiza Ratiba" else "Import Timetable", maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (records.isEmpty()) {
                item(key = "cw_empty") {
                    Surface(
                        color = palette.cardBackground,
                        shape = RoundedCornerShape(AppRadii.lg),
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AssignmentTurnedIn,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = if (isSw) "Hakuna somo bado" else "No coursework tracked yet",
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (isSw) "Ongeza somo ili kuanza kuhesabu alama za kazi, majaribio, na mtihani wa UE."
                                else "Add a course to calculate weighted assignments, tests, remaining CW, and combined CW + UE marks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Button(
                                onClick = {
                                    haptics.light()
                                    onRequestAddRecord()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                modifier = Modifier.testTag("cw_empty_add_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSw) "Ongeza Somo" else "Add Course", color = palette.onPrimary)
                            }
                        }
                    }
                }
            } else {
                items(records, key = { it.id }) { record ->
                    val eval = remember(record) { CourseworkEngine.evaluate(record) }
                    val isExpanded = expandedId == record.id
                    CourseworkRecordCard(
                        record = record,
                        eval = eval,
                        timetables = timetables,
                        allRecords = records,
                        streamLabel = streamLabel,
                        isExpanded = isExpanded,
                        isSw = isSw,
                        cardBorder = cardBorder,
                        onToggleExpand = {
                            haptics.light()
                            expandedId = if (isExpanded) null else record.id
                        },
                        onDoneCollapse = {
                            if (eval.hasValidationErrors) haptics.warning() else haptics.confirm()
                            expandedId = null
                        },
                        onUpdate = { updated ->
                            onRecordsChange(records.map { if (it.id == record.id) updated else it })
                        },
                        onDelete = {
                            haptics.warning()
                            onRecordsChange(records.filterNot { it.id == record.id })
                            if (expandedId == record.id) expandedId = null
                        },
                        onSendToActualGpa = {
                            if (eval.hasValidationErrors) {
                                haptics.warning()
                                Toast.makeText(
                                    context,
                                    if (isSw) "Sahihisha makosa kabla ya kutuma." else "Fix validation warnings before sending.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                haptics.mediumSave()
                                expandedId = null
                                onSendToActualGpa(record)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseworkRecordCard(
    record: CourseworkRecord,
    eval: CourseworkCalculationResult,
    timetables: List<TimetableItem>,
    allRecords: List<CourseworkRecord>,
    streamLabel: String,
    isExpanded: Boolean,
    isSw: Boolean,
    cardBorder: BorderStroke?,
    onToggleExpand: () -> Unit,
    onDoneCollapse: () -> Unit,
    onUpdate: (CourseworkRecord) -> Unit,
    onDelete: () -> Unit,
    onSendToActualGpa: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val haptics = rememberAppHaptics()
    var showModuleSwitchSheet by remember { mutableStateOf(false) }

    var maxCwText by remember(record.id, record.maxCwMarks) { mutableStateOf(CourseworkEngine.fmtNum(record.maxCwMarks)) }
    var maxUeText by remember(record.id, record.maxUeMarks) { mutableStateOf(CourseworkEngine.fmtNum(record.maxUeMarks)) }
    var uePctText by remember(record.id) { mutableStateOf(record.resolvedUePercent()?.let { CourseworkEngine.fmtNum(it) }.orEmpty()) }

    val statusColor = when {
        eval.hasValidationErrors -> AppStatusColors.Danger
        eval.finalCombinedMarks != null -> AppStatusColors.Success
        eval.isCourseworkComplete -> palette.primary
        else -> AppStatusColors.Warning
    }

    Surface(
        color = palette.cardBackground,
        shape = RoundedCornerShape(AppRadii.lg),
        border = if (eval.hasValidationErrors) BorderStroke(1.dp, AppStatusColors.Danger.copy(alpha = 0.65f)) else cardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cw_record_card_${record.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header row (no grade badge!)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.courseCode.ifBlank { record.courseName.ifBlank { "Course" } },
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (record.courseName.isNotBlank() && record.courseName != record.courseCode) {
                                append(record.courseName)
                                append(" • ")
                            }
                            append("CW ${CourseworkEngine.fmtNum(eval.earnedCwMarks)}/${CourseworkEngine.fmtNum(eval.maxCwMarks)}")
                            if (eval.remainingCwWeight > 0.05) {
                                append(" • ${CourseworkEngine.fmtNum(eval.remainingCwWeight)} left")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Numeric final or CW pill (strictly NO letter grade!)
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Text(
                        text = if (eval.finalCombinedMarks != null) {
                            "${CourseworkEngine.fmtNum(eval.finalCombinedMarks)}/100"
                        } else {
                            "${CourseworkEngine.fmtNum(eval.earnedCwMarks)}/${CourseworkEngine.fmtNum(eval.maxCwMarks)}"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = palette.textSecondary
                    )
                }
            }

            GlowingPillProgressBar(
                progress = if (eval.maxCwMarks > 0.0) (eval.earnedCwMarks / eval.maxCwMarks).toFloat().coerceIn(0f, 1f) else 0f,
                modifier = Modifier.fillMaxWidth()
            )

            // Status / Incomplete / Validation line
            Surface(
                color = statusColor.copy(alpha = 0.11f),
                shape = RoundedCornerShape(AppRadii.sm),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = if (eval.hasValidationErrors) Icons.Default.WarningAmber else Icons.Default.Info,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = eval.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.14f))

                    // Max CW / Max UE split configurator + module change shortcut
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isSw) "Mpangilio wa CW / UE" else "CW / UE Maximum Marks",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textSecondary
                        )
                        if (timetables.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    haptics.light()
                                    showModuleSwitchSheet = true
                                },
                                modifier = Modifier.testTag("cw_change_module_${record.id}")
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isSw) "Badili Somo" else "Change Module", fontSize = 12.sp)
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(40.0 to 60.0, 50.0 to 50.0, 30.0 to 70.0), key = { it.first }) { (cw, ue) ->
                            val selected = kotlin.math.abs(record.maxCwMarks - cw) < 0.01 && kotlin.math.abs(record.maxUeMarks - ue) < 0.01
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    haptics.confirm()
                                    maxCwText = CourseworkEngine.fmtNum(cw)
                                    maxUeText = CourseworkEngine.fmtNum(ue)
                                    onUpdate(record.copy(maxCwMarks = cw, maxUeMarks = ue))
                                },
                                label = { Text("${cw.toInt()} / ${ue.toInt()}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primary,
                                    selectedLabelColor = palette.onPrimary
                                )
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = maxCwText,
                            onValueChange = { raw ->
                                haptics.noteTyping()
                                maxCwText = raw
                                raw.trim().toDoubleOrNull()?.let { v ->
                                    if (v >= 0.0 && v <= 100.0) {
                                        val pairedUe = (100.0 - v).coerceIn(0.0, 100.0)
                                        maxUeText = CourseworkEngine.fmtNum(pairedUe)
                                        onUpdate(record.copy(maxCwMarks = v, maxUeMarks = pairedUe))
                                    }
                                }
                            },
                            label = { Text(if (isSw) "CW max" else "Max CW") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxUeText,
                            onValueChange = { raw ->
                                haptics.noteTyping()
                                maxUeText = raw
                                raw.trim().toDoubleOrNull()?.let { v ->
                                    if (v >= 0.0 && v <= 100.0) {
                                        onUpdate(record.copy(maxUeMarks = v))
                                    }
                                }
                            },
                            label = { Text(if (isSw) "UE max" else "Max UE") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Dynamic Assessment Components
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isSw) "Vyanzo vya Coursework" else "Assessments",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${CourseworkEngine.fmtNum(eval.totalAllocatedWeight)} / ${CourseworkEngine.fmtNum(eval.maxCwMarks)} wt",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (eval.weightMatchesMaxCw) AppStatusColors.Success else AppStatusColors.Warning
                        )
                    }

                    eval.evaluations.forEach { compEval ->
                        key(compEval.component.id) {
                            AssessmentComponentEditorRow(
                                evaluation = compEval,
                                isSw = isSw,
                                onChange = { next ->
                                    onUpdate(
                                        record.copy(
                                            components = record.components.map { if (it.id == next.id) next else it }
                                        )
                                    )
                                },
                                onDelete = {
                                    haptics.warning()
                                    onUpdate(
                                        record.copy(
                                            components = record.components.filterNot { it.id == compEval.component.id }
                                        )
                                    )
                                }
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CwQuickCategories, key = { it.first }) { (label, pair) ->
                            val (defMax, defWt) = pair
                            AssistChip(
                                onClick = {
                                    val exists = record.components.any {
                                        CourseworkEngine.normalizeLabel(it.label) == CourseworkEngine.normalizeLabel(label)
                                    }
                                    val uniqueName = if (!exists) label else {
                                        var idx = 2
                                        while (record.components.any {
                                                CourseworkEngine.normalizeLabel(it.label) == CourseworkEngine.normalizeLabel("$label $idx")
                                            }
                                        ) idx++
                                        "$label $idx"
                                    }
                                    haptics.light()
                                    onUpdate(
                                        record.copy(
                                            components = record.components + AssessmentComponent(
                                                label = uniqueName,
                                                maxMarks = defMax,
                                                weight = defWt
                                            )
                                        )
                                    )
                                },
                                label = { Text("+ $label", fontSize = 11.sp) }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            haptics.light()
                            onUpdate(
                                record.copy(
                                    components = record.components + AssessmentComponent(
                                        label = "",
                                        maxMarks = 100.0,
                                        weight = 10.0
                                    )
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("cw_add_component_${record.id}")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSw) "Ongeza Kipengele" else "Add Assessment")
                    }

                    // Coursework totals breakdown (incomplete-safe!)
                    Surface(
                        color = palette.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(if (isSw) "CW ulizopata" else "Earned CW", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                Text(
                                    "${CourseworkEngine.fmtNum(eval.earnedCwMarks)} / ${CourseworkEngine.fmtNum(eval.maxCwMarks)} (${CourseworkEngine.fmtNum(eval.cwPercentageOfMax)}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(if (isSw) "Uzito uliobaki" else "Remaining CW Weight", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                Text(
                                    CourseworkEngine.fmtNum(eval.remainingCwWeight),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (eval.remainingCwWeight > 0.05) AppStatusColors.Warning else AppStatusColors.Success
                                )
                            }
                            if (eval.gradedWeight > 0.0 && eval.remainingCwWeight > 0.05 && eval.cwPercentageOfGraded != null) {
                                Text(
                                    text = if (isSw) "Kwa vilivyopimwa pekee: ${CourseworkEngine.fmtNum(eval.cwPercentageOfGraded)}% (si jumla kamili ya CW)"
                                    else "Graded items pace so far: ${CourseworkEngine.fmtNum(eval.cwPercentageOfGraded)}% (CW incomplete)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }

                    // Optional UE Score % (0–100) — auto-scaled by Max UE split (no letter grade!)
                    OutlinedTextField(
                        value = uePctText,
                        onValueChange = { raw ->
                            haptics.noteTyping()
                            uePctText = raw
                            val parsed = if (raw.isBlank()) null else raw.trim().toDoubleOrNull()
                            if (raw.isBlank() || parsed != null) {
                                onUpdate(record.copy(ueScorePercent = parsed, ueObtainedMarks = null))
                            }
                        },
                        label = { Text(if (isSw) "Alama za UE % (0–100)" else "UE Score % (0–100)") },
                        placeholder = { Text(if (isSw) "mf. 80" else "e.g. 80") },
                        isError = eval.ueError != null,
                        supportingText = eval.ueError?.let { err -> { Text(err) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("cw_ue_input_${record.id}")
                    )

                    if (eval.ueScorePercent != null && eval.ueObtainedMarks != null && eval.ueError == null) {
                        Surface(
                            color = palette.primary.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(AppRadii.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = if (isSw) "UE iliyokokotolewa" else "Auto-scaled UE mark",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                Text(
                                    text = "${CourseworkEngine.fmtNum(eval.ueScorePercent)}% × ${CourseworkEngine.fmtNum(eval.maxUeMarks)} = ${CourseworkEngine.fmtNum(eval.ueObtainedMarks)} / ${CourseworkEngine.fmtNum(eval.maxUeMarks)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.primary
                                )
                            }
                        }
                    }

                    if (eval.finalCombinedMarks != null) {
                        Surface(
                            color = AppStatusColors.Success.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(AppRadii.md),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = if (isSw) "Jumla ya Mwisho (CW + UE)" else "Final Combined Mark (CW + UE)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${CourseworkEngine.fmtNum(eval.finalCombinedMarks)} / 100",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = AppStatusColors.Success
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = if (isSw) "Futa" else "Delete",
                                tint = AppStatusColors.Danger,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = onDoneCollapse,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("cw_done_${record.id}")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isSw) "Maliza" else "Done", maxLines = 1)
                        }
                        Button(
                            onClick = onSendToActualGpa,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("cw_send_to_gpa_${record.id}")
                        ) {
                            Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isSw) "Actual GPA" else "To GPA", color = palette.onPrimary, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showModuleSwitchSheet) {
        val addedKeys = remember(allRecords, record.id) {
            allRecords.filter { it.id != record.id }
                .map { TimetableModuleHelper.normalizeKey(it.courseCode, it.courseName) }
                .toSet()
        }
        val options = remember(timetables, addedKeys) {
            TimetableModuleHelper.buildModuleOptions(timetables, addedKeys)
        }
        TimetableModulePickerSheet(
            options = options,
            streamLabel = streamLabel,
            isSw = isSw,
            onSelectModule = { opt ->
                haptics.confirm()
                onUpdate(record.copy(courseCode = opt.courseCode, courseName = opt.courseName))
                showModuleSwitchSheet = false
            },
            onChooseCustom = { showModuleSwitchSheet = false },
            onDismiss = {
                haptics.back()
                showModuleSwitchSheet = false
            }
        )
    }
}

@Composable
private fun AssessmentComponentEditorRow(
    evaluation: ComponentEvaluation,
    isSw: Boolean,
    onChange: (AssessmentComponent) -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val haptics = rememberAppHaptics()
    val comp = evaluation.component

    var labelText by remember(comp.id) { mutableStateOf(comp.label) }
    var obtainedText by remember(comp.id) { mutableStateOf(comp.obtainedMarks?.let { CourseworkEngine.fmtNum(it) }.orEmpty()) }
    var maxText by remember(comp.id) { mutableStateOf(CourseworkEngine.fmtNum(comp.maxMarks)) }
    var weightText by remember(comp.id) { mutableStateOf(CourseworkEngine.fmtNum(comp.weight)) }

    val hasError = !evaluation.isValid

    Surface(
        color = palette.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(AppRadii.md),
        border = if (hasError) BorderStroke(1.dp, AppStatusColors.Danger.copy(alpha = 0.7f)) else BorderStroke(0.5.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = labelText,
                    onValueChange = {
                        haptics.noteTyping()
                        labelText = it
                        onChange(comp.copy(label = it))
                    },
                    label = { Text(if (isSw) "Kipengele" else "Assessment") },
                    singleLine = true,
                    isError = AssessmentIssue.DUPLICATE_LABEL in evaluation.issues,
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = AppStatusColors.Danger, modifier = Modifier.size(19.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = obtainedText,
                    onValueChange = { raw ->
                        haptics.noteTyping()
                        obtainedText = raw
                        val parsed = if (raw.isBlank()) null else raw.trim().toDoubleOrNull()
                        if (raw.isBlank() || parsed != null) {
                            onChange(comp.copy(obtainedMarks = parsed))
                        }
                    },
                    label = { Text(if (isSw) "Ulipata" else "Obtained") },
                    singleLine = true,
                    isError = AssessmentIssue.NEGATIVE_OBTAINED in evaluation.issues || AssessmentIssue.EXCEEDS_MAX_MARKS in evaluation.issues,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxText,
                    onValueChange = { raw ->
                        haptics.noteTyping()
                        maxText = raw
                        raw.trim().toDoubleOrNull()?.let { onChange(comp.copy(maxMarks = it)) }
                    },
                    label = { Text(if (isSw) "Kati ya" else "Max") },
                    singleLine = true,
                    isError = AssessmentIssue.INVALID_MAX_MARKS in evaluation.issues,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { raw ->
                        haptics.noteTyping()
                        weightText = raw
                        raw.trim().toDoubleOrNull()?.let { onChange(comp.copy(weight = it)) }
                    },
                    label = { Text(if (isSw) "Uzito" else "Weight") },
                    singleLine = true,
                    isError = AssessmentIssue.NEGATIVE_WEIGHT in evaluation.issues,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.weight(0.9f)
                )
            }

            when {
                evaluation.skippedAsDuplicate -> Text(
                    text = if (isSw) "Nakala — haijahesabiwa kwenye jumla." else "Duplicate name — excluded from total to prevent double counting.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppStatusColors.Danger
                )
                AssessmentIssue.EXCEEDS_MAX_MARKS in evaluation.issues -> Text(
                    text = if (isSw) "Alama haziwezi kuzidi ${CourseworkEngine.fmtNum(comp.maxMarks)}." else "Obtained marks cannot exceed max (${CourseworkEngine.fmtNum(comp.maxMarks)}).",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppStatusColors.Danger
                )
                AssessmentIssue.NEGATIVE_OBTAINED in evaluation.issues || AssessmentIssue.NEGATIVE_WEIGHT in evaluation.issues -> Text(
                    text = if (isSw) "Alama hasi haziruhusiwi." else "Negative values are not allowed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppStatusColors.Danger
                )
                AssessmentIssue.INVALID_MAX_MARKS in evaluation.issues -> Text(
                    text = if (isSw) "Max lazima izidi 0." else "Max marks must be greater than 0.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppStatusColors.Danger
                )
                evaluation.weightedScore != null -> Surface(
                    color = palette.primary.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${CourseworkEngine.fmtNum(comp.obtainedMarks!!)}/${CourseworkEngine.fmtNum(comp.maxMarks)} × ${CourseworkEngine.fmtNum(comp.weight)} = ${CourseworkEngine.fmtNum(evaluation.weightedScore)} / ${CourseworkEngine.fmtNum(comp.weight)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AddCourseworkDialog(
    timetables: List<TimetableItem>,
    existingRecords: List<CourseworkRecord>,
    streamLabel: String,
    isSw: Boolean,
    onAdd: (CourseworkRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val haptics = rememberAppHaptics()
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var customEntryMode by remember(timetables) { mutableStateOf(timetables.isEmpty()) }
    var maxCw by remember { mutableStateOf("40") }
    var maxUe by remember { mutableStateOf("60") }

    val addedKeys = remember(existingRecords) {
        existingRecords.map { TimetableModuleHelper.normalizeKey(it.courseCode, it.courseName) }.toSet()
    }
    val canCreate = code.isNotBlank() || name.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text(if (isSw) "Somo Jipya (Coursework)" else "New Coursework", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ModuleIdentitySelectorSection(
                    courseCode = code,
                    courseName = name,
                    customEntryMode = customEntryMode,
                    timetables = timetables,
                    addedKeys = addedKeys,
                    streamLabel = streamLabel,
                    isSw = isSw,
                    onModulePicked = { pickedCode, pickedName ->
                        code = pickedCode
                        name = pickedName
                    },
                    onCustomCodeChange = { code = it },
                    onCustomNameChange = { name = it },
                    onCustomEntryModeChange = { customEntryMode = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxCw,
                        onValueChange = {
                            maxCw = it
                            it.toDoubleOrNull()?.let { v ->
                                if (v in 0.0..100.0) maxUe = CourseworkEngine.fmtNum(100.0 - v)
                            }
                        },
                        label = { Text("Max CW") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxUe,
                        onValueChange = { maxUe = it },
                        label = { Text("Max UE") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!canCreate) {
                        haptics.warning()
                        return@Button
                    }
                    val cw = maxCw.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 40.0
                    val ue = maxUe.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: (100.0 - cw)
                    haptics.mediumSave()
                    onAdd(
                        CourseworkRecord(
                            courseCode = code.trim().ifBlank { name.trim().take(10) },
                            courseName = name.trim(),
                            maxCwMarks = cw,
                            maxUeMarks = ue,
                            components = listOf(
                                AssessmentComponent(label = "Individual Assignment", maxMarks = 100.0, weight = 10.0),
                                AssessmentComponent(label = "Tutorial", maxMarks = 100.0, weight = 10.0)
                            )
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                Text(if (isSw) "Unda" else "Create", color = palette.onPrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptics.back()
                onDismiss()
            }) {
                Text(if (isSw) "Ghairi" else "Cancel", color = palette.textSecondary)
            }
        }
    )
}
