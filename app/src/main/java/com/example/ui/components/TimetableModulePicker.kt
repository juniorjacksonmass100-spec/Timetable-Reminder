package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TimetableItem
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.rememberAppHaptics
import java.util.Locale

data class TimetableModuleOption(
    val courseCode: String,
    val courseName: String,
    val isAlreadyAdded: Boolean = false
)

object TimetableModuleHelper {
    private val BRACKET_PREFIX = Regex("""^\[[^\]]+\]\s*""")

    fun normalizeKey(courseCode: String, courseName: String = ""): String {
        val code = courseCode.trim().uppercase(Locale.US)
        if (code.isNotBlank()) return code
        return courseName.trim().uppercase(Locale.US)
    }

    /**
     * Builds deduplicated, sorted module options from the user's active timetable items,
     * flagging modules already present in [addedKeys] so duplicates cannot be re-added.
     */
    fun buildModuleOptions(
        timetables: List<TimetableItem>,
        addedKeys: Set<String>
    ): List<TimetableModuleOption> {
        val normalizedAdded = addedKeys.map { it.trim().uppercase(Locale.US) }.filter { it.isNotEmpty() }.toSet()
        val byKey = linkedMapOf<String, Pair<String, String>>()

        timetables.forEach { item ->
            val rawCode = item.courseCode.trim()
            val cleanedName = item.courseName.trim().replace(BRACKET_PREFIX, "").trim()
            if (rawCode.isBlank() && cleanedName.isBlank()) return@forEach

            val effectiveCode = rawCode.ifBlank { cleanedName.take(10) }
            val key = normalizeKey(effectiveCode, cleanedName)
            val existing = byKey[key]
            if (existing == null) {
                byKey[key] = effectiveCode to cleanedName
            } else if (existing.second.isBlank() && cleanedName.isNotBlank()) {
                byKey[key] = existing.first to cleanedName
            }
        }

        return byKey.entries
            .sortedWith(compareBy({ it.value.first.uppercase(Locale.US) }, { it.value.second.uppercase(Locale.US) }))
            .map { (key, pair) ->
                TimetableModuleOption(
                    courseCode = pair.first,
                    courseName = pair.second,
                    isAlreadyAdded = key in normalizedAdded
                )
            }
    }

    fun filterOptions(
        options: List<TimetableModuleOption>,
        query: String
    ): List<TimetableModuleOption> {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return options
        return options.filter {
            it.courseCode.lowercase(Locale.US).contains(q) ||
                it.courseName.lowercase(Locale.US).contains(q)
        }
    }
}

/**
 * Interactive Course Code + Course Name selector pair for Add/Edit dialogs across
 * Coursework, Actual GPA, and Estimator. Tapping either field opens the user's module list,
 * with a clean toggle for custom manual entry.
 */
@Composable
fun ModuleIdentitySelectorSection(
    courseCode: String,
    courseName: String,
    customEntryMode: Boolean,
    timetables: List<TimetableItem>,
    addedKeys: Set<String>,
    streamLabel: String,
    isSw: Boolean,
    onModulePicked: (code: String, name: String) -> Unit,
    onCustomCodeChange: (String) -> Unit,
    onCustomNameChange: (String) -> Unit,
    onCustomEntryModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val haptics = rememberAppHaptics()
    var showPickerSheet by remember { mutableStateOf(false) }

    val options = remember(timetables, addedKeys) {
        TimetableModuleHelper.buildModuleOptions(timetables, addedKeys)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (isSw) "Somo / Moduli" else "Module Selection",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textSecondary
            )
            FilterChip(
                selected = customEntryMode,
                onClick = {
                    haptics.light()
                    if (customEntryMode) {
                        onCustomEntryModeChange(false)
                        if (options.isNotEmpty()) showPickerSheet = true
                    } else {
                        onCustomEntryModeChange(true)
                    }
                },
                label = {
                    Text(
                        text = if (customEntryMode) {
                            if (isSw) "Chagua kwenye Ratiba" else "Pick from Timetable"
                        } else {
                            if (isSw) "Andika Somo Jipya" else "Custom Module"
                        },
                        fontSize = 11.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (customEntryMode) Icons.Default.ListAlt else Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                },
                modifier = Modifier.testTag("module_custom_toggle_chip")
            )
        }

        if (!customEntryMode) {
            ModulePickerTriggerBox(
                label = if (isSw) "Msimbo wa Somo" else "Course Code",
                value = courseCode,
                placeholder = if (isSw) "Gusa kuchagua msimbo wa somo..." else "Tap to choose module code...",
                onClick = {
                    haptics.light()
                    showPickerSheet = true
                },
                testTag = "module_picker_code_field"
            )
            ModulePickerTriggerBox(
                label = if (isSw) "Jina la Somo" else "Course Name",
                value = courseName,
                placeholder = if (isSw) "Gusa kuchagua jina la somo..." else "Tap to choose module name...",
                onClick = {
                    haptics.light()
                    showPickerSheet = true
                },
                testTag = "module_picker_name_field"
            )
        } else {
            OutlinedTextField(
                value = courseCode,
                onValueChange = onCustomCodeChange,
                label = { Text(if (isSw) "Msimbo (mf. CS 201)" else "Course Code") },
                singleLine = true,
                colors = premiumOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("module_custom_code_input")
            )
            OutlinedTextField(
                value = courseName,
                onValueChange = onCustomNameChange,
                label = { Text(if (isSw) "Jina la somo" else "Course Name") },
                singleLine = true,
                colors = premiumOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("module_custom_name_input")
            )
        }
    }

    if (showPickerSheet) {
        TimetableModulePickerSheet(
            options = options,
            streamLabel = streamLabel,
            isSw = isSw,
            onSelectModule = { opt ->
                haptics.confirm()
                onModulePicked(opt.courseCode, opt.courseName)
                onCustomEntryModeChange(false)
                showPickerSheet = false
            },
            onChooseCustom = {
                haptics.light()
                onCustomEntryModeChange(true)
                showPickerSheet = false
            },
            onDismiss = {
                haptics.back()
                showPickerSheet = false
            }
        )
    }
}

@Composable
private fun ModulePickerTriggerBox(
    label: String,
    value: String,
    placeholder: String,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = palette.surfaceVariant.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, palette.cardBorder),
        shape = RoundedCornerShape(AppRadii.sm),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(AppRadii.sm))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.primary
                )
                Text(
                    text = value.ifBlank { placeholder },
                    fontSize = 14.sp,
                    fontWeight = if (value.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (value.isNotBlank()) palette.textPrimary else palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = label,
                tint = palette.textSecondary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableModulePickerSheet(
    options: List<TimetableModuleOption>,
    streamLabel: String,
    isSw: Boolean,
    onSelectModule: (TimetableModuleOption) -> Unit,
    onChooseCustom: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) {
        TimetableModuleHelper.filterOptions(options, query)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 300.dp, max = 560.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSw) "Chagua Somo Lako" else "Choose Your Module",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (streamLabel.isNotBlank()) {
                            "$streamLabel • ${options.size} ${if (isSw) "masomo" else "modules"}"
                        } else {
                            "${options.size} ${if (isSw) "masomo kwenye ratiba" else "timetable modules"}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = palette.textSecondary)
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (isSw) "Tafuta msimbo au jina..." else "Search module code or name...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                colors = premiumOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("module_picker_search_input")
            )

            // Always allow custom entry at top (electives, past semesters, carry-overs)
            Surface(
                color = palette.primary.copy(alpha = 0.10f),
                shape = RoundedCornerShape(AppRadii.md),
                border = BorderStroke(0.5.dp, palette.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(AppRadii.md))
                    .clickable(onClick = onChooseCustom)
                    .testTag("module_picker_custom_row")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Default.EditNote, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSw) "Andika Somo Lingine (Maalum)" else "Enter Custom Module",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary
                        )
                        Text(
                            text = if (isSw) "Kwa somo lisilopo kwenye ratiba ya sasa" else "For electives, past semesters, or courses not on timetable",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 24.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.School, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(30.dp))
                        Text(
                            text = if (options.isEmpty()) {
                                if (isSw) "Hakuna masomo kwenye ratiba bado — tumia Andika Somo Lingine."
                                else "No timetable modules yet — use Enter Custom Module above."
                            } else {
                                if (isSw) "Hakuna somo linalolingana na \"$query\"." else "No module matches \"$query\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(filtered, key = { "${it.courseCode}|${it.courseName}" }) { opt ->
                        Surface(
                            color = if (opt.isAlreadyAdded) palette.surfaceVariant.copy(alpha = 0.32f) else palette.cardBackground,
                            shape = RoundedCornerShape(AppRadii.md),
                            border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .alpha(if (opt.isAlreadyAdded) 0.6f else 1f)
                                .clip(RoundedCornerShape(AppRadii.md))
                                .clickable(enabled = !opt.isAlreadyAdded) { onSelectModule(opt) }
                                .testTag("module_picker_item_${opt.courseCode}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Surface(
                                    color = if (opt.isAlreadyAdded) palette.surfaceVariant else palette.primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(AppRadii.sm)
                                ) {
                                    Text(
                                        text = opt.courseCode,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (opt.isAlreadyAdded) palette.textSecondary else palette.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = opt.courseName.ifBlank { opt.courseCode },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (opt.isAlreadyAdded) {
                                    Surface(
                                        color = AppStatusColors.Success.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(AppRadii.full)
                                    ) {
                                        Text(
                                            text = if (isSw) "Imeongezwa" else "Added",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = AppStatusColors.Success,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
