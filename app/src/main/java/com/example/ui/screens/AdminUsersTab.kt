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
import kotlin.math.ceil
import kotlin.math.sin

const val DECEMBER_20_USER_GOAL = 200

private enum class UserContactFilter(val label: String) {
    ALL("All"),
    PHONE("Phone"),
    EMAIL("Email")
}

private data class Dec20GoalStatus(
    val daysRemaining: Int,
    val hoursRemaining: Int,
    val remainingNeeded: Int,
    val dailyPaceNeeded: Int,
    val targetLabel: String
)

private fun computeDec20GoalStatus(activeCount: Int): Dec20GoalStatus {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply {
        val currentYear = now.get(Calendar.YEAR)
        val dec20ThisYear = Calendar.getInstance().apply {
            set(currentYear, Calendar.DECEMBER, 20, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val useYear = if (now.after(dec20ThisYear)) currentYear + 1 else currentYear
        set(useYear, Calendar.DECEMBER, 20, 23, 59, 59)
        set(Calendar.MILLISECOND, 999)
    }

    val diffMs = (target.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
    val totalHours = (diffMs / 3_600_000L).toInt()
    val days = totalHours / 24
    val hours = totalHours % 24
    val remaining = (DECEMBER_20_USER_GOAL - activeCount).coerceAtLeast(0)
    val effectiveDays = days.coerceAtLeast(1)
    val pace = if (remaining == 0) 0 else ceil(remaining.toDouble() / effectiveDays.toDouble()).toInt()
    return Dec20GoalStatus(
        daysRemaining = days,
        hoursRemaining = hours,
        remainingNeeded = remaining,
        dailyPaceNeeded = pace,
        targetLabel = "20 Dec ${target.get(Calendar.YEAR)}"
    )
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
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    var searchQuery by remember { mutableStateOf("") }
    var contactFilter by remember { mutableStateOf(UserContactFilter.ALL) }
    var selectedUniversity by remember { mutableStateOf("ALL") }

    val totalUsers = users.size
    val universitiesBreakdown = remember(users) {
        users.groupBy { it.university.ifBlank { "Other" } }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
    }

    val filteredUsers = remember(users, searchQuery, contactFilter, selectedUniversity) {
        val q = searchQuery.trim().lowercase()
        users.filter { user ->
            val filterOk = when (contactFilter) {
                UserContactFilter.ALL -> true
                UserContactFilter.PHONE -> user.contactType.equals("Phone", ignoreCase = true) || user.phoneNumber.isNotBlank()
                UserContactFilter.EMAIL -> user.contactType.equals("Email", ignoreCase = true) || user.email.isNotBlank()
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // 1. Live Active Users & Dec 20 200-Student Goal Hero Card
        item(key = "live_goal_card") {
            LiveActiveUsersGoalCard(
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UserContactFilter.entries.forEach { f ->
                        val selected = contactFilter == f
                        FilterChip(
                            selected = selected,
                            onClick = { contactFilter = f },
                            label = {
                                Text(
                                    text = f.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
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
        } else {
            items(filteredUsers, key = { it.id }) { student ->
                ActiveStudentRowCard(student = student)
            }
        }
    }
}

@Composable
private fun LiveActiveUsersGoalCard(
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
    val goalStatus = remember(activeCount) { computeDec20GoalStatus(activeCount) }
    val targetFraction = (activeCount.toFloat() / DECEMBER_20_USER_GOAL.toFloat()).coerceIn(0f, 1f)
    val goalReached = activeCount >= DECEMBER_20_USER_GOAL

    // Live spring counter & progress animations
    val animatedCount by animateIntAsState(
        targetValue = activeCount,
        animationSpec = tween(durationMillis = if (perf.reducedMotion) 200 else 850, easing = FastOutSlowInEasing),
        label = "active_users_counter"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (perf.reducedMotion) {
            tween(durationMillis = 150)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        },
        label = "goal_progress_spring"
    )

    // Continuous cute live animations (gated for low-end / reduced-motion devices)
    val livePulseScale: Float
    val mascotFloat: Float
    val shimmerShift: Float
    if (perf.allowDecorativeInfiniteAnim) {
        val infinite = rememberInfiniteTransition(label = "live_goal_animations")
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
            label = "mascot_float_phase"
        )
        val shimmerAnim by infinite.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "progress_shimmer"
        )
        livePulseScale = pulseAnim
        mascotFloat = floatAnim
        shimmerShift = shimmerAnim
    } else {
        livePulseScale = 1f
        mascotFloat = 0f
        shimmerShift = -1f
    }

    val percentText = ((activeCount * 100f) / DECEMBER_20_USER_GOAL).toInt().coerceAtMost(999)
    val liveGreen = AppStatusColors.Success
    val accentGold = AppStatusColors.Gold

    Card(
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(1.dp, palette.cardStrokeBrush),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_live_users_goal_card")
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
                // Header Row: Live Pulse Indicator + Title + Refresh Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = liveGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .scale(livePulseScale)
                                        .clip(CircleShape)
                                        .background(liveGreen)
                                )
                                Text(
                                    text = "LIVE USERS",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = liveGreen
                                )
                            }
                        }

                        Surface(
                            color = palette.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(
                                text = "Goal: ${goalStatus.targetLabel}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(palette.cardBackground.copy(alpha = 0.75f))
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh Users",
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Main Metric Row + Cute Animated Goal Mascot
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "$animatedCount",
                                fontSize = 36.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.onPrimaryContainer
                            )
                            Text(
                                text = " / $DECEMBER_20_USER_GOAL students",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onPrimaryContainer.copy(alpha = 0.78f),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        Text(
                            text = if (goalReached) {
                                "Milestone reached: $activeCount students active before ${goalStatus.targetLabel}"
                            } else {
                                "${goalStatus.remainingNeeded} more to go • ${goalStatus.daysRemaining}d ${goalStatus.hoursRemaining}h left (~${goalStatus.dailyPaceNeeded}/day)"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (goalReached) liveGreen else palette.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Cute Animated Campus Goal Companion Canvas
                    CuteGoalMascotBadge(
                        progress = animatedProgress,
                        phase = mascotFloat,
                        percentText = percentText,
                        primaryColor = palette.primary,
                        liveGreen = liveGreen,
                        goldColor = accentGold
                    )
                }

                // Shimmering Animated Goal Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cardBackground.copy(alpha = 0.6f))
                ) {
                    val primaryCol = palette.primary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val barWidth = (size.width * animatedProgress).coerceAtLeast(
                            if (activeCount > 0) size.height else 0f
                        )
                        if (barWidth > 0f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = if (goalReached) {
                                        listOf(liveGreen, Color(0xFF55EFC4))
                                    } else {
                                        listOf(primaryCol, liveGreen)
                                    }
                                ),
                                size = Size(barWidth, size.height),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                            )
                            // Moving cute highlight streak inside progress fill
                            val streakX = barWidth * shimmerShift
                            if (streakX in -30f..barWidth) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.42f),
                                    radius = size.height * 0.75f,
                                    center = Offset(streakX, size.height / 2f)
                                )
                            }
                        }
                    }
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
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectUniversity(uni) }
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
    }
}

@Composable
private fun CuteGoalMascotBadge(
    progress: Float,
    phase: Float,
    percentText: Int,
    primaryColor: Color,
    liveGreen: Color,
    goldColor: Color
) {
    val palette = LocalTimeThemePalette.current
    val isGents = palette.style == ThemeStyle.GENTS
    val ringColor = if (progress >= 1f) liveGreen else primaryColor
    val clamped = progress.coerceIn(0f, 1f)
    val bob = sin(phase.toDouble()).toFloat() * 3.5f

    Box(
        modifier = Modifier.size(72.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 6.dp.toPx()
            val pad = strokeW / 2f + 2.dp.toPx()
            val diameter = (size.minDimension - pad * 2f).coerceAtLeast(0f)
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val center = Offset(size.width / 2f, size.height / 2f)

            drawArc(
                color = ringColor.copy(alpha = 0.16f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            if (clamped > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * clamped.coerceAtLeast(0.02f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }

            if (isGents) {
                val pulse = 0.80f + 0.20f * ((sin(phase.toDouble()).toFloat() + 1f) / 2f)
                val glowRadius = 22.dp.toPx().coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to ringColor.copy(alpha = 0.34f * pulse),
                            0.55f to ringColor.copy(alpha = 0.12f * pulse),
                            1f to Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = center
                )
                drawCircle(
                    color = ringColor.copy(alpha = 0.14f),
                    radius = 16.dp.toPx(),
                    center = center
                )
            } else {
                // Floating star accent dots
                drawCircle(
                    color = goldColor,
                    radius = 3.2.dp.toPx(),
                    center = Offset(size.width * 0.86f, size.height * 0.16f + bob)
                )
                drawCircle(
                    color = liveGreen.copy(alpha = 0.85f),
                    radius = 2.6.dp.toPx(),
                    center = Offset(size.width * 0.14f, size.height * 0.22f - bob * 0.8f)
                )

                // White center face disc
                drawCircle(
                    color = Color.White.copy(alpha = 0.88f),
                    radius = 19.dp.toPx(),
                    center = center
                )

                // Eyes
                val eyeOffsetX = 6.dp.toPx()
                val eyeY = center.y - 3.dp.toPx()
                drawCircle(
                    color = primaryColor,
                    radius = 2.dp.toPx(),
                    center = Offset(center.x - eyeOffsetX, eyeY)
                )
                drawCircle(
                    color = primaryColor,
                    radius = 2.dp.toPx(),
                    center = Offset(center.x + eyeOffsetX, eyeY)
                )

                // Rosy cheeks
                val cheekOffsetX = 10.dp.toPx()
                val cheekY = center.y + 1.5.dp.toPx()
                drawCircle(
                    color = Color(0xFFFF7675).copy(alpha = 0.45f),
                    radius = 2.5.dp.toPx(),
                    center = Offset(center.x - cheekOffsetX, cheekY)
                )
                drawCircle(
                    color = Color(0xFFFF7675).copy(alpha = 0.45f),
                    radius = 2.5.dp.toPx(),
                    center = Offset(center.x + cheekOffsetX, cheekY)
                )

                // Smile
                val smilePath = Path().apply {
                    val sy = center.y + 2.5.dp.toPx()
                    moveTo(center.x - 4.5.dp.toPx(), sy)
                    quadraticTo(center.x, sy + 5.dp.toPx(), center.x + 4.5.dp.toPx(), sy)
                }
                drawPath(
                    path = smilePath,
                    color = primaryColor,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        if (isGents) {
            Icon(
                imageVector = if (progress >= 1f) Icons.Default.EmojiEvents else Icons.Default.Groups,
                contentDescription = null,
                tint = ringColor,
                modifier = Modifier.size(22.dp)
            )
        }

        Surface(
            color = ringColor,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 4.dp)
        ) {
            Text(
                text = "$percentText%",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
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
    student: CloudActiveUserRow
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
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.25f)),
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
        }
    }
}
