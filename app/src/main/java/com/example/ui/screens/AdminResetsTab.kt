package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudPasswordResetRequestRow
import com.example.cloud.CloudSyncClient
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

private fun generateTempPassword(): String {
    val words = listOf("Study", "Plan", "Focus", "Learn", "Class", "Notes")
    val word = words[Random.nextInt(words.size)]
    val num = Random.nextInt(1000, 9999)
    return "$word-$num"
}

private fun openStudentWhatsApp(context: Context, phoneE164: String, message: String) {
    val digits = phoneE164.filter { it.isDigit() }
    val uri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (_: Exception) {
        Toast.makeText(context, "Could not open WhatsApp.", Toast.LENGTH_SHORT).show()
    }
}

private fun openStudentSms(context: Context, phoneE164: String, message: String) {
    val uri = Uri.parse("smsto:${phoneE164.trim()}")
    try {
        context.startActivity(Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (_: Exception) {
        Toast.makeText(context, "Could not open SMS app.", Toast.LENGTH_SHORT).show()
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied to clipboard.", Toast.LENGTH_SHORT).show()
}

/**
 * Admin console tab for verifying and fulfilling phone-number password reset requests.
 * Calls the server-side `admin-reset-password` Supabase Edge Function (never holds service keys).
 */
@Composable
fun AdminResetsTab(
    adminToken: String,
    onPendingCountChanged: (Int) -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var requests by remember { mutableStateOf<List<CloudPasswordResetRequestRow>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf("PENDING") }
    var searchQuery by remember { mutableStateOf("") }

    var activeTarget by remember { mutableStateOf<CloudPasswordResetRequestRow?>(null) }
    var rejectTarget by remember { mutableStateOf<CloudPasswordResetRequestRow?>(null) }
    var resolvedHandover by remember { mutableStateOf<Pair<CloudPasswordResetRequestRow, String>?>(null) }

    val dateFormatter = remember { SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()) }

    fun loadRequests() {
        if (adminToken.isBlank()) return
        scope.launch {
            isLoading = true
            loadError = null
            CloudSyncClient.adminFetchPasswordResetRequests(adminToken)
                .onSuccess { list ->
                    requests = list
                    onPendingCountChanged(list.count { it.status == "PENDING" })
                }
                .onFailure { err ->
                    loadError = err.message ?: "Failed to load reset requests."
                }
            isLoading = false
        }
    }

    LaunchedEffect(adminToken) {
        loadRequests()
    }

    val filtered = remember(requests, statusFilter, searchQuery) {
        val byStatus = when (statusFilter) {
            "PENDING" -> requests.filter { it.status == "PENDING" }
            "RESOLVED" -> requests.filter { it.status != "PENDING" }
            else -> requests
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) byStatus else byStatus.filter { row ->
            row.phoneNumber.lowercase().contains(q) ||
                row.fullNameHint.lowercase().contains(q) ||
                row.universityHint.lowercase().contains(q) ||
                row.note.lowercase().contains(q)
        }
    }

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
                val pendingCount = requests.count { it.status == "PENDING" }
                listOf(
                    "PENDING" to "Pending ($pendingCount)",
                    "RESOLVED" to "Done",
                    "ALL" to "All (${requests.size})"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }
            IconButton(onClick = { loadRequests() }, enabled = !isLoading) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh reset requests", tint = palette.primary)
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search phone, name, or campus", fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(AppRadii.md),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_reset_search_input")
        )

        if (isLoading && requests.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.primary)
            }
        } else if (loadError != null && requests.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = loadError.orEmpty(),
                    fontSize = 12.sp,
                    color = AppStatusColors.Danger,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = if (statusFilter == "PENDING") "No pending password reset requests." else "No requests in this view.",
                    fontSize = 13.sp,
                    color = palette.textSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filtered, key = { it.id }) { row ->
                    val isPending = row.status == "PENDING"
                    val badgeColor = when (row.status) {
                        "PENDING" -> AppStatusColors.Warning
                        "RESOLVED" -> Color(0xFF1E8E3E)
                        else -> AppStatusColors.Danger
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                        border = null,
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = if (!palette.isDark && palette.cardBackground.alpha >= 0.99f) 1.5.dp else 0.dp
                        ),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier.fillMaxWidth()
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
                                Text(
                                    text = row.fullNameHint.ifBlank { row.phoneNumber },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = palette.textPrimary
                                )
                                Surface(
                                    color = badgeColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = row.status,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = buildString {
                                    append(row.phoneNumber)
                                    if (row.universityHint.isNotBlank()) append(" • ${row.universityHint}")
                                    if (row.createdAtMillis > 0L) append(" • ${dateFormatter.format(Date(row.createdAtMillis))}")
                                },
                                fontSize = 11.sp,
                                color = palette.textSecondary
                            )
                            if (row.whatsappNumber.isNotBlank() && row.whatsappNumber != row.phoneNumber) {
                                Text(
                                    text = "Active WhatsApp: ${row.whatsappNumber}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1F9D55)
                                )
                            }
                            if (row.note.isNotBlank()) {
                                Text(
                                    text = "\"${row.note}\"",
                                    fontSize = 12.sp,
                                    color = palette.textPrimary
                                )
                            }
                            if (row.adminNote.isNotBlank()) {
                                Text(
                                    text = "Admin note: ${row.adminNote}",
                                    fontSize = 11.sp,
                                    color = palette.textSecondary
                                )
                            }
                            if (isPending) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { activeTarget = row },
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_reset_set_temp_btn")
                                    ) {
                                        Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Set Temp Password", fontSize = 12.sp, color = Color.White)
                                    }
                                    OutlinedButton(
                                        onClick = { rejectTarget = row },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Dismiss", fontSize = 12.sp, color = AppStatusColors.Danger)
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        openStudentWhatsApp(
                                            context,
                                            row.effectiveWhatsAppPhone,
                                            "Hello${if (row.fullNameHint.isNotBlank()) " ${row.fullNameHint}" else ""}, regarding your Timetable Reminder password reset request:"
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.ChatBubble, contentDescription = null, tint = Color(0xFF25D366), modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("WhatsApp Student", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val target = activeTarget
    if (target != null) {
        var tempPassword by remember(target.id) { mutableStateOf(generateTempPassword()) }
        var adminNote by remember(target.id) { mutableStateOf("") }
        var isSubmitting by remember(target.id) { mutableStateOf(false) }
        var errText by remember(target.id) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!isSubmitting) activeTarget = null },
            containerColor = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            title = {
                Text("Set Temporary Password", fontWeight = FontWeight.Bold, color = palette.textPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Student: ${target.fullNameHint.ifBlank { "Student" }} (${target.phoneNumber})\nVerify identity first before sending.",
                        fontSize = 12.sp,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = tempPassword,
                        onValueChange = { tempPassword = it },
                        label = { Text("Temporary Password (min 6 chars)") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { tempPassword = generateTempPassword() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Generate password")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = adminNote,
                        onValueChange = { adminNote = it },
                        label = { Text("Admin note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errText != null) {
                        Text(errText.orEmpty(), fontSize = 12.sp, color = AppStatusColors.Danger)
                    }
                    TextButton(
                        onClick = {
                            scope.launch {
                                isSubmitting = true
                                CloudSyncClient.adminUpdatePasswordResetStatus(
                                    accessToken = adminToken,
                                    requestId = target.id,
                                    status = "RESOLVED",
                                    adminNote = adminNote.ifBlank { "Marked resolved manually." }
                                ).onSuccess {
                                    activeTarget = null
                                    onStatusMessage("Marked ${target.phoneNumber} as resolved.")
                                    loadRequests()
                                }.onFailure { errText = it.message }
                                isSubmitting = false
                            }
                        },
                        enabled = !isSubmitting
                    ) {
                        Text("Already reset manually in Supabase? Mark Done", fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmitting && tempPassword.length >= 6,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    onClick = {
                        scope.launch {
                            isSubmitting = true
                            errText = null
                            CloudSyncClient.adminResolvePasswordResetViaEdgeFunction(
                                accessToken = adminToken,
                                requestId = target.id,
                                phoneNumber = target.phoneNumber,
                                newPassword = tempPassword,
                                adminNote = adminNote
                            ).onSuccess {
                                activeTarget = null
                                resolvedHandover = target to tempPassword
                                onStatusMessage("Password updated for ${target.phoneNumber}!")
                                loadRequests()
                            }.onFailure { err ->
                                errText = err.message ?: "Could not reset password."
                            }
                            isSubmitting = false
                        }
                    }
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Apply Reset", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeTarget = null }, enabled = !isSubmitting) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    val handover = resolvedHandover
    if (handover != null) {
        val (reqRow, tempPwd) = handover
        var useSwahiliMsg by remember(reqRow.id) { mutableStateOf(false) }
        val shareMsg = if (useSwahiliMsg) {
            "Habari${if (reqRow.fullNameHint.isNotBlank()) " ${reqRow.fullNameHint}" else ""}, neno lako la siri la Timetable Reminder limewekwa upya.\n\nNeno la siri la muda: $tempPwd\n\nTafadhali ingia kisha nenda Settings → Change Password mara moja uweke neno lako binafsi."
        } else {
            "Hello${if (reqRow.fullNameHint.isNotBlank()) " ${reqRow.fullNameHint}" else ""}, your Timetable Reminder password has been reset.\n\nTemporary password: $tempPwd\n\nPlease sign in and go to Settings → Change Password right away to set your own private password."
        }
        AlertDialog(
            onDismissRequest = { resolvedHandover = null },
            containerColor = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            title = { Text("Password Reset Complete", fontWeight = FontWeight.Bold, color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = buildString {
                            append("Send this temporary password privately to WhatsApp: ${reqRow.effectiveWhatsAppPhone}")
                            if (reqRow.effectiveWhatsAppPhone != reqRow.phoneNumber) {
                                append("\n(Account phone: ${reqRow.phoneNumber})")
                            }
                        },
                        fontSize = 12.sp,
                        color = palette.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !useSwahiliMsg,
                            onClick = { useSwahiliMsg = false },
                            label = { Text("English", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = useSwahiliMsg,
                            onClick = { useSwahiliMsg = true },
                            label = { Text("Kiswahili", fontSize = 11.sp) }
                        )
                    }
                    Surface(
                        color = palette.primaryContainer,
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = tempPwd,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onPrimaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { copyToClipboard(context, "Temporary password", tempPwd) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_reset_copy_pwd_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { openStudentSms(context, reqRow.effectiveWhatsAppPhone, shareMsg) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_reset_send_sms_btn")
                        ) {
                            Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SMS", fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        openStudentWhatsApp(context, reqRow.effectiveWhatsAppPhone, shareMsg)
                        resolvedHandover = null
                    }
                ) {
                    Text("Send on WhatsApp", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { resolvedHandover = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close", color = palette.textSecondary)
                }
            }
        )
    }

    val pendingReject = rejectTarget
    if (pendingReject != null) {
        ConfirmDeleteDialog(
            title = "Dismiss Reset Request?",
            body = "Mark the reset request from ${pendingReject.phoneNumber} as rejected/dismissed?",
            confirmLabel = "Dismiss",
            confirmTestTag = "admin_reset_reject_confirm_btn",
            onConfirm = {
                rejectTarget = null
                scope.launch {
                    CloudSyncClient.adminUpdatePasswordResetStatus(
                        accessToken = adminToken,
                        requestId = pendingReject.id,
                        status = "REJECTED",
                        adminNote = "Dismissed by admin."
                    ).onSuccess {
                        onStatusMessage("Dismissed request from ${pendingReject.phoneNumber}.")
                        loadRequests()
                    }.onFailure { onStatusMessage(it.message ?: "Could not dismiss request.") }
                }
            },
            onDismiss = { rejectTarget = null }
        )
    }
}
