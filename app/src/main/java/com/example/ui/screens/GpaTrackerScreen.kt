package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GpaTrackerPrefs
import com.example.domain.*
import com.example.ui.MainViewModel
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.GlowingPillProgressBar
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import java.util.UUID

private enum class GpaTrackerTab { CALCULATOR, ESTIMATOR }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GpaTrackerScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val bottomNavPadding = LocalBottomNavPadding.current
    val profile by viewModel.userProfile.collectAsState()
    val timetables by viewModel.allTimetables.collectAsState()
    val isSw = profile.language.equals("sw", ignoreCase = true)

    val gpaHaptics = com.example.ui.theme.rememberAppHaptics()
    var activeTab by remember { mutableStateOf(GpaTrackerTab.CALCULATOR) }
    var semesters by remember { mutableStateOf(GpaTrackerPrefs.loadSemesters(context)) }
    var defaultCwWeight by remember { mutableStateOf(GpaTrackerPrefs.loadDefaultCwWeight(context)) }
    var selectedSemesterId by remember { mutableStateOf<String?>(null) }

    // Smart GPA Estimator persisted state
    var estimatorCourses by remember { mutableStateOf(GpaTrackerPrefs.loadEstimatorCourses(context)) }
    var estimatorTargetGpa by remember { mutableStateOf(GpaTrackerPrefs.loadEstimatorTargetGpa(context)) }
    var estimatorIncludeCgpa by remember { mutableStateOf(GpaTrackerPrefs.loadEstimatorIncludeCurrentCgpa(context)) }
    var estimatorMinUePass by remember { mutableStateOf(GpaTrackerPrefs.loadEstimatorMinUePass(context)) }

    var showAddSemesterDialog by remember { mutableStateOf(false) }
    var showCourseDialog by remember { mutableStateOf(false) }
    var showAddEstimatorCourseDialog by remember { mutableStateOf(false) }
    var editingCourse by remember { mutableStateOf<GpaCourseEntry?>(null) }
    var coursePendingDelete by remember { mutableStateOf<GpaCourseEntry?>(null) }
    var semesterPendingDelete by remember { mutableStateOf<GpaSemester?>(null) }
    var showScaleSheet by remember { mutableStateOf(false) }

    fun persist(next: List<GpaSemester>) {
        semesters = next
        GpaTrackerPrefs.saveSemesters(context, next)
    }

    val activeSemester = if (activeTab == GpaTrackerTab.CALCULATOR) {
        semesters.firstOrNull { it.id == selectedSemesterId }
    } else null
    val cumulativeSummary = remember(semesters) { TcuGpaCalculator.calculateCumulative(semesters) }
    val cardBorder = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.55f)) else null

    BackHandler(enabled = activeSemester != null || activeTab == GpaTrackerTab.ESTIMATOR) {
        gpaHaptics.back()
        if (activeSemester != null) {
            selectedSemesterId = null
        } else {
            activeTab = GpaTrackerTab.CALCULATOR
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
                            gpaHaptics.back()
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
                            text = activeSemester?.title ?: if (isSw) "Kikokotoo cha GPA" else "GPA Tracker",
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isSw) "Kiwango cha TCU 5.0 • Desimali 1" else "TCU 5.0 Scale • 1-decimal truncation",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            gpaHaptics.tick()
                            showScaleSheet = true
                        },
                        modifier = Modifier.testTag("gpa_scale_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = if (isSw) "Kiwango cha alama" else "TCU grading scale",
                            tint = palette.primary
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    gpaHaptics.tick()
                    when {
                        activeTab == GpaTrackerTab.ESTIMATOR -> showAddEstimatorCourseDialog = true
                        activeSemester == null -> showAddSemesterDialog = true
                        else -> {
                            editingCourse = null
                            showCourseDialog = true
                        }
                    }
                },
                containerColor = palette.primary,
                contentColor = palette.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = {
                    Text(
                        text = when {
                            activeTab == GpaTrackerTab.ESTIMATOR -> if (isSw) "Ongeza Somo" else "Add Course"
                            activeSemester == null -> if (isSw) "Muhula Mpya" else "New Semester"
                            else -> if (isSw) "Ongeza Somo" else "Add Course"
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
                            .widthIn(max = 520.dp)
                            .testTag("gpa_mode_tabs")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                GpaTrackerTab.CALCULATOR to (if (isSw) "Calculator" else "Calculator"),
                                GpaTrackerTab.ESTIMATOR to (if (isSw) "Estimator" else "Estimator")
                            ).forEach { (tab, label) ->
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
                                                gpaHaptics.tick()
                                                activeTab = tab
                                            }
                                        }
                                        .testTag("gpa_tab_${tab.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (tab == GpaTrackerTab.CALCULATOR) Icons.Default.Calculate else Icons.Default.TrackChanges,
                                                contentDescription = null,
                                                tint = if (selected) palette.onPrimary else palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = label,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (selected) palette.onPrimary else palette.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (activeTab == GpaTrackerTab.ESTIMATOR) {
                GpaEstimatorTab(
                    courses = estimatorCourses,
                    targetGpa = estimatorTargetGpa,
                    includeCurrentCgpa = estimatorIncludeCgpa,
                    enforceMinUePass = estimatorMinUePass,
                    defaultCwWeight = defaultCwWeight,
                    cumulativeSummary = cumulativeSummary,
                    timetables = timetables,
                    calculatorSemesters = semesters,
                    isSw = isSw,
                    onCoursesChange = { next ->
                        estimatorCourses = next
                        GpaTrackerPrefs.saveEstimatorCourses(context, next)
                    },
                    onTargetGpaChange = { next ->
                        estimatorTargetGpa = next
                        GpaTrackerPrefs.saveEstimatorTargetGpa(context, next)
                    },
                    onIncludeCurrentCgpaChange = { next ->
                        estimatorIncludeCgpa = next
                        GpaTrackerPrefs.saveEstimatorIncludeCurrentCgpa(context, next)
                    },
                    onEnforceMinUePassChange = { next ->
                        estimatorMinUePass = next
                        GpaTrackerPrefs.saveEstimatorMinUePass(context, next)
                    },
                    onDefaultCwWeightChange = { next ->
                        defaultCwWeight = next
                        GpaTrackerPrefs.saveDefaultCwWeight(context, next)
                    },
                    onRequestAddCourse = { showAddEstimatorCourseDialog = true },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp + bottomNavPadding),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (activeSemester == null) {
                    // --- Folders-style Overview: Hero CGPA + Semesters List ---
                    item(key = "gpa_hero_card") {
                        GpaHeroSummaryCard(
                            label = if (isSw) "CGPA Yako ya Jumla" else "Cumulative GPA",
                            summary = cumulativeSummary,
                            isSw = isSw
                        )
                    }

                    item(key = "gpa_semesters_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isSw) "Mihula" else "Semesters",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${semesters.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary
                            )
                        }
                    }

                    item(key = "gpa_semesters_group") {
                        Surface(
                            color = palette.cardBackground,
                            shape = RoundedCornerShape(AppRadii.lg),
                            border = cardBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                semesters.forEachIndexed { idx, sem ->
                                    val semSummary = remember(sem.courses) {
                                        TcuGpaCalculator.calculateCourses(sem.courses)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                gpaHaptics.tick()
                                                selectedSemesterId = sem.id
                                            }
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                            .testTag("gpa_semester_row_${sem.id}")
                                    ) {
                                        Surface(
                                            color = palette.primary.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.School,
                                                    contentDescription = null,
                                                    tint = palette.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sem.title,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${sem.courses.size} ${if (isSw) "masomo" else "courses"} • ${
                                                    String.format(java.util.Locale.US, "%.0f", semSummary.totalCredits)
                                                } cr",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                        Text(
                                            text = if (semSummary.totalCredits > 0.0) {
                                                TcuGpaCalculator.formatGpa(semSummary.gpa)
                                            } else {
                                                "—"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = palette.primary
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = null,
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    if (idx < semesters.lastIndex) {
                                        HorizontalDivider(
                                            color = palette.textSecondary.copy(alpha = 0.14f),
                                            modifier = Modifier.padding(start = 66.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (semesters.isNotEmpty()) {
                        item(key = "gpa_degree_bands_card") {
                            DegreeBandsMiniCard(currentGpa = cumulativeSummary.gpa, isSw = isSw, cardBorder = cardBorder)
                        }
                    }
                } else {
                    // --- Semester Detail: Semester GPA + Import from Timetable + Grouped Courses ---
                    val semSummary = TcuGpaCalculator.calculateCourses(activeSemester.courses)
                    item(key = "sem_hero") {
                        GpaHeroSummaryCard(
                            label = if (isSw) "GPA ya Muhula" else "Semester GPA",
                            summary = semSummary,
                            isSw = isSw
                        )
                    }

                    item(key = "sem_actions_row") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val uniqueModules = timetables
                                        .filter { it.courseCode.isNotBlank() || it.courseName.isNotBlank() }
                                        .distinctBy { it.courseCode.trim().uppercase().ifBlank { it.courseName.trim().uppercase() } }
                                    if (uniqueModules.isEmpty()) {
                                        Toast.makeText(
                                            context,
                                            if (isSw) "Hakuna masomo kwenye ratiba bado." else "No timetable courses found to import.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        val existingCodes = activeSemester.courses
                                            .map { it.courseCode.trim().uppercase() }
                                            .toSet()
                                        val toAdd = uniqueModules.mapNotNull { mod ->
                                            val code = mod.courseCode.trim().uppercase()
                                            if (code.isNotBlank() && code in existingCodes) return@mapNotNull null
                                            GpaCourseEntry(
                                                id = UUID.randomUUID().toString(),
                                                courseCode = mod.courseCode.ifBlank { mod.courseName.take(8) },
                                                courseName = mod.courseName.ifBlank { mod.courseCode },
                                                credits = 3.0,
                                                grade = TcuGrade.PENDING
                                            )
                                        }
                                        if (toAdd.isEmpty()) {
                                            Toast.makeText(
                                                context,
                                                if (isSw) "Masomo yote tayari yapo." else "All timetable courses are already added.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            persist(
                                                semesters.map { s ->
                                                    if (s.id == activeSemester.id) s.copy(courses = s.courses + toAdd) else s
                                                }
                                            )
                                            Toast.makeText(
                                                context,
                                                if (isSw) "Masomo ${toAdd.size} yameingizwa." else "Imported ${toAdd.size} courses.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gpa_import_timetable_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSw) "Ingiza Ratiba" else "Import Courses", maxLines = 1)
                            }
                            if (semesters.size > 1) {
                                TextButton(
                                    onClick = { semesterPendingDelete = activeSemester },
                                    modifier = Modifier.testTag("gpa_delete_semester_button")
                                ) {
                                    Text(
                                        text = if (isSw) "Futa Muhula" else "Delete",
                                        color = AppStatusColors.Danger
                                    )
                                }
                            }
                        }
                    }

                    if (activeSemester.courses.isEmpty()) {
                        item(key = "sem_empty") {
                            Surface(
                                color = palette.cardBackground,
                                shape = RoundedCornerShape(AppRadii.lg),
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MenuBook,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = if (isSw) "Hakuna masomo bado" else "No courses yet",
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = if (isSw) "Bonyeza + kuongeza somo au Ingiza kutoka ratiba." else "Tap Add Course or Import Courses from your timetable.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "sem_courses_group") {
                            Surface(
                                color = palette.cardBackground,
                                shape = RoundedCornerShape(AppRadii.lg),
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    activeSemester.courses.forEachIndexed { idx, course ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    gpaHaptics.tick()
                                                    editingCourse = course
                                                    showCourseDialog = true
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                                .testTag("gpa_course_row_${course.id}")
                                        ) {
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
                                                        append("${String.format(java.util.Locale.US, "%.1f", course.credits).removeSuffix(".0")} cr")
                                                        val effCw = course.effectiveCwScore()
                                                        if (effCw != null) {
                                                            append(" • CW ${String.format(java.util.Locale.US, "%.1f", effCw).removeSuffix(".0")}/${String.format(java.util.Locale.US, "%.0f", course.cwWeight)}")
                                                        } else if (course.assessments.isNotEmpty()) {
                                                            append(" • ${course.assessments.size} ${if (isSw) "vyanzo" else "sources"}")
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                color = if (course.grade.countsInGpa) {
                                                    palette.primary.copy(alpha = 0.14f)
                                                } else {
                                                    palette.surfaceVariant
                                                },
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(
                                                    text = course.grade.label,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (course.grade.countsInGpa) palette.primary else palette.textSecondary,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    gpaHaptics.reject()
                                                    coursePendingDelete = course
                                                },
                                                modifier = Modifier.testTag("gpa_delete_course_${course.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = if (isSw) "Futa somo" else "Delete course",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (idx < activeSemester.courses.lastIndex) {
                                            HorizontalDivider(
                                                color = palette.textSecondary.copy(alpha = 0.14f),
                                                modifier = Modifier.padding(start = 16.dp)
                                            )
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
                        val newSem = GpaSemester(
                            id = UUID.randomUUID().toString(),
                            title = title.trim().ifBlank { "Semester ${semesters.size + 1}" }
                        )
                        persist(semesters + newSem)
                        selectedSemesterId = newSem.id
                        showAddSemesterDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(if (isSw) "Unda" else "Create", color = palette.onPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSemesterDialog = false }) {
                    Text(if (isSw) "Ghairi" else "Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    if (showCourseDialog && activeSemester != null) {
        var code by remember(editingCourse) { mutableStateOf(editingCourse?.courseCode.orEmpty()) }
        var name by remember(editingCourse) { mutableStateOf(editingCourse?.courseName.orEmpty()) }
        var creditsText by remember(editingCourse) {
            mutableStateOf(
                editingCourse?.credits?.let {
                    String.format(java.util.Locale.US, "%.1f", it).removeSuffix(".0")
                } ?: "3"
            )
        }
        var cwMaxText by remember(editingCourse) {
            mutableStateOf(
                String.format(java.util.Locale.US, "%.1f", editingCourse?.cwWeight ?: defaultCwWeight).removeSuffix(".0")
            )
        }
        var selectedGrade by remember(editingCourse) { mutableStateOf(editingCourse?.grade ?: TcuGrade.A) }
        var courseSourceRows by remember(editingCourse) {
            val starter = if (editingCourse == null) {
                TcuGpaCalculator.defaultCourseworkSources()
            } else {
                editingCourse!!.assessments
            }
            mutableStateOf(starter.map { EditableSourceRow.fromAssessment(it) })
        }
        val parsedCwMax = cwMaxText.trim().toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: defaultCwWeight

        AlertDialog(
            onDismissRequest = { showCourseDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = if (editingCourse == null) {
                        if (isSw) "Ongeza Somo" else "Add Course"
                    } else {
                        if (isSw) "Hariri Somo" else "Edit Course"
                    },
                    color = palette.textPrimary
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text(if (isSw) "Msimbo (mf. CS 201)" else "Course Code (e.g. CS 201)") },
                        singleLine = true,
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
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
                            label = { Text(if (isSw) "Credits" else "Credits") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cwMaxText,
                            onValueChange = { cwMaxText = it },
                            label = { Text(if (isSw) "CW max" else "CW marks") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = premiumOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.14f))
                    CourseworkSourcesEditor(
                        rows = courseSourceRows,
                        isSw = isSw,
                        expectedCwMax = parsedCwMax,
                        tagPrefix = "course_cw",
                        onRowsChange = { courseSourceRows = it }
                    )
                    HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.14f))
                    Text(
                        text = if (isSw) "Daraja (TCU 5.0)" else "Grade (TCU 5.0)",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TcuGrade.entries, key = { it.name }) { g ->
                            val selected = selectedGrade == g
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    gpaHaptics.tick()
                                    selectedGrade = g
                                },
                                label = { Text(g.label, fontWeight = FontWeight.Bold) },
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
                        gpaHaptics.confirm()
                        val credits = creditsText.toDoubleOrNull()?.coerceIn(0.5, 30.0) ?: 3.0
                        val assessments = courseSourceRows
                            .map { it.toAssessmentItem() }
                            .filter { it.label.isNotBlank() || it.weightPercent > 0.0 || it.hasScore() }
                        val cwScore = if (assessments.isNotEmpty()) {
                            TcuGpaCalculator.totalScoredFromSources(assessments)?.coerceIn(0.0, parsedCwMax)
                        } else {
                            editingCourse?.courseworkScore
                        }
                        val entry = GpaCourseEntry(
                            id = editingCourse?.id ?: UUID.randomUUID().toString(),
                            courseCode = code.trim().ifBlank { name.trim().take(10).ifBlank { "COURSE" } },
                            courseName = name.trim(),
                            credits = credits,
                            grade = selectedGrade,
                            cwWeight = parsedCwMax,
                            courseworkScore = cwScore,
                            minUePassPercent = editingCourse?.minUePassPercent,
                            assessments = assessments
                        )
                        persist(
                            semesters.map { sem ->
                                if (sem.id != activeSemester.id) {
                                    sem
                                } else {
                                    val updated = if (editingCourse == null) {
                                        sem.courses + entry
                                    } else {
                                        sem.courses.map { if (it.id == editingCourse!!.id) entry else it }
                                    }
                                    sem.copy(courses = updated)
                                }
                            }
                        )
                        showCourseDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(if (isSw) "Hifadhi" else "Save", color = palette.onPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    gpaHaptics.back()
                    showCourseDialog = false
                }) {
                    Text(if (isSw) "Ghairi" else "Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    coursePendingDelete?.let { target ->
        ConfirmDeleteDialog(
            title = if (isSw) "Futa somo?" else "Delete course?",
            body = "${target.courseCode} ${target.courseName}".trim(),
            onConfirm = {
                val activeId = activeSemester?.id
                if (activeId != null) {
                    persist(
                        semesters.map { sem ->
                            if (sem.id == activeId) {
                                sem.copy(courses = sem.courses.filterNot { it.id == target.id })
                            } else sem
                        }
                    )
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
                persist(semesters.filterNot { it.id == target.id })
                selectedSemesterId = null
                semesterPendingDelete = null
            },
            onDismiss = { semesterPendingDelete = null }
        )
    }

    if (showAddEstimatorCourseDialog) {
        AddEstimatorCourseDialog(
            defaultCwWeight = defaultCwWeight,
            isSw = isSw,
            onAdd = { newPlan ->
                val updated = estimatorCourses + newPlan
                estimatorCourses = updated
                GpaTrackerPrefs.saveEstimatorCourses(context, updated)
                showAddEstimatorCourseDialog = false
            },
            onDismiss = { showAddEstimatorCourseDialog = false }
        )
    }

    if (showScaleSheet) {
        ModalBottomSheet(
            onDismissRequest = { showScaleSheet = false },
            containerColor = palette.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isSw) "Kiwango Rasmi cha TCU 5.0" else "Official TCU 5.0 Scale",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = if (isSw) {
                        "Alama hukatwa hadi desimali 1 bila kuongeza juu (mf. 4.39 → 4.3)."
                    } else {
                        "Scores are truncated to 1 decimal place without rounding up (e.g. 4.39 → 4.3)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                TcuGrade.entries.filter { it.countsInGpa }.forEach { g ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(g.label, fontWeight = FontWeight.Bold, color = palette.primary)
                        Text(g.percentRange, color = palette.textSecondary)
                        Text(String.format(java.util.Locale.US, "%.1f pts", g.gradePoint), fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun GpaHeroSummaryCard(
    label: String,
    summary: GpaSummary,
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
                .background(
                    Brush.linearGradient(
                        listOf(palette.primaryContainer, palette.cardBackground)
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onPrimaryContainer.copy(alpha = 0.85f)
                )
                if (hasData) {
                    Surface(
                        color = palette.primary,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (isSw) summary.degreeClass.labelSw else summary.degreeClass.label,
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
                    text = if (hasData) TcuGpaCalculator.formatGpa(summary.gpa) else "0.0",
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.onPrimaryContainer
                )
                Text(
                    text = "/ 5.0",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onPrimaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            GlowingPillProgressBar(
                progress = if (hasData) (summary.gpa / 5.0).toFloat().coerceIn(0f, 1f) else 0f,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = if (hasData) {
                    "${String.format(java.util.Locale.US, "%.1f", summary.totalCredits).removeSuffix(".0")} ${
                        if (isSw) "credits zilizokamilika" else "graded credits"
                    }"
                } else {
                    if (isSw) "Fungua muhula ili kuongeza masomo na alama." else "Open a semester to add courses and grades."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.onPrimaryContainer.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun DegreeBandsMiniCard(
    currentGpa: Double,
    isSw: Boolean,
    cardBorder: BorderStroke?
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = palette.cardBackground,
        shape = RoundedCornerShape(AppRadii.lg),
        border = cardBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isSw) "Madaraja ya TCU" else "TCU Degree Classifications",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            TcuDegreeClass.entries.forEach { band ->
                val isCurrent = TcuGpaCalculator.classify(currentGpa) == band && currentGpa > 0.0
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isCurrent) palette.primary.copy(alpha = 0.12f) else Color.Transparent)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isSw) band.labelSw else band.label,
                        fontSize = 12.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = if (isCurrent) palette.primary else palette.textPrimary
                    )
                    Text(
                        text = "${String.format(java.util.Locale.US, "%.1f", band.minGpa)} – ${String.format(java.util.Locale.US, "%.1f", band.maxGpa)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCurrent) palette.primary else palette.textSecondary
                    )
                }
            }
        }
    }
}
