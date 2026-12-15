package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import com.example.cloud.CloudFeedbackMessageRow
import com.example.cloud.CloudSyncClient
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminFeedbackTab(
    adminToken: String,
    onStatusMessage: (String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val scope = rememberCoroutineScope()

    var itemsList by remember { mutableStateOf<List<CloudFeedbackMessageRow>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf("ALL") } // ALL, NEW, REVIEWED

    fun loadMessages() {
        if (adminToken.isBlank()) return
        scope.launch {
            isLoading = true
            loadError = null
            CloudSyncClient.adminFetchFeedbackMessages(adminToken)
                .onSuccess { itemsList = it }
                .onFailure { loadError = it.message ?: "Failed to load inbox." }
            isLoading = false
        }
    }

    LaunchedEffect(adminToken) {
        loadMessages()
    }

    val filtered = remember(itemsList, statusFilter) {
        when (statusFilter) {
            "NEW" -> itemsList.filter { it.status == "NEW" }
            "REVIEWED" -> itemsList.filter { it.status != "NEW" }
            else -> itemsList
        }
    }

    val dateFormatter = remember { SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL" to "All (${itemsList.size})", "NEW" to "New (${itemsList.count { it.status == "NEW" }})", "REVIEWED" to "Reviewed").forEach { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }
            IconButton(onClick = { loadMessages() }, enabled = !isLoading) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh Inbox", tint = palette.primary)
            }
        }

        if (isLoading && itemsList.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.primary)
            }
        } else if (loadError != null && itemsList.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = loadError.orEmpty(),
                    fontSize = 12.sp,
                    color = Color(0xFFD63031),
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("No anonymous messages in this view.", fontSize = 13.sp, color = palette.textSecondary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filtered, key = { it.id }) { row ->
                    val isNew = row.status == "NEW"
                    Card(
                        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                        shape = RoundedCornerShape(AppRadii.md),
                        border = BorderStroke(1.dp, palette.cardStrokeBrush),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        color = palette.primary.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = row.category,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.primary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        color = if (isNew) Color(0xFF00B894).copy(alpha = 0.16f) else palette.surfaceVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = row.status,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isNew) Color(0xFF00B894) else palette.textSecondary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (row.createdAtMillis > 0L) {
                                    Text(
                                        text = dateFormatter.format(Date(row.createdAtMillis)),
                                        fontSize = 10.sp,
                                        color = palette.textSecondary
                                    )
                                }
                            }

                            Text(
                                text = row.message,
                                fontSize = 13.sp,
                                color = palette.textPrimary,
                                lineHeight = 19.sp
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${row.university} • ${row.stream}" + if (row.appVersion.isNotBlank()) " • v${row.appVersion}" else "",
                                    fontSize = 10.sp,
                                    color = palette.textSecondary
                                )
                                if (isNew) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                CloudSyncClient.adminUpdateFeedbackStatus(
                                                    accessToken = adminToken,
                                                    feedbackId = row.id,
                                                    status = "REVIEWED"
                                                ).onSuccess {
                                                    onStatusMessage("Marked feedback as Reviewed.")
                                                    loadMessages()
                                                }.onFailure { err ->
                                                    onStatusMessage(err.message ?: "Update failed.")
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Mark Reviewed", fontSize = 11.sp)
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
