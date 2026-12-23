package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.GlowingPillProgressBar
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.ModuleIdentitySelectorSection
import com.example.ui.components.TimetableModuleHelper
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.rememberAppHaptics
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActualGpaTab(
    semesters: List<AcademicSemester>,
    selectedSemesterId: String?,
    scale: GradingScaleConfig,
    timetables: List<TimetableItem>,
    isSw: Boolean,
    onSelectSemester: (String?) -> Unit,
    onSemestersChange: (List<AcademicSemester>) -> Unit,
    onScaleChange: (GradingScaleConfig) -> Unit,
    onEditCourseRequest: (AcademicSemester, AcademicCourseRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val haptics = rememberAppHaptics()
    val bottomNavPadding = LocalBottomNavPadding.current
    val cardBorder = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.55f)) else null

    val activeSemester = semesters.firstOrNull { it.id == selectedSemesterId }
    val cumulative = remember(semesters, scale) { GpaEngine.computeCumulative(semesters, scale) }
    val activeSemSummary = remember(activeSemester, scale) {
        activeSemester?.let { GpaEngine.computeSummary(it.courses, scale) }
    }
    var showScaleSheet by remember { mutableStateOf(false) }
    var coursePendingDelete by remember { mutableStateOf<AcademicCourseRecord?>(null) }
    var semesterPendingDelete by remember { mutableStateOf<AcademicSemester?>(null) }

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
            if (activeSemester == null) {
                item(key = "agpa_hero") {
                    ActualGpaHeroCard(
                        title = if (isSw) "CGPA Yako Halisi" else "Cumulative GPA",
                        summary = cumulative,
                        scaleName = scale.name,
                        isSw = isSw
                    )
                }

                // Configurable Grading Scale selector bar
                item(key = "agpa_scale_bar") {
                    Surface(
                        color = palette.cardBackground,
                        shape = RoundedCornerShape(AppRadii.lg),
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics.light()
                                showScaleSheet = true
                            }
                            .testTag("actual_gpa_scale_card")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Surface(
                                color = palette.primary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Tune, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isSw) "Kiwango cha Alama: ${scale.name}" else "Grading Scale: ${scale.name}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = buildString {
                                        append("${scale.bands.size} bands • ${if (isSw) scale.truncationMode.labelSw else scale.truncationMode.labelEn}")
                                        if (scale.enforceMinUePass) {
                                            append(" • Min UE ${CourseworkEngine.fmtNum(scale.minUePassPercent)}%")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = palette.textSecondary)
                        }
                    }
                }

                item(key = "agpa_sem_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isSw) "Mihula & Kumbukumbu" else "Historical Semesters",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text("${semesters.size}", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
                    }
                }

                item(key = "agpa_sem_list") {
                    Surface(
                        color = palette.cardBackground,
                        shape = RoundedCornerShape(AppRadii.lg),
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            semesters.forEachIndexed { idx, sem ->
                                val semSummary = remember(sem.courses, scale) { GpaEngine.computeSummary(sem.courses, scale) }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.light()
                                            onSelectSemester(sem.id)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .testTag("actual_sem_row_${sem.id}")
                                ) {
                                    Surface(
                                        color = palette.primary.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.School, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sem.title, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = buildString {
                                                append("${sem.courses.size} ${if (isSw) "masomo" else "courses"}")
                                                append(" • ${CourseworkEngine.fmtNum(semSummary.totalCredits)} cr")
                                                if (semSummary.missingCreditsCount > 0) {
                                                    append(" • ${semSummary.missingCreditsCount} missing cr")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (semSummary.missingCreditsCount > 0) AppStatusColors.Warning else palette.textSecondary
                                        )
                                    }
                                    Text(
                                        text = if (semSummary.totalCredits > 0.0) GpaEngine.formatGpa(semSummary.gpa, scale.truncationMode) else "—",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = palette.primary
                                    )
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(20.dp))
                                }
                                if (idx < semesters.lastIndex) {
                                    HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.14f), modifier = Modifier.padding(start = 66.dp))
                                }
                            }
                        }
                    }
                }
            } else if (activeSemSummary != null) {
                item(key = "sem_hero_v2") {
                    ActualGpaHeroCard(
                        title = activeSemester.title,
                        summary = activeSemSummary,
                        scaleName = scale.name,
                        isSw = isSw
                    )
                }

                item(key = "sem_actions_v2") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                haptics.light()
                                val uniqueMods = timetables
                                    .filter { it.courseCode.isNotBlank() || it.courseName.isNotBlank() }
                                    .distinctBy { it.courseCode.trim().uppercase().ifBlank { it.courseName.trim().uppercase() } }
                                val existingCodes = activeSemester.courses.map { it.courseCode.trim().uppercase() }.toSet()
                                val toAdd = uniqueMods.mapNotNull { mod ->
                                    val code = mod.courseCode.trim().uppercase()
                                    if (code.isNotBlank() && code in existingCodes) return@mapNotNull null
                                    // Credits intentionally left null so students provide real credit units!
                                    AcademicCourseRecord(
                                        courseCode = mod.courseCode.ifBlank { mod.courseName.take(10) },
                                        courseName = mod.courseName,
                                        credits = null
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
                                    onSemestersChange(semesters.map {
                                        if (it.id == activeSemester.id) it.copy(courses = it.courses + toAdd) else it
                                    })
                                    Toast.makeText(
                                        context,
                                        if (isSw) "Masomo ${toAdd.size} yameingizwa — weka credits zake." else "Imported ${toAdd.size} courses — tap each to enter credits & marks.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("actual_import_timetable_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSw) "Ingiza Ratiba" else "Import Courses", maxLines = 1)
                        }
                        if (semesters.size > 1) {
                            TextButton(onClick = { semesterPendingDelete = activeSemester }) {
                                Text(if (isSw) "Futa Muhula" else "Delete", color = AppStatusColors.Danger)
                            }
                        }
                    }
                }

                if (activeSemester.courses.isEmpty()) {
                    item(key = "sem_empty_v2") {
                        Surface(
                            color = palette.cardBackground,
                            shape = RoundedCornerShape(AppRadii.lg),
                            border = cardBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(Icons.Default.School, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(32.dp))
                                Text(if (isSw) "Hakuna masomo bado" else "No courses in this semester", fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                Text(
                                    text = if (isSw) "Bonyeza + kuongeza somo au tuma kutoka kichupo cha Coursework."
                                    else "Tap Add Course, import from timetable, or send a completed course from the Coursework tab.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                } else {
                    item(key = "sem_courses_v2") {
                        Surface(
                            color = palette.cardBackground,
                            shape = RoundedCornerShape(AppRadii.lg),
                            border = cardBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                activeSemester.courses.forEachIndexed { idx, course ->
                                    val resolved = GpaEngine.resolveCourseGrade(course, scale)
                                    val band = resolved.band
                                    val finalMark = resolved.finalMark
                                    val cwMark = course.resolveCwMarks()
                                    val scaledUe = course.resolveScaledUeMarks()
                                    val missingCredits = course.credits == null || course.credits <= 0.0
                                    val badgeBg = when {
                                        resolved.failedMinUePass -> AppStatusColors.Danger.copy(alpha = 0.14f)
                                        resolved.isLegacyReadOnly -> AppStatusColors.Warning.copy(alpha = 0.14f)
                                        band != null && !missingCredits -> palette.primary.copy(alpha = 0.14f)
                                        else -> palette.surfaceVariant
                                    }
                                    val badgeFg = when {
                                        resolved.failedMinUePass -> AppStatusColors.Danger
                                        resolved.isLegacyReadOnly -> AppStatusColors.Warning
                                        band != null && !missingCredits -> palette.primary
                                        else -> palette.textSecondary
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                haptics.light()
                                                onEditCourseRequest(activeSemester, course)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                            .testTag("actual_course_row_${course.id}")
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = course.courseCode.ifBlank { course.courseName.ifBlank { "Course" } },
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    if (missingCredits) {
                                                        append(if (isSw) "Weka credits" else "Add credits")
                                                    } else {
                                                        append("${CourseworkEngine.fmtNum(course.credits!!)} cr")
                                                    }
                                                    when {
                                                        cwMark != null && scaledUe != null && finalMark != null -> {
                                                            append(" • CW ${CourseworkEngine.fmtNum(cwMark)} + UE ${CourseworkEngine.fmtNum(scaledUe)} = ${CourseworkEngine.fmtNum(finalMark)}")
                                                        }
                                                        finalMark != null -> {
                                                            append(" • ${CourseworkEngine.fmtNum(finalMark)}/100")
                                                        }
                                                        resolved.isLegacyReadOnly -> {
                                                            append(" • ${if (isSw) "Daraja la zamani (weka CW & UE)" else "Legacy grade — add CW & UE"}")
                                                        }
                                                        else -> {
                                                            append(" • ${if (isSw) "Alama hazipo" else "Marks pending"}")
                                                        }
                                                    }
                                                    if (resolved.failedMinUePass) {
                                                        append(" • ${if (isSw) "UE chini ya ${CourseworkEngine.fmtNum(scale.minUePassPercent)}%" else "Below UE pass"}")
                                                    }
                                                    band?.gradePoint?.let { gp ->
                                                        append(" • ${CourseworkEngine.fmtNum(gp)} pts")
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    resolved.failedMinUePass -> AppStatusColors.Danger
                                                    missingCredits -> AppStatusColors.Warning
                                                    else -> palette.textSecondary
                                                },
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = badgeBg,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = band?.label ?: "—",
                                                fontWeight = FontWeight.ExtraBold,
                                                color = badgeFg,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                haptics.warning()
                                                coursePendingDelete = course
                                            }
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    if (idx < activeSemester.courses.lastIndex) {
                                        HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.14f), modifier = Modifier.padding(start = 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScaleSheet) {
        GradingScaleEditorSheet(
            currentScale = scale,
            isSw = isSw,
            onSave = { nextScale ->
                haptics.mediumSave()
                onScaleChange(nextScale)
                showScaleSheet = false
            },
            onDismiss = {
                haptics.back()
                showScaleSheet = false
            }
        )
    }

    coursePendingDelete?.let { target ->
        ConfirmDeleteDialog(
            title = if (isSw) "Futa somo?" else "Delete course?",
            body = "${target.courseCode} ${target.courseName}".trim(),
            onConfirm = {
                if (activeSemester != null) {
                    onSemestersChange(semesters.map {
                        if (it.id == activeSemester.id) it.copy(courses = it.courses.filterNot { c -> c.id == target.id }) else it
                    })
                }
                coursePendingDelete = null
            },
            onDismiss = { coursePendingDelete = null }
        )
    }

    semesterPendingDelete?.let { target ->
        ConfirmDeleteDialog(
            title = if (isSw) "Futa muhula?" else "Delete semester?",
            body = "${target.title} (${target.courses.size} courses)",
            onConfirm = {
                onSemestersChange(semesters.filterNot { it.id == target.id })
                onSelectSemester(null)
                semesterPendingDelete = null
            },
            onDismiss = { semesterPendingDelete = null }
        )
    }
}

@Composable
private fun ActualGpaHeroCard(
    title: String,
    summary: ComputedGpaSummary,
    scaleName: String,
    isSw: Boolean
) {
    val palette = LocalTimeThemePalette.current
    val hasData = summary.totalCredits > 0.0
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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = palette.onPrimaryContainer.copy(alpha = 0.85f))
                if (summary.classification != null) {
                    Surface(color = palette.primary, shape = RoundedCornerShape(AppRadii.full)) {
                        Text(
                            text = summary.classification,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (hasData) GpaEngine.formatGpa(summary.gpa, summary.truncationMode) else "—",
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.onPrimaryContainer
                )
                Text(
                    text = "/ ${CourseworkEngine.fmtNum(summary.maxGradePoint)}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onPrimaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            GlowingPillProgressBar(
                progress = if (hasData && summary.maxGradePoint > 0.0) (summary.gpa / summary.maxGradePoint).toFloat().coerceIn(0f, 1f) else 0f,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = buildString {
                    append(scaleName)
                    if (hasData) append(" • ${CourseworkEngine.fmtNum(summary.totalCredits)} cr counted")
                    if (summary.missingCreditsCount > 0) append(" • ${summary.missingCreditsCount} skipped (no credits)")
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.onPrimaryContainer.copy(alpha = 0.82f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradingScaleEditorSheet(
    currentScale: GradingScaleConfig,
    isSw: Boolean,
    onSave: (GradingScaleConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val haptics = rememberAppHaptics()

    var workingPreset by remember { mutableStateOf(currentScale.preset) }
    var name by remember { mutableStateOf(currentScale.name) }
    var maxGpText by remember { mutableStateOf(CourseworkEngine.fmtNum(currentScale.maxGradePoint)) }
    var truncMode by remember { mutableStateOf(currentScale.truncationMode) }
    var bands by remember { mutableStateOf(currentScale.bands) }
    var enforceMinUePass by remember { mutableStateOf(currentScale.enforceMinUePass) }
    var minUePassText by remember { mutableStateOf(CourseworkEngine.fmtNum(currentScale.minUePassPercent)) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isSw) "Kiwango cha Alama cha Chuo" else "University Grading Scale",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GradingScalePreset.entries, key = { it.name }) { preset ->
                    FilterChip(
                        selected = workingPreset == preset,
                        onClick = {
                            haptics.light()
                            val template = GradingScaleConfig.forPreset(preset)
                            workingPreset = preset
                            name = template.name
                            maxGpText = CourseworkEngine.fmtNum(template.maxGradePoint)
                            truncMode = template.truncationMode
                            bands = template.bands
                        },
                        label = { Text(if (isSw) preset.labelSw else preset.labelEn, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.primary,
                            selectedLabelColor = palette.onPrimary
                        )
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isSw) "Jina la kiwango" else "Scale Name") },
                    singleLine = true,
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = maxGpText,
                    onValueChange = { maxGpText = it },
                    label = { Text("Max GP") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.weight(0.7f)
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TruncationMode.entries, key = { it.name }) { mode ->
                    FilterChip(
                        selected = truncMode == mode,
                        onClick = {
                            haptics.light()
                            truncMode = mode
                        },
                        label = { Text(if (isSw) mode.labelSw else mode.labelEn, fontSize = 11.sp) }
                    )
                }
            }

            Surface(
                color = palette.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(AppRadii.md),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSw) "Sheria ya Chini ya UE" else "Minimum UE Pass Rule",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (isSw) "Kama UE % iko chini ya kiwango hiki, daraja linakuwa Fail/Supp."
                                else "If UE % falls below this threshold, grade becomes Fail/Supp even if total looks passing.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = enforceMinUePass,
                            onCheckedChange = {
                                haptics.soft()
                                enforceMinUePass = it
                            },
                            modifier = Modifier.testTag("scale_min_ue_switch")
                        )
                    }
                    if (enforceMinUePass) {
                        val parsedUe = minUePassText.trim().toDoubleOrNull()
                        val ueErr = parsedUe == null || parsedUe !in 0.0..100.0
                        OutlinedTextField(
                            value = minUePassText,
                            onValueChange = { minUePassText = it },
                            label = { Text(if (isSw) "Kiwango cha chini cha UE %" else "Minimum UE Pass % (0–100)") },
                            isError = ueErr,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("scale_min_ue_percent_input")
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.14f))

            bands.forEach { band ->
                key(band.id) {
                    var labelText by remember(band.id) { mutableStateOf(band.label) }
                    var minText by remember(band.id) { mutableStateOf(CourseworkEngine.fmtNum(band.minPercent)) }
                    var maxText by remember(band.id) { mutableStateOf(CourseworkEngine.fmtNum(band.maxPercent)) }
                    var gpText by remember(band.id) { mutableStateOf(band.gradePoint?.let { CourseworkEngine.fmtNum(it) }.orEmpty()) }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = labelText,
                            onValueChange = {
                                labelText = it
                                workingPreset = GradingScalePreset.CUSTOM
                                bands = bands.map { b -> if (b.id == band.id) b.copy(label = it) else b }
                            },
                            label = { Text("Grade") },
                            singleLine = true,
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.weight(0.9f)
                        )
                        OutlinedTextField(
                            value = minText,
                            onValueChange = { raw ->
                                minText = raw
                                workingPreset = GradingScalePreset.CUSTOM
                                raw.toDoubleOrNull()?.let { v ->
                                    bands = bands.map { b -> if (b.id == band.id) b.copy(minPercent = v) else b }
                                }
                            },
                            label = { Text("Min %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxText,
                            onValueChange = { raw ->
                                maxText = raw
                                workingPreset = GradingScalePreset.CUSTOM
                                raw.toDoubleOrNull()?.let { v ->
                                    bands = bands.map { b -> if (b.id == band.id) b.copy(maxPercent = v) else b }
                                }
                            },
                            label = { Text("Max %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = gpText,
                            onValueChange = { raw ->
                                gpText = raw
                                workingPreset = GradingScalePreset.CUSTOM
                                raw.toDoubleOrNull()?.let { v ->
                                    bands = bands.map { b -> if (b.id == band.id) b.copy(gradePoint = v) else b }
                                }
                            },
                            label = { Text("GP") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.weight(0.85f)
                        )
                        IconButton(
                            onClick = {
                                haptics.warning()
                                workingPreset = GradingScalePreset.CUSTOM
                                bands = bands.filterNot { it.id == band.id }
                            }
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete band", tint = AppStatusColors.Danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    haptics.light()
                    workingPreset = GradingScalePreset.CUSTOM
                    bands = bands + GradeBand(label = "New", minPercent = 0.0, maxPercent = 0.0, gradePoint = 0.0)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isSw) "Ongeza Daraja" else "Add Grade Band")
            }

            Button(
                onClick = {
                    val maxGp = maxGpText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 5.0
                    val degreeClasses = if (workingPreset == GradingScalePreset.TCU_5) {
                        GradingScaleConfig.tcu5Default().degreeClasses
                    } else if (workingPreset == GradingScalePreset.SCALE_4) {
                        GradingScaleConfig.scale4Default().degreeClasses
                    } else emptyList()
                    val minUePct = minUePassText.trim().toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 40.0
                    onSave(
                        GradingScaleConfig(
                            id = currentScale.id,
                            name = name.trim().ifBlank { "Custom Scale" },
                            preset = workingPreset,
                            maxGradePoint = maxGp,
                            truncationMode = truncMode,
                            bands = bands.filter { it.label.isNotBlank() },
                            degreeClasses = degreeClasses,
                            enforceMinUePass = enforceMinUePass,
                            minUePassPercent = minUePct
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                modifier = Modifier.fillMaxWidth().testTag("save_grading_scale_button")
            ) {
                Text(if (isSw) "Hifadhi Kiwango" else "Save Grading Scale", color = palette.onPrimary)
            }
        }
    }
}

@Composable
fun EditAcademicCourseDialog(
    existing: AcademicCourseRecord?,
    scale: GradingScaleConfig,
    timetables: List<TimetableItem>,
    existingCourses: List<AcademicCourseRecord>,
    streamLabel: String,
    isSw: Boolean,
    onSave: (AcademicCourseRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val haptics = rememberAppHaptics()

    var code by remember(existing) { mutableStateOf(existing?.courseCode.orEmpty()) }
    var name by remember(existing) { mutableStateOf(existing?.courseName.orEmpty()) }
    var customEntryMode by remember(existing, timetables) { mutableStateOf(timetables.isEmpty()) }
    val addedKeys = remember(existingCourses, existing?.id) {
        existingCourses.filter { it.id != existing?.id }
            .map { TimetableModuleHelper.normalizeKey(it.courseCode, it.courseName) }
            .toSet()
    }
    // NEVER prefill 3.0 — leave blank for new courses so students enter real credit units
    var creditsText by remember(existing) { mutableStateOf(existing?.credits?.let { CourseworkEngine.fmtNum(it) }.orEmpty()) }

    val linkedCw = existing?.coursework?.takeIf { it.components.isNotEmpty() }
    val linkedCwEarned = remember(linkedCw) {
        linkedCw?.let { CourseworkEngine.evaluate(it).earnedCwMarks }
    }

    var maxCwText by remember(existing) {
        mutableStateOf(CourseworkEngine.fmtNum(existing?.effectiveMaxCw() ?: 40.0))
    }
    var maxUeText by remember(existing) {
        mutableStateOf(CourseworkEngine.fmtNum(existing?.effectiveMaxUe() ?: 60.0))
    }
    var manualCwText by remember(existing) {
        mutableStateOf(existing?.manualCwMarks?.let { CourseworkEngine.fmtNum(it) }.orEmpty())
    }
    var uePctText by remember(existing) {
        mutableStateOf(existing?.resolveUePercent()?.let { CourseworkEngine.fmtNum(it) }.orEmpty())
    }

    val maxCwVal = maxCwText.trim().toDoubleOrNull()
    val maxUeVal = maxUeText.trim().toDoubleOrNull()
    val splitValid = maxCwVal != null && maxUeVal != null && maxCwVal > 0.0 && maxUeVal >= 0.0 &&
        kotlin.math.abs((maxCwVal + maxUeVal) - 100.0) <= 0.05
    val effectiveMaxCw = linkedCw?.maxCwMarks ?: (maxCwVal?.coerceIn(0.0, 100.0) ?: 40.0)
    val effectiveMaxUe = linkedCw?.maxUeMarks ?: (maxUeVal?.coerceIn(0.0, 100.0) ?: 60.0)

    val creditsError = creditsText.isNotBlank() && (creditsText.toDoubleOrNull() == null || creditsText.toDouble() <= 0.0)
    val cwError = linkedCw == null && manualCwText.isNotBlank() && (
        manualCwText.toDoubleOrNull() == null ||
            manualCwText.toDouble() < 0.0 ||
            manualCwText.toDouble() > effectiveMaxCw + 1e-4
        )
    val uePctError = uePctText.isNotBlank() && (
        uePctText.toDoubleOrNull() == null ||
            uePctText.toDouble() !in 0.0..100.0
        )

    val previewCourse = AcademicCourseRecord(
        id = existing?.id ?: "preview",
        courseCode = code.trim(),
        courseName = name.trim(),
        credits = creditsText.trim().toDoubleOrNull()?.takeIf { it > 0.0 },
        coursework = linkedCw,
        directFinalMark = null,
        legacyGradeLabel = existing?.legacyGradeLabel,
        maxCwMarks = effectiveMaxCw,
        maxUeMarks = effectiveMaxUe,
        manualCwMarks = if (linkedCw == null && !cwError) manualCwText.trim().toDoubleOrNull() else null,
        ueScorePercent = if (!uePctError) uePctText.trim().toDoubleOrNull() else null
    )
    val previewResolved = GpaEngine.resolveCourseGrade(previewCourse, scale)
    val previewScaledUe = if (!uePctError) previewCourse.resolveScaledUeMarks() else null
    val previewUePct = if (!uePctError) previewCourse.resolveUePercent() else null
    val previewCw = previewCourse.resolveCwMarks()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(
                text = if (existing == null) (if (isSw) "Ongeza Somo" else "Add Course")
                else (if (isSw) "Hariri Somo" else "Edit Course"),
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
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
                OutlinedTextField(
                    value = creditsText,
                    onValueChange = { creditsText = it },
                    label = { Text(if (isSw) "Credit Units (mf. 3, 4, 6)" else "Credit Units (required for GPA)") },
                    supportingText = {
                        Text(
                            if (isSw) "Uzito wa somo kwenye GPA (kutoka course outline)."
                            else "How much this course weighs in GPA (see your course outline)."
                        )
                    },
                    isError = creditsError,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("actual_course_credits_input")
                )

                // CW / UE split rule (read-only when linked to itemized coursework)
                if (linkedCw == null) {
                    Text(
                        text = if (isSw) "Mpangilio wa CW / UE" else "CW / UE Split Rule",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(40.0 to 60.0, 50.0 to 50.0, 30.0 to 70.0), key = { it.first }) { (cw, ue) ->
                            val selected = kotlin.math.abs(effectiveMaxCw - cw) < 0.01 && kotlin.math.abs(effectiveMaxUe - ue) < 0.01
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    haptics.confirm()
                                    maxCwText = CourseworkEngine.fmtNum(cw)
                                    maxUeText = CourseworkEngine.fmtNum(ue)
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
                                maxCwText = raw
                                raw.trim().toDoubleOrNull()?.let { v ->
                                    if (v in 0.0..100.0) maxUeText = CourseworkEngine.fmtNum(100.0 - v)
                                }
                            },
                            label = { Text("Max CW") },
                            isError = !splitValid,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxUeText,
                            onValueChange = { maxUeText = it },
                            label = { Text("Max UE") },
                            isError = !splitValid,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Coursework marks (read-only if linked to itemized coursework assessments)
                if (linkedCw != null && linkedCwEarned != null) {
                    Surface(
                        color = palette.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isSw) "Alama za CW (kutoka Coursework)" else "CW Marks (from Coursework tab)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                Text(
                                    text = "${linkedCw.components.size} ${if (isSw) "vipengele" else "assessments"} • ${CourseworkEngine.fmtNum(linkedCw.maxCwMarks)}/${CourseworkEngine.fmtNum(linkedCw.maxUeMarks)} split",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary.copy(alpha = 0.8f)
                                )
                            }
                            Text(
                                text = "${CourseworkEngine.fmtNum(linkedCwEarned)} / ${CourseworkEngine.fmtNum(linkedCw.maxCwMarks)}",
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = manualCwText,
                        onValueChange = { manualCwText = it },
                        label = {
                            Text(
                                if (isSw) "Alama za CW (0–${CourseworkEngine.fmtNum(effectiveMaxCw)})"
                                else "CW Marks (out of ${CourseworkEngine.fmtNum(effectiveMaxCw)})"
                            )
                        },
                        isError = cwError,
                        supportingText = if (cwError) {
                            { Text(if (isSw) "Weka kati ya 0 na ${CourseworkEngine.fmtNum(effectiveMaxCw)}." else "Must be between 0 and ${CourseworkEngine.fmtNum(effectiveMaxCw)}.") }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("actual_course_cw_input")
                    )
                }

                // UE Score % (0–100) — auto-scaled by split rule
                OutlinedTextField(
                    value = uePctText,
                    onValueChange = { uePctText = it },
                    label = { Text(if (isSw) "Alama za UE % (0–100)" else "UE Score % (0–100)") },
                    placeholder = { Text(if (isSw) "mf. 80" else "e.g. 80") },
                    isError = uePctError,
                    supportingText = if (uePctError) {
                        { Text(if (isSw) "Weka kati ya 0 na 100." else "Enter a value between 0 and 100.") }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("actual_course_ue_pct_input")
                )

                if (previewUePct != null && previewScaledUe != null) {
                    Surface(
                        color = palette.primary.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${if (isSw) "UE iliyokokotolewa" else "Auto-scaled UE"}: ${CourseworkEngine.fmtNum(previewUePct)}% × ${CourseworkEngine.fmtNum(effectiveMaxUe)} = ${CourseworkEngine.fmtNum(previewScaledUe)} / ${CourseworkEngine.fmtNum(effectiveMaxUe)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Strictly read-only auto-derived Grade Preview (ZERO manual grade entry!)
                val previewBand = previewResolved.band
                when {
                    previewResolved.finalMark != null && previewBand != null -> {
                        val isFail = previewResolved.failedMinUePass
                        val previewBg = if (isFail) AppStatusColors.Danger.copy(alpha = 0.14f) else palette.primary.copy(alpha = 0.12f)
                        val previewFg = if (isFail) AppStatusColors.Danger else palette.primary
                        Surface(
                            color = previewBg,
                            shape = RoundedCornerShape(AppRadii.sm),
                            modifier = Modifier.fillMaxWidth().testTag("actual_course_auto_grade_preview")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = if (previewCw != null && previewScaledUe != null) {
                                        "CW ${CourseworkEngine.fmtNum(previewCw)} + UE ${CourseworkEngine.fmtNum(previewScaledUe)} = ${CourseworkEngine.fmtNum(previewResolved.finalMark)} / 100"
                                    } else {
                                        "${if (isSw) "Alama ya mwisho" else "Final mark"}: ${CourseworkEngine.fmtNum(previewResolved.finalMark)} / 100"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${if (isSw) "Daraja la kiotomatiki" else "Auto grade"} (${scale.name}): ${previewBand.label} (${CourseworkEngine.fmtNum(previewBand.gradePoint ?: 0.0)} pts)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = previewFg
                                )
                                if (isFail) {
                                    Text(
                                        text = if (isSw) "UE iko chini ya kiwango cha kufaulu (${CourseworkEngine.fmtNum(scale.minUePassPercent)}%) → Fail/Supp."
                                        else "Below min UE pass (${CourseworkEngine.fmtNum(scale.minUePassPercent)}%) → Fail/Supp.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppStatusColors.Danger
                                    )
                                }
                            }
                        }
                    }
                    previewResolved.isLegacyReadOnly && previewBand != null -> {
                        Surface(
                            color = AppStatusColors.Warning.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(AppRadii.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isSw) "Daraja la zamani (kusoma tu): ${previewBand.label}. Weka alama za CW na UE % ili kuhesabu upya kiotomatiki."
                                else "Legacy grade (read-only): ${previewBand.label}. Enter CW & UE % above to calculate automatically.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = if (isSw) "Daraja litakokotolewa kiotomatiki baada ya kuweka alama za CW na UE %."
                            else "Grade calculates automatically once both CW and UE % are entered.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (creditsError || cwError || uePctError || (linkedCw == null && !splitValid)) {
                        haptics.warning()
                        return@Button
                    }
                    haptics.mediumSave()
                    val cleanCredits = creditsText.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                    val cleanCw = if (linkedCw == null) manualCwText.trim().toDoubleOrNull()?.takeIf { it in 0.0..effectiveMaxCw } else null
                    val cleanUePct = uePctText.trim().toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
                    val updatedCwLink = linkedCw?.copy(
                        ueScorePercent = cleanUePct,
                        ueObtainedMarks = null
                    )
                    val hasBoth = (linkedCw != null || cleanCw != null) && cleanUePct != null
                    onSave(
                        AcademicCourseRecord(
                            id = existing?.id ?: UUID.randomUUID().toString(),
                            courseCode = code.trim().ifBlank { name.trim().take(10).ifBlank { "COURSE" } },
                            courseName = name.trim(),
                            credits = cleanCredits,
                            coursework = updatedCwLink,
                            directFinalMark = null,
                            legacyGradeLabel = if (hasBoth) null else existing?.legacyGradeLabel,
                            maxCwMarks = effectiveMaxCw,
                            maxUeMarks = effectiveMaxUe,
                            manualCwMarks = cleanCw,
                            ueScorePercent = cleanUePct
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                modifier = Modifier.testTag("actual_course_save_button")
            ) {
                Text(if (isSw) "Hifadhi" else "Save", color = palette.onPrimary)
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
