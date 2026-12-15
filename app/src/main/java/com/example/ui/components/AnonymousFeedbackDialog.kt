package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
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
import com.example.cloud.CloudSyncClient
import com.example.data.model.UserProfile
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch

@Composable
fun AnonymousFeedbackDialog(
    profile: UserProfile,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val categories = remember(strings) {
        listOf(
            "Suggestion" to strings.feedbackCatSuggestion,
            "Timetable" to strings.feedbackCatTimetable,
            "App Idea" to strings.feedbackCatIdea,
            "Other" to strings.feedbackCatOther
        )
    }

    var selectedCategory by remember { mutableStateOf("Suggestion") }
    var message by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSending by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        containerColor = palette.surface,
        shape = RoundedCornerShape(AppRadii.xl),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.feedbackDialogTitle,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = palette.primary.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.feedbackDialogSubtitle,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text(
                    text = strings.feedbackCategoryLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { (rawCat, label) ->
                        FilterChip(
                            selected = selectedCategory == rawCat,
                            onClick = { selectedCategory = rawCat },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = it.take(1500)
                        errorText = null
                    },
                    placeholder = { Text(strings.feedbackInputHint, fontSize = 12.sp) },
                    minLines = 4,
                    maxLines = 7,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_anonymous_feedback")
                )

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        fontSize = 11.sp,
                        color = AppStatusColors.Danger
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSending,
                onClick = {
                    val trimmed = message.trim()
                    if (trimmed.length < 3) {
                        errorText = strings.feedbackEmptyError
                        return@Button
                    }
                    scope.launch {
                        isSending = true
                        val result = CloudSyncClient.submitAnonymousFeedback(
                            accessToken = profile.accessToken,
                            message = trimmed,
                            category = selectedCategory,
                            university = profile.university,
                            stream = profile.stream
                        )
                        isSending = false
                        result.onSuccess {
                            Toast.makeText(context, strings.feedbackSentSuccess, Toast.LENGTH_LONG).show()
                            onDismiss()
                        }.onFailure { err ->
                            errorText = err.message ?: strings.errorGenericOffline
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                modifier = Modifier.testTag("btn_send_anonymous_feedback")
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isSending) strings.feedbackSendingBtn else strings.feedbackSendBtn,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSending,
                onClick = onDismiss
            ) {
                Text(strings.cancel, color = palette.textSecondary)
            }
        }
    )
}
