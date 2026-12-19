package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CatalogTimetableEntry
import com.example.data.UniversityTimetablesCatalog
import com.example.data.model.ProgramEntity
import com.example.ui.screens.LibraryOrganizationHelper
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette

data class CatalogPickerOption(
    val value: String,
    val title: String,
    val subtitle: String = ""
)

object CatalogLookupHelper {
    private val BRACKET_PREFIX = Regex("""^\[[^\]]+\]\s*""")

    fun buildAllSubjectNameMap(entries: List<CatalogTimetableEntry>): Map<String, String> {
        val map = linkedMapOf<String, String>()
        entries.forEach { entry ->
            val code = LibraryOrganizationHelper.normalizeModuleCode(entry.courseCode)
            if (code.isBlank() || map.containsKey(code)) return@forEach
            val cleaned = entry.courseName.trim().replace(BRACKET_PREFIX, "").trim()
            if (cleaned.isNotBlank() && !cleaned.equals(code, ignoreCase = true)) {
                map[code] = cleaned
            }
        }
        return map
    }

    fun buildUniversityOptions(programs: List<ProgramEntity>, includeAll: Boolean = true): List<CatalogPickerOption> {
        val codes = programs
            .map { UniversityTimetablesCatalog.getUniversityAbbreviation(it.university) }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        val list = codes.map { code ->
            val full = UniversityTimetablesCatalog.getUniversityFullName(code)
            CatalogPickerOption(
                value = code,
                title = if (full.isNotBlank() && !full.equals(code, ignoreCase = true)) "$code — $full" else code,
                subtitle = if (full.isNotBlank() && !full.equals(code, ignoreCase = true)) full else ""
            )
        }
        return if (includeAll) listOf(CatalogPickerOption("ALL", "ALL — All Universities", "Show across every university")) + list else list
    }

    fun buildCourseOptions(
        programs: List<ProgramEntity>,
        selectedUniversity: String,
        includeAll: Boolean = true
    ): List<CatalogPickerOption> {
        val matching = if (selectedUniversity.equals("ALL", true)) programs else programs.filter {
            UniversityTimetablesCatalog.getUniversityAbbreviation(it.university).equals(selectedUniversity, true)
        }
        val map = linkedMapOf<String, CatalogPickerOption>()
        matching.sortedBy { it.course.uppercase() }.forEach { prog ->
            val code = prog.course.trim().uppercase()
            if (code.isBlank() || map.containsKey(code)) return@forEach
            val name = prog.courseName.trim()
            val uniAbbr = UniversityTimetablesCatalog.getUniversityAbbreviation(prog.university)
            val title = if (name.isNotBlank() && !name.equals(code, ignoreCase = true)) "$code — $name" else code
            val sub = if (selectedUniversity.equals("ALL", true)) uniAbbr else ""
            map[code] = CatalogPickerOption(value = code, title = title, subtitle = sub)
        }
        val list = map.values.toList()
        return if (includeAll) listOf(CatalogPickerOption("ALL", "ALL — All Courses", "General / all programmes")) + list else list
    }

    fun buildYearOptions(
        programs: List<ProgramEntity>,
        selectedUniversity: String,
        selectedCourse: String,
        includeAll: Boolean = true
    ): List<CatalogPickerOption> {
        val matching = programs.filter { prog ->
            val uniOk = selectedUniversity.equals("ALL", true) ||
                UniversityTimetablesCatalog.getUniversityAbbreviation(prog.university).equals(selectedUniversity, true)
            val courseOk = selectedCourse.equals("ALL", true) || prog.course.trim().equals(selectedCourse, true)
            uniOk && courseOk
        }
        val years = matching.map { it.yearLevel }.filter { it in 1..6 }.distinct().sorted().ifEmpty { (1..6).toList() }
        val list = years.map { CatalogPickerOption(it.toString(), "Year $it") }
        return if (includeAll) listOf(CatalogPickerOption("0", "ALL — All Years")) + list else list
    }

    fun buildModuleOptions(
        programs: List<ProgramEntity>,
        catalogEntries: List<CatalogTimetableEntry>,
        extraCodes: Collection<String>,
        selectedUniversity: String,
        selectedCourse: String,
        selectedYear: Int,
        includeAll: Boolean = true,
        allLabel: String = "ALL — General / Any Module"
    ): List<CatalogPickerOption> {
        val allFilter = selectedUniversity.equals("ALL", true) &&
            selectedCourse.equals("ALL", true) &&
            selectedYear == 0
        val matchingStreams = if (allFilter) emptySet() else programs.filter { prog ->
            val uniOk = selectedUniversity.equals("ALL", true) ||
                UniversityTimetablesCatalog.getUniversityAbbreviation(prog.university).equals(selectedUniversity, true)
            val courseOk = selectedCourse.equals("ALL", true) || prog.course.trim().equals(selectedCourse, true)
            val yearOk = selectedYear == 0 || prog.yearLevel == selectedYear
            uniOk && courseOk && yearOk
        }.map { it.stream.trim().uppercase() }.toSet()

        val nameByCode = linkedMapOf<String, String>()
        catalogEntries.forEach { entry ->
            if (!allFilter && !matchingStreams.contains(entry.stream.trim().uppercase())) return@forEach
            val code = LibraryOrganizationHelper.normalizeModuleCode(entry.courseCode)
            if (code.isBlank()) return@forEach
            val cleaned = entry.courseName.trim().replace(BRACKET_PREFIX, "").trim()
            if (!nameByCode.containsKey(code)) {
                nameByCode[code] = if (cleaned.isNotBlank() && !cleaned.equals(code, ignoreCase = true)) cleaned else ""
            }
        }
        extraCodes.forEach { raw ->
            val code = LibraryOrganizationHelper.normalizeModuleCode(raw)
            if (code.isNotBlank() && !nameByCode.containsKey(code)) {
                nameByCode[code] = ""
            }
        }
        val sorted = nameByCode.entries.sortedBy { it.key }.map { (code, name) ->
            val fullTitle = if (name.isNotBlank()) "$code — $name" else code
            CatalogPickerOption(value = code, title = fullTitle, subtitle = name)
        }
        return if (includeAll) listOf(CatalogPickerOption("ALL", allLabel)) + sorted else sorted
    }
}

/**
 * Full-name selector field that opens a searchable dialog instead of a cramped popup menu.
 */
@Composable
fun SearchablePickerField(
    label: String,
    selectedValue: String,
    options: List<CatalogPickerOption>,
    dialogTitle: String = "Select $label",
    searchPlaceholder: String = "Search by code or name...",
    customActionLabel: String? = null,
    onCustomAction: (() -> Unit)? = null,
    onSelected: (CatalogPickerOption) -> Unit,
    testTag: String = "",
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    var showDialog by remember { mutableStateOf(false) }
    val displayLabel = remember(selectedValue, options) {
        options.firstOrNull { it.value.equals(selectedValue, ignoreCase = true) }?.title
            ?: selectedValue.ifBlank { "ALL" }
    }

    Surface(
        color = palette.surfaceVariant.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, palette.cardBorder),
        shape = RoundedCornerShape(AppRadii.sm),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(AppRadii.sm))
            .clickable { showDialog = true }
            .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.primary
                )
                Text(
                    text = displayLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = "Choose $label",
                tint = palette.textSecondary
            )
        }
    }

    if (showDialog) {
        SearchablePickerDialog(
            title = dialogTitle,
            searchPlaceholder = searchPlaceholder,
            options = options,
            selectedValue = selectedValue,
            customActionLabel = customActionLabel,
            onCustomAction = onCustomAction?.let { action ->
                {
                    showDialog = false
                    action()
                }
            },
            onSelected = { option ->
                showDialog = false
                onSelected(option)
            },
            onDismiss = { showDialog = false }
        )
    }
}

@Composable
fun SearchablePickerDialog(
    title: String,
    searchPlaceholder: String = "Search by code or name...",
    options: List<CatalogPickerOption>,
    selectedValue: String,
    customActionLabel: String? = null,
    onCustomAction: (() -> Unit)? = null,
    onSelected: (CatalogPickerOption) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    var query by remember { mutableStateOf("") }

    val filtered = remember(options, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) options
        else options.filter { opt ->
            opt.value.lowercase().contains(q) ||
                opt.title.lowercase().contains(q) ||
                opt.subtitle.lowercase().contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 580.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${filtered.size}",
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(searchPlaceholder, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("searchable_picker_input")
                )

                if (customActionLabel != null && onCustomAction != null) {
                    TextButton(
                        onClick = onCustomAction,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(customActionLabel, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matches for \"$query\"",
                            color = palette.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(filtered, key = { it.value + "|" + it.title }) { opt ->
                            val isSelected = opt.value.equals(selectedValue, ignoreCase = true)
                            Surface(
                                color = if (isSelected) palette.primary.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent,
                                shape = RoundedCornerShape(AppRadii.sm),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(AppRadii.sm))
                                    .clickable { onSelected(opt) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = opt.title,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) palette.primary else palette.textPrimary
                                        )
                                        if (opt.subtitle.isNotBlank() && !opt.title.contains(opt.subtitle)) {
                                            Text(
                                                text = opt.subtitle,
                                                fontSize = 11.sp,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = palette.primary,
                                            modifier = Modifier.size(18.dp)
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
