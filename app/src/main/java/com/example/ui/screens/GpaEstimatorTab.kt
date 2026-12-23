package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.rememberAppHaptics
import java.util.Locale
import java.util.UUID

private fun fmtNum(v: Double): String =
    String.format(Locale.US, "%.1f", v).removeSuffix(".0")

@Composable
fun GpaEstimatorTab(
    courses: List<EstimatorCoursePlan>,
    targetGpa: Double,
    includeCurrentCgpa: Boolean,
    enforceMinUePass: Boolean,
    defaultCwWeight: Double,
    cumulativeSummary: GpaSummary,
    timetables: List<TimetableItem>,
    calculatorSemesters: List<GpaSemester>,
    isSw: Boolean,
    onCoursesChange: (List<EstimatorCoursePlan>) -> Unit,
    onTargetGpaChange: (Double) -> Unit,
    onIncludeCurrentCgpaChange: (Boolean) -> Unit,
    onEnforceMinUePassChange: (Boolean) -> Unit,
    onDefaultCwWeightChange: (Double) -> Unit,
    onRequestAddCourse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val haptics = rememberAppHaptics()
    val bottomNavPadding = LocalBottomNavPadding.current
    val density = LocalDensity.current
    val cardBorder = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.55f)) else null

    var targetInput by remember(targetGpa) { mutableStateOf(TcuGpaCalculator.formatGpa(targetGpa)) }
    var cwSplitInput by remember(defaultCwWeight) { mutableStateOf(fmtNum(defaultCwWeight)) }
    var expandedCourseIds by remember { mutableStateOf(setOf<String>()) }
    var sourceDrafts by remember { mutableStateOf<Map<String, List<EditableSourceRow>>>(emptyMap()) }

    // Drag reorder state
    var draggedCourseId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val swapThresholdPx = with(density) { 88.dp.toPx() }

    val activePreset = AssessmentSplitPreset.fromCwWeight(defaultCwWeight)
    val allocation = remember(courses, targetGpa, includeCurrentCgpa, enforceMinUePass, cumulativeSummary) {
        TcuGpaCalculator.allocateTargetGradesByDifficulty(
            courses = courses,
            targetGpa = targetGpa,
            completedQualityPoints = if (includeCurrentCgpa) cumulativeSummary.totalQualityPoints else 0.0,
            completedCredits = if (includeCurrentCgpa) cumulativeSummary.totalCredits else 0.0,
            enforceMinUePass = enforceMinUePass
        )
    }

    fun moveCourse(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in courses.indices || toIndex !in courses.indices || fromIndex == toIndex) return
        val mutable = courses.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        haptics.tick()
        onCoursesChange(mutable)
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
            // --- 1. Target GPA Hero Card ---
            item(key = "est_hero") {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(AppRadii.xl),
                    border = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.6f)) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("estimator_hero_card")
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
                                text = if (isSw) "Kikadirio Mahiri cha GPA" else "Smart Target GPA Planner",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.onPrimaryContainer.copy(alpha = 0.9f)
                            )
                            if (courses.isNotEmpty()) {
                                val pillColor = if (allocation.achievable) palette.primary else AppStatusColors.Warning
                                Surface(
                                    color = pillColor,
                                    shape = RoundedCornerShape(AppRadii.full)
                                ) {
                                    Text(
                                        text = if (allocation.achievable) {
                                            if (isSw) allocation.degreeClass.labelSw else allocation.degreeClass.label
                                        } else {
                                            if (isSw) "Haifikiki" else "Above Max"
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
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (courses.isNotEmpty()) TcuGpaCalculator.formatGpa(allocation.projectedGpa) else "—",
                                        fontSize = 38.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.onPrimaryContainer
                                    )
                                    Text(
                                        text = "/ 5.0",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.onPrimaryContainer.copy(alpha = 0.72f),
                                        modifier = Modifier.padding(bottom = 7.dp)
                                    )
                                }
                                Text(
                                    text = if (isSw) "Lengo: ${TcuGpaCalculator.formatGpa(targetGpa)}" else "Target: ${TcuGpaCalculator.formatGpa(targetGpa)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.onPrimaryContainer.copy(alpha = 0.78f)
                                )
                            }
                            OutlinedTextField(
                                value = targetInput,
                                onValueChange = { raw ->
                                    targetInput = raw
                                    raw.trim().toDoubleOrNull()?.let { parsed ->
                                        onTargetGpaChange(parsed.coerceIn(0.0, 5.0))
                                    }
                                },
                                label = { Text(if (isSw) "Lengo" else "Target GPA") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = premiumOutlinedFieldColors(),
                                modifier = Modifier
                                    .width(126.dp)
                                    .testTag("estimator_target_gpa_input")
                            )
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val quickTargets = listOf(4.5, 4.4, 4.0, 3.5, 3.0)
                            items(quickTargets, key = { it }) { preset ->
                                val selected = kotlin.math.abs(targetGpa - preset) < 0.01
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        haptics.tick()
                                        targetInput = TcuGpaCalculator.formatGpa(preset)
                                        onTargetGpaChange(preset)
                                    },
                                    label = { Text(TcuGpaCalculator.formatGpa(preset), fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.primary,
                                        selectedLabelColor = palette.onPrimary
                                    ),
                                    modifier = Modifier.testTag("estimator_target_chip_${preset.toString().replace('.', '_')}")
                                )
                            }
                        }

                        if (courses.isNotEmpty()) {
                            GlowingPillProgressBar(
                                progress = (allocation.projectedGpa / 5.0).toFloat().coerceIn(0f, 1f),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = allocation.summaryMessage,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = palette.onPrimaryContainer.copy(alpha = 0.88f)
                            )
                        }

                        HorizontalDivider(color = palette.onPrimaryContainer.copy(alpha = 0.14f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isSw) "Jumuisha CGPA ya sasa" else "Include my current CGPA",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.onPrimaryContainer
                                )
                                Text(
                                    text = if (cumulativeSummary.totalCredits > 0.0) {
                                        "${TcuGpaCalculator.formatGpa(cumulativeSummary.gpa)} • ${fmtNum(cumulativeSummary.totalCredits)} cr"
                                    } else {
                                        if (isSw) "Hakuna masomo yaliyokamilika kwenye Calculator bado"
                                        else "No graded semesters in Calculator yet"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onPrimaryContainer.copy(alpha = 0.72f)
                                )
                            }
                            Switch(
                                checked = includeCurrentCgpa,
                                onCheckedChange = {
                                    haptics.soft()
                                    onIncludeCurrentCgpaChange(it)
                                },
                                modifier = Modifier.testTag("estimator_include_cgpa_switch")
                            )
                        }
                    }
                }
            }

            // --- 2. University CW / UE Split Card ---
            item(key = "est_split_card") {
                Surface(
                    color = palette.cardBackground,
                    shape = RoundedCornerShape(AppRadii.lg),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isSw) "Mgawanyo wa CW / UE wa Chuo" else "University CW / UE Split",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "CW ${fmtNum(defaultCwWeight)} / UE ${fmtNum(100.0 - defaultCwWeight)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(AssessmentSplitPreset.entries, key = { it.name }) { preset ->
                                val selected = activePreset == preset
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        haptics.tick()
                                        if (preset != AssessmentSplitPreset.CUSTOM) {
                                            cwSplitInput = fmtNum(preset.cwWeight)
                                            onDefaultCwWeightChange(preset.cwWeight)
                                        }
                                    },
                                    label = { Text(preset.label, fontWeight = FontWeight.SemiBold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.primary,
                                        selectedLabelColor = palette.onPrimary
                                    ),
                                    modifier = Modifier.testTag("estimator_split_${preset.name.lowercase()}")
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = cwSplitInput,
                                onValueChange = { raw ->
                                    cwSplitInput = raw
                                    raw.trim().toDoubleOrNull()?.let { parsed ->
                                        onDefaultCwWeightChange(parsed.coerceIn(0.0, 100.0))
                                    }
                                },
                                label = { Text(if (isSw) "CW max" else "CW marks") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = premiumOutlinedFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("estimator_cw_split_input")
                            )
                            OutlinedTextField(
                                value = fmtNum((100.0 - defaultCwWeight).coerceIn(0.0, 100.0)),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(if (isSw) "UE max" else "UE marks") },
                                singleLine = true,
                                colors = premiumOutlinedFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isSw) "Sheria ya chini ya UE (40%)" else "Enforce min 40% UE pass rule",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = enforceMinUePass,
                                onCheckedChange = {
                                    haptics.soft()
                                    onEnforceMinUePassChange(it)
                                },
                                modifier = Modifier.testTag("estimator_min_ue_switch")
                            )
                        }

                        if (courses.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    haptics.confirm()
                                    onCoursesChange(courses.map { it.copy(cwWeight = defaultCwWeight) })
                                    Toast.makeText(
                                        context,
                                        if (isSw) "Mgawanyo wa CW ${fmtNum(defaultCwWeight)}/UE ${fmtNum(100.0 - defaultCwWeight)} umetumika kwa masomo yote."
                                        else "Applied ${fmtNum(defaultCwWeight)}/${fmtNum(100.0 - defaultCwWeight)} split to all courses.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier.align(Alignment.End).testTag("estimator_apply_split_all_button")
                            ) {
                                Text(if (isSw) "Tumia kwa masomo yote" else "Apply split to all courses")
                            }
                        }
                    }
                }
            }

            // --- 3. Courses Header + Import Controls ---
            item(key = "est_courses_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSw) "Panga kwa Ugumu" else "Rank by Difficulty",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (isSw) "Buruta au chagua Rahisi / Wastani / Ngumu"
                                else "Tag Easy / Medium / Hard & drag to prioritize",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Text(
                            text = "${courses.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                haptics.tick()
                                val uniqueModules = timetables
                                    .filter { it.courseCode.isNotBlank() || it.courseName.isNotBlank() }
                                    .distinctBy { it.courseCode.trim().uppercase().ifBlank { it.courseName.trim().uppercase() } }
                                val existingCodes = courses.map { it.courseCode.trim().uppercase() }.toSet()
                                val toAdd = uniqueModules.mapNotNull { mod ->
                                    val code = mod.courseCode.trim().uppercase()
                                    if (code.isNotBlank() && code in existingCodes) return@mapNotNull null
                                    EstimatorCoursePlan(
                                        id = UUID.randomUUID().toString(),
                                        courseCode = mod.courseCode.ifBlank { mod.courseName.take(8) },
                                        courseName = mod.courseName.ifBlank { mod.courseCode },
                                        credits = 3.0,
                                        difficulty = CourseDifficulty.MEDIUM,
                                        cwWeight = defaultCwWeight,
                                        assessments = TcuGpaCalculator.defaultCourseworkSources()
                                    )
                                }
                                if (toAdd.isEmpty()) {
                                    Toast.makeText(
                                        context,
                                        if (isSw) "Hakuna masomo mapya kwenye ratiba." else "No new timetable courses to import.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    haptics.confirm()
                                    onCoursesChange(courses + toAdd)
                                    Toast.makeText(
                                        context,
                                        if (isSw) "Masomo ${toAdd.size} yameingizwa." else "Imported ${toAdd.size} courses.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("estimator_import_timetable_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSw) "Ratiba" else "Timetable", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                haptics.tick()
                                val calcCourses = calculatorSemesters.flatMap { it.courses }
                                val existingCodes = courses.map { it.courseCode.trim().uppercase() }.toSet()
                                val toAdd = calcCourses.mapNotNull { c ->
                                    val code = c.courseCode.trim().uppercase()
                                    if (code.isNotBlank() && code in existingCodes) return@mapNotNull null
                                    EstimatorCoursePlan(
                                        id = UUID.randomUUID().toString(),
                                        courseCode = c.courseCode,
                                        courseName = c.courseName,
                                        credits = c.credits,
                                        difficulty = CourseDifficulty.MEDIUM,
                                        cwWeight = c.cwWeight.takeIf { it > 0.0 } ?: defaultCwWeight,
                                        assessments = c.assessments.ifEmpty { TcuGpaCalculator.defaultCourseworkSources() }
                                    )
                                }.distinctBy { it.courseCode.trim().uppercase() }
                                if (toAdd.isEmpty()) {
                                    Toast.makeText(
                                        context,
                                        if (isSw) "Hakuna masomo mapya kwenye Calculator." else "No new courses in Calculator to import.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    haptics.confirm()
                                    onCoursesChange(courses + toAdd)
                                    Toast.makeText(
                                        context,
                                        if (isSw) "Masomo ${toAdd.size} yameingizwa." else "Imported ${toAdd.size} courses.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("estimator_import_calc_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSw) "Calculator" else "From Calc", maxLines = 1)
                        }
                    }
                }
            }

            if (courses.isEmpty()) {
                item(key = "est_empty") {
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
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = if (isSw) "Anza Mpango Wako wa GPA" else "Build Your GPA Plan",
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (isSw) "Ongeza masomo, yapange kwa ugumu (Rahisi / Wastani / Ngumu) na app itapendekeza alama za CW na UE kufikia lengo lako."
                                else "Add courses, tag Easy / Medium / Hard, and get exact CW & UE scores needed to reach your target GPA.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Button(
                                onClick = {
                                    haptics.tick()
                                    onRequestAddCourse()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                modifier = Modifier.testTag("estimator_empty_add_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSw) "Ongeza Somo" else "Add Course", color = palette.onPrimary)
                            }
                        }
                    }
                }
            } else {
                // --- 4. Reorderable Difficulty Course Cards ---
                itemsIndexed(courses, key = { _, c -> c.id }) { index, course ->
                    val alloc = allocation.allocations.firstOrNull { it.course.id == course.id }
                    val isDragging = draggedCourseId == course.id
                    val isExpanded = course.id in expandedCourseIds
                    val currentRows = sourceDrafts[course.id] ?: course.assessments.map { EditableSourceRow.fromAssessment(it) }

                    val diffColor = when (course.difficulty) {
                        CourseDifficulty.EASY -> AppStatusColors.Success
                        CourseDifficulty.MEDIUM -> AppStatusColors.Warning
                        CourseDifficulty.HARD -> AppStatusColors.Danger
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
                            .testTag("estimator_course_card_${course.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Top row: Drag handle + title + recommended grade badge + delete
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .pointerInput(course.id, courses.size) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    draggedCourseId = course.id
                                                    dragOffsetY = 0f
                                                    haptics.soft()
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetY += dragAmount.y
                                                    val currentIdx = courses.indexOfFirst { it.id == course.id }
                                                    if (dragOffsetY > swapThresholdPx && currentIdx < courses.lastIndex) {
                                                        moveCourse(currentIdx, currentIdx + 1)
                                                        dragOffsetY -= swapThresholdPx
                                                    } else if (dragOffsetY < -swapThresholdPx && currentIdx > 0) {
                                                        moveCourse(currentIdx, currentIdx - 1)
                                                        dragOffsetY += swapThresholdPx
                                                    }
                                                },
                                                onDragEnd = {
                                                    draggedCourseId = null
                                                    dragOffsetY = 0f
                                                },
                                                onDragCancel = {
                                                    draggedCourseId = null
                                                    dragOffsetY = 0f
                                                }
                                            )
                                        }
                                        .testTag("estimator_drag_handle_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DragHandle,
                                        contentDescription = if (isSw) "Buruta kupanga" else "Drag to reorder",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = course.courseCode.ifBlank { course.courseName },
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            if (course.courseName.isNotBlank() && course.courseName != course.courseCode) {
                                                append(course.courseName)
                                                append(" • ")
                                            }
                                            append("${fmtNum(course.credits)} cr • CW ${fmtNum(course.cwWeight)}/${fmtNum(course.ueWeight)}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (alloc != null) {
                                    Surface(
                                        color = palette.primary.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = alloc.recommendedGrade.label,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.primary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        haptics.reject()
                                        expandedCourseIds = expandedCourseIds - course.id
                                        sourceDrafts = sourceDrafts - course.id
                                        onCoursesChange(courses.filterNot { it.id == course.id })
                                    },
                                    modifier = Modifier.testTag("estimator_delete_course_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = if (isSw) "Futa somo" else "Delete course",
                                        tint = AppStatusColors.Danger,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            // Difficulty chips + accessible Up/Down reorder buttons
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CourseDifficulty.entries.forEach { diff ->
                                        val selected = course.difficulty == diff
                                        val chipColor = when (diff) {
                                            CourseDifficulty.EASY -> AppStatusColors.Success
                                            CourseDifficulty.MEDIUM -> AppStatusColors.Warning
                                            CourseDifficulty.HARD -> AppStatusColors.Danger
                                        }
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                haptics.tick()
                                                onCoursesChange(courses.map {
                                                    if (it.id == course.id) it.copy(difficulty = diff) else it
                                                })
                                            },
                                            label = {
                                                Text(
                                                    text = if (isSw) diff.labelSw else diff.labelEn,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = chipColor.copy(alpha = 0.2f),
                                                selectedLabelColor = chipColor
                                            ),
                                            modifier = Modifier.testTag("estimator_diff_${index}_${diff.name.lowercase()}")
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { moveCourse(index, index - 1) },
                                        enabled = index > 0,
                                        modifier = Modifier.testTag("estimator_move_up_$index")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowUp,
                                            contentDescription = if (isSw) "Sogeza juu" else "Move up",
                                            tint = if (index > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.3f)
                                        )
                                    }
                                    IconButton(
                                        onClick = { moveCourse(index, index + 1) },
                                        enabled = index < courses.lastIndex,
                                        modifier = Modifier.testTag("estimator_move_down_$index")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = if (isSw) "Sogeza chini" else "Move down",
                                            tint = if (index < courses.lastIndex) palette.textPrimary else palette.textSecondary.copy(alpha = 0.3f)
                                        )
                                    }
                                }
                            }

                            // Inline Recommendation strip (CW + UE target)
                            if (alloc != null) {
                                val modEst = alloc.moduleEstimate
                                Surface(
                                    color = (if (modEst.achievable) diffColor else AppStatusColors.Warning).copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(AppRadii.md),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (isSw) "Lengo: ${alloc.recommendedGrade.label} (${fmtNum(modEst.requiredTotalPercent)}%)"
                                                else "Target: ${alloc.recommendedGrade.label} (${fmtNum(modEst.requiredTotalPercent)}%)",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = "UE ≥ ${fmtNum(modEst.requiredUeMarks)}/${fmtNum(modEst.ueWeight)} (${fmtNum(modEst.requiredUePercent)}%)",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.primary
                                            )
                                        }
                                        if (alloc.gradedCwPoints > 0.0) {
                                            Text(
                                                text = if (isSw) "CW ulizopata: ${fmtNum(alloc.earnedCwPoints)}/${fmtNum(alloc.gradedCwPoints)} pts zilizopimwa"
                                                else "CW earned: ${fmtNum(alloc.earnedCwPoints)}/${fmtNum(alloc.gradedCwPoints)} graded pts",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                        Text(
                                            text = modEst.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary.copy(alpha = 0.88f)
                                        )
                                        if (alloc.sourceTargetHints.isNotEmpty()) {
                                            HorizontalDivider(
                                                color = palette.textSecondary.copy(alpha = 0.16f),
                                                modifier = Modifier.padding(vertical = 3.dp)
                                            )
                                            alloc.sourceTargetHints.forEach { hint ->
                                                Row(
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = hint.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.textSecondary
                                                    )
                                                    Text(
                                                        text = "~${fmtNum(hint.recommendedPercent)}% (${fmtNum(hint.recommendedScore)}/${fmtNum(hint.weightPercent)})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = palette.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Expand/Collapse coursework % sources
                            TextButton(
                                onClick = {
                                    haptics.tick()
                                    if (isExpanded) {
                                        expandedCourseIds = expandedCourseIds - course.id
                                    } else {
                                        sourceDrafts = sourceDrafts + (course.id to course.assessments.map { EditableSourceRow.fromAssessment(it) })
                                        expandedCourseIds = expandedCourseIds + course.id
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.Start)
                                    .testTag("estimator_toggle_cw_$index")
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isExpanded) {
                                        if (isSw) "Ficha vyanzo vya CW (%)" else "Hide coursework scores (%)"
                                    } else {
                                        if (isSw) "Weka alama za CW % (${course.assessments.size})" else "Enter coursework scores % (${course.assessments.size})"
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                CourseworkSourcesEditor(
                                    rows = currentRows,
                                    isSw = isSw,
                                    expectedCwMax = course.cwWeight,
                                    tagPrefix = "est_c${index}_cw",
                                    onRowsChange = { nextRows ->
                                        sourceDrafts = sourceDrafts + (course.id to nextRows)
                                        val updatedItems = nextRows.map { it.toAssessmentItem() }
                                        onCoursesChange(
                                            courses.map {
                                                if (it.id == course.id) it.copy(assessments = updatedItems) else it
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddEstimatorCourseDialog(
    defaultCwWeight: Double,
    isSw: Boolean,
    onAdd: (EstimatorCoursePlan) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val haptics = rememberAppHaptics()
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var creditsText by remember { mutableStateOf("3") }
    var cwText by remember { mutableStateOf(fmtNum(defaultCwWeight)) }
    var difficulty by remember { mutableStateOf(CourseDifficulty.MEDIUM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text(if (isSw) "Ongeza Somo kwenye Mpango" else "Add Course to Plan", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text(if (isSw) "Msimbo (mf. CS 201)" else "Course Code (e.g. CS 201)") },
                    singleLine = true,
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("estimator_add_code_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isSw) "Jina la somo" else "Course Name") },
                    singleLine = true,
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = creditsText,
                        onValueChange = { creditsText = it },
                        label = { Text("Credits") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cwText,
                        onValueChange = { cwText = it },
                        label = { Text(if (isSw) "CW max" else "CW marks") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = if (isSw) "Kiwango cha ugumu" else "Difficulty",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CourseDifficulty.entries.forEach { d ->
                        val selected = difficulty == d
                        FilterChip(
                            selected = selected,
                            onClick = {
                                haptics.tick()
                                difficulty = d
                            },
                            label = { Text(if (isSw) d.labelSw else d.labelEn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = palette.onPrimary
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    val credits = creditsText.toDoubleOrNull()?.coerceIn(0.5, 30.0) ?: 3.0
                    val cw = cwText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: defaultCwWeight
                    onAdd(
                        EstimatorCoursePlan(
                            id = UUID.randomUUID().toString(),
                            courseCode = code.trim().ifBlank { name.trim().take(10).ifBlank { "COURSE" } },
                            courseName = name.trim(),
                            credits = credits,
                            difficulty = difficulty,
                            cwWeight = cw,
                            assessments = TcuGpaCalculator.defaultCourseworkSources()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                modifier = Modifier.testTag("estimator_add_confirm_button")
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
