package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncClient
import com.example.cloud.PhoneAuthHelper
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch

/**
 * Dual-mode password recovery dialog for Sign In:
 * - Email / Gmail tab: triggers Supabase email recovery link (`POST /auth/v1/recover`).
 * - Phone Number tab: submits an admin-assisted reset request (`submit_password_reset_request`)
 *   and offers an optional WhatsApp shortcut for faster verification.
 */
@Composable
fun ForgotPasswordDialog(
    initialIdentifier: String = "",
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val startsAsEmail = initialIdentifier.contains("@")
    var isPhoneTab by remember { mutableStateOf(!startsAsEmail) }
    var emailInput by remember { mutableStateOf(if (startsAsEmail) initialIdentifier.trim() else "") }
    var phoneInput by remember { mutableStateOf(if (!startsAsEmail) initialIdentifier.trim() else "") }
    var whatsappInput by remember { mutableStateOf("") }
    var nameHint by remember { mutableStateOf("") }
    var universityHint by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    var isBusy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isNotRegisteredError by remember { mutableStateOf(false) }
    var successMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = palette.surface,
        shape = RoundedCornerShape(AppRadii.xl),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LockReset,
                    contentDescription = null,
                    tint = palette.primary
                )
                Text(
                    text = if (isSw) "Rejesha Neno la Siri" else "Reset Password",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Tab selector: Phone vs Email / Gmail
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AppRadii.sm))
                        .background(palette.surfaceVariant.copy(alpha = 0.65f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(true to (if (isSw) "Simu" else "Phone"), false to "Email / Gmail").forEach { (phoneMode, label) ->
                        val selected = isPhoneTab == phoneMode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(AppRadii.xs))
                                .background(if (selected) palette.primary else Color.Transparent)
                                .clickable(enabled = !isBusy) {
                                    isPhoneTab = phoneMode
                                    errorMsg = null
                                    isNotRegisteredError = false
                                    successMsg = null
                                }
                                .testTag(if (phoneMode) "forgot_tab_phone" else "forgot_tab_email")
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else palette.textPrimary
                            )
                        }
                    }
                }

                if (isPhoneTab) {
                    Text(
                        text = if (isSw) {
                            "Weka namba yako ya simu. Ombi lako litamfikia Admin ili athibitishe na kukupa neno la siri la muda."
                        } else {
                            "Enter your registered phone number. Your request notifies the Admin to verify your identity and set a temporary password."
                        },
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = {
                            phoneInput = it
                            isNotRegisteredError = false
                        },
                        label = { Text(if (isSw) "Namba Iliyosajiliwa" else "Registered Phone Number") },
                        placeholder = { Text("0712 345 678") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        enabled = !isBusy,
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forgot_phone_input")
                    )
                    OutlinedTextField(
                        value = whatsappInput,
                        onValueChange = { whatsappInput = it },
                        label = {
                            Text(if (isSw) "Namba ya WhatsApp Hai (hiari)" else "Active WhatsApp Number (optional)")
                        },
                        placeholder = {
                            Text(if (isSw) "Acha wazi kama ni namba ileile" else "Leave blank if same number")
                        },
                        supportingText = {
                            Text(
                                text = if (isSw) {
                                    "Neno la siri la muda litatumwa kwenye namba hii ya WhatsApp."
                                } else {
                                    "Your new temporary password will be sent to this active WhatsApp number."
                                },
                                fontSize = 11.sp
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.ChatBubble, contentDescription = null, tint = Color(0xFF25D366)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        enabled = !isBusy,
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forgot_whatsapp_input")
                    )
                    OutlinedTextField(
                        value = nameHint,
                        onValueChange = { nameHint = it },
                        label = { Text(if (isSw) "Jina kamili (hiari)" else "Full name (optional)") },
                        singleLine = true,
                        enabled = !isBusy,
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = universityHint,
                        onValueChange = { universityHint = it },
                        label = { Text(if (isSw) "Chuo / Kozi (hiari)" else "University / Course (optional)") },
                        placeholder = { Text("IFM / BEF 2A") },
                        singleLine = true,
                        enabled = !isBusy,
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it.take(300) },
                        label = { Text(if (isSw) "Ujumbe mfupi (hiari)" else "Short note (optional)") },
                        maxLines = 2,
                        enabled = !isBusy,
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = if (isSw) {
                            "Weka barua pepe (Gmail) uliyotumia kusajili. Tutakutumia kiungo cha kuweka neno la siri jipya."
                        } else {
                            "Enter the Gmail / email address linked to your account. We'll send a password reset link to your inbox."
                        },
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text(if (isSw) "Barua pepe / Gmail" else "Email / Gmail Address") },
                        placeholder = { Text("name@gmail.com") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        enabled = !isBusy,
                        colors = premiumOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forgot_email_input")
                    )
                }

                if (errorMsg != null) {
                    Surface(
                        color = AppStatusColors.Danger.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(AppRadii.xs),
                        border = BorderStroke(1.dp, AppStatusColors.Danger.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Text(
                                text = errorMsg.orEmpty(),
                                fontSize = 12.sp,
                                color = AppStatusColors.Danger
                            )
                            if (isPhoneTab && !isNotRegisteredError) {
                                OutlinedButton(
                                    onClick = {
                                        val cleanPhone = PhoneAuthHelper.normalizePhoneNumber(phoneInput) ?: phoneInput.trim()
                                        val cleanWa = if (whatsappInput.isBlank()) cleanPhone else (PhoneAuthHelper.normalizePhoneNumber(whatsappInput) ?: whatsappInput.trim())
                                        val waText = buildString {
                                            append("Hello Admin, I need help resetting my Timetable Reminder password.")
                                            if (cleanPhone.isNotBlank()) append("\nRegistered phone: $cleanPhone")
                                            if (cleanWa.isNotBlank() && cleanWa != cleanPhone) append("\nActive WhatsApp: $cleanWa")
                                            if (nameHint.isNotBlank()) append("\nName: ${nameHint.trim()}")
                                            if (universityHint.isNotBlank()) append("\nUniversity: ${universityHint.trim()}")
                                            if (noteInput.isNotBlank()) append("\nNote: ${noteInput.trim()}")
                                        }
                                        openDeveloperWhatsApp(context, waText)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("forgot_error_whatsapp_admin_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubble,
                                        contentDescription = null,
                                        tint = Color(0xFF25D366),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isSw) "Tuma Ombi WhatsApp (Bure)" else "Send via WhatsApp (Free)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                if (successMsg != null) {
                    Surface(
                        color = palette.primaryContainer,
                        shape = RoundedCornerShape(AppRadii.xs),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Text(
                                text = successMsg.orEmpty(),
                                fontSize = 12.sp,
                                color = palette.onPrimaryContainer,
                                lineHeight = 17.sp
                            )
                            if (isPhoneTab) {
                                OutlinedButton(
                                    onClick = {
                                        val cleanPhone = PhoneAuthHelper.normalizePhoneNumber(phoneInput) ?: phoneInput.trim()
                                        val cleanWa = if (whatsappInput.isBlank()) cleanPhone else (PhoneAuthHelper.normalizePhoneNumber(whatsappInput) ?: whatsappInput.trim())
                                        val waText = buildString {
                                            append("Hello Admin, I submitted a password reset request in Timetable Reminder.")
                                            append("\nRegistered phone: $cleanPhone")
                                            if (cleanWa != cleanPhone) append("\nActive WhatsApp: $cleanWa")
                                            if (nameHint.isNotBlank()) append("\nName: ${nameHint.trim()}")
                                            if (universityHint.isNotBlank()) append("\nUniversity: ${universityHint.trim()}")
                                        }
                                        openDeveloperWhatsApp(context, waText)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("forgot_whatsapp_admin_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubble,
                                        contentDescription = null,
                                        tint = Color(0xFF25D366),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isSw) "Mjulishe Admin WhatsApp" else "Notify Admin on WhatsApp",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    errorMsg = null
                    isNotRegisteredError = false
                    successMsg = null
                    scope.launch {
                        isBusy = true
                        if (isPhoneTab) {
                            CloudSyncClient.submitPhonePasswordResetRequest(
                                phoneNumber = phoneInput,
                                whatsappNumber = whatsappInput,
                                fullNameHint = nameHint,
                                universityHint = universityHint,
                                note = noteInput
                            ).onSuccess {
                                successMsg = if (isSw) {
                                    "Akaunti imethibitishwa na ombi limetumwa! Admin atakutumia neno la siri la muda kwenye WhatsApp yako hai. Unaweza pia kumjulisha sasa ili kuharakisha."
                                } else {
                                    "Account verified and request sent! The Admin will send your temporary password to your active WhatsApp number. You can also notify Admin now for faster help."
                                }
                            }.onFailure { err ->
                                if (err is com.example.cloud.PhoneNotRegisteredException) {
                                    isNotRegisteredError = true
                                    errorMsg = if (isSw) {
                                        "Namba hii haijasajiliwa. Hakiki tarakimu au fungua akaunti mpya."
                                    } else {
                                        "This phone number is not registered. Check the digits or create a new account."
                                    }
                                } else {
                                    errorMsg = err.message ?: "Could not submit reset request."
                                }
                            }
                        } else {
                            CloudSyncClient.requestEmailPasswordReset(emailInput)
                                .onSuccess {
                                    successMsg = if (isSw) {
                                        "Kiungo cha kurejesha neno la siri kimetumwa kwenye barua pepe yako. Angalia Inbox au Spam."
                                    } else {
                                        "Reset link sent! Check your Gmail Inbox (and Spam folder), then tap the link to set a new password."
                                    }
                                }.onFailure { err ->
                                    errorMsg = err.message ?: "Could not send reset email."
                                }
                        }
                        isBusy = false
                    }
                },
                enabled = !isBusy && (if (isPhoneTab) phoneInput.isNotBlank() else emailInput.isNotBlank()),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                modifier = Modifier.testTag("forgot_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isPhoneTab) {
                        if (isSw) "Tuma Ombi" else "Send Request"
                    } else {
                        if (isSw) "Tuma Kiungo" else "Send Link"
                    },
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(
                    text = if (successMsg != null) (if (isSw) "Funga" else "Done") else strings.cancel,
                    color = palette.textSecondary
                )
            }
        }
    )
}

/**
 * Dialog for changing password while logged in (from Settings) OR completing a Gmail
 * recovery deep link (`studysync://reset-password#access_token=...`).
 */
@Composable
fun ChangePasswordDialog(
    titleOverride: String? = null,
    onSubmit: suspend (newPassword: String) -> Result<Unit>,
    onSuccessClose: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val scope = rememberCoroutineScope()

    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = palette.surface,
        shape = RoundedCornerShape(AppRadii.xl),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Password, contentDescription = null, tint = palette.primary)
                Text(
                    text = titleOverride ?: (if (isSw) "Badili Neno la Siri" else "Change Password"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isSw) {
                        "Weka neno la siri jipya lenye herufi au namba zisizopungua 6."
                    } else {
                        "Choose a new password with at least 6 characters."
                    },
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        errorMsg = null
                    },
                    label = { Text(if (isSw) "Neno la siri jipya" else "New password") },
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPasswords = !showPasswords }) {
                            Icon(
                                imageVector = if (showPasswords) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isSw) "Onyesha au ficha" else "Toggle visibility"
                            )
                        }
                    },
                    singleLine = true,
                    enabled = !isBusy,
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_password_new_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMsg = null
                    },
                    label = { Text(if (isSw) "Thibitisha neno la siri" else "Confirm new password") },
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    enabled = !isBusy,
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_password_confirm_input")
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        fontSize = 12.sp,
                        color = AppStatusColors.Danger
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPassword.length < 6) {
                        errorMsg = if (isSw) "Neno la siri liwe na angalau herufi 6." else "Password must be at least 6 characters."
                        return@Button
                    }
                    if (newPassword != confirmPassword) {
                        errorMsg = if (isSw) "Maneno ya siri hayafanani." else "Passwords do not match."
                        return@Button
                    }
                    scope.launch {
                        isBusy = true
                        errorMsg = null
                        onSubmit(newPassword)
                            .onSuccess { onSuccessClose() }
                            .onFailure { err -> errorMsg = err.message ?: "Could not update password." }
                        isBusy = false
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                modifier = Modifier.testTag("change_password_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isSw) "Hifadhi" else "Update",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(strings.cancel, color = palette.textSecondary)
            }
        }
    )
}
