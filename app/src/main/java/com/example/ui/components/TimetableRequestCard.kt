package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.School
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
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette

fun buildTimetableRequestWhatsAppMessage(
    studentName: String,
    studentPhone: String,
    universityName: String,
    courseAndYear: String,
    extraDetails: String
): String {
    val cleanName = studentName.trim().ifBlank { "A student" }
    val cleanUni = universityName.trim().ifBlank { "[University Name]" }
    val cleanCourse = courseAndYear.trim().ifBlank { "[Course & Year]" }
    val cleanPhone = studentPhone.trim()
    val cleanNotes = extraDetails.trim()

    return buildString {
        appendLine("Hello CEO Junior Massawe,")
        appendLine()
        appendLine("I'm registering on Timetable Reminder and my university timetable isn't listed yet. Please help add it:")
        appendLine("• Student: $cleanName")
        if (cleanPhone.isNotBlank()) {
            appendLine("• Phone: $cleanPhone")
        }
        appendLine("• University: $cleanUni")
        appendLine("• Course & Year: $cleanCourse")
        if (cleanNotes.isNotBlank()) {
            appendLine("• Notes: $cleanNotes")
        }
        appendLine()
        append("I can share the PDF/photo of our class timetable here on WhatsApp.")
    }
}

/**
 * Expandable registration card allowing students from unlisted universities or courses
 * to compose and send a personalised timetable integration request straight to the developer's WhatsApp.
 */
@Composable
fun TimetableRequestWhatsAppCard(
    studentName: String,
    studentPhone: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current
    val whatsAppGreen = Color(0xFF25D366)

    var expanded by remember { mutableStateOf(false) }
    var universityInput by remember { mutableStateOf("") }
    var courseInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val previewMessage = remember(studentName, studentPhone, universityInput, courseInput, notesInput) {
        buildTimetableRequestWhatsAppMessage(
            studentName = studentName,
            studentPhone = studentPhone,
            universityName = universityInput,
            courseAndYear = courseInput,
            extraDetails = notesInput
        )
    }

    Surface(
        color = palette.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("auth_request_timetable_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppRadii.md))
                    .clickable(enabled = enabled) { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("auth_request_timetable_toggle")
            ) {
                Surface(
                    color = whatsAppGreen.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = strings.timetableRequestTitle,
                            tint = whatsAppGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.timetableRequestTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = strings.timetableRequestSubtitle,
                        fontSize = 11.sp,
                        color = palette.textSecondary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) strings.close else strings.add,
                    tint = palette.primary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = universityInput,
                        onValueChange = {
                            universityInput = it
                            validationError = null
                        },
                        label = { Text(if (isSw) "Jina la Chuo Kikuu / Taasisi" else "University / Institute Name") },
                        placeholder = { Text(if (isSw) "mf. UDSM, CBE, Mzumbe, Ardhi" else "e.g. UDSM, CBE, Mzumbe, Ardhi") },
                        singleLine = true,
                        enabled = enabled,
                        shape = RoundedCornerShape(AppRadii.sm),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("request_uni_input")
                    )

                    OutlinedTextField(
                        value = courseInput,
                        onValueChange = {
                            courseInput = it
                            validationError = null
                        },
                        label = { Text(if (isSw) "Kozi / Programu na Mwaka" else "Course / Programme & Year") },
                        placeholder = { Text(if (isSw) "mf. Shahada ya Sayansi ya Kompyuta - Mwaka 1" else "e.g. BSc Computer Science - Year 1") },
                        singleLine = true,
                        enabled = enabled,
                        shape = RoundedCornerShape(AppRadii.sm),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("request_course_input")
                    )

                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text(if (isSw) "Maelezo ya Ziada (Hiari)" else "Extra Details (Optional)") },
                        placeholder = { Text(if (isSw) "Mkondo, kampasi au kundi la semina" else "Stream, campus, or tutorial group") },
                        minLines = 2,
                        enabled = enabled,
                        shape = RoundedCornerShape(AppRadii.sm),
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("request_notes_input")
                    )

                    Surface(
                        color = palette.cardBackground.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isSw) "Hakikisho la Ujumbe wa WhatsApp" else "WhatsApp Message Preview",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                            Text(
                                text = previewMessage,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = palette.textSecondary
                            )
                        }
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError!!,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Button(
                        onClick = {
                            if (universityInput.isBlank() || courseInput.isBlank()) {
                                validationError = if (isSw) {
                                    "Tafadhali andika chuo chako na kozi/mwaka kwanza."
                                } else {
                                    "Please enter both your university and course/year first."
                                }
                                return@Button
                            }
                            openDeveloperWhatsApp(context, customMessage = previewMessage)
                        },
                        enabled = enabled,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = whatsAppGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("auth_request_timetable_whatsapp")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubble,
                            contentDescription = strings.timetableRequestSendBtn,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.timetableRequestSendBtn,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
