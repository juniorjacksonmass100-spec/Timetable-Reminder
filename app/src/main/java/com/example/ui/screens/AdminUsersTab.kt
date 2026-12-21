package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudActiveUserRow
import com.example.data.UniversityTimetablesCatalog
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.ThemeStyle
import java.util.Calendar
import kotlin.math.sin

import com.example.ui.components.ConfirmDeleteDialog

private enum class UserContactFilter(val label: String) {
    ALL("All"),
    PHONE("Phone"),
    EMAIL("Email"),
    DUPLICATES("Duplicates")
}

internal fun normalizeUserName(name: String): String =
    name.trim().lowercase().replace(Regex("\\s+"), " ")

internal fun findDuplicateNameGroups(
    users: List<CloudActiveUserRow>
): List<Pair<String, List<CloudActiveUserRow>>> {
    return users
        .filter { normalizeUserName(it.fullName).isNotBlank() && normalizeUserName(it.fullName) != "student" }
        .groupBy { normalizeUserName(it.fullName) }
        .filterValues { it.size > 1 }
        .entries
        .sortedByDescending { it.value.size }
        .map { entry ->
            val displayTitle = entry.value.first().fullName.trim().ifBlank { entry.key }
            displayTitle to entry.value.sortedByDescending { it.createdAt }
        }
}

private fun formatShortDate(isoRaw: String): String {
    if (isoRaw.length < 10) return ""
    val datePart = isoRaw.substring(0, 10)
    val parts = datePart.split("-")
    if (parts.size != 3) return datePart
    val monthName = when (parts[1]) {
        "01" -> "Jan"; "02" -> "Feb"; "03" -> "Mar"; "04" -> "Apr"
        "05" -> "May"; "06" -> "Jun"; "07" -> "Jul"; "08" -> "Aug"
        "09" -> "Sep"; "10" -> "Oct"; "11" -> "Nov"; "12" -> "Dec"
        else -> parts[1]
    }
    return "${parts[2]} $monthName ${parts[0]}"
}

@Composable
fun AdminUsersTab(
    users: List<CloudActiveUserRow>,
    isLoading: Boolean,
    loadError: String?,
    onRefresh: () -> Unit,
    onDeleteUser: ((CloudActiveUserRow) -> Unit)? = null,
    isDeletingUserId: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    var searchQuery by remember { mutableStateOf("") }
    var contactFilter by remember { mutableStateOf(UserContactFilter.ALL) }
    var selectedUniversity by remember { mutableStateOf("ALL") }
    var userPendingDelete by remember { mutableStateOf<CloudActiveUserRow?>(null) }

    val totalUsers = users.size
    val universitiesBreakdown = remember(users) {
        users.groupBy { it.university.ifBlank { "Other" } }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
    }
    val duplicateGroups = remember(users) { findDuplicateNameGroups(users) }
    val duplicateUserIds = remember(duplicateGroups) {
        duplicateGroups.flatMap { group -> group.second.map { it.id } }.toSet()
    }

    val filteredUsers = remember(users, searchQuery, contactFilter, selectedUniversity, duplicateUserIds) {
        val q = searchQuery.trim().lowercase()
        users.filter { user ->
            val filterOk = when (contactFilter) {
                UserContactFilter.ALL -> true
                UserContactFilter.PHONE -> user.contactType.equals("Phone", ignoreCase = true) || user.phoneNumber.isNotBlank()
                UserContactFilter.EMAIL -> user.contactType.equals("Email", ignoreCase = true) || user.email.isNotBlank()
                UserContactFilter.DUPLICATES -> user.id in duplicateUserIds
            }
            val uniOk = selectedUniversity == "ALL" || user.university.equals(selectedUniversity, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                user.fullName.lowercase().contains(q) ||
                user.university.lowercase().contains(q) ||
                user.stream.lowercase().contains(q) ||
                user.contactValue.lowercase().contains(q) ||
                user.phoneNumber.lowercase().contains(q) ||
                user.email.lowercase().contains(q)
            filterOk && uniOk && queryOk
        }
    }
    val filteredDuplicateGroups = remember(filteredUsers) {
        findDuplicateNameGroups(filteredUsers)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // 1. Live Organic Active Users Hero Card
        item(key = "live_users_card") {
            LiveActiveUsersCard(
                activeCount = totalUsers,
                phoneCount = users.count { it.contactType.equals("Phone", ignoreCase = true) || it.phoneNumber.isNotBlank() },
                emailCount = users.count { it.email.isNotBlank() },
                universitiesBreakdown = universitiesBreakdown,
                selectedUniversity = selectedUniversity,
                isLoading = isLoading,
                onSelectUniversity = { uni ->
                    selectedUniversity = if (selectedUniversity == uni) "ALL" else uni
                },
                onRefresh = onRefresh
            )
        }

        if (loadError != null) {
            item(key = "users_error") {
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

        // 2. Search & Contact Type Filter Bar
        item(key = "users_search_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search name, university, phone or email...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_users_search")
                )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(UserContactFilter.entries, key = { it.name }) { f ->
                        val selected = contactFilter == f
                        val chipText = if (f == UserContactFilter.DUPLICATES && duplicateGroups.isNotEmpty()) {
                            "${f.label} (${duplicateGroups.size})"
                        } else {
                            f.label
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { contactFilter = f },
                            label = {
                                Text(
                                    text = chipText,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = palette.onPrimary
                            ),
                            modifier = Modifier.testTag("admin_users_filter_${f.name.lowercase()}")
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (selectedUniversity == "ALL") {
                            "Signed-In Students (${filteredUsers.size})"
                        } else {
                            "$selectedUniversity Students (${filteredUsers.size})"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = palette.textPrimary
                    )
                    if (selectedUniversity != "ALL") {
                        TextButton(onClick = { selectedUniversity = "ALL" }) {
                            Text("Show All Unis", fontSize = 11.sp, color = palette.primary)
                        }
                    }
                }
            }
        }

        if (isLoading && users.isEmpty()) {
            item(key = "users_loading") {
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
            item(key = "users_empty") {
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
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = if (users.isEmpty()) "No active students loaded yet" else "No students match your filter",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        } else if (contactFilter == UserContactFilter.DUPLICATES) {
            if (filteredDuplicateGroups.isEmpty()) {
                item(key = "duplicates_empty") {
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
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = AppStatusColors.Success,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "No duplicate names found",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            } else {
                items(filteredDuplicateGroups, key = { "dup_${normalizeUserName(it.first)}" }) { (groupName, groupUsers) ->
                    Surface(
                        color = palette.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(AppRadii.md),
                        border = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.6f)) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = groupName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = AppStatusColors.Warning.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${groupUsers.size} accounts",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppStatusColors.Warning,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            groupUsers.forEach { student ->
                                ActiveStudentRowCard(
                                    student = student,
                                    isDeleting = isDeletingUserId == student.id,
                                    onDeleteClick = if (onDeleteUser != null && !student.role.equals("admin", ignoreCase = true)) {
                                        { userPendingDelete = student }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredUsers, key = { it.id }) { student ->
                ActiveStudentRowCard(
                    student = student,
                    isDeleting = isDeletingUserId == student.id,
                    onDeleteClick = if (onDeleteUser != null && !student.role.equals("admin", ignoreCase = true)) {
                        { userPendingDelete = student }
                    } else null
                )
            }
        }
    }

    userPendingDelete?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete user account?",
            body = "Permanently remove ${target.fullName} (${target.contactValue}) from the cloud database? This cannot be undone.",
            confirmLabel = "Delete User",
            onConfirm = {
                userPendingDelete = null
                onDeleteUser?.invoke(target)
            },
            onDismiss = { userPendingDelete = null }
        )
    }
}

@Composable
private fun LiveActiveUsersCard(
    activeCount: Int,
    phoneCount: Int,
    emailCount: Int,
    universitiesBreakdown: List<Pair<String, Int>>,
    selectedUniversity: String,
    isLoading: Boolean,
    onSelectUniversity: (String) -> Unit,
    onRefresh: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current

    val animatedCount by animateIntAsState(
        targetValue = activeCount,
        animationSpec = tween(durationMillis = if (perf.reducedMotion) 200 else 750, easing = FastOutSlowInEasing),
        label = "active_users_counter"
    )

    val livePulseScale: Float
    val mascotFloat: Float
    if (perf.allowDecorativeInfiniteAnim) {
        val infinite = rememberInfiniteTransition(label = "live_users_animations")
        val pulseAnim by infinite.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "live_dot_pulse"
        )
        val floatAnim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "badge_float_phase"
        )
        livePulseScale = pulseAnim
        mascotFloat = floatAnim
    } else {
        livePulseScale = 1f
        mascotFloat = 0f
    }

    val liveGreen = AppStatusColors.Success

    Card(
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(1.dp, palette.cardStrokeBrush),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_live_users_card")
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
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Header Row: Live Pulse Indicator + Refresh Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = liveGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .scale(livePulseScale)
                                    .clip(CircleShape)
                                    .background(liveGreen)
                            )
                            Text(
                                text = "LIVE ACTIVE USERS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = liveGreen
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.cardBackground.copy(alpha = 0.75f))
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = palette.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh Users",
                                tint = palette.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Organic Active User Count Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "$animatedCount",
                                fontSize = 40.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.onPrimaryContainer
                            )
                            Text(
                                text = "active students",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onPrimaryContainer.copy(alpha = 0.78f),
                                modifier = Modifier.padding(bottom = 7.dp)
                            )
                        }
                        Text(
                            text = if (universitiesBreakdown.size == 1) {
                                "Organic live count across 1 university"
                            } else {
                                "Organic live count across ${universitiesBreakdown.size} universities"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    OrganicUsersPulseBadge(
                        phase = mascotFloat,
                        primaryColor = palette.primary,
                        liveGreen = liveGreen
                    )
                }

                // Contact Split Summary Row (Symmetric 3-column mini stats)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GoalMiniStatPill(
                        label = "Phone Users",
                        value = "$phoneCount",
                        icon = Icons.Default.Phone,
                        modifier = Modifier.weight(1f)
                    )
                    GoalMiniStatPill(
                        label = "Email Users",
                        value = "$emailCount",
                        icon = Icons.Default.Email,
                        modifier = Modifier.weight(1f)
                    )
                    GoalMiniStatPill(
                        label = "Universities",
                        value = "${universitiesBreakdown.size}",
                        icon = Icons.Default.AccountBalance,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Interactive Per-University Chips
                AnimatedVisibility(
                    visible = universitiesBreakdown.isNotEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(universitiesBreakdown, key = { it.first }) { (uni, count) ->
                            val isSelected = selectedUniversity.equals(uni, ignoreCase = true)
                            Surface(
                                color = if (isSelected) palette.primary else palette.cardBackground.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) palette.primary else palette.cardBorder.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectUniversity(uni) }
                            ) {
                                Text(
                                    text = "$uni: $count",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
private fun OrganicUsersPulseBadge(
    phase: Float,
    primaryColor: Color,
    liveGreen: Color
) {
    val palette = LocalTimeThemePalette.current
    val pulse = 0.82f + 0.18f * ((sin(phase.toDouble()).toFloat() + 1f) / 2f)
    Box(
        modifier = Modifier.size(64.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val glowRadius = (size.minDimension / 2f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to liveGreen.copy(alpha = 0.32f * pulse),
                        0.6f to primaryColor.copy(alpha = 0.14f * pulse),
                        1f to Color.Transparent
                    ),
                    center = center,
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = center
            )
            drawCircle(
                color = palette.cardBackground.copy(alpha = 0.85f),
                radius = 22.dp.toPx(),
                center = center
            )
            drawCircle(
                color = liveGreen.copy(alpha = 0.5f),
                radius = 22.dp.toPx(),
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }
        Icon(
            imageVector = Icons.Default.Groups,
            contentDescription = "Active students",
            tint = primaryColor,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun GoalMiniStatPill(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = palette.cardBackground.copy(alpha = 0.78f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = palette.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(text = value, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.textPrimary)
            }
            Text(text = label, fontSize = 10.sp, color = palette.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun ActiveStudentRowCard(
    student: CloudActiveUserRow,
    isDeleting: Boolean = false,
    onDeleteClick: (() -> Unit)? = null
) {
    val palette = LocalTimeThemePalette.current
    val initial = student.fullName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
    val isAdmin = student.role.equals("admin", ignoreCase = true)
    val uniFullName = UniversityTimetablesCatalog.getUniversityFullName(student.university)
    val joinedLabel = remember(student.createdAt) { formatShortDate(student.createdAt) }
    val contactIcon = if (student.contactType.equals("Phone", ignoreCase = true)) {
        Icons.Default.Phone
    } else {
        Icons.Default.Email
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        shape = RoundedCornerShape(16.dp),
        border = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.5f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = palette.primary
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                    if (isAdmin) {
                        Surface(
                            color = palette.primary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "ADMIN",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                // University + Stream
                val uniAbbr = UniversityTimetablesCatalog.getUniversityAbbreviation(student.university)
                Text(
                    text = "$uniFullName ($uniAbbr) • ${student.stream}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Sign-in Contact (Phone or Email) + Join Date
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = contactIcon,
                            contentDescription = student.contactType,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${student.contactType}: ${student.contactValue}",
                            fontSize = 11.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (joinedLabel.isNotBlank()) {
                        Text(
                            text = joinedLabel,
                            fontSize = 10.sp,
                            color = palette.textSecondary.copy(alpha = 0.78f)
                        )
                    }
                }

                if (student.phoneNumber.isNotBlank() && student.email.isNotBlank()) {
                    Text(
                        text = "Email: ${student.email}",
                        fontSize = 10.sp,
                        color = palette.textSecondary.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onDeleteClick != null) {
                IconButton(
                    onClick = onDeleteClick,
                    enabled = !isDeleting,
                    modifier = Modifier.testTag("admin_delete_user_${student.id}")
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = AppStatusColors.Danger
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete ${student.fullName}",
                            tint = AppStatusColors.Danger,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
