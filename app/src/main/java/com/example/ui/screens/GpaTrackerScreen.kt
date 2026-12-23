package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AcademicPrefs
import com.example.domain.*
import com.example.ui.MainViewModel
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.rememberAppHaptics
import java.util.UUID

private enum class AcademicTab(val labelEn: String, val labelSw: String) {
    COURSEWORK("Coursework", "Coursework"),
    ACTUAL_GPA("Actual GPA", "Actual GPA"),
    ESTIMATOR("Estimator", "Estimator")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GpaTrackerScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val bottomNavPadding = LocalBottomNavPadding.current
    val haptics = rememberAppHaptics()

    val profile by viewModel.userProfile.collectAsState()
    val timetables by viewModel.allTimetables.collectAsState()
    val isSw = profile.language.equals("sw", ignoreCase = true)

    var activeTab by remember { mutableStateOf(AcademicTab.COURSEWORK) }

    // Unified persisted state (auto-migrated non-destructively from legacy GpaTrackerPrefs)
    var courseworkRecords by remember { mutableStateOf(AcademicPrefs.loadCourseworkRecords(context)) }
    var gradingScale by remember { mutableStateOf(AcademicPrefs.loadGradingScale(context)) }
    var semesters by remember { mutableStateOf(AcademicPrefs.loadSemesters(context)) }
    var selectedSemesterId by remember { mutableStateOf<String?>(null) }

    var estimatorSubjects by remember { mutableStateOf(AcademicPrefs.loadEstimatorSubjects(context)) }
    var estimatorTargetGpa by remember { mutableStateOf(AcademicPrefs.loadEstimatorTargetGpa(context)) }
    var estimatorStrategy by remember { mutableStateOf(AcademicPrefs.loadEstimatorStrategy(context)) }
    var estimatorIncludeCgpa by remember { mutableStateOf(AcademicPrefs.loadEstimatorIncludeCgpa(context)) }
    var estimatorMinUe by remember { mutableStateOf(AcademicPrefs.loadEstimatorMinUe(context)) }

    // Dialog states
    var showAddCourseworkDialog by remember { mutableStateOf(false) }
    var showAddSemesterDialog by remember { mutableStateOf(false) }
    var showEditCourseDialog by remember { mutableStateOf(false) }
    var editingCourse by remember { mutableStateOf<AcademicCourseRecord?>(null) }
    var showAddEstimatorDialog by remember { mutableStateOf(false) }
    var requestedCwExpandId by remember { mutableStateOf<String?>(null) }
    val streamLabel = profile.stream.ifBlank { profile.course }

    val activeSemester = if (activeTab == AcademicTab.ACTUAL_GPA) {
        semesters.firstOrNull { it.id == selectedSemesterId }
    } else null
    val cumulativeSummary = remember(semesters, gradingScale) {
        GpaEngine.computeCumulative(semesters, gradingScale)
    }

    fun persistCoursework(next: List<CourseworkRecord>) {
        courseworkRecords = next
        AcademicPrefs.saveCourseworkRecords(context, next)
    }

    fun persistSemesters(next: List<AcademicSemester>) {
        semesters = next
        AcademicPrefs.saveSemesters(context, next)
    }

    fun persistScale(next: GradingScaleConfig) {
        gradingScale = next
        AcademicPrefs.saveGradingScale(context, next)
    }

    BackHandler(enabled = activeSemester != null || activeTab != AcademicTab.COURSEWORK) {
        haptics.back()
        when {
            activeSemester != null -> selectedSemesterId = null
            else -> activeTab = AcademicTab.COURSEWORK
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    if (activeSemester != null) {
                        IconButton(onClick = {
                            haptics.back()
                            selectedSemesterId = null
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isSw) "Rudi" else "Back",
                                tint = palette.primary
                            )
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            text = activeSemester?.title ?: if (isSw) "GPA & Coursework" else "GPA Tracker",
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (activeTab) {
                                AcademicTab.COURSEWORK -> if (isSw) "Alama za Coursework • Bila Madaraja" else "Weighted Coursework • Numeric Only"
                                AcademicTab.ACTUAL_GPA -> "${gradingScale.name} • ${if (isSw) "Hesabu Halisi" else "Actual Records"}"
                                AcademicTab.ESTIMATOR -> if (isSw) "Mpangilio wa Lengo • Mikakati 3" else "Target Planner • 3 Strategies"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    haptics.light()
                    when (activeTab) {
                        AcademicTab.COURSEWORK -> showAddCourseworkDialog = true
                        AcademicTab.ACTUAL_GPA -> {
                            if (activeSemester == null) {
                                showAddSemesterDialog = true
                            } else {
                                editingCourse = null
                                showEditCourseDialog = true
                            }
                        }
                        AcademicTab.ESTIMATOR -> showAddEstimatorDialog = true
                    }
                },
                containerColor = palette.primary,
                contentColor = palette.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = {
                    Text(
                        text = when {
                            activeTab == AcademicTab.COURSEWORK -> if (isSw) "Ongeza Somo" else "Add Course"
                            activeTab == AcademicTab.ACTUAL_GPA && activeSemester == null -> if (isSw) "Muhula Mpya" else "New Semester"
                            activeTab == AcademicTab.ACTUAL_GPA -> if (isSw) "Ongeza Somo" else "Add Course"
                            else -> if (isSw) "Ongeza Somo" else "Add Subject"
                        }
                    )
                },
                modifier = Modifier
                    .padding(bottom = bottomNavPadding)
                    .testTag("gpa_primary_fab")
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (activeSemester == null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    Surface(
                        color = palette.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(AppRadii.full),
                        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .testTag("academic_three_tabs")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AcademicTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                Surface(
                                    color = if (selected) palette.primary else Color.Transparent,
                                    shape = RoundedCornerShape(AppRadii.full),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(AppRadii.full))
                                        .clickable {
                                            if (!selected) {
                                                haptics.light()
                                                activeTab = tab
                                            }
                                        }
                                        .testTag("gpa_tab_${tab.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)) {
                                        Text(
                                            text = if (isSw) tab.labelSw else tab.labelEn,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (selected) palette.onPrimary else palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (activeTab) {
                AcademicTab.COURSEWORK -> CourseworkCalculatorTab(
                    records = courseworkRecords,
                    timetables = timetables,
                    streamLabel = streamLabel,
                    requestedExpandId = requestedCwExpandId,
                    onConsumeExpandId = { requestedCwExpandId = null },
                    isSw = isSw,
                    onRecordsChange = ::persistCoursework,
                    onSendToActualGpa = { cw ->
                        val targetSem = semesters.firstOrNull { it.id == selectedSemesterId }
                            ?: semesters.lastOrNull()
                            ?: AcademicSemester(id = "sem_1", title = "Year 1 • Semester 1")
                        val existingSemList = if (semesters.isEmpty()) listOf(targetSem) else semesters
                        val normCode = cw.courseCode.trim().uppercase()
                        val updatedSemesters = existingSemList.map { sem ->
                            if (sem.id != targetSem.id) sem else {
                                val match = sem.courses.firstOrNull { it.courseCode.trim().uppercase() == normCode && normCode.isNotEmpty() }
                                val uePct = cw.resolvedUePercent()
                                val hasBoth = cw.components.isNotEmpty() && uePct != null
                                val nextCourses = if (match != null) {
                                    sem.courses.map {
                                        if (it.id == match.id) it.copy(
                                            coursework = cw,
                                            directFinalMark = null,
                                            maxCwMarks = cw.maxCwMarks,
                                            maxUeMarks = cw.maxUeMarks,
                                            manualCwMarks = null,
                                            ueScorePercent = uePct,
                                            legacyGradeLabel = if (hasBoth) null else it.legacyGradeLabel
                                        ) else it
                                    }
                                } else {
                                    sem.courses + AcademicCourseRecord(
                                        courseCode = cw.courseCode,
                                        courseName = cw.courseName,
                                        credits = null, // explicit — student enters real credits
                                        coursework = cw,
                                        maxCwMarks = cw.maxCwMarks,
                                        maxUeMarks = cw.maxUeMarks,
                                        ueScorePercent = uePct
                                    )
                                }
                                sem.copy(courses = nextCourses)
                            }
                        }
                        persistSemesters(updatedSemesters)
                        selectedSemesterId = targetSem.id
                        activeTab = AcademicTab.ACTUAL_GPA
                        Toast.makeText(
                            context,
                            if (isSw) "${cw.courseCode} imetumwa kwenye ${targetSem.title}. Weka credit units."
                            else "${cw.courseCode} sent to ${targetSem.title}. Confirm credit units to include in GPA.",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    onRequestAddRecord = { showAddCourseworkDialog = true },
                    modifier = Modifier.weight(1f)
                )

                AcademicTab.ACTUAL_GPA -> ActualGpaTab(
                    semesters = semesters,
                    selectedSemesterId = selectedSemesterId,
                    scale = gradingScale,
                    timetables = timetables,
                    isSw = isSw,
                    onSelectSemester = { selectedSemesterId = it },
                    onSemestersChange = ::persistSemesters,
                    onScaleChange = ::persistScale,
                    onEditCourseRequest = { _, course ->
                        editingCourse = course
                        showEditCourseDialog = true
                    },
                    modifier = Modifier.weight(1f)
                )

                AcademicTab.ESTIMATOR -> IntelligentEstimatorTab(
                    subjects = estimatorSubjects,
                    targetGpa = estimatorTargetGpa,
                    strategy = estimatorStrategy,
                    includeCgpa = estimatorIncludeCgpa,
                    enforceMinUe = estimatorMinUe,
                    scale = gradingScale,
                    cumulativeSummary = cumulativeSummary,
                    courseworkRecords = courseworkRecords,
                    timetables = timetables,
                    isSw = isSw,
                    onSubjectsChange = { next ->
                        estimatorSubjects = next
                        AcademicPrefs.saveEstimatorSubjects(context, next)
                    },
                    onTargetGpaChange = { next ->
                        estimatorTargetGpa = next
                        AcademicPrefs.saveEstimatorTargetGpa(context, next)
                    },
                    onStrategyChange = { next ->
                        estimatorStrategy = next
                        AcademicPrefs.saveEstimatorStrategy(context, next)
                    },
                    onIncludeCgpaChange = { next ->
                        estimatorIncludeCgpa = next
                        AcademicPrefs.saveEstimatorIncludeCgpa(context, next)
                    },
                    onEnforceMinUeChange = { next ->
                        estimatorMinUe = next
                        AcademicPrefs.saveEstimatorMinUe(context, next)
                    },
                    onRequestAddSubject = { showAddEstimatorDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showAddCourseworkDialog) {
        AddCourseworkDialog(
            timetables = timetables,
            existingRecords = courseworkRecords,
            streamLabel = streamLabel,
            isSw = isSw,
            onAdd = { record ->
                persistCoursework(courseworkRecords + record)
                requestedCwExpandId = record.id
                showAddCourseworkDialog = false
            },
            onDismiss = { showAddCourseworkDialog = false }
        )
    }

    if (showAddSemesterDialog) {
        var title by remember { mutableStateOf("Year ${(semesters.size / 2) + 1} • Semester ${(semesters.size % 2) + 1}") }
        AlertDialog(
            onDismissRequest = { showAddSemesterDialog = false },
            containerColor = palette.surface,
            title = { Text(if (isSw) "Muhula Mpya" else "New Semester", color = palette.textPrimary) },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isSw) "Jina la muhula" else "Semester name") },
                    singleLine = true,
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.mediumSave()
                        val newSem = AcademicSemester(
                            id = UUID.randomUUID().toString(),
                            title = title.trim().ifBlank { "Semester ${semesters.size + 1}" }
                        )
                        persistSemesters(semesters + newSem)
                        selectedSemesterId = newSem.id
                        showAddSemesterDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(if (isSw) "Unda" else "Create", color = palette.onPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    haptics.back()
                    showAddSemesterDialog = false
                }) {
                    Text(if (isSw) "Ghairi" else "Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    if (showEditCourseDialog && activeSemester != null) {
        EditAcademicCourseDialog(
            existing = editingCourse,
            scale = gradingScale,
            timetables = timetables,
            existingCourses = activeSemester.courses,
            streamLabel = streamLabel,
            isSw = isSw,
            onSave = { saved ->
                persistSemesters(
                    semesters.map { sem ->
                        if (sem.id != activeSemester.id) sem else {
                            val updated = if (editingCourse == null) {
                                sem.courses + saved
                            } else {
                                sem.courses.map { if (it.id == editingCourse!!.id) saved else it }
                            }
                            sem.copy(courses = updated)
                        }
                    }
                )
                showEditCourseDialog = false
            },
            onDismiss = { showEditCourseDialog = false }
        )
    }

    if (showAddEstimatorDialog) {
        AddEstimatorSubjectDialog(
            timetables = timetables,
            existingSubjects = estimatorSubjects,
            streamLabel = streamLabel,
            isSw = isSw,
            onAdd = { subj ->
                val updated = estimatorSubjects + subj
                estimatorSubjects = updated
                AcademicPrefs.saveEstimatorSubjects(context, updated)
                showAddEstimatorDialog = false
            },
            onDismiss = { showAddEstimatorDialog = false }
        )
    }
}
