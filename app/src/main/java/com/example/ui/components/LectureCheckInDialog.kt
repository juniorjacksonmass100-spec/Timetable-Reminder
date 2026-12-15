package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.LocalAppStrings
import com.example.ui.PendingLectureCheckIn
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette

@Composable
fun LectureCheckInDialog(
    target: PendingLectureCheckIn,
    onDismiss: () -> Unit,
    onSubmit: (rating: String, note: String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    var selectedRating by remember(target) { mutableStateOf("Great") }
    var note by remember(target) { mutableStateOf("") }

    val options = listOf(
        Triple("Great", "🔥", strings.checkInRateGreat),
        Triple("Okay", "🙂", strings.checkInRateOkay),
        Triple("Tough", "😕", strings.checkInRateTough)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(AppRadii.xl),
        title = {
            Column {
                Text(
                    text = strings.checkInHowWasClass(target.courseName),
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = if (target.courseCode.isNotBlank()) {
                        "${target.sessionType} (${target.courseCode})"
                    } else {
                        target.sessionType
                    },
                    fontSize = 12.sp,
                    color = palette.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.checkInSubtitle,
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    options.forEach { (key, emoji, label) ->
                        val selected = selectedRating == key
                        FilterChip(
                            selected = selected,
                            onClick = { selectedRating = key },
                            label = {
                                Text(
                                    text = "$emoji $label",
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("checkin_rating_$key")
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(strings.checkInNotePlaceholder) },
                    maxLines = 2,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("checkin_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedRating, note) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                modifier = Modifier.testTag("checkin_submit_button")
            ) {
                Text(strings.checkInSubmit, color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.checkInSkip, color = palette.textSecondary)
            }
        }
    )
}
