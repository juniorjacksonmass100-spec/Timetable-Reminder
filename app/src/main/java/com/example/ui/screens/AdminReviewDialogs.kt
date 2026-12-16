package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cloud.CloudPhoneReviewUser
import com.example.cloud.OutreachChannel
import com.example.cloud.ReviewActivityTier
import com.example.cloud.ReviewOutreachHelper
import com.example.cloud.ReviewSentiment
import com.example.cloud.ReviewTemplateKind
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette

@Composable
fun ReviewComposerDialog(
    student: CloudPhoneReviewUser,
    monthDisplay: String,
    isBusy: Boolean,
    initialTemplate: ReviewTemplateKind? = null,
    onDismiss: () -> Unit,
    onSend: (channel: OutreachChannel, message: String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val activityTier = remember(student.createdAt, student.lastSignInAt) {
        ReviewOutreachHelper.classifyActivityTier(student.createdAt, student.lastSignInAt)
    }
    val recommendedTemplate = remember(student.createdAt, student.lastSignInAt, student.isContactedThisMonth) {
        ReviewOutreachHelper.recommendedTemplateKind(
            createdAt = student.createdAt,
            lastSignInAt = student.lastSignInAt,
            isContactedThisMonth = student.isContactedThisMonth
        )
    }

    val startingTemplate = initialTemplate ?: recommendedTemplate
    var selectedTemplate by remember(student.id, initialTemplate) { mutableStateOf(startingTemplate) }
    var messageText by remember(student.id, initialTemplate) {
        mutableStateOf(
            ReviewOutreachHelper.buildTailoredMessage(
                template = startingTemplate,
                fullName = student.fullName,
                university = student.university,
                stream = student.stream,
                monthDisplay = monthDisplay
            )
        )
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
                .fillMaxWidth(0.93f)
                .widthIn(max = 600.dp)
                .wrapContentHeight()
                .testTag("review_composer_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val isPlayStoreTemplate =
                            selectedTemplate == ReviewTemplateKind.PLAY_STORE_MIGRATION_EN ||
                                selectedTemplate == ReviewTemplateKind.PLAY_STORE_MIGRATION_SW
                        Text(
                            text = if (isPlayStoreTemplate) "Play Store Switch Notice" else "Tailored Review Message",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${student.fullName} • ${student.phoneNumber}",
                            fontSize = 12.sp,
                            color = palette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = palette.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = activityTier.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Previous month context if available
                if (student.previousSentimentTag.isNotBlank() || student.previousAdminNote.isNotBlank()) {
                    val prevSentiment = ReviewSentiment.fromKey(student.previousSentimentTag)
                    Surface(
                        color = palette.cardBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Last Check-In (${student.totalMonthsContacted}x total): ${prevSentiment.shortBadge}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            if (student.previousAdminNote.isNotBlank()) {
                                Text(
                                    text = "Note: ${student.previousAdminNote}",
                                    fontSize = 11.sp,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Template Preset",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ReviewTemplateKind.entries, key = { it.id }) { tpl ->
                        val isSelected = selectedTemplate == tpl
                        val isRecommended = tpl == recommendedTemplate
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedTemplate = tpl
                                messageText = ReviewOutreachHelper.buildTailoredMessage(
                                    template = tpl,
                                    fullName = student.fullName,
                                    university = student.university,
                                    stream = student.stream,
                                    monthDisplay = monthDisplay
                                )
                            },
                            label = {
                                Text(
                                    text = if (isRecommended) "${tpl.label} (Suggested)" else tpl.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("review_template_${tpl.id}")
                        )
                    }
                }

                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    label = { Text("Editable Message") },
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("review_message_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${student.university} • ${student.stream}",
                        fontSize = 11.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            messageText = ReviewOutreachHelper.buildTailoredMessage(
                                template = selectedTemplate,
                                fullName = student.fullName,
                                university = student.university,
                                stream = student.stream,
                                monthDisplay = monthDisplay
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset template",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", fontSize = 11.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSend(OutreachChannel.SMS, messageText.trim()) },
                        enabled = !isBusy && messageText.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("review_send_sms_button")
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SMS", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { onSend(OutreachChannel.WHATSAPP, messageText.trim()) },
                        enabled = !isBusy && messageText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B894)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.35f)
                            .heightIn(min = 48.dp)
                            .testTag("review_send_whatsapp_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WhatsApp", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 44.dp)
                ) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        }
    }
}

@Composable
fun ReviewOutcomeDialog(
    student: CloudPhoneReviewUser,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (sentiment: ReviewSentiment, adminNote: String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    var selectedSentiment by remember(student.id) {
        mutableStateOf(ReviewSentiment.fromKey(student.sentimentTag))
    }
    var noteText by remember(student.id) { mutableStateOf(student.adminNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(AppRadii.xl),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Student Feedback Outcome",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = palette.textPrimary
                )
                Text(
                    text = "${student.fullName} • ${student.university}",
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "How did the app treat them this month?",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textSecondary
                )

                ReviewSentiment.entries.forEach { sentiment ->
                    val selected = selectedSentiment == sentiment
                    Surface(
                        color = if (selected) palette.primary.copy(alpha = 0.14f) else palette.cardBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) palette.primary else palette.cardBorder.copy(alpha = 0.25f)
                        ),
                        onClick = { selectedSentiment = sentiment },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("review_sentiment_${sentiment.key.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = sentiment.shortBadge,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.primary else palette.textPrimary
                            )
                            if (selected) {
                                Text(
                                    text = "Selected",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.primary
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Feedback Note (optional)") },
                    placeholder = { Text("e.g. Requested dark widget or reported missing tutorial") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("review_outcome_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedSentiment, noteText.trim()) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                modifier = Modifier.testTag("review_outcome_save_button")
            ) {
                Text("Save Outcome", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}
