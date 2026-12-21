package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.GoalMilestone
import com.example.data.model.GoalMilestoneCodec
import com.example.data.model.PersonalGoalEntity
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.ScreenBackHeader
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlin.math.roundToInt

@Composable
fun GoalsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val bottomNavPadding = LocalBottomNavPadding.current

    val goals by viewModel.allGoals.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingGoals.collectAsStateWithLifecycle()

    var editingGoal by remember { mutableStateOf<PersonalGoalEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var goalPendingDelete by remember { mutableStateOf<PersonalGoalEntity?>(null) }
    var syncBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.syncGoals()
    }

    val activeGoals = remember(goals) { goals.filter { !it.isCompleted } }
    val completedGoals = remember(goals) { goals.filter { it.isCompleted } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    ScreenBackHeader(
                        title = strings.goalsTitle,
                        subtitle = strings.goalsSubtitle,
                        onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                    )
                }
                IconButton(
                    onClick = {
                        viewModel.syncGoals { ok ->
                            syncBanner = if (ok) strings.goalsSyncDone else strings.goalsOfflineNote
                        }
                    },
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("goals_sync_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Sync, contentDescription = strings.goalsSyncDone, tint = palette.primary)
                    }
                }
            }

            if (syncBanner != null) {
                Surface(
                    color = palette.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(syncBanner.orEmpty(), fontSize = 12.sp, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { syncBanner = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp + bottomNavPadding)
            ) {
                if (goals.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                            border = BorderStroke(1.dp, palette.cardBorder),
                            shape = RoundedCornerShape(AppRadii.xl),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Flag,
                                    contentDescription = null,
                                    tint = palette.primary.copy(alpha = 0.7f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(strings.goalsEmptyTitle, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Text(strings.goalsEmptyBody, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                    }
                } else {
                    if (activeGoals.isNotEmpty()) {
                        item {
                            Text(
                                text = strings.goalsActiveSection,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        }
                        items(activeGoals, key = { it.id }) { goal ->
                            GoalCard(
                                goal = goal,
                                onEdit = {
                                    editingGoal = goal
                                    showEditor = true
                                },
                                onToggleComplete = {
                                    viewModel.saveGoal(goal.copy(isCompleted = !goal.isCompleted))
                                },
                                onToggleMilestone = { msId ->
                                    val updated = GoalMilestoneCodec.decode(goal.milestonesJson).map { ms ->
                                        if (ms.id == msId) ms.copy(completed = !ms.completed) else ms
                                    }
                                    val allDone = updated.isNotEmpty() && updated.all { it.completed }
                                    viewModel.saveGoal(
                                        goal.copy(
                                            milestonesJson = GoalMilestoneCodec.encode(updated),
                                            isCompleted = allDone
                                        )
                                    )
                                },
                                onDelete = { goalPendingDelete = goal }
                            )
                        }
                    }
                    if (completedGoals.isNotEmpty()) {
                        item {
                            Text(
                                text = strings.goalsCompletedSection,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = AppStatusColors.Success,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(completedGoals, key = { it.id }) { goal ->
                            GoalCard(
                                goal = goal,
                                onEdit = {
                                    editingGoal = goal
                                    showEditor = true
                                },
                                onToggleComplete = {
                                    viewModel.saveGoal(goal.copy(isCompleted = !goal.isCompleted))
                                },
                                onToggleMilestone = {},
                                onDelete = { goalPendingDelete = goal }
                            )
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editingGoal = null
                showEditor = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(strings.goalsNew) },
            containerColor = palette.primary,
            contentColor = Color.White,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 16.dp + bottomNavPadding)
                .testTag("goals_add_fab")
        )
    }

    if (showEditor) {
        GoalEditorDialog(
            initial = editingGoal,
            onSave = { saved ->
                viewModel.saveGoal(saved)
                showEditor = false
                editingGoal = null
            },
            onDismiss = {
                showEditor = false
                editingGoal = null
            }
        )
    }

    val toDelete = goalPendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { goalPendingDelete = null },
            containerColor = palette.surface,
            title = { Text(strings.goalsDeleteTitle, color = palette.textPrimary) },
            text = { Text(strings.goalsDeleteBody, color = palette.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGoal(toDelete.id)
                        goalPendingDelete = null
                    },
                    modifier = Modifier.testTag("goals_delete_confirm_button")
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { goalPendingDelete = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun GoalCard(
    goal: PersonalGoalEntity,
    onEdit: () -> Unit,
    onToggleComplete: () -> Unit,
    onToggleMilestone: (String) -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val milestones = remember(goal.milestonesJson) { GoalMilestoneCodec.decode(goal.milestonesJson) }
    val progress = remember(goal) { goal.progressFraction() }
    val pct = (progress * 100f).roundToInt()

    Card(
        onClick = onEdit,
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        border = BorderStroke(1.dp, if (goal.isCompleted) AppStatusColors.Success.copy(alpha = 0.5f) else palette.cardBorder),
        shape = RoundedCornerShape(AppRadii.lg),
        modifier = Modifier.fillMaxWidth().testTag("goal_card_${goal.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleComplete) {
                    Icon(
                        imageVector = if (goal.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = strings.goalsMarkDone,
                        tint = if (goal.isCompleted) AppStatusColors.Success else palette.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        textDecoration = if (goal.isCompleted) TextDecoration.LineThrough else null,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${goal.category} • $pct%" + if (goal.pendingSync) " • ${strings.goalsOfflineNote}" else "",
                        fontSize = 11.sp,
                        color = if (goal.isCompleted) AppStatusColors.Success else palette.textSecondary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = palette.textSecondary)
                }
            }
            if (goal.description.isNotBlank()) {
                Text(
                    text = goal.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            if (goal.isCompleted) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = AppStatusColors.Success,
                    trackColor = AppStatusColors.Success.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
            } else {
                com.example.ui.components.GlowingPillProgressBar(
                    progress = progress,
                    height = 8.dp
                )
            }
            if (milestones.isNotEmpty() && !goal.isCompleted) {
                Spacer(Modifier.height(8.dp))
                milestones.take(4).forEach { ms ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = ms.completed,
                            onCheckedChange = { onToggleMilestone(ms.id) }
                        )
                        Text(
                            text = ms.title,
                            fontSize = 12.sp,
                            color = palette.textPrimary,
                            textDecoration = if (ms.completed) TextDecoration.LineThrough else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else if (goal.targetValue > 0.0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${goal.currentValue.roundToInt()} / ${goal.targetValue.roundToInt()} ${goal.unitLabel}",
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun GoalEditorDialog(
    initial: PersonalGoalEntity?,
    onSave: (PersonalGoalEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current

    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: PersonalGoalEntity.CATEGORY_ACADEMIC) }
    var targetText by remember(initial?.id) { mutableStateOf((initial?.targetValue ?: 100.0).roundToInt().toString()) }
    var currentText by remember(initial?.id) { mutableStateOf((initial?.currentValue ?: 0.0).roundToInt().toString()) }
    var unitLabel by remember(initial?.id) { mutableStateOf(initial?.unitLabel ?: "%") }
    var milestones by remember(initial?.id) { mutableStateOf(GoalMilestoneCodec.decode(initial?.milestonesJson.orEmpty())) }
    var newStep by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (initial == null) strings.goalsNew else strings.goalsEdit,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.goalsTitleHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal_editor_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.goalsDescHint) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(strings.goalsCategoryLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PersonalGoalEntity.ALL_CATEGORIES) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 11.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentText,
                        onValueChange = { currentText = it.filter(Char::isDigit).take(6) },
                        label = { Text(strings.goalsCurrentLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter(Char::isDigit).take(6) },
                        label = { Text(strings.goalsTargetLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitLabel,
                        onValueChange = { unitLabel = it.take(8) },
                        label = { Text(strings.goalsUnitLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Text(strings.goalsMilestonesLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                milestones.forEachIndexed { idx, ms ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = ms.completed,
                            onCheckedChange = { checked ->
                                milestones = milestones.toMutableList().also { it[idx] = ms.copy(completed = checked) }
                            }
                        )
                        Text(ms.title, modifier = Modifier.weight(1f), color = palette.textPrimary)
                        IconButton(onClick = { milestones = milestones.toMutableList().also { it.removeAt(idx) } }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newStep,
                        onValueChange = { newStep = it },
                        placeholder = { Text(strings.goalsAddMilestone, fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val t = newStep.trim()
                            if (t.isNotEmpty()) {
                                milestones = milestones + GoalMilestone(title = t)
                                newStep = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.AddCircle, contentDescription = strings.goalsAddMilestone, tint = palette.primary)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = title.isNotBlank(),
                        onClick = {
                            val base = initial ?: PersonalGoalEntity(title = title.trim())
                            val target = targetText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0
                            val current = currentText.toDoubleOrNull()?.coerceIn(0.0, target) ?: 0.0
                            onSave(
                                base.copy(
                                    title = title.trim(),
                                    description = description.trim(),
                                    category = category,
                                    targetValue = target,
                                    currentValue = current,
                                    unitLabel = unitLabel.ifBlank { "%" },
                                    milestonesJson = GoalMilestoneCodec.encode(milestones),
                                    pendingSync = true,
                                    updatedAtMillis = System.currentTimeMillis()
                                )
                            )
                        },
                        modifier = Modifier.testTag("goal_editor_save_button")
                    ) {
                        Text(strings.save)
                    }
                }
            }
        }
    }
}
