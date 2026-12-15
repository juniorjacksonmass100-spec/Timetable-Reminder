package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.UniversityTimetablesCatalog
import com.example.data.model.ProgramEntity
import com.example.data.model.UserProfile
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette

data class ProgramSelection(
    val university: String,
    val campus: String,
    val course: String,
    val yearLevel: Int,
    val stream: String,
    val groupName: String
)

fun resolveSelectionFromProfile(
    programs: List<ProgramEntity>,
    profile: UserProfile
): ProgramSelection {
    val normalizedStream = UniversityTimetablesCatalog.normalizeLegacyStream(profile.stream)
    val exact = programs.find { it.stream == normalizedStream }
    if (exact != null) {
        val validGroups = exact.availableGroups()
        val chosenGroup = if (profile.groupName in validGroups) profile.groupName else validGroups.first()
        return ProgramSelection(
            university = exact.university,
            campus = exact.campus,
            course = exact.course,
            yearLevel = exact.yearLevel,
            stream = exact.stream,
            groupName = chosenGroup
        )
    }
    val fallback = programs.firstOrNull()
    return if (fallback != null) {
        ProgramSelection(
            university = fallback.university,
            campus = fallback.campus,
            course = fallback.course,
            yearLevel = fallback.yearLevel,
            stream = fallback.stream,
            groupName = fallback.availableGroups().first()
        )
    } else {
        ProgramSelection(
            university = profile.university.ifBlank { "IFM" },
            campus = profile.campus.ifBlank { "Main Campus" },
            course = profile.course.ifBlank { "BEF" },
            yearLevel = profile.yearLevel.coerceIn(1, 4),
            stream = profile.stream.ifBlank { "BEF 2A" },
            groupName = profile.groupName.ifBlank { "G1" }
        )
    }
}

private data class UniversityCatalogItem(
    val code: String,
    val abbreviation: String,
    val fullName: String,
    val courseCount: Int,
    val streamCount: Int
)

private data class CourseCatalogItem(
    val code: String,
    val name: String,
    val years: List<Int>,
    val streamCount: Int
)

fun sortUniversitiesAlphabetically(codes: Iterable<String>): List<String> {
    return codes.distinct()
        .sortedWith(
            compareBy<String> { code ->
                UniversityTimetablesCatalog.getUniversityFullName(code)
                    .removePrefix("The ")
                    .trim()
                    .lowercase()
            }.thenBy { it.lowercase() }
        )
        .ifEmpty { listOf("IFM") }
}

/**
 * Multi-university cascading academic catalogue selector:
 * Clean "Choose Your University" card -> Searchable University Picker Dialog -> Campus ->
 * Searchable Course Catalogue -> Year -> Stream -> Group.
 * Dynamically adapts to all programmes fetched from cloud + bundled offline catalog.
 */
@Composable
fun CascadingProgramSelector(
    programs: List<ProgramEntity>,
    selection: ProgramSelection,
    onSelectionChange: (ProgramSelection) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    requireExplicitUniversity: Boolean = false
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    var showUniversityDialog by remember { mutableStateOf(false) }
    var showCourseDialog by remember { mutableStateOf(false) }

    val universities = remember(programs) {
        sortUniversitiesAlphabetically(programs.map { it.university })
    }

    val universityItems = remember(programs, universities) {
        universities.map { code ->
            val uniProgs = programs.filter { it.university == code }
            UniversityCatalogItem(
                code = code,
                abbreviation = UniversityTimetablesCatalog.getUniversityAbbreviation(code),
                fullName = UniversityTimetablesCatalog.getUniversityFullName(code),
                courseCount = uniProgs.map { it.course }.distinct().size,
                streamCount = uniProgs.size
            )
        }
    }

    val hasChosenUniversity = !requireExplicitUniversity ||
        (selection.university.isNotBlank() && selection.university in universities)

    val effectiveUni = when {
        selection.university in universities -> selection.university
        hasChosenUniversity -> universities.first()
        else -> ""
    }

    val campuses = remember(programs, effectiveUni) {
        if (effectiveUni.isBlank()) emptyList()
        else programs.filter { it.university == effectiveUni }
            .map { it.campus }
            .distinct()
            .ifEmpty { listOf("Main Campus") }
    }
    val effectiveCampus = if (selection.campus in campuses) selection.campus else campuses.firstOrNull().orEmpty()

    val courseCatalog = remember(programs, effectiveUni, effectiveCampus) {
        if (effectiveUni.isBlank()) emptyList()
        else programs.filter { it.university == effectiveUni && it.campus == effectiveCampus }
            .groupBy { it.course }
            .map { (code, list) ->
                CourseCatalogItem(
                    code = code,
                    name = list.first().courseName,
                    years = list.map { it.yearLevel }.distinct().sorted(),
                    streamCount = list.size
                )
            }
            .sortedBy { it.code }
    }

    val effectiveCourse = when {
        !hasChosenUniversity -> ""
        courseCatalog.any { it.code == selection.course } -> selection.course
        else -> courseCatalog.firstOrNull()?.code ?: selection.course
    }
    val effectiveCourseName = courseCatalog.find { it.code == effectiveCourse }?.name ?: effectiveCourse

    val years = remember(programs, effectiveUni, effectiveCampus, effectiveCourse) {
        if (effectiveUni.isBlank() || effectiveCourse.isBlank()) emptyList()
        else programs.filter {
            it.university == effectiveUni &&
                it.campus == effectiveCampus &&
                it.course == effectiveCourse
        }.map { it.yearLevel }.distinct().sorted().ifEmpty { listOf(1) }
    }
    val effectiveYear = if (years.isEmpty()) 1 else if (selection.yearLevel in years) selection.yearLevel else years.first()

    val matchingPrograms = remember(programs, effectiveUni, effectiveCampus, effectiveCourse, effectiveYear) {
        if (effectiveUni.isBlank() || effectiveCourse.isBlank()) emptyList()
        else programs.filter {
            it.university == effectiveUni &&
                it.campus == effectiveCampus &&
                it.course == effectiveCourse &&
                it.yearLevel == effectiveYear
        }
    }
    val selectedProgram = matchingPrograms.find { it.stream == selection.stream } ?: matchingPrograms.firstOrNull()
    val effectiveStream = if (!hasChosenUniversity) "" else (selectedProgram?.stream ?: selection.stream)
    val availableGroups = selectedProgram?.availableGroups() ?: listOf("ALL")
    val effectiveGroup = if (!hasChosenUniversity) "" else if (selection.groupName in availableGroups) selection.groupName else availableGroups.first()

    // Ensure parent state stays normalized once a university has been chosen
    LaunchedEffect(
        hasChosenUniversity, effectiveUni, effectiveCampus, effectiveCourse, effectiveYear, effectiveStream, effectiveGroup
    ) {
        if (hasChosenUniversity && (
                selection.university != effectiveUni ||
                    selection.campus != effectiveCampus ||
                    selection.course != effectiveCourse ||
                    selection.yearLevel != effectiveYear ||
                    selection.stream != effectiveStream ||
                    selection.groupName != effectiveGroup
                )
        ) {
            onSelectionChange(
                ProgramSelection(
                    university = effectiveUni,
                    campus = effectiveCampus,
                    course = effectiveCourse,
                    yearLevel = effectiveYear,
                    stream = effectiveStream,
                    groupName = effectiveGroup
                )
            )
        }
    }

    fun selectHierarchy(
        uni: String = effectiveUni,
        campus: String = effectiveCampus,
        course: String = effectiveCourse,
        year: Int = effectiveYear,
        stream: String = effectiveStream,
        group: String = effectiveGroup
    ) {
        val nextCampuses = programs.filter { it.university == uni }.map { it.campus }.distinct()
        val finalCampus = if (campus in nextCampuses) campus else (nextCampuses.firstOrNull() ?: "Main Campus")

        val nextCourses = programs.filter { it.university == uni && it.campus == finalCampus }
            .map { it.course }.distinct().sorted()
        val finalCourse = if (course in nextCourses) course else (nextCourses.firstOrNull() ?: course)

        val nextYears = programs.filter {
            it.university == uni && it.campus == finalCampus && it.course == finalCourse
        }.map { it.yearLevel }.distinct().sorted()
        val finalYear = if (year in nextYears) year else (nextYears.firstOrNull() ?: 1)

        val nextProgs = programs.filter {
            it.university == uni &&
                it.campus == finalCampus &&
                it.course == finalCourse &&
                it.yearLevel == finalYear
        }
        val finalProg = nextProgs.find { it.stream == stream } ?: nextProgs.firstOrNull()
        val finalStream = finalProg?.stream ?: stream
        val nextGroups = finalProg?.availableGroups() ?: listOf("ALL")
        val finalGroup = if (group in nextGroups) group else nextGroups.first()

        onSelectionChange(
            ProgramSelection(
                university = uni,
                campus = finalCampus,
                course = finalCourse,
                yearLevel = finalYear,
                stream = finalStream,
                groupName = finalGroup
            )
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Clean "Choose Your University" Selector Card
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = if (!hasChosenUniversity) {
                    palette.primaryContainer.copy(alpha = 0.45f)
                } else {
                    palette.surfaceVariant.copy(alpha = if (enabled) 0.55f else 0.35f)
                },
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    width = if (!hasChosenUniversity) 1.5.dp else 1.dp,
                    color = if (!hasChosenUniversity) palette.primary.copy(alpha = 0.65f) else palette.cardBorder.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = enabled && universities.isNotEmpty()) { showUniversityDialog = true }
                    .testTag("selector_university")
            ) {
                val selectedUniAbbr = UniversityTimetablesCatalog.getUniversityAbbreviation(effectiveUni)
                val selectedUniFull = UniversityTimetablesCatalog.getUniversityFullName(effectiveUni)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = strings.selectorChooseUniversity,
                            tint = palette.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (!hasChosenUniversity) {
                                if (isSw) {
                                    "Chuo Kikuu / Taasisi (vinapatikana ${universities.size})"
                                } else {
                                    "University / Institute (${universities.size} available)"
                                }
                            } else {
                                strings.selectorSelectedUni(selectedUniAbbr)
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!hasChosenUniversity) palette.primary else palette.textSecondary
                        )
                        Text(
                            text = if (!hasChosenUniversity) {
                                strings.selectorChooseUniversity
                            } else {
                                selectedUniFull
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 20.sp,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (!hasChosenUniversity) {
                                strings.selectorTapToBrowse
                            } else {
                                val courseWord = if (isSw) {
                                    if (courseCatalog.size == 1) "kozi" else "kozi"
                                } else {
                                    if (courseCatalog.size == 1) "course" else "courses"
                                }
                                "$effectiveCampus • ${courseCatalog.size} $courseWord"
                            },
                            fontSize = 12.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = strings.selectorChooseUniversity,
                        tint = palette.primary
                    )
                }
            }

            if (hasChosenUniversity && campuses.size > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${strings.selectorCampus}: $effectiveCampus",
                        fontSize = 11.sp,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    DropdownPickerInline(
                        label = effectiveCampus,
                        options = campuses,
                        enabled = enabled,
                        onSelect = { selectHierarchy(campus = it) },
                        modifier = Modifier.testTag("selector_campus")
                    )
                }
            } else {
                Box(modifier = Modifier.testTag("selector_campus"))
            }
        }

        if (hasChosenUniversity) {
            // 2. Searchable Course Catalogue Card
            val courseDisplayTitle = if (
                effectiveCourseName.isBlank() ||
                effectiveCourseName.equals(effectiveCourse, ignoreCase = true)
            ) {
                effectiveCourse
            } else {
                "$effectiveCourse — $effectiveCourseName"
            }

            Surface(
                color = palette.surfaceVariant.copy(alpha = if (enabled) 0.55f else 0.35f),
                shape = RoundedCornerShape(AppRadii.md),
                border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(AppRadii.md))
                    .clickable(enabled = enabled && courseCatalog.isNotEmpty()) { showCourseDialog = true }
                    .testTag("selector_course")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSw) {
                                "${strings.selectorCourse} (zinapatikana ${courseCatalog.size})"
                            } else {
                                "Course / Degree Programme (${courseCatalog.size} available)"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = courseDisplayTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = strings.selectorCourse,
                        tint = palette.textSecondary
                    )
                }
            }

            // 3. Year of Study (1, 2, 3...)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.selectorYear,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    years.forEach { yr ->
                        val selected = yr == effectiveYear
                        FilterChip(
                            selected = selected,
                            onClick = { if (enabled) selectHierarchy(year = yr) },
                            enabled = enabled,
                            label = {
                                Text(
                                    text = strings.yearLabel(yr),
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("selector_year_$yr")
                        )
                    }
                }
            }

            // 4. Stream / Track Selection
            if (matchingPrograms.size > 1 || (matchingPrograms.size == 1 && matchingPrograms.first().streamLabel != "All Students")) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isSw) "${strings.selectorStream} / Mchepuo" else "Stream / Track",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = palette.textSecondary
                    )
                    matchingPrograms.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { prog ->
                                val selected = prog.stream == effectiveStream
                                val label = when {
                                    prog.streamLabel.startsWith("Track:") -> prog.streamLabel.removePrefix("Track:").trim()
                                    prog.university == "DIT" && prog.streamLabel.startsWith("Stream ") -> prog.streamLabel
                                    else -> prog.stream
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { if (enabled) selectHierarchy(stream = prog.stream) },
                                    enabled = enabled,
                                    label = {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.primary,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("selector_stream_${prog.stream}")
                                )
                            }
                        }
                    }
                }
            }

            // 5. Tutorial / Practical Group Selection
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if ((effectiveUni == "NIT" || effectiveUni == "MUST") && availableGroups.size > 1) {
                        if (isSw) "Kundi la Mazoezi ya Vitendo" else "Practical Session Group"
                    } else {
                        if (isSw) "Kundi la Semina / Mafunzo" else "Tutorial Group"
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
                if (availableGroups.size == 1 && availableGroups.first() == "ALL") {
                    Surface(
                        color = palette.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.selectorAllIncluded(effectiveStream),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    val chunkSize = if (availableGroups.any { it.length > 4 }) 2 else 4
                    availableGroups.chunked(chunkSize).forEach { rowGroups ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowGroups.forEach { group ->
                                val selected = group == effectiveGroup
                                val label = when {
                                    group == "ALL" -> strings.all
                                    group.matches(Regex("G\\d+")) -> "G${group.removePrefix("G")}"
                                    else -> group
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { if (enabled) selectHierarchy(group = group) },
                                    enabled = enabled,
                                    label = {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.primary,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("selector_group_$group")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUniversityDialog) {
        UniversityCatalogDialog(
            universities = universityItems,
            selectedUniversityCode = effectiveUni,
            onSelect = { chosenCode ->
                showUniversityDialog = false
                selectHierarchy(uni = chosenCode)
            },
            onDismiss = { showUniversityDialog = false }
        )
    }

    if (showCourseDialog && effectiveUni.isNotBlank()) {
        CourseCatalogDialog(
            university = effectiveUni,
            campus = effectiveCampus,
            courses = courseCatalog,
            selectedCourseCode = effectiveCourse,
            onSelect = { chosenCode ->
                showCourseDialog = false
                selectHierarchy(course = chosenCode)
            },
            onDismiss = { showCourseDialog = false }
        )
    }
}

@Composable
private fun UniversityCatalogDialog(
    universities: List<UniversityCatalogItem>,
    selectedUniversityCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    var query by remember { mutableStateOf("") }

    val filteredUniversities = remember(universities, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) universities
        else universities.filter {
            it.abbreviation.lowercase().contains(q) ||
                it.code.lowercase().contains(q) ||
                it.fullName.lowercase().contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            border = BorderStroke(1.dp, palette.cardStrokeBrush),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 600.dp)
                .heightIn(max = 620.dp)
                .testTag("university_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = strings.selectorChooseUniversity,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (isSw) {
                                "Vyuo vikuu na taasisi ${universities.size} zinapatikana"
                            } else {
                                "${universities.size} universities & institutes available"
                            },
                            fontSize = 12.sp,
                            color = palette.textSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = strings.close, tint = palette.textPrimary)
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(strings.selectorSearchUniHint, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("university_search_input")
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(filteredUniversities, key = { it.code }) { item ->
                        val isSelected = item.code == selectedUniversityCode
                        Surface(
                            color = if (isSelected) palette.primaryContainer.copy(alpha = 0.9f) else palette.cardBackground,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) palette.primary else palette.cardBorder.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 68.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelect(item.code) }
                                .testTag("selector_university_${item.code}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Surface(
                                    color = if (isSelected) {
                                        palette.primary.copy(alpha = 0.22f)
                                    } else {
                                        palette.primary.copy(alpha = 0.12f)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.2f)),
                                    modifier = Modifier.width(82.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = item.abbreviation,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.5.sp,
                                            letterSpacing = 0.4.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = palette.primary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = item.fullName,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        lineHeight = 19.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = if (isSw) {
                                            "${item.abbreviation} • kozi ${item.courseCount} • makundi ${item.streamCount}"
                                        } else {
                                            "${item.abbreviation} • ${item.courseCount} ${if (item.courseCount == 1) "course" else "courses"} • ${item.streamCount} ${if (item.streamCount == 1) "group" else "groups"}"
                                        },
                                        fontSize = 11.5.sp,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = strings.ok,
                                        tint = palette.primary,
                                        modifier = Modifier.size(22.dp)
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

@Composable
private fun DropdownPickerInline(
    label: String,
    options: List<String>,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        TextButton(
            onClick = { if (enabled) expanded = true },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier.heightIn(min = 32.dp)
        ) {
            Text(
                text = if (isSw) "Badili" else "Change",
                fontSize = 11.sp,
                color = palette.primary,
                fontWeight = FontWeight.Bold
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(palette.surface)
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            fontSize = 13.sp,
                            fontWeight = if (option == label) FontWeight.Bold else FontWeight.Normal,
                            color = if (option == label) palette.primary else palette.textPrimary
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun CourseCatalogDialog(
    university: String,
    campus: String,
    courses: List<CourseCatalogItem>,
    selectedCourseCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    var query by remember { mutableStateOf("") }

    val filteredCourses = remember(courses, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) courses
        else courses.filter {
            it.code.lowercase().contains(q) || it.name.lowercase().contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            border = BorderStroke(1.dp, palette.cardStrokeBrush),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 600.dp)
                .heightIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSw) {
                                "Orodha ya Kozi (${UniversityTimetablesCatalog.getUniversityAbbreviation(university)})"
                            } else {
                                "${UniversityTimetablesCatalog.getUniversityAbbreviation(university)} Course Catalogue"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${UniversityTimetablesCatalog.getUniversityFullName(university)} • $campus",
                            fontSize = 11.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = strings.close, tint = palette.textPrimary)
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(strings.selectorSearchCourseHint, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(filteredCourses, key = { it.code }) { item ->
                        val isSelected = item.code == selectedCourseCode
                        val yrsText = if (item.years.size == 1) {
                            strings.yearLabel(item.years.first())
                        } else {
                            if (isSw) {
                                "Miaka ${item.years.first()}–${item.years.last()}"
                            } else {
                                "Years ${item.years.first()}–${item.years.last()}"
                            }
                        }
                        val titleText = if (item.name.isBlank() || item.name.equals(item.code, ignoreCase = true)) {
                            if (isSw) "Programu ${item.code}" else "Programme ${item.code}"
                        } else {
                            item.name
                        }
                        Surface(
                            color = if (isSelected) palette.primaryContainer else palette.cardBackground,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) palette.primary else palette.cardBorder.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect(item.code) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Surface(
                                    color = palette.primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = item.code,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = palette.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = titleText,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = if (isSw) {
                                            "$yrsText • mikondo ${item.streamCount}"
                                        } else {
                                            "$yrsText • ${item.streamCount} ${if (item.streamCount == 1) "stream" else "streams"}"
                                        },
                                        fontSize = 11.sp,
                                        color = palette.textSecondary
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = strings.ok,
                                        tint = palette.primary,
                                        modifier = Modifier.size(20.dp)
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
