package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudPhoneReviewUser
import com.example.cloud.CloudSyncClient
import com.example.cloud.OutreachChannel
import com.example.cloud.ReviewActivityTier
import com.example.cloud.ReviewGroupFilter
import com.example.cloud.ReviewOutreachHelper
import com.example.cloud.ReviewSentiment
import com.example.cloud.ReviewTemplateKind
import com.example.data.UniversityTimetablesCatalog
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch

@Composable
fun AdminReviewsTab(
    queueUsers: List<CloudPhoneReviewUser>,
    isLoading: Boolean,
    loadError: String?,
    adminToken: String,
    currentMonthKey: String,
    onRefresh: () -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val monthDisplay = remember(currentMonthKey) { ReviewOutreachHelper.formatMonthDisplay(currentMonthKey) }
    val shortMonth = remember(currentMonthKey) { ReviewOutreachHelper.formatShortMonth(currentMonthKey) }
    val daysToReset = remember(currentMonthKey) { ReviewOutreachHelper.daysUntilMonthRefresh() }
    val nextResetDate = remember(currentMonthKey) { ReviewOutreachHelper.nextMonthResetLabel() }

    var groupFilter by remember { mutableStateOf(ReviewGroupFilter.TO_TEXT) }
    var activityFilter by remember { mutableStateOf(ReviewActivityTier.ALL) }
    var selectedUniversity by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    var isActionBusy by remember { mutableStateOf(false) }
    var composerTarget by remember { mutableStateOf<CloudPhoneReviewUser?>(null) }
    var composerInitialTemplate by remember { mutableStateOf<ReviewTemplateKind?>(null) }
    var playStoreMigrationMode by remember { mutableStateOf(false) }
    var outcomeTarget by remember { mutableStateOf<CloudPhoneReviewUser?>(null) }
    var recentOutreachUser by remember { mutableStateOf<CloudPhoneReviewUser?>(null) }

    val activePool = remember(queueUsers) { queueUsers.filter { !it.optedOut } }
    val toTextCount = remember(activePool) { activePool.count { !it.isContactedThisMonth } }
    val textedCount = remember(activePool) { activePool.count { it.isContactedThisMonth } }
    val followUpCount = remember(activePool) {
        activePool.count {
            it.isContactedThisMonth && (
                it.sentimentTag.equals(ReviewSentiment.ISSUE_REPORTED.key, ignoreCase = true) ||
                    it.sentimentTag.equals(ReviewSentiment.NO_REPLY.key, ignoreCase = true)
                )
        }
    }
    val optedOutCount = remember(queueUsers) { queueUsers.count { it.optedOut } }

    val universitiesBreakdown = remember(queueUsers) {
        queueUsers.groupBy { it.university.ifBlank { "Other" } }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
    }

    val filteredUsers = remember(queueUsers, groupFilter, activityFilter, selectedUniversity, searchQuery) {
        val q = searchQuery.trim().lowercase()
        queueUsers.filter { user ->
            val groupOk = when (groupFilter) {
                ReviewGroupFilter.TO_TEXT -> !user.optedOut && !user.isContactedThisMonth
                ReviewGroupFilter.TEXTED -> !user.optedOut && user.isContactedThisMonth
                ReviewGroupFilter.FOLLOW_UP -> !user.optedOut && user.isContactedThisMonth && (
                    user.sentimentTag.equals(ReviewSentiment.ISSUE_REPORTED.key, ignoreCase = true) ||
                        user.sentimentTag.equals(ReviewSentiment.NO_REPLY.key, ignoreCase = true)
                    )
                ReviewGroupFilter.OPTED_OUT -> user.optedOut
            }
            val tierOk = activityFilter == ReviewActivityTier.ALL ||
                ReviewOutreachHelper.classifyActivityTier(user.createdAt, user.lastSignInAt) == activityFilter
            val uniOk = selectedUniversity == "ALL" ||
                user.university.equals(selectedUniversity, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                user.fullName.lowercase().contains(q) ||
                user.phoneNumber.lowercase().contains(q) ||
                user.university.lowercase().contains(q) ||
                user.stream.lowercase().contains(q)
            groupOk && tierOk && uniOk && queryOk
        }
    }

    fun launchAndLogMessage(student: CloudPhoneReviewUser, channel: OutreachChannel, message: String) {
        val launched = when (channel) {
            OutreachChannel.WHATSAPP -> {
                val uri = ReviewOutreachHelper.buildWhatsAppUri(student.phoneNumber, message)
                if (uri == null) {
                    onStatusMessage("Invalid phone number for ${student.fullName}.")
                    false
                } else {
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                        true
                    } catch (_: ActivityNotFoundException) {
                        onStatusMessage("WhatsApp is not installed on this device. Try SMS instead.")
                        false
                    }
                }
            }
            OutreachChannel.SMS -> {
                val uri = ReviewOutreachHelper.buildSmsUri(student.phoneNumber)
                if (uri == null) {
                    onStatusMessage("Invalid phone number for ${student.fullName}.")
                    false
                } else {
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_SENDTO, uri).apply {
                                putExtra("sms_body", message)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                        true
                    } catch (_: ActivityNotFoundException) {
                        onStatusMessage("No SMS app available on this device.")
                        false
                    }
                }
            }
        }

        if (!launched) return

        scope.launch {
            isActionBusy = true
            CloudSyncClient.adminLogReviewOutreach(
                accessToken = adminToken,
                targetUserId = student.id,
                reviewMonth = currentMonthKey,
                channel = channel.key,
                messagePreview = message.take(280),
                sentimentTag = if (student.isContactedThisMonth) student.sentimentTag else ReviewSentiment.PENDING_REPLY.key,
                adminNote = student.adminNote
            ).onSuccess {
                composerTarget = null
                composerInitialTemplate = null
                recentOutreachUser = student
                onStatusMessage("Opened ${channel.label} for ${student.fullName} & moved to Texted ($shortMonth).")
                onRefresh()
            }.onFailure { err ->
                onStatusMessage(err.message ?: "Opened ${channel.label}, but failed to save outreach log.")
            }
            isActionBusy = false
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // 1. Monthly Cycle Progress Hero Card
        item(key = "review_cycle_hero") {
            MonthlyCycleProgressCard(
                monthDisplay = monthDisplay,
                nextResetDate = nextResetDate,
                daysToReset = daysToReset,
                totalEligible = activePool.size,
                toTextCount = toTextCount,
                textedCount = textedCount,
                followUpCount = followUpCount,
                isLoading = isLoading,
                onSelectGroup = { groupFilter = it },
                onRefresh = onRefresh
            )
        }

        // 1b. Dedicated Play Store Switch Mode card for migrating legacy APK users
        item(key = "play_store_migration_mode_card") {
            Surface(
                color = if (playStoreMigrationMode) palette.primaryContainer.copy(alpha = 0.72f) else palette.cardBackground,
                shape = RoundedCornerShape(AppRadii.md),
                border = BorderStroke(
                    1.dp,
                    if (playStoreMigrationMode) palette.primary.copy(alpha = 0.45f) else palette.cardBorder.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reviews_play_store_mode_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(AppRadii.sm))
                            .background(palette.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shop,
                            contentDescription = "Google Play Store switch mode",
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Play Store Switch Mode",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Pre-fills instructions to uninstall older APKs and install from Google Play.",
                            fontSize = 11.sp,
                            color = palette.textSecondary,
                            lineHeight = 14.sp
                        )
                    }
                    Switch(
                        checked = playStoreMigrationMode,
                        onCheckedChange = { playStoreMigrationMode = it },
                        modifier = Modifier.testTag("reviews_play_store_mode_toggle")
                    )
                }
            }
        }

        // Quick 1-tap Undo banner immediately after sending a message
        item(key = "recent_outreach_undo") {
            AnimatedVisibility(
                visible = recentOutreachUser != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val recent = recentOutreachUser
                if (recent != null) {
                    Surface(
                        color = Color(0xFF00B894).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF00B894).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Logged ${recent.fullName} as Texted ($shortMonth).",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        isActionBusy = true
                                        CloudSyncClient.adminUndoReviewOutreach(
                                            accessToken = adminToken,
                                            targetUserId = recent.id,
                                            reviewMonth = currentMonthKey
                                        ).onSuccess {
                                            recentOutreachUser = null
                                            onStatusMessage("Moved ${recent.fullName} back to To Text.")
                                            onRefresh()
                                        }.onFailure { err ->
                                            onStatusMessage(err.message ?: "Could not undo outreach.")
                                        }
                                        isActionBusy = false
                                    }
                                },
                                enabled = !isActionBusy
                            ) {
                                Text("Undo", fontWeight = FontWeight.Bold, color = Color(0xFF00B894))
                            }
                        }
                    }
                }
            }
        }

        if (loadError != null) {
            item(key = "reviews_error") {
                Surface(
                    color = Color(0xFFFF7675).copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = loadError,
                            fontSize = 12.sp,
                            color = Color(0xFFD63031),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRefresh) {
                            Text("Retry", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Grouping Chips + Search + Filters
        item(key = "reviews_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ReviewGroupFilter.entries, key = { it.name }) { group ->
                        val count = when (group) {
                            ReviewGroupFilter.TO_TEXT -> toTextCount
                            ReviewGroupFilter.TEXTED -> textedCount
                            ReviewGroupFilter.FOLLOW_UP -> followUpCount
                            ReviewGroupFilter.OPTED_OUT -> optedOutCount
                        }
                        val selected = groupFilter == group
                        FilterChip(
                            selected = selected,
                            onClick = { groupFilter = group },
                            label = {
                                Text(
                                    text = "${group.label} ($count)",
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("reviews_group_${group.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search phone student, number, uni or stream...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reviews_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ReviewActivityTier.entries, key = { it.name }) { tier ->
                        val selected = activityFilter == tier
                        FilterChip(
                            selected = selected,
                            onClick = { activityFilter = tier },
                            label = {
                                Text(
                                    text = tier.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primaryContainer,
                                selectedLabelColor = palette.onPrimaryContainer
                            )
                        )
                    }
                }

                if (universitiesBreakdown.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(universitiesBreakdown, key = { it.first }) { (uni, count) ->
                            val isSelected = selectedUniversity.equals(uni, ignoreCase = true)
                            Surface(
                                color = if (isSelected) palette.primary else palette.cardBackground.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) palette.primary else palette.cardBorder.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedUniversity = if (isSelected) "ALL" else uni
                                    }
                            ) {
                                Text(
                                    text = "$uni: $count",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isLoading && queueUsers.isEmpty()) {
            item(key = "reviews_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = palette.primary)
                }
            }
        } else if (filteredUsers.isEmpty()) {
            item(key = "reviews_empty") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            tint = Color(0xFF00B894),
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = when {
                                queueUsers.isEmpty() -> "No phone-signed-in students loaded yet"
                                groupFilter == ReviewGroupFilter.TO_TEXT && toTextCount == 0 ->
                                    "All phone users have been texted for $monthDisplay! Queue auto-resets $nextResetDate."
                                else -> "No students match this filter"
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        } else {
            items(filteredUsers, key = { it.id }) { student ->
                PhoneReviewStudentCard(
                    student = student,
                    isBusy = isActionBusy,
                    playStoreMode = playStoreMigrationMode,
                    onCompose = {
                        composerInitialTemplate = if (playStoreMigrationMode) {
                            ReviewTemplateKind.PLAY_STORE_MIGRATION_EN
                        } else {
                            null
                        }
                        composerTarget = student
                    },
                    onSendPlayStore = {
                        composerInitialTemplate = ReviewTemplateKind.PLAY_STORE_MIGRATION_EN
                        composerTarget = student
                    },
                    onEditOutcome = { outcomeTarget = student },
                    onUndo = {
                        scope.launch {
                            isActionBusy = true
                            CloudSyncClient.adminUndoReviewOutreach(
                                accessToken = adminToken,
                                targetUserId = student.id,
                                reviewMonth = currentMonthKey
                            ).onSuccess {
                                onStatusMessage("Moved ${student.fullName} back to To Text.")
                                onRefresh()
                            }.onFailure { err ->
                                onStatusMessage(err.message ?: "Failed to undo outreach.")
                            }
                            isActionBusy = false
                        }
                    },
                    onToggleOptOut = { optOut ->
                        scope.launch {
                            isActionBusy = true
                            CloudSyncClient.adminSetReviewOptOut(
                                accessToken = adminToken,
                                targetUserId = student.id,
                                optedOut = optOut
                            ).onSuccess {
                                onStatusMessage(
                                    if (optOut) "${student.fullName} marked Opted Out (DNC)."
                                    else "${student.fullName} re-enabled for monthly reviews."
                                )
                                onRefresh()
                            }.onFailure { err ->
                                onStatusMessage(err.message ?: "Could not update opt-out state.")
                            }
                            isActionBusy = false
                        }
                    }
                )
            }
        }
    }

    val composeStudent = composerTarget
    if (composeStudent != null) {
        ReviewComposerDialog(
            student = composeStudent,
            monthDisplay = monthDisplay,
            isBusy = isActionBusy,
            initialTemplate = composerInitialTemplate,
            onDismiss = {
                composerTarget = null
                composerInitialTemplate = null
            },
            onSend = { channel, message ->
                launchAndLogMessage(composeStudent, channel, message)
            }
        )
    }

    val outcomeStudent = outcomeTarget
    if (outcomeStudent != null) {
        ReviewOutcomeDialog(
            student = outcomeStudent,
            isBusy = isActionBusy,
            onDismiss = { outcomeTarget = null },
            onSave = { sentiment, note ->
                scope.launch {
                    isActionBusy = true
                    CloudSyncClient.adminLogReviewOutreach(
                        accessToken = adminToken,
                        targetUserId = outcomeStudent.id,
                        reviewMonth = currentMonthKey,
                        channel = outcomeStudent.channel.ifBlank { OutreachChannel.WHATSAPP.key },
                        messagePreview = outcomeStudent.messagePreview,
                        sentimentTag = sentiment.key,
                        adminNote = note
                    ).onSuccess {
                        outcomeTarget = null
                        onStatusMessage("Saved ${sentiment.label} for ${outcomeStudent.fullName}.")
                        onRefresh()
                    }.onFailure { err ->
                        onStatusMessage(err.message ?: "Failed to save feedback outcome.")
                    }
                    isActionBusy = false
                }
            }
        )
    }
}

@Composable
private fun MonthlyCycleProgressCard(
    monthDisplay: String,
    nextResetDate: String,
    daysToReset: Int,
    totalEligible: Int,
    toTextCount: Int,
    textedCount: Int,
    followUpCount: Int,
    isLoading: Boolean,
    onSelectGroup: (ReviewGroupFilter) -> Unit,
    onRefresh: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current
    val targetFraction = if (totalEligible <= 0) 0f else (textedCount.toFloat() / totalEligible.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(
            durationMillis = if (perf.reducedMotion) 120 else 220,
            easing = FastOutSlowInEasing
        ),
        label = "monthly_review_progress"
    )
    val liveGreen = AppStatusColors.Success

    Card(
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(1.dp, palette.cardStrokeBrush),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reviews_monthly_cycle_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            palette.primaryContainer.copy(alpha = 0.96f),
                            palette.surfaceVariant.copy(alpha = 0.72f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$monthDisplay Reviews",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.onPrimaryContainer
                        )
                        Text(
                            text = "Auto-refreshes $nextResetDate (${daysToReset}d left)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(palette.cardBackground.copy(alpha = 0.78f))
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.primary)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh queue", tint = palette.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = if (toTextCount == 0 && totalEligible > 0) liveGreen else palette.primary,
                    trackColor = palette.cardBackground.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReviewCycleMiniPill(
                        label = "To Text",
                        value = "$toTextCount",
                        onClick = { onSelectGroup(ReviewGroupFilter.TO_TEXT) },
                        modifier = Modifier.weight(1f)
                    )
                    ReviewCycleMiniPill(
                        label = "Texted",
                        value = "$textedCount",
                        onClick = { onSelectGroup(ReviewGroupFilter.TEXTED) },
                        modifier = Modifier.weight(1f)
                    )
                    ReviewCycleMiniPill(
                        label = "Follow-Up",
                        value = "$followUpCount",
                        onClick = { onSelectGroup(ReviewGroupFilter.FOLLOW_UP) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewCycleMiniPill(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = palette.cardBackground.copy(alpha = 0.82f),
        shape = RoundedCornerShape(12.dp),
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp)
        ) {
            Text(text = value, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.textPrimary)
            Text(text = label, fontSize = 10.sp, color = palette.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun PhoneReviewStudentCard(
    student: CloudPhoneReviewUser,
    isBusy: Boolean,
    playStoreMode: Boolean,
    onCompose: () -> Unit,
    onSendPlayStore: () -> Unit,
    onEditOutcome: () -> Unit,
    onUndo: () -> Unit,
    onToggleOptOut: (Boolean) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val initial = student.fullName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
    val uniAbbr = UniversityTimetablesCatalog.getUniversityAbbreviation(student.university)
    val tier = remember(student.createdAt, student.lastSignInAt) {
        ReviewOutreachHelper.classifyActivityTier(student.createdAt, student.lastSignInAt)
    }
    val sentiment = remember(student.sentimentTag) { ReviewSentiment.fromKey(student.sentimentTag) }

    Card(
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, palette.cardStrokeBrush),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_student_card_${student.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = initial, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = palette.primary)
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = student.fullName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = when (tier) {
                                ReviewActivityTier.NEW_USER -> Color(0xFF00B894).copy(alpha = 0.16f)
                                ReviewActivityTier.QUIET -> Color(0xFFE17055).copy(alpha = 0.16f)
                                else -> palette.primary.copy(alpha = 0.12f)
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = tier.label,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = when (tier) {
                                    ReviewActivityTier.NEW_USER -> Color(0xFF00B894)
                                    ReviewActivityTier.QUIET -> Color(0xFFD63031)
                                    else -> palette.primary
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = "$uniAbbr • ${student.stream} • ${student.phoneNumber}",
                        fontSize = 11.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (student.totalMonthsContacted > 0 && !student.isContactedThisMonth && student.previousSentimentTag.isNotBlank()) {
                val prevSentiment = ReviewSentiment.fromKey(student.previousSentimentTag)
                Text(
                    text = "History (${student.totalMonthsContacted}x): ${prevSentiment.shortBadge}" +
                        if (student.previousAdminNote.isNotBlank()) " — ${student.previousAdminNote}" else "",
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (student.isContactedThisMonth && !student.optedOut) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = palette.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        onClick = onEditOutcome
                    ) {
                        Text(
                            text = "${sentiment.shortBadge} • Tap to edit",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "via ${student.channel.ifBlank { "WhatsApp" }}",
                        fontSize = 11.sp,
                        color = palette.textSecondary
                    )
                }
                if (student.adminNote.isNotBlank()) {
                    Text(
                        text = "Note: ${student.adminNote}",
                        fontSize = 11.sp,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Action Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                when {
                    student.optedOut -> {
                        OutlinedButton(
                            onClick = { onToggleOptOut(false) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Re-enable Monthly Reviews", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    student.isContactedThisMonth -> {
                        OutlinedButton(
                            onClick = onCompose,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (playStoreMode) "Play Store" else "Follow Up",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onEditOutcome,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Outcome", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (!playStoreMode) {
                            IconButton(
                                onClick = onSendPlayStore,
                                enabled = !isBusy,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("review_play_store_btn_${student.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shop,
                                    contentDescription = "Send Play Store switch instructions",
                                    tint = palette.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = onUndo,
                            enabled = !isBusy,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Move back to To Text",
                                tint = palette.textSecondary
                            )
                        }
                    }
                    else -> {
                        Button(
                            onClick = onCompose,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("review_compose_btn_${student.id}")
                        ) {
                            Icon(
                                imageVector = if (playStoreMode) Icons.Default.Shop else Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (playStoreMode) "Send Play Store" else "Tailor & Text",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }
                        if (!playStoreMode) {
                            OutlinedButton(
                                onClick = onSendPlayStore,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("review_play_store_btn_${student.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shop,
                                    contentDescription = "Send Play Store switch instructions",
                                    tint = palette.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        IconButton(
                            onClick = { onToggleOptOut(true) },
                            enabled = !isBusy,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = "Mark Opted Out (Do Not Contact)",
                                tint = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
