package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.model.UserProfile
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette

fun buildReportErrorMessage(
    profile: UserProfile,
    issueType: String,
    details: String
): String {
    val cleanName = profile.name.trim().ifBlank { "A student" }
    val cleanPhone = profile.phoneNumber.trim().ifBlank { profile.email }.ifBlank { "Not provided" }
    val cleanUni = profile.university.trim().ifBlank { "IFM" }
    val cleanCampus = profile.campus.trim().ifBlank { "Main Campus" }
    val cleanStream = profile.stream.trim().ifBlank { "BEF 2A" }
    val cleanGroup = profile.groupName.trim().ifBlank { "ALL" }
    val cleanType = issueType.trim().ifBlank { "General Feedback" }
    val cleanDetails = details.trim().ifBlank { "No additional notes provided." }

    return buildString {
        appendLine("Hello CEO Junior Massawe,")
        appendLine()
        appendLine("I'm reporting an error or adjustment needed in Timetable Reminder:")
        appendLine("• Issue Type: $cleanType")
        appendLine("• Student: $cleanName ($cleanPhone)")
        appendLine("• University: $cleanUni ($cleanCampus)")
        appendLine("• Stream / Group: $cleanStream • $cleanGroup")
        appendLine("• App Version: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})")
        appendLine()
        appendLine("Details:")
        append(cleanDetails)
    }
}

@Composable
fun ReportErrorQuickActionCard(
    profile: UserProfile,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    var showDialog by remember { mutableStateOf(false) }
    val whatsAppGreen = Color(0xFF25D366)

    Surface(
        color = palette.cardBackground,
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, whatsAppGreen.copy(alpha = 0.35f)),
        modifier = modifier
            .height(84.dp)
            .clip(RoundedCornerShape(AppRadii.md))
            .clickable { showDialog = true }
            .testTag("quick_action_report_error")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = whatsAppGreen.copy(alpha = 0.16f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
            ) {
                Text(
                    text = strings.reportErrorBadge,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = whatsAppGreen,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 10.dp, horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.BugReport,
                    contentDescription = strings.reportErrorCardLabel,
                    tint = whatsAppGreen,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.reportErrorCardLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1
                )
            }
        }
    }

    if (showDialog) {
        ReportErrorDialog(
            profile = profile,
            onDismiss = { showDialog = false }
        )
    }
}

@Composable
internal fun ReportErrorDialog(
    profile: UserProfile,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current
    val whatsAppGreen = Color(0xFF25D366)

    val issueTypes = remember(isSw) {
        if (isSw) {
            listOf(
                "Hitilafu ya Ratiba / Ukumbi",
                "Somo au Kundi Halipo",
                "Hitilafu ya Programu",
                "Pendekezo la Maboresho"
            )
        } else {
            listOf(
                "Timetable / Venue Error",
                "Missing Module or Group",
                "App Bug / Crash",
                "Feature Adjustment"
            )
        }
    }
    var selectedType by remember(issueTypes) { mutableStateOf(issueTypes[0]) }
    var detailsInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewMessage = remember(profile, selectedType, detailsInput) {
        buildReportErrorMessage(profile, selectedType, detailsInput)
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
                .widthIn(max = 580.dp)
                .heightIn(max = 640.dp)
                .testTag("report_error_dialog")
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
                            text = strings.reportDialogTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = strings.reportDialogSubtitle,
                            fontSize = 11.sp,
                            color = palette.textSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = strings.close, tint = palette.textPrimary)
                    }
                }

                Text(
                    text = strings.reportSelectCategory,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )

                issueTypes.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { type ->
                            val selected = selectedType == type
                            FilterChip(
                                selected = selected,
                                onClick = { selectedType = type },
                                label = {
                                    Text(
                                        text = type,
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
                }

                OutlinedTextField(
                    value = detailsInput,
                    onValueChange = {
                        detailsInput = it
                        errorText = null
                    },
                    label = { Text(strings.reportDetailsLabel) },
                    placeholder = {
                        Text(
                            if (isSw) {
                                "mf. Ukumbi wa somo la Jumanne ni TH_L badala ya TBA"
                            } else {
                                "e.g. Venue for EFU 07302 on Tuesday is TH_L instead of TBA"
                            }
                        )
                    },
                    minLines = 3,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_details_input")
                )

                Surface(
                    color = palette.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isSw) {
                                "Hakikisho la Ujumbe wa WhatsApp (lina taarifa zako na v${BuildConfig.VERSION_NAME})"
                            } else {
                                "WhatsApp Message Preview (Includes your profile & v${BuildConfig.VERSION_NAME})"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary
                        )
                        Text(
                            text = previewMessage,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = palette.textSecondary,
                            maxLines = 6
                        )
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("Timetable Feedback", previewMessage)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, strings.reportCopiedToast, Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.reportCopyBtn, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            if (detailsInput.isBlank()) {
                                errorText = strings.reportEmptyError
                                return@Button
                            }
                            openDeveloperWhatsApp(context, customMessage = previewMessage)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = whatsAppGreen),
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("send_report_whatsapp")
                    ) {
                        Icon(Icons.Default.ChatBubble, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.reportErrorAction, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
