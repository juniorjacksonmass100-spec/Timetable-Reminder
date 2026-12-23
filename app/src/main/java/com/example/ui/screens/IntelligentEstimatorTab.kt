package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.model.TimetableItem
import com.example.domain.*
import com.example.ui.components.GlowingPillProgressBar
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.ModuleIdentitySelectorSection
import com.example.ui.components.TimetableModuleHelper
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.rememberAppHaptics

@Composable
fun IntelligentEstimatorTab(
    subjects: List<EstimatorSubjectPlan>,
    targetGpa: Double,
    strategy: PlanningStrategy,
    includeCgpa: Boolean,
    enforceMinUe: Boolean,
    scale: GradingScaleConfig,
    cumulativeSummary: ComputedGpaSummary,
    courseworkRecords: List<CourseworkRecord>,
    timetables: List<TimetableItem>,
    isSw: Boolean,
    onSubjectsChange: (List<EstimatorSubjectPlan>) -> Unit,
    onTargetGpaChange: (Double) -> Unit,
    onStrategyChange: (PlanningStrategy) -> Unit,
    onIncludeCgpaChange: (Boolean) -> Unit,
    onEnforceMinUeChange: (Boolean) -> Unit,
    onRequestAddSubject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val haptics = rememberAppHaptics()
    val bottomNavPadding = LocalBottomNavPadding.current
    val density = LocalDensity.current
    val cardBorder = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.55f)) else null

    val clampedTarget = targetGpa.coerceIn(0.0, scale.maxGradePoint)
    var targetInput by remember(clampedTarget, scale.id) {
        mutableStateOf(GpaEngine.formatGpa(clampedTarget, scale.truncationMode))
    }
    var showAssumptions by remember { mutableStateOf(false) }
    var expandedSubjectIds by remember { mutableStateOf(setOf<String>()) }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val swapThresholdPx = with(density) { 88.dp.toPx() }

    val completedQp = if (includeCgpa) cumulativeSummary.totalQualityPoints else 0.0
    val completedCr = if (includeCgpa) cumulativeSummary.totalCredits else 0.0
    val minUePct = if (enforceMinUe) scale.minUePassPercent else null

    val allStrategies = remember(subjects, clampedTarget, includeCgpa, enforceMinUe, scale, cumulativeSummary) {
        PlanningStrategy.entries.associateWith { st ->
            GpaEstimatorEngine.estimate(
                subjects = subjects,
                targetGpa = clampedTarget,
                strategy = st,
                scale = scale,
                completedQualityPoints = completedQp,
                completedCredits = completedCr,
                enforceMinUePassPercent = minUePct
            )
        }
    }
    val activeResult = allStrategies[strategy] ?: allStrategies.values.first()

    fun moveSubject(from: Int, to: Int) {
        if (from !in subjects.indices || to !in subjects.indices || from == to) return
        val mutable = subjects.toMutableList()
        mutable.add(to, mutable.removeAt(from))
        haptics.light()
        onSubjectsChange(mutable)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 108.dp + bottomNavPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- 1. Target GPA Dashboard ---
            item(key = "est_v2_hero") {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(AppRadii.xl),
                    border = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.6f)) else null,
                    modifier = Modifier.fillMaxWidth().testTag("estimator_v2_hero_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(palette.primaryContainer, palette.cardBackground)))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isSw) "Dashibodi ya Lengo la GPA" else "Target GPA Dashboard",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.onPrimaryContainer
                            )
                            if (subjects.isNotEmpty()) {
                                val badgeColor = if (activeResult.achievable) AppStatusColors.Success else AppStatusColors.Danger
                                Surface(color = badgeColor, shape = RoundedCornerShape(AppRadii.full)) {
                                    Text(
                                        text = if (activeResult.achievable) {
                                            if (isSw) "Inafikika" else "Achievable"
                                        } else {
                                            if (isSw) "Haifikiki" else "Impossible"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.onPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (subjects.isNotEmpty()) GpaEngine.formatGpa(activeResult.projectedGpa, scale.truncationMode) else "—",
                                        fontSize = 38.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.onPrimaryContainer
                                    )
                                    Text(
                                        text = "/ ${CourseworkEngine.fmtNum(scale.maxGradePoint)}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.onPrimaryContainer.copy(alpha = 0.72f),
                                        modifier = Modifier.padding(bottom = 7.dp)
                                    )
                                }
                                Text(
                                    text = "${scale.name} • Max possible ${GpaEngine.formatGpa(activeResult.maxPossibleGpa, scale.truncationMode)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            OutlinedTextField(
                                value = targetInput,
                                onValueChange = { raw ->
                                    haptics.noteTyping()
                                    targetInput = raw
                                    raw.trim().toDoubleOrNull()?.let { v ->
                                        onTargetGpaChange(v.coerceIn(0.0, scale.maxGradePoint))
                                    }
                                },
                                label = { Text(if (isSw) "Lengo" else "Target") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = premiumOutlinedFieldColors(),
                                modifier = Modifier.width(116.dp).testTag("estimator_v2_target_input")
                            )
                        }

                        val presets = if (scale.maxGradePoint <= 4.1) listOf(4.0, 3.7, 3.5, 3.0, 2.5)
                        else listOf(4.8, 4.5, 4.4, 4.0, 3.5)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(presets, key = { it }) { p ->
                                FilterChip(
                                    selected = kotlin.math.abs(clampedTarget - p) < 0.02,
                                    onClick = {
                                        haptics.confirm()
                                        targetInput = GpaEngine.formatGpa(p, scale.truncationMode)
                                        onTargetGpaChange(p)
                                    },
                                    label = { Text(GpaEngine.formatGpa(p, scale.truncationMode), fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.primary,
                                        selectedLabelColor = palette.onPrimary
                                    )
                                )
                            }
                        }

                        if (subjects.isNotEmpty()) {
                            GlowingPillProgressBar(
                                progress = if (scale.maxGradePoint > 0.0) (activeResult.projectedGpa / scale.maxGradePoint).toFloat().coerceIn(0f, 1f) else 0f,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = activeResult.summaryMessage,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = palette.onPrimaryContainer.copy(alpha = 0.9f)
                            )
                        }

                        HorizontalDivider(color = palette.onPrimaryContainer.copy(alpha = 0.14f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isSw) "Jumuisha CGPA ya sasa (${GpaEngine.formatGpa(cumulativeSummary.gpa, scale.truncationMode)})"
                                else "Include current CGPA (${GpaEngine.formatGpa(cumulativeSummary.gpa, scale.truncationMode)} • ${CourseworkEngine.fmtNum(cumulativeSummary.totalCredits)} cr)",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = includeCgpa,
                                onCheckedChange = {
                                    haptics.soft()
                                    onIncludeCgpaChange(it)
                                }
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isSw) "Sheria ya chini ya UE (${CourseworkEngine.fmtNum(scale.minUePassPercent)}%)"
                                else "Enforce min ${CourseworkEngine.fmtNum(scale.minUePassPercent)}% UE pass rule",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = enforceMinUe,
                                onCheckedChange = {
                                    haptics.soft()
                                    onEnforceMinUeChange(it)
                                }
                            )
                        }
                    }
                }
            }

            // --- 2. Three Strategy Scenario Comparison ---
            item(key = "est_v2_strategies") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isSw) "Chagua Mkakati wa Kupanga" else "Planning Strategies",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PlanningStrategy.entries.forEach { st ->
                            val stResult = allStrategies[st]!!
                            val selected = strategy == st
                            Surface(
                                color = if (selected) palette.primary else palette.cardBackground,
                                shape = RoundedCornerShape(AppRadii.md),
                                border = if (selected) null else cardBorder,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 64.dp)
                                    .clickable {
                                        if (stResult.achievable) haptics.success() else haptics.confirm()
                                        onStrategyChange(st)
                                    }
                                    .testTag("estimator_strategy_${st.name.lowercase()}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = if (isSw) st.labelSw else st.labelEn,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) palette.onPrimary else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (subjects.isNotEmpty()) GpaEngine.formatGpa(stResult.projectedGpa, scale.truncationMode) else "—",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (selected) palette.onPrimary else palette.primary
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = strategy.shortDescEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            // --- 3. Transparent Assumptions Drawer ---
            item(key = "est_v2_assumptions") {
                Surface(
                    color = palette.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier.fillMaxWidth().clickable {
                        haptics.light()
                        showAssumptions = !showAssumptions
                    }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isSw) "Misingi ya Hesabu" else "Calculation Assumptions",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Icon(
                                imageVector = if (showAssumptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        AnimatedVisibility(visible = showAssumptions) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 4.dp)) {
                                activeResult.assumptions.forEach { a ->
                                    Text("• $a", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // --- 4. Import / Rank Header ---
            item(key = "est_v2_import_row") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            haptics.light()
                            val existing = subjects.map { it.courseCode.trim().uppercase() }.toSet()
                            val toAdd = courseworkRecords.mapNotNull { cw ->
                                val code = cw.courseCode.trim().uppercase()
                                if (code.isNotBlank() && code in existing) return@mapNotNull null
                                EstimatorSubjectPlan(
                                    courseCode = cw.courseCode,
                                    courseName = cw.courseName,
                                    credits = null, // explicit — never auto-3.0!
                                    maxCwMarks = cw.maxCwMarks,
                                    maxUeMarks = cw.maxUeMarks,
                                    components = cw.components,
                                    ueObtainedMarks = cw.scaledUeMarks()
                                )
                            }
                            if (toAdd.isEmpty()) {
                                Toast.makeText(context, if (isSw) "Hakuna somo jipya kwenye Coursework." else "No new coursework records to import.", Toast.LENGTH_SHORT).show()
                            } else {
                                haptics.mediumSave()
                                onSubjectsChange(subjects + toAdd)
                                Toast.makeText(context, if (isSw) "Masomo ${toAdd.size} yameingizwa — weka credits." else "Imported ${toAdd.size} courses — enter credits to activate.", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AssignmentTurnedIn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSw) "Coursework" else "From CW", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.light()
                            val uniqueMods = timetables
                                .filter { it.courseCode.isNotBlank() || it.courseName.isNotBlank() }
                                .distinctBy { it.courseCode.trim().uppercase().ifBlank { it.courseName.trim().uppercase() } }
                            val existing = subjects.map { it.courseCode.trim().uppercase() }.toSet()
                            val toAdd = uniqueMods.mapNotNull { mod ->
                                val code = mod.courseCode.trim().uppercase()
                                if (code.isNotBlank() && code in existing) return@mapNotNull null
                                EstimatorSubjectPlan(
                                    courseCode = mod.courseCode.ifBlank { mod.courseName.take(10) },
                                    courseName = mod.courseName,
                                    credits = null, // explicit — never auto-3.0!
                                    maxCwMarks = 40.0,
                                    maxUeMarks = 60.0
                                )
                            }
                            if (toAdd.isEmpty()) {
                                Toast.makeText(context, if (isSw) "Hakuna somo jipya kwenye ratiba." else "No new timetable courses to import.", Toast.LENGTH_SHORT).show()
                            } else {
                                haptics.mediumSave()
                                onSubjectsChange(subjects + toAdd)
                                Toast.makeText(context, if (isSw) "Masomo ${toAdd.size} yameingizwa — weka credits." else "Imported ${toAdd.size} courses — enter credits to activate.", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSw) "Ratiba" else "Timetable", maxLines = 1)
                    }
                }
            }

            if (subjects.isEmpty()) {
                item(key = "est_v2_empty") {
                    Surface(
                        color = palette.cardBackground,
                        shape = RoundedCornerShape(AppRadii.lg),
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = palette.primary, modifier = Modifier.size(34.dp))
                            Text(if (isSw) "Anza Mpango Wako" else "Build Your Target Plan", fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text(
                                text = if (isSw) "Ongeza masomo yenye credit units halisi, panga ugumu, na ulinganishe mikakati 3."
                                else "Add subjects with real credit units, rank difficulty, and compare Minimum, Balanced, and High strategies.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Button(
                                onClick = {
                                    haptics.light()
                                    onRequestAddSubject()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSw) "Ongeza Somo" else "Add Subject", color = palette.onPrimary)
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(subjects, key = { _, s -> s.id }) { index, subj ->
                    val plan = activeResult.subjectPlans.firstOrNull { it.subject.id == subj.id }
                    val isDragging = draggedId == subj.id
                    val isExpanded = subj.id in expandedSubjectIds
                    val diffColor = when (subj.difficulty) {
                        CourseDifficulty.EASY -> AppStatusColors.Success
                        CourseDifficulty.MEDIUM -> AppStatusColors.Warning
                        CourseDifficulty.HARD -> AppStatusColors.Danger
                    }

                    var creditsText by remember(subj.id, subj.credits) {
                        mutableStateOf(subj.credits?.let { CourseworkEngine.fmtNum(it) }.orEmpty())
                    }

                    Surface(
                        color = palette.cardBackground,
                        shape = RoundedCornerShape(AppRadii.lg),
                        border = if (isDragging) BorderStroke(1.5.dp, palette.primary) else cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = dragOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                }
                            }
                            .then(if (isDragging) Modifier.shadow(10.dp, RoundedCornerShape(AppRadii.lg)) else Modifier)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Header with drag handle + course code + target grade + delete
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .pointerInput(subj.id, subjects.size) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    draggedId = subj.id
                                                    dragOffsetY = 0f
                                                    haptics.soft()
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetY += dragAmount.y
                                                    val cur = subjects.indexOfFirst { it.id == subj.id }
                                                    if (dragOffsetY > swapThresholdPx && cur < subjects.lastIndex) {
                                                        moveSubject(cur, cur + 1)
                                                        dragOffsetY -= swapThresholdPx
                                                    } else if (dragOffsetY < -swapThresholdPx && cur > 0) {
                                                        moveSubject(cur, cur - 1)
                                                        dragOffsetY += swapThresholdPx
                                                    }
                                                },
                                                onDragEnd = { draggedId = null; dragOffsetY = 0f },
                                                onDragCancel = { draggedId = null; dragOffsetY = 0f }
                                            )
                                        }
                                ) {
                                    Icon(Icons.Default.DragHandle, contentDescription = "Drag to reorder", tint = palette.textSecondary, modifier = Modifier.size(22.dp))
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = subj.courseCode.ifBlank { subj.courseName.ifBlank { "Subject" } },
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (subj.credits == null || subj.credits <= 0.0) {
                                            if (isSw) "Weka credits hapa chini" else "Enter credits below to include"
                                        } else {
                                            "${CourseworkEngine.fmtNum(subj.credits)} cr • CW ${CourseworkEngine.fmtNum(subj.maxCwMarks)} / UE ${CourseworkEngine.fmtNum(subj.maxUeMarks)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (subj.credits == null || subj.credits <= 0.0) AppStatusColors.Warning else palette.textSecondary
                                    )
                                }

                                if (plan != null && plan.hasValidCredits) {
                                    Surface(color = palette.primary.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp)) {
                                        Text(
                                            text = plan.requiredGradeLabel,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.primary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        haptics.warning()
                                        onSubjectsChange(subjects.filterNot { it.id == subj.id })
                                    }
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = AppStatusColors.Danger, modifier = Modifier.size(19.dp))
                                }
                            }

                            // Difficulty chips + Up/Down buttons
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CourseDifficulty.entries.forEach { d ->
                                        val sel = subj.difficulty == d
                                        val cc = when (d) {
                                            CourseDifficulty.EASY -> AppStatusColors.Success
                                            CourseDifficulty.MEDIUM -> AppStatusColors.Warning
                                            CourseDifficulty.HARD -> AppStatusColors.Danger
                                        }
                                        FilterChip(
                                            selected = sel,
                                            onClick = {
                                                haptics.light()
                                                onSubjectsChange(subjects.map { if (it.id == subj.id) it.copy(difficulty = d) else it })
                                            },
                                            label = { Text(if (isSw) d.labelSw else d.labelEn, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium) },
                                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cc.copy(alpha = 0.2f), selectedLabelColor = cc)
                                        )
                                    }
                                }
                                Row {
                                    IconButton(onClick = { moveSubject(index, index - 1) }, enabled = index > 0) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up")
                                    }
                                    IconButton(onClick = { moveSubject(index, index + 1) }, enabled = index < subjects.lastIndex) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down")
                                    }
                                }
                            }

                            // Explicit inline credit input when missing (or inside expanded section)
                            if (subj.credits == null || subj.credits <= 0.0 || isExpanded) {
                                OutlinedTextField(
                                    value = creditsText,
                                    onValueChange = { raw ->
                                        haptics.noteTyping()
                                        creditsText = raw
                                        val parsed = if (raw.isBlank()) null else raw.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                                        if (raw.isBlank() || parsed != null) {
                                            onSubjectsChange(subjects.map { if (it.id == subj.id) it.copy(credits = parsed) else it })
                                        }
                                    },
                                    label = { Text(if (isSw) "Credit Units za Somo" else "Credit Units (see course outline)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    colors = premiumOutlinedFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (plan != null) {
                                Surface(
                                    color = (if (plan.achievable) diffColor else AppStatusColors.Danger).copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(AppRadii.md),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = "Final ≥ ${CourseworkEngine.fmtNum(plan.requiredFinalMarks)}/100 (${plan.requiredGradeLabel})",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = "UE ≥ ${CourseworkEngine.fmtNum(plan.requiredUeMarks)}/${CourseworkEngine.fmtNum(subj.maxUeMarks)} (${CourseworkEngine.fmtNum(plan.requiredUePercent)}%)",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.primary
                                            )
                                        }
                                        Text(
                                            text = "CW ${CourseworkEngine.fmtNum(plan.currentEarnedCw)} earned • ${CourseworkEngine.fmtNum(plan.remainingCwWeight)} CW left • ${CourseworkEngine.fmtNum(plan.remainingMarksNeeded)} total marks needed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                        Text(
                                            text = plan.studyRecommendation,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                            }

                            TextButton(
                                onClick = {
                                    haptics.light()
                                    expandedSubjectIds = if (isExpanded) expandedSubjectIds - subj.id else expandedSubjectIds + subj.id
                                }
                            ) {
                                Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isExpanded) {
                                        if (isSw) "Ficha maelezo na what-if" else "Hide trade-offs & what-if"
                                    } else {
                                        if (isSw) "Mchanganyiko wa CW/UE & What-If" else "Practical CW/UE combos & What-If"
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            AnimatedVisibility(visible = isExpanded && plan != null) {
                                if (plan != null) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        // What-If Slider
                                        val sliderVal = (subj.whatIfFinalPercent ?: plan.requiredFinalMarks).toFloat().coerceIn(0f, 100f)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = "What-If final mark: ${CourseworkEngine.fmtNum(sliderVal.toDouble())}/100",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary
                                            )
                                            if (subj.whatIfFinalPercent != null) {
                                                TextButton(onClick = {
                                                    haptics.light()
                                                    onSubjectsChange(subjects.map { if (it.id == subj.id) it.copy(whatIfFinalPercent = null) else it })
                                                }) {
                                                    Text("Reset")
                                                }
                                            }
                                        }
                                        Slider(
                                            value = sliderVal,
                                            onValueChange = { nextVal ->
                                                onSubjectsChange(subjects.map {
                                                    if (it.id == subj.id) it.copy(whatIfFinalPercent = nextVal.toDouble()) else it
                                                })
                                            },
                                            valueRange = 0f..100f
                                        )

                                        // Practical CW/UE Combinations with Trade-offs
                                        if (plan.practicalCombos.isNotEmpty()) {
                                            Text(
                                                text = if (isSw) "Njia Zinazowezekana (CW / UE)" else "Practical Combinations & Trade-offs",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textSecondary
                                            )
                                            plan.practicalCombos.forEach { combo ->
                                                Surface(
                                                    color = palette.surfaceVariant.copy(alpha = 0.5f),
                                                    shape = RoundedCornerShape(AppRadii.sm),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                            Text(combo.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = palette.primary)
                                                            Text(
                                                                "CW ${CourseworkEngine.fmtNum(combo.cwMarks)} + UE ${CourseworkEngine.fmtNum(combo.ueMarks)} (${CourseworkEngine.fmtNum(combo.uePercent)}%)",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = palette.textPrimary
                                                            )
                                                        }
                                                        Text(combo.tradeOff, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddEstimatorSubjectDialog(
    timetables: List<TimetableItem>,
    existingSubjects: List<EstimatorSubjectPlan>,
    streamLabel: String,
    isSw: Boolean,
    onAdd: (EstimatorSubjectPlan) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val haptics = rememberAppHaptics()

    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var customEntryMode by remember(timetables) { mutableStateOf(timetables.isEmpty()) }
    var creditsText by remember { mutableStateOf("") } // blank — never hardcoded 3.0!
    var maxCwText by remember { mutableStateOf("40") }
    var difficulty by remember { mutableStateOf(CourseDifficulty.MEDIUM) }

    val addedKeys = remember(existingSubjects) {
        existingSubjects.map { TimetableModuleHelper.normalizeKey(it.courseCode, it.courseName) }.toSet()
    }
    val canAdd = code.isNotBlank() || name.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text(if (isSw) "Ongeza Somo (Estimator)" else "Add Subject to Estimator", color = palette.textPrimary) },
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
                        value = creditsText,
                        onValueChange = { creditsText = it },
                        label = { Text("Credit Units") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxCwText,
                        onValueChange = { maxCwText = it },
                        label = { Text("Max CW") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = if (isSw) "Ugumu" else "Perceived Difficulty",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CourseDifficulty.entries.forEach { d ->
                        FilterChip(
                            selected = difficulty == d,
                            onClick = {
                                haptics.light()
                                difficulty = d
                            },
                            label = { Text(if (isSw) d.labelSw else d.labelEn) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.primary, selectedLabelColor = palette.onPrimary)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!canAdd) {
                        haptics.warning()
                        return@Button
                    }
                    val cw = maxCwText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 40.0
                    haptics.mediumSave()
                    onAdd(
                        EstimatorSubjectPlan(
                            courseCode = code.trim().ifBlank { name.trim().take(10) },
                            courseName = name.trim(),
                            credits = creditsText.trim().toDoubleOrNull()?.takeIf { it > 0.0 },
                            difficulty = difficulty,
                            maxCwMarks = cw,
                            maxUeMarks = (100.0 - cw).coerceIn(0.0, 100.0)
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                Text(if (isSw) "Ongeza" else "Add", color = palette.onPrimary)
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
