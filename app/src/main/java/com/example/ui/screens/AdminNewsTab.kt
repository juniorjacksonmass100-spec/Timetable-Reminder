package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudAnnouncementRow
import com.example.cloud.CloudSyncClient
import androidx.compose.foundation.BorderStroke
import com.example.data.model.ProgramEntity
import com.example.ui.MainViewModel
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch

private enum class NewsListFilter(val label: String) {
    ALL("All"),
    ACTIVE("Live"),
    PAUSED("Paused")
}

@Composable
fun AdminNewsTabContent(
    programs: List<ProgramEntity>,
    selectedStream: String,
    adminToken: String,
    isBusy: Boolean,
    viewModel: MainViewModel,
    onBusyChange: (Boolean) -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val scope = rememberCoroutineScope()

    var newsHeadline by remember { mutableStateOf("") }
    var newsMessage by remember { mutableStateOf("") }
    var newsPriority by remember { mutableStateOf("URGENT") }
    var newsUniversity by remember { mutableStateOf("ALL") }
    var newsTargetAllStreams by remember { mutableStateOf(true) }
    var selectedTargetStreams by remember { mutableStateOf<Set<String>>(emptySet()) }
    var streamSearchQuery by remember { mutableStateOf("") }
    var newsExpiryHours by remember { mutableIntStateOf(48) }
    var sendPhoneNotification by remember { mutableStateOf(true) }

    var cloudNews by remember { mutableStateOf<List<CloudAnnouncementRow>>(emptyList()) }
    var isLoadingNews by remember { mutableStateOf(false) }
    var listFilter by remember { mutableStateOf(NewsListFilter.ALL) }
    var pendingDelete by remember { mutableStateOf<CloudAnnouncementRow?>(null) }

    fun refreshNewsList() {
        if (adminToken.isBlank()) return
        scope.launch {
            isLoadingNews = true
            CloudSyncClient.adminFetchAllAnnouncements(adminToken)
                .onSuccess { rows -> cloudNews = rows }
                .onFailure { err -> onStatusMessage(err.message ?: "Failed to load news.") }
            isLoadingNews = false
        }
    }

    LaunchedEffect(adminToken) {
        if (adminToken.isNotBlank()) {
            refreshNewsList()
        }
    }

    val filteredNews = remember(cloudNews, listFilter) {
        when (listFilter) {
            NewsListFilter.ALL -> cloudNews
            NewsListFilter.ACTIVE -> cloudNews.filter { it.isActive }
            NewsListFilter.PAUSED -> cloudNews.filter { !it.isActive }
        }
    }

    val filteredStreamsForUni = remember(programs, newsUniversity, streamSearchQuery) {
        val base = if (newsUniversity == "ALL") {
            programs
        } else {
            programs.filter { it.university.equals(newsUniversity, ignoreCase = true) }
        }
        val q = streamSearchQuery.trim()
        val matching = if (q.isBlank()) {
            base
        } else {
            base.filter {
                it.stream.contains(q, ignoreCase = true) ||
                    it.courseName.contains(q, ignoreCase = true) ||
                    it.course.contains(q, ignoreCase = true) ||
                    it.university.contains(q, ignoreCase = true)
            }
        }
        matching
            .distinctBy { it.stream }
            .sortedWith(compareBy({ it.university }, { it.stream }))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                shape = RoundedCornerShape(AppRadii.md),
                border = BorderStroke(1.dp, palette.cardStrokeBrush),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Broadcast Notice & Live News Ticker",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Syncs immediately into online students' Home ticker & notification shade, and caches offline.",
                        fontSize = 11.sp,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = newsHeadline,
                        onValueChange = { newsHeadline = it },
                        label = { Text("Ticker Headline (short)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_news_headline_input")
                    )
                    OutlinedTextField(
                        value = newsMessage,
                        onValueChange = { newsMessage = it },
                        label = { Text("Full Notice Details") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_news_message_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = newsPriority == "URGENT",
                            onClick = { newsPriority = "URGENT" },
                            label = { Text("Urgent Alert", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = newsPriority == "NORMAL",
                            onClick = { newsPriority = "NORMAL" },
                            label = { Text("Normal News", fontSize = 11.sp) }
                        )
                    }
                    Text("Target University:", fontSize = 11.sp, color = palette.textSecondary)
                    val uniTargets = remember(programs) {
                        listOf("ALL") + programs.map { it.university }.distinct().sorted()
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(uniTargets) { u ->
                            FilterChip(
                                selected = newsUniversity == u,
                                onClick = { newsUniversity = u },
                                label = { Text(u, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text("Target Stream(s):", fontSize = 11.sp, color = palette.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = newsTargetAllStreams,
                            onClick = { newsTargetAllStreams = true },
                            label = { Text("All Streams", fontSize = 11.sp) },
                            modifier = Modifier.testTag("admin_news_all_streams_chip")
                        )
                        FilterChip(
                            selected = !newsTargetAllStreams,
                            onClick = { newsTargetAllStreams = false },
                            label = {
                                val count = selectedTargetStreams.size
                                Text(
                                    text = if (count == 0) "Pick Stream(s)" else "Selected ($count)",
                                    fontSize = 11.sp
                                )
                            },
                            modifier = Modifier.testTag("admin_news_pick_streams_chip")
                        )
                    }
                    if (!newsTargetAllStreams) {
                        OutlinedTextField(
                            value = streamSearchQuery,
                            onValueChange = { streamSearchQuery = it },
                            label = { Text("Search stream, course or uni (single or multi-select)") },
                            singleLine = true,
                            trailingIcon = {
                                if (streamSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { streamSearchQuery = "" }) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_news_stream_search")
                        )
                        if (selectedTargetStreams.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Targeting ${selectedTargetStreams.size} stream(s): ${selectedTargetStreams.joinToString(", ")}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { selectedTargetStreams = emptySet() }) {
                                    Text("Clear", fontSize = 11.sp, color = Color(0xFFD63031))
                                }
                            }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(filteredStreamsForUni, key = { "news_stream_${it.stream}" }) { prog ->
                                val isSelected = prog.stream in selectedTargetStreams
                                val chipText = if (newsUniversity == "ALL") {
                                    "${prog.university} • ${prog.stream}"
                                } else {
                                    prog.stream
                                }
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedTargetStreams = if (isSelected) {
                                            selectedTargetStreams - prog.stream
                                        } else {
                                            selectedTargetStreams + prog.stream
                                        }
                                    },
                                    label = { Text(chipText, fontSize = 11.sp) },
                                    modifier = Modifier.testTag("admin_news_stream_chip_${prog.stream}")
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(24 to "24h", 48 to "48h", 168 to "7 Days").forEach { (hrs, lbl) ->
                            FilterChip(
                                selected = newsExpiryHours == hrs,
                                onClick = { newsExpiryHours = hrs },
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Send Phone Notification",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Instant via Realtime when open; ~15m background sync when closed.",
                                fontSize = 10.sp,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = sendPhoneNotification,
                            onCheckedChange = { sendPhoneNotification = it },
                            modifier = Modifier.testTag("admin_news_phone_notif_switch")
                        )
                    }
                    Button(
                        onClick = {
                            if (newsHeadline.isBlank()) {
                                onStatusMessage("Enter a ticker headline first.")
                                return@Button
                            }
                            if (!newsTargetAllStreams && selectedTargetStreams.isEmpty()) {
                                onStatusMessage("Pick at least one target stream or select All Streams.")
                                return@Button
                            }
                            scope.launch {
                                onBusyChange(true)
                                val targetStream = if (newsTargetAllStreams) {
                                    "ALL"
                                } else {
                                    selectedTargetStreams.sorted().joinToString(",")
                                }
                                val res = CloudSyncClient.adminBroadcastAnnouncement(
                                    accessToken = adminToken,
                                    title = newsHeadline.trim(),
                                    message = newsMessage.ifBlank { newsHeadline }.trim(),
                                    priority = newsPriority,
                                    targetUniversity = newsUniversity,
                                    targetStream = targetStream,
                                    expiresInHours = newsExpiryHours
                                )
                                res.onSuccess { entity ->
                                    viewModel.cacheBroadcastedAnnouncement(
                                        announcement = entity,
                                        notifySystemShade = sendPhoneNotification
                                    )
                                    newsHeadline = ""
                                    newsMessage = ""
                                    onStatusMessage("Broadcasted live to $newsUniversity / $targetStream!")
                                    refreshNewsList()
                                }.onFailure { err ->
                                    onStatusMessage(err.message ?: "Broadcast failed.")
                                }
                                onBusyChange(false)
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_broadcast_news_button")
                    ) {
                        Icon(
                            Icons.Default.Campaign,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Broadcast News Now", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                shape = RoundedCornerShape(AppRadii.md),
                border = BorderStroke(1.dp, palette.cardStrokeBrush),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Manage Published News (${cloudNews.size})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Turn down temporarily to pause across student devices, or delete permanently.",
                                fontSize = 11.sp,
                                color = palette.textSecondary
                            )
                        }
                        IconButton(
                            onClick = { refreshNewsList() },
                            enabled = !isLoadingNews && !isBusy,
                            modifier = Modifier.testTag("admin_refresh_news_button")
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Refresh news list",
                                tint = palette.primary
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NewsListFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                NewsListFilter.ALL -> cloudNews.size
                                NewsListFilter.ACTIVE -> cloudNews.count { it.isActive }
                                NewsListFilter.PAUSED -> cloudNews.count { !it.isActive }
                            }
                            FilterChip(
                                selected = listFilter == filter,
                                onClick = { listFilter = filter },
                                label = { Text("${filter.label} ($count)", fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }
        }

        if (isLoadingNews && cloudNews.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), color = palette.primary)
                }
            }
        } else if (filteredNews.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.cardBackground.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (cloudNews.isEmpty()) {
                            "No news notices found on server yet."
                        } else {
                            "No ${listFilter.label.lowercase()} notices."
                        },
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredNews, key = { it.id }) { item ->
                val isExpired = item.expiresAtMillis > 0L && item.expiresAtMillis <= System.currentTimeMillis()
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.isActive && !isExpired) {
                            palette.cardBackground
                        } else {
                            palette.cardBackground.copy(alpha = 0.65f)
                        }
                    ),
                    shape = RoundedCornerShape(AppRadii.md),
                    border = BorderStroke(1.dp, palette.cardStrokeBrush),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_news_card_${item.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val statusText = when {
                                    isExpired -> "EXPIRED"
                                    item.isActive -> "LIVE"
                                    else -> "PAUSED"
                                }
                                val statusColor = when {
                                    isExpired -> palette.textSecondary
                                    item.isActive -> palette.secondary
                                    else -> palette.accentGlow
                                }
                                Surface(
                                    color = statusColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = statusText,
                                        color = statusColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (item.priority.equals("URGENT", ignoreCase = true)) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "URGENT",
                                            color = MaterialTheme.colorScheme.error,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${item.targetUniversity} / ${item.targetStream}",
                                fontSize = 10.sp,
                                color = palette.textSecondary
                            )
                        }

                        Text(
                            text = item.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.message.isNotBlank() && item.message != item.title) {
                            Text(
                                text = item.message,
                                fontSize = 11.sp,
                                color = palette.textSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val nextActive = !item.isActive
                                    scope.launch {
                                        onBusyChange(true)
                                        CloudSyncClient.adminSetAnnouncementActive(
                                            accessToken = adminToken,
                                            announcementId = item.id,
                                            isActive = nextActive
                                        ).onSuccess {
                                            cloudNews = cloudNews.map {
                                                if (it.id == item.id) it.copy(isActive = nextActive) else it
                                            }
                                            if (nextActive) {
                                                viewModel.cacheBroadcastedAnnouncement(
                                                    announcement = item.toEntity(isRead = true),
                                                    notifySystemShade = sendPhoneNotification
                                                )
                                                onStatusMessage("Resumed '${item.title}' live for students.")
                                            } else {
                                                viewModel.removeCachedAnnouncement(item.id)
                                                onStatusMessage("Paused '${item.title}' (hidden from students).")
                                            }
                                        }.onFailure { err ->
                                            onStatusMessage(err.message ?: "Could not update status.")
                                        }
                                        onBusyChange(false)
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_toggle_news_${item.id}")
                            ) {
                                Icon(
                                    imageVector = if (item.isActive) {
                                        Icons.Default.PauseCircleOutline
                                    } else {
                                        Icons.Default.PlayCircleOutline
                                    },
                                    contentDescription = if (item.isActive) "Turn down notice" else "Resume notice",
                                    tint = palette.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (item.isActive) "Turn Down" else "Resume Live",
                                    fontSize = 12.sp,
                                    color = palette.primary
                                )
                            }

                            OutlinedButton(
                                onClick = { pendingDelete = item },
                                enabled = !isBusy,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_delete_news_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete notice permanently",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    val deleteTarget = pendingDelete
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            title = {
                Text("Delete News Permanently?", fontWeight = FontWeight.Bold, color = palette.textPrimary)
            },
            text = {
                Text(
                    text = "Remove \"${deleteTarget.title}\" from Supabase and sync deletion to student devices? Tip: Use \"Turn Down\" instead if you might want to turn it back on later.",
                    fontSize = 13.sp,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete = null
                        scope.launch {
                            onBusyChange(true)
                            CloudSyncClient.adminDeleteAnnouncement(
                                accessToken = adminToken,
                                announcementId = deleteTarget.id
                            ).onSuccess {
                                cloudNews = cloudNews.filterNot { it.id == deleteTarget.id }
                                viewModel.removeCachedAnnouncement(deleteTarget.id)
                                onStatusMessage("Deleted '${deleteTarget.title}' and synced removal.")
                            }.onFailure { err ->
                                onStatusMessage(err.message ?: "Delete failed.")
                            }
                            onBusyChange(false)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("admin_confirm_delete_news_button")
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}
