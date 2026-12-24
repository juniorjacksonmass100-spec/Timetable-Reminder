package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.UniversityTimetablesCatalog
import com.example.i18n.LocalAppStrings
import com.example.ui.AuthUiState
import com.example.ui.MainViewModel
import com.example.ui.components.CascadingProgramSelector
import com.example.ui.components.DeveloperContactCard
import com.example.ui.components.ForgotPasswordDialog
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.ProgramSelection
import com.example.ui.components.TermsAndPrivacySheet
import com.example.ui.components.ThemeStyleSelectorRow
import com.example.ui.components.TimetableRequestWhatsAppCard
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.ThemeStyle

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AuthScreen(
    viewModel: MainViewModel,
    onRequestAdminPortal: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current

    val authState by viewModel.authUiState.collectAsState()
    val programs by viewModel.allPrograms.collectAsState()
    val profile by viewModel.userProfile.collectAsState()

    var isCreateAccountMode by remember { mutableStateOf(true) }
    var fullName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var loginIdentifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var termsAccepted by remember { mutableStateOf(false) }
    var termsErrorHighlight by remember { mutableStateOf(false) }
    var showTermsSheet by remember { mutableStateOf(false) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var selectedThemeStyle by remember(profile.themeStyle) {
        val parsed = ThemeStyle.parse(profile.themeStyle)
        mutableStateOf(if (parsed == ThemeStyle.CLASSIC) ThemeStyle.GENTS.key else parsed.key)
    }

    var selection by remember {
        mutableStateOf(
            ProgramSelection(
                university = "",
                campus = "",
                course = "",
                yearLevel = 1,
                stream = "",
                groupName = ""
            )
        )
    }

    var logoTapCount by remember { mutableIntStateOf(0) }

    val isLoading = authState is AuthUiState.Loading
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact English / Kiswahili Switcher at top
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = palette.cardBackground,
                    shape = RoundedCornerShape(AppRadii.lg),
                    border = if (palette.isGlassMode || !palette.isDark) null else BorderStroke(1.dp, palette.cardStrokeBrush)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = strings.settingsLanguageTitle,
                            tint = palette.primary,
                            modifier = Modifier
                                .padding(start = 4.dp, end = 2.dp)
                                .size(16.dp)
                        )
                        listOf("en" to "English", "sw" to "Kiswahili").forEach { (code, label) ->
                            val selected = profile.language.equals(code, ignoreCase = true)
                            Surface(
                                color = if (selected) palette.primary else Color.Transparent,
                                shape = RoundedCornerShape(AppRadii.sm),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(AppRadii.sm))
                                    .clickable { viewModel.setLanguage(code) }
                                    .testTag("auth_lang_$code")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // App Emblem
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(palette.editorialSurface)
                    .border(2.dp, palette.editorialAccent, CircleShape)
                    .clickable {
                        logoTapCount++
                        if (logoTapCount >= 5) {
                            logoTapCount = 0
                            onRequestAdminPortal()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_launcher_mark),
                    contentDescription = strings.appName,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = strings.authWelcomeTitle,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = strings.authTagline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = strings.authMotto,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp, bottom = 20.dp)
            )

            // Sign In / Create Account Card
            PremiumSurfaceCard(
                shape = RoundedCornerShape(AppRadii.xl),
                contentPadding = 20.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AppRadii.md))
                        .background(palette.surfaceVariant.copy(alpha = 0.65f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabModifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(AppRadii.sm))
                    Box(
                        modifier = tabModifier
                            .background(if (!isCreateAccountMode) palette.primary else Color.Transparent)
                            .clickable(enabled = !isLoading) {
                                isCreateAccountMode = false
                                viewModel.clearAuthStatus()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.authSignInTab,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (!isCreateAccountMode) Color.White else palette.textPrimary
                        )
                    }
                    Box(
                        modifier = tabModifier
                            .background(if (isCreateAccountMode) palette.primary else Color.Transparent)
                            .clickable(enabled = !isLoading) {
                                isCreateAccountMode = true
                                viewModel.clearAuthStatus()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.authSignUpTab,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isCreateAccountMode) Color.White else palette.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (isCreateAccountMode) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(strings.authFullNameLabel) },
                        placeholder = { Text(if (isSw) "mf. Junior Massawe" else "e.g. Junior Massawe") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        singleLine = true,
                        enabled = !isLoading,
                        colors = premiumOutlinedFieldColors(),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_input_name")
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val tzPhoneError = if (phoneNumber.isNotBlank()) {
                        com.example.cloud.PhoneAuthHelper.tanzanianMobileValidationError(phoneNumber, isSw)
                    } else null
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = { Text(strings.authPhoneLabel) },
                        placeholder = { Text(if (isSw) "0712 345 678 au +255 712 345 678" else "0712 345 678 or +255 712 345 678") },
                        isError = tzPhoneError != null,
                        supportingText = {
                            Text(
                                text = tzPhoneError ?: strings.authPhoneSupport,
                                fontSize = 11.sp,
                                color = if (tzPhoneError != null) AppStatusColors.Danger else palette.textSecondary,
                                modifier = if (tzPhoneError != null) Modifier.testTag("auth_phone_error_text") else Modifier
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        enabled = !isLoading,
                        colors = premiumOutlinedFieldColors(),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_input_phone")
                    )
                } else {
                    OutlinedTextField(
                        value = loginIdentifier,
                        onValueChange = { loginIdentifier = it },
                        label = { Text(strings.authPhoneOrEmailLabel) },
                        placeholder = { Text(if (isSw) "0712 345 678 au jina@mfano.com" else "0712 345 678 or name@example.com") },
                        supportingText = {
                            Text(
                                text = strings.authIdentifierSupport,
                                fontSize = 11.sp
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        singleLine = true,
                        enabled = !isLoading,
                        colors = premiumOutlinedFieldColors(),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_input_identifier")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(strings.authPasswordLabel) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isSw) "Onyesha au ficha neno la siri" else "Toggle password visibility"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    enabled = !isLoading,
                    colors = premiumOutlinedFieldColors(),
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_input_password")
                )

                if (!isCreateAccountMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { showForgotPasswordDialog = true },
                            enabled = !isLoading,
                            modifier = Modifier.testTag("auth_forgot_password_button")
                        ) {
                            Text(
                                text = if (isSw) "Umesahau neno la siri?" else "Forgot password?",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (!isCreateAccountMode) 4.dp else 14.dp))

                Text(
                    text = strings.themeStyleTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                ThemeStyleSelectorRow(
                    selectedStyle = selectedThemeStyle,
                    gentsLabel = strings.themeStyleGents,
                    ladiesLabel = strings.themeStyleLadies,
                    onSelect = { chosen ->
                        selectedThemeStyle = chosen
                        viewModel.setThemeStyle(chosen)
                    }
                )

                if (isCreateAccountMode) {
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = strings.authAcademicProgTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    CascadingProgramSelector(
                        programs = programs,
                        selection = selection,
                        onSelectionChange = { selection = it },
                        enabled = !isLoading,
                        requireExplicitUniversity = true
                    )

                    if (selection.university.isNotBlank() && selection.stream.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            color = palette.primaryContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(AppRadii.sm),
                            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val grpDesc = if (selection.groupName == "ALL") {
                                if (isSw) "vipindi vyote" else "all sessions"
                            } else {
                                strings.groupLabel(selection.groupName.removePrefix("G"))
                            }
                            val sessionCount = remember(selection.stream, selection.groupName) {
                                UniversityTimetablesCatalog.getSessionCountFor(context, selection.stream, selection.groupName)
                            }
                            val countNote = if (sessionCount > 0) {
                                if (isSw) " (vipindi $sessionCount kwa wiki nje ya mtandao)"
                                else " ($sessionCount weekly sessions ready offline)"
                            } else ""
                            val setupDesc = if (isSw) {
                                "${UniversityTimetablesCatalog.getUniversityFullName(selection.university)} • ${selection.stream} ($grpDesc) itapakiwa kiotomatiki$countNote."
                            } else {
                                "${UniversityTimetablesCatalog.getUniversityFullName(selection.university)} • ${selection.stream} ($grpDesc) will be set up automatically$countNote."
                            }
                            Text(
                                text = setupDesc,
                                fontSize = 12.sp,
                                color = palette.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TimetableRequestWhatsAppCard(
                        studentName = fullName,
                        studentPhone = phoneNumber,
                        enabled = !isLoading
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        color = if (termsErrorHighlight && !termsAccepted) {
                            AppStatusColors.Danger.copy(alpha = 0.14f)
                        } else {
                            palette.surfaceVariant.copy(alpha = 0.45f)
                        },
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (termsErrorHighlight && !termsAccepted) AppStatusColors.Danger
                                else palette.cardBorder,
                                shape = RoundedCornerShape(AppRadii.md)
                            )
                            .clip(RoundedCornerShape(AppRadii.md))
                            .testTag("auth_terms_row")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Checkbox(
                                checked = termsAccepted,
                                onCheckedChange = { checked ->
                                    termsAccepted = checked
                                    if (checked) termsErrorHighlight = false
                                },
                                enabled = !isLoading,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = palette.primary,
                                    uncheckedColor = if (termsErrorHighlight) AppStatusColors.Danger else palette.textSecondary
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("auth_terms_checkbox")
                            )
                            val termsLabel = buildAnnotatedString {
                                append(strings.authTermsAgreePrefix)
                                withStyle(
                                    SpanStyle(
                                        color = palette.primary,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = TextDecoration.Underline
                                    )
                                ) {
                                    append(strings.authTermsAgreeLink)
                                }
                            }
                            Text(
                                text = termsLabel,
                                fontSize = 12.sp,
                                color = palette.textPrimary,
                                lineHeight = 17.sp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(AppRadii.xs))
                                    .clickable(enabled = !isLoading) { showTermsSheet = true }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                                    .testTag("auth_terms_link")
                            )
                        }
                    }
                }

                when (val state = authState) {
                    is AuthUiState.Error -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = AppStatusColors.Danger.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(AppRadii.sm),
                            border = BorderStroke(1.dp, AppStatusColors.Danger.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = state.message,
                                    fontSize = 12.sp,
                                    color = AppStatusColors.Danger,
                                    fontWeight = FontWeight.Medium
                                )
                                if (!isCreateAccountMode) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(
                                        onClick = { showForgotPasswordDialog = true },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("auth_error_forgot_password_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LockReset,
                                            contentDescription = null,
                                            tint = palette.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isSw) {
                                                "Umesahau neno la siri la zamani? Omba msaada bure"
                                            } else {
                                                "Forgot your old password? Request a free reset"
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    is AuthUiState.Info -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = palette.primaryContainer,
                            shape = RoundedCornerShape(AppRadii.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.message,
                                fontSize = 12.sp,
                                color = palette.onPrimaryContainer,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    is AuthUiState.Loading -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = palette.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = state.message,
                                fontSize = 13.sp,
                                color = palette.textPrimary
                            )
                        }
                    }
                    AuthUiState.Idle -> Unit
                }

                Spacer(modifier = Modifier.height(18.dp))

                GradientPrimaryButton(
                    onClick = {
                        if (isCreateAccountMode) {
                            if (!termsAccepted) {
                                termsErrorHighlight = true
                            }
                            viewModel.signUpWithPhone(
                                fullName = fullName,
                                phoneNumber = phoneNumber,
                                password = password,
                                termsAccepted = termsAccepted,
                                university = selection.university,
                                campus = selection.campus,
                                course = selection.course,
                                yearLevel = selection.yearLevel,
                                stream = selection.stream,
                                groupName = selection.groupName,
                                themeStyle = selectedThemeStyle
                            )
                        } else {
                            viewModel.setThemeStyle(selectedThemeStyle)
                            viewModel.signIn(identifier = loginIdentifier, password = password)
                        }
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("auth_submit_button")
                ) {
                    Text(
                        text = if (isCreateAccountMode) strings.authCreateAccountButton else strings.authSignInButton,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                if (!isCreateAccountMode) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { showTermsSheet = true },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("auth_view_terms_link")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PrivacyTip,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.authViewTerms,
                            fontSize = 12.sp,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            DeveloperContactCard(onLongClick = onRequestAdminPortal)
        }
    }

    if (showTermsSheet) {
        TermsAndPrivacySheet(
            showAcceptButton = isCreateAccountMode,
            onAcceptAndClose = {
                termsAccepted = true
                termsErrorHighlight = false
                showTermsSheet = false
            },
            onDismiss = { showTermsSheet = false }
        )
    }

    if (showForgotPasswordDialog) {
        ForgotPasswordDialog(
            initialIdentifier = loginIdentifier,
            onDismiss = { showForgotPasswordDialog = false }
        )
    }
}
