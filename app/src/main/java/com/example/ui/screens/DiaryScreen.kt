package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DiaryEntryEntity
import com.example.domain.HabitStatsHelper
import com.example.i18n.LocalAppStrings
import com.example.media.ReminderMediaManager
import com.example.security.DiaryLockManager
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated warm paper (light) & roasted espresso (dark) palette scoped exclusively
 * to the strictly device-only Personal Diary so it feels like a private physical journal.
 */
@Immutable
private data class DiaryJournalPalette(
    val isDark: Boolean,
    val pageTop: Color,
    val pageBottom: Color,
    val sheetBg: Color,
    val sheetBorder: Color,
    val spineAccent: Color,
    val ruleLine: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val sealBg: Color,
    val sealTint: Color,
    val chipSelectedBg: Color,
    val polaroidBg: Color
)

/**
 * Selectable cozy paper themes scoped exclusively to the device-only Personal Diary.
 */
private enum class DiaryPaperTheme(
    val key: String,
    val label: String,
    val subtitle: String,
    val lightSwatch: Color,
    val darkSwatch: Color
) {
    PARCHMENT(
        key = "PARCHMENT",
        label = "Parchment & Espresso",
        subtitle = "Warm cream paper & roasted espresso ink",
        lightSwatch = Color(0xFFA65A32),
        darkSwatch = Color(0xFFD99B66)
    ),
    SAGE(
        key = "SAGE",
        label = "Sage Botanical",
        subtitle = "Soft linen & calm forest leaf tones",
        lightSwatch = Color(0xFF3E6E58),
        darkSwatch = Color(0xFF82B89A)
    ),
    MIDNIGHT(
        key = "MIDNIGHT",
        label = "Midnight Ink",
        subtitle = "Cool stationery & deep sapphire ink",
        lightSwatch = Color(0xFF355070),
        darkSwatch = Color(0xFF8AB4F8)
    ),
    BLUSH(
        key = "BLUSH",
        label = "Warm Blush",
        subtitle = "Rosewood cotton paper & plum ink",
        lightSwatch = Color(0xFFA04B66),
        darkSwatch = Color(0xFFE097AE)
    );

    companion object {
        fun fromKey(raw: String): DiaryPaperTheme =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: PARCHMENT
    }
}

private fun diaryJournalPalette(theme: DiaryPaperTheme, isDark: Boolean): DiaryJournalPalette = when (theme) {
    DiaryPaperTheme.PARCHMENT -> if (isDark) {
        DiaryJournalPalette(
            isDark = true,
            pageTop = Color(0xFF1F1611),
            pageBottom = Color(0xFF150F0B),
            sheetBg = Color(0xFF2A1F18),
            sheetBorder = Color(0xFF433226),
            spineAccent = Color(0xFFD99B66),
            ruleLine = Color(0xFF3A2B21),
            inkPrimary = Color(0xFFF5EBDC),
            inkSecondary = Color(0xFFC5B09B),
            inkMuted = Color(0xFF96806D),
            accent = Color(0xFFD99B66),
            onAccent = Color(0xFF24160C),
            sealBg = Color(0xFF3B2B1F),
            sealTint = Color(0xFFE8B47E),
            chipSelectedBg = Color(0xFF523927),
            polaroidBg = Color(0xFF35281F)
        )
    } else {
        DiaryJournalPalette(
            isDark = false,
            pageTop = Color(0xFFFCF7EE),
            pageBottom = Color(0xFFF3E9D8),
            sheetBg = Color(0xFFFFFCF6),
            sheetBorder = Color(0xFFE4D5BE),
            spineAccent = Color(0xFFA65A32),
            ruleLine = Color(0xFFEDE0CC),
            inkPrimary = Color(0xFF2E2017),
            inkSecondary = Color(0xFF6B5443),
            inkMuted = Color(0xFF8F7663),
            accent = Color(0xFF9C4F28),
            onAccent = Color(0xFFFFF8EE),
            sealBg = Color(0xFFF2E5D2),
            sealTint = Color(0xFF8C4521),
            chipSelectedBg = Color(0xFFECD9C1),
            polaroidBg = Color(0xFFF6EFE2)
        )
    }

    DiaryPaperTheme.SAGE -> if (isDark) {
        DiaryJournalPalette(
            isDark = true,
            pageTop = Color(0xFF141D18),
            pageBottom = Color(0xFF0E1511),
            sheetBg = Color(0xFF1D2922),
            sheetBorder = Color(0xFF314439),
            spineAccent = Color(0xFF82B89A),
            ruleLine = Color(0xFF28382F),
            inkPrimary = Color(0xFFEAF3ED),
            inkSecondary = Color(0xFFB3C7BA),
            inkMuted = Color(0xFF829A8B),
            accent = Color(0xFF79B493),
            onAccent = Color(0xFF102118),
            sealBg = Color(0xFF27392E),
            sealTint = Color(0xFF95CAAE),
            chipSelectedBg = Color(0xFF314B3C),
            polaroidBg = Color(0xFF24332A)
        )
    } else {
        DiaryJournalPalette(
            isDark = false,
            pageTop = Color(0xFFF4F8F3),
            pageBottom = Color(0xFFE6EFE5),
            sheetBg = Color(0xFFFCFFFC),
            sheetBorder = Color(0xFFCCDCCB),
            spineAccent = Color(0xFF3E6E58),
            ruleLine = Color(0xFFDCE8DC),
            inkPrimary = Color(0xFF1E3228),
            inkSecondary = Color(0xFF4F695B),
            inkMuted = Color(0xFF738B7E),
            accent = Color(0xFF35634E),
            onAccent = Color(0xFFF4FBF6),
            sealBg = Color(0xFFE2EDE1),
            sealTint = Color(0xFF2F5B46),
            chipSelectedBg = Color(0xFFD3E5D2),
            polaroidBg = Color(0xFFEBF3EB)
        )
    }

    DiaryPaperTheme.MIDNIGHT -> if (isDark) {
        DiaryJournalPalette(
            isDark = true,
            pageTop = Color(0xFF121824),
            pageBottom = Color(0xFF0C111A),
            sheetBg = Color(0xFF1A2233),
            sheetBorder = Color(0xFF2D3A54),
            spineAccent = Color(0xFF8AB4F8),
            ruleLine = Color(0xFF253047),
            inkPrimary = Color(0xFFEDF2FC),
            inkSecondary = Color(0xFFB3C0D9),
            inkMuted = Color(0xFF7F90B0),
            accent = Color(0xFF82AEF5),
            onAccent = Color(0xFF0D1B33),
            sealBg = Color(0xFF23304A),
            sealTint = Color(0xFFA0C3FC),
            chipSelectedBg = Color(0xFF2D3F61),
            polaroidBg = Color(0xFF202A3E)
        )
    } else {
        DiaryJournalPalette(
            isDark = false,
            pageTop = Color(0xFFF4F6FA),
            pageBottom = Color(0xFFE7ECF5),
            sheetBg = Color(0xFFFBFCFF),
            sheetBorder = Color(0xFFCFD8E6),
            spineAccent = Color(0xFF355070),
            ruleLine = Color(0xFFDCE3EE),
            inkPrimary = Color(0xFF1B273A),
            inkSecondary = Color(0xFF4D5E78),
            inkMuted = Color(0xFF72839E),
            accent = Color(0xFF2E4968),
            onAccent = Color(0xFFF4F8FF),
            sealBg = Color(0xFFE1E8F2),
            sealTint = Color(0xFF294260),
            chipSelectedBg = Color(0xFFD3DFEE),
            polaroidBg = Color(0xFFEAEEF6)
        )
    }

    DiaryPaperTheme.BLUSH -> if (isDark) {
        DiaryJournalPalette(
            isDark = true,
            pageTop = Color(0xFF20151A),
            pageBottom = Color(0xFF160E12),
            sheetBg = Color(0xFF2C1E25),
            sheetBorder = Color(0xFF47303B),
            spineAccent = Color(0xFFE097AE),
            ruleLine = Color(0xFF3D2832),
            inkPrimary = Color(0xFFF8ECF0),
            inkSecondary = Color(0xFFCBB1BA),
            inkMuted = Color(0xFF9C7E88),
            accent = Color(0xFFDC90A8),
            onAccent = Color(0xFF2A121A),
            sealBg = Color(0xFF3D2732),
            sealTint = Color(0xFFEBADC0),
            chipSelectedBg = Color(0xFF523342),
            polaroidBg = Color(0xFF36242D)
        )
    } else {
        DiaryJournalPalette(
            isDark = false,
            pageTop = Color(0xFFFCF4F6),
            pageBottom = Color(0xFFF4E6EA),
            sheetBg = Color(0xFFFFFAFB),
            sheetBorder = Color(0xFFE5CDD5),
            spineAccent = Color(0xFFA04B66),
            ruleLine = Color(0xFFEFDCE2),
            inkPrimary = Color(0xFF331D25),
            inkSecondary = Color(0xFF6E4E5A),
            inkMuted = Color(0xFF94737F),
            accent = Color(0xFF94415C),
            onAccent = Color(0xFFFFF5F8),
            sealBg = Color(0xFFF2DFE5),
            sealTint = Color(0xFF833750),
            chipSelectedBg = Color(0xFFECD1DA),
            polaroidBg = Color(0xFFF6EBEF)
        )
    }
}

private fun moodLabel(mood: String): String = when (mood.uppercase()) {
    DiaryEntryEntity.MOOD_GREAT -> "Great"
    DiaryEntryEntity.MOOD_GOOD -> "Good"
    DiaryEntryEntity.MOOD_CALM -> "Calm"
    DiaryEntryEntity.MOOD_TIRED -> "Tired"
    DiaryEntryEntity.MOOD_STRESSED -> "Stressed"
    else -> mood
}

private fun moodEmoji(mood: String): String = when (mood.uppercase()) {
    DiaryEntryEntity.MOOD_GREAT -> "😄"
    DiaryEntryEntity.MOOD_GOOD -> "🙂"
    DiaryEntryEntity.MOOD_CALM -> "😌"
    DiaryEntryEntity.MOOD_TIRED -> "😴"
    DiaryEntryEntity.MOOD_STRESSED -> "😣"
    else -> "📝"
}

private fun moodSealColor(mood: String, isDark: Boolean): Color = when (mood.uppercase()) {
    DiaryEntryEntity.MOOD_GREAT -> if (isDark) Color(0xFF4A3D22) else Color(0xFFF5E6C4)
    DiaryEntryEntity.MOOD_GOOD -> if (isDark) Color(0xFF2C3E2E) else Color(0xFFDDEBD8)
    DiaryEntryEntity.MOOD_CALM -> if (isDark) Color(0xFF2A3642) else Color(0xFFDCE7EE)
    DiaryEntryEntity.MOOD_TIRED -> if (isDark) Color(0xFF3A2F3D) else Color(0xFFE7DFEB)
    DiaryEntryEntity.MOOD_STRESSED -> if (isDark) Color(0xFF4A2B26) else Color(0xFFF3DDD6)
    else -> if (isDark) Color(0xFF3B2B1F) else Color(0xFFF2E5D2)
}

/**
 * Strictly device-only Personal Diary screen with its own warm paper & espresso journal theme.
 * Entries and photos NEVER leave this device. Protected by optional salted SHA-256 PIN
 * and/or Android system screen lock (biometric / pattern / PIN).
 */
@Composable
fun DiaryScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val appPalette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val bottomNavPadding = LocalBottomNavPadding.current

    var selectedTheme by remember { mutableStateOf(DiaryPaperTheme.fromKey(DiaryLockManager.getDiaryTheme(context))) }
    val journal = remember(selectedTheme, appPalette.isDark) {
        diaryJournalPalette(selectedTheme, appPalette.isDark)
    }

    val entries by viewModel.allDiaryEntries.collectAsStateWithLifecycle()

    var pinEnabled by remember { mutableStateOf(DiaryLockManager.isPinEnabled(context)) }
    var deviceLockEnabled by remember { mutableStateOf(DiaryLockManager.isDeviceLockEnabled(context)) }
    var isUnlocked by remember { mutableStateOf(!DiaryLockManager.isAnyLockEnabled(context)) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var showThemeDialog by remember { mutableStateOf(false) }
    var showLockDialog by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<DiaryEntryEntity?>(null) }
    var entryPendingDelete by remember { mutableStateOf<DiaryEntryEntity?>(null) }

    val deviceUnlockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isUnlocked = true
            pinError = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(journal.pageTop, journal.pageBottom)))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 18.dp)
        ) {
            // Custom Serif Journal Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = journal.sheetBg,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, journal.sheetBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.navigateTo(AppScreen.DASHBOARD) },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("button_back_home")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.back,
                            tint = journal.inkPrimary
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.diaryTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif),
                        fontWeight = FontWeight.Bold,
                        color = journal.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.diarySubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = journal.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = journal.sealBg,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, journal.sheetBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = { showThemeDialog = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("diary_theme_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Diary paper theme",
                            tint = journal.sealTint
                        )
                    }
                }

                Surface(
                    color = journal.sealBg,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, journal.sheetBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = { showLockDialog = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("diary_lock_settings_button")
                    ) {
                        Icon(
                            imageVector = if (pinEnabled || deviceLockEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = strings.diaryLockSettings,
                            tint = journal.sealTint
                        )
                    }
                }
            }

            // Quiet journal privacy seal + subtle horizontal ink rule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = journal.sealBg,
                    border = BorderStroke(1.dp, journal.sheetBorder),
                    shape = RoundedCornerShape(AppRadii.full)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = journal.sealTint,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = strings.diaryDeviceOnlyBadge,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = journal.sealTint
                        )
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = journal.ruleLine,
                    thickness = 1.dp
                )
                if (isUnlocked && entries.isNotEmpty()) {
                    Text(
                        text = "${entries.size}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic
                        ),
                        color = journal.inkMuted
                    )
                }
            }

            if (!isUnlocked) {
                // Cozy leather-and-paper Lock Gate
                Surface(
                    color = journal.sheetBg,
                    border = BorderStroke(1.dp, journal.sheetBorder),
                    shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 22.dp, bottomEnd = 22.dp),
                    shadowElevation = if (journal.isDark) 0.dp else 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                drawRect(
                                    color = journal.spineAccent,
                                    size = Size(6.dp.toPx(), size.height)
                                )
                            }
                            .padding(start = 30.dp, end = 24.dp, top = 24.dp, bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(journal.sealBg)
                                    .border(1.dp, journal.sheetBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = journal.spineAccent,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = strings.diaryUnlockTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif),
                                fontWeight = FontWeight.Bold,
                                color = journal.inkPrimary
                            )
                            Text(
                                text = strings.diaryUnlockBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = journal.inkSecondary
                            )
                            if (pinEnabled) {
                                OutlinedTextField(
                                    value = pinInput,
                                    onValueChange = {
                                        pinInput = it.filter(Char::isDigit).take(6)
                                        pinError = null
                                    },
                                    label = { Text(strings.diaryEnterPinHint, color = journal.inkMuted) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = journal.inkPrimary,
                                        unfocusedTextColor = journal.inkPrimary,
                                        focusedBorderColor = journal.accent,
                                        unfocusedBorderColor = journal.sheetBorder,
                                        cursorColor = journal.accent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("diary_unlock_pin_input")
                                )
                                if (pinError != null) {
                                    Text(pinError.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        if (DiaryLockManager.verifyPin(context, pinInput)) {
                                            isUnlocked = true
                                            pinInput = ""
                                            pinError = null
                                        } else {
                                            pinError = strings.diaryPinWrong
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = journal.accent,
                                        contentColor = journal.onAccent
                                    ),
                                    shape = RoundedCornerShape(AppRadii.md),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("diary_unlock_pin_button")
                                ) {
                                    Text(strings.diaryUnlockButton, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (deviceLockEnabled) {
                                OutlinedButton(
                                    onClick = {
                                        val intent = DiaryLockManager.createDeviceUnlockIntent(
                                            context,
                                            strings.diaryTitle,
                                            strings.diaryUnlockBody
                                        )
                                        if (intent != null) {
                                            runCatching { deviceUnlockLauncher.launch(intent) }
                                        }
                                    },
                                    border = BorderStroke(1.dp, journal.sheetBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = journal.inkPrimary),
                                    shape = RoundedCornerShape(AppRadii.md),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("diary_unlock_device_button")
                                ) {
                                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.diaryUseDeviceLockButton)
                                }
                            }
                        }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 112.dp + bottomNavPadding)
                ) {
                    if (entries.isEmpty()) {
                        item {
                            Surface(
                                color = journal.sheetBg,
                                border = BorderStroke(1.dp, journal.sheetBorder),
                                shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 22.dp, bottomEnd = 22.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .drawBehind {
                                            drawRect(
                                                color = journal.spineAccent.copy(alpha = 0.7f),
                                                size = Size(5.dp.toPx(), size.height)
                                            )
                                        }
                                        .padding(start = 31.dp, end = 26.dp, top = 26.dp, bottom = 26.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoStories,
                                        contentDescription = null,
                                        tint = journal.spineAccent,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = strings.diaryEmptyTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                                        fontWeight = FontWeight.Bold,
                                        color = journal.inkPrimary
                                    )
                                    Text(
                                        text = strings.diaryEmptyBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = journal.inkSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(entries, key = { it.id }) { entry ->
                            DiaryEntryCard(
                                entry = entry,
                                journal = journal,
                                onClick = {
                                    editingEntry = entry
                                    showEditor = true
                                },
                                onDelete = { entryPendingDelete = entry }
                            )
                        }
                    }
                }
            }
        }

        if (isUnlocked) {
            ExtendedFloatingActionButton(
                onClick = {
                    editingEntry = null
                    showEditor = true
                },
                icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                text = {
                    Text(
                        text = strings.diaryNewEntry,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                containerColor = journal.accent,
                contentColor = journal.onAccent,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 16.dp + bottomNavPadding)
                    .testTag("diary_add_fab")
            )
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = journal.sheetBg,
            title = {
                Text(
                    text = "Journal Paper Theme",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = journal.inkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiaryPaperTheme.entries.forEach { preset ->
                        val isSelected = selectedTheme == preset
                        val swatch = if (appPalette.isDark) preset.darkSwatch else preset.lightSwatch
                        Surface(
                            onClick = {
                                selectedTheme = preset
                                DiaryLockManager.setDiaryTheme(context, preset.key)
                                showThemeDialog = false
                            },
                            color = if (isSelected) journal.chipSelectedBg else journal.pageTop,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) swatch else journal.sheetBorder
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("diary_theme_${preset.key.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(1.dp, journal.sheetBorder, CircleShape)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.label,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = journal.inkPrimary
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        fontSize = 11.sp,
                                        color = journal.inkSecondary
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = swatch,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text(strings.close, color = journal.accent)
                }
            }
        )
    }

    if (showLockDialog) {
        DiaryLockSettingsDialog(
            journal = journal,
            pinEnabled = pinEnabled,
            deviceLockEnabled = deviceLockEnabled,
            onChanged = { newPin, newDev ->
                pinEnabled = newPin
                deviceLockEnabled = newDev
            },
            onDismiss = { showLockDialog = false }
        )
    }

    if (showEditor && isUnlocked) {
        DiaryEditorDialog(
            journal = journal,
            initial = editingEntry,
            onSave = { saved ->
                viewModel.saveDiaryEntry(saved)
                showEditor = false
                editingEntry = null
            },
            onDismiss = {
                showEditor = false
                editingEntry = null
            }
        )
    }

    val toDelete = entryPendingDelete
    if (toDelete != null) {
        ConfirmDeleteDialog(
            title = strings.diaryDeleteTitle,
            body = strings.diaryDeleteBody,
            containerColor = journal.sheetBg,
            titleColor = journal.inkPrimary,
            bodyColor = journal.inkSecondary,
            fontFamily = FontFamily.Serif,
            confirmTestTag = "diary_delete_confirm_button",
            onConfirm = {
                viewModel.deleteDiaryEntry(toDelete)
                entryPendingDelete = null
            },
            onDismiss = { entryPendingDelete = null }
        )
    }
}

@Composable
private fun DiaryEntryCard(
    entry: DiaryEntryEntity,
    journal: DiaryJournalPalette,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    var thumb by remember(entry.photoPath) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(entry.photoPath) {
        if (entry.photoPath.isNotBlank()) {
            thumb = withContext(Dispatchers.IO) {
                ReminderMediaManager.loadAlarmPhotoBitmap(entry.photoPath, maxDimension = 480)
            }
        }
    }

    val sheetShape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)
    Surface(
        onClick = onClick,
        color = journal.sheetBg,
        border = BorderStroke(1.dp, journal.sheetBorder),
        shape = sheetShape,
        shadowElevation = if (journal.isDark) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diary_entry_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = journal.spineAccent.copy(alpha = 0.85f),
                        size = Size(5.dp.toPx(), size.height)
                    )
                }
                .padding(start = 19.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
                // Date stamp & mood seal row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.dateKey,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic
                        ),
                        color = journal.inkMuted
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = moodSealColor(entry.moodTag, journal.isDark),
                        shape = RoundedCornerShape(AppRadii.full),
                        border = BorderStroke(1.dp, journal.sheetBorder)
                    ) {
                        Text(
                            text = "${moodEmoji(entry.moodTag)} ${moodLabel(entry.moodTag)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = journal.inkPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = strings.delete,
                            tint = journal.inkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Serif entry title
                if (entry.title.isNotBlank()) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                        fontWeight = FontWeight.Bold,
                        color = journal.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }

                HorizontalDivider(
                    color = journal.ruleLine,
                    thickness = 1.dp,
                    modifier = Modifier.padding(end = 6.dp)
                )

                // Body text with relaxed journal line spacing
                if (entry.body.isNotBlank()) {
                    Text(
                        text = entry.body,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Serif,
                            lineHeight = 22.sp
                        ),
                        color = journal.inkSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }

                // Polaroid-style photo attachment frame
                val bmp = thumb
                if (bmp != null && !bmp.isRecycled) {
                    Surface(
                        color = journal.polaroidBg,
                        border = BorderStroke(1.dp, journal.sheetBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 6.dp, top = 2.dp)
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Diary photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(6.dp)
                                .height(148.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                    }
                }
        }
    }
}

@Composable
private fun DiaryEditorDialog(
    journal: DiaryJournalPalette,
    initial: DiaryEntryEntity?,
    onSave: (DiaryEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var body by remember(initial?.id) { mutableStateOf(initial?.body.orEmpty()) }
    var mood by remember(initial?.id) { mutableStateOf(initial?.moodTag ?: DiaryEntryEntity.MOOD_CALM) }
    var photoPath by remember(initial?.id) { mutableStateOf(initial?.photoPath.orEmpty()) }
    var confirmRemovePhoto by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = DiaryLockManager.saveDiaryPhotoFromUri(context, uri)
                if (saved != null) photoPath = saved
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = journal.sheetBg,
            border = BorderStroke(1.dp, journal.sheetBorder),
            shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 24.dp, bottomEnd = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(
                            color = journal.spineAccent,
                            size = Size(6.dp.toPx(), size.height)
                        )
                    }
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 18.dp, top = 18.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (initial == null) strings.diaryNewEntry else strings.diaryEditEntry,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                            fontWeight = FontWeight.Bold,
                            color = journal.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = journal.inkSecondary)
                        }
                    }
                    Text(
                        strings.diaryMoodLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = journal.inkSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DiaryEntryEntity.ALL_MOODS) { m ->
                            FilterChip(
                                selected = mood == m,
                                onClick = { mood = m },
                                label = { Text("${moodEmoji(m)} ${moodLabel(m)}", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = journal.chipSelectedBg,
                                    selectedLabelColor = journal.inkPrimary
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(strings.diaryTitleHint, color = journal.inkMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = journal.inkPrimary,
                            unfocusedTextColor = journal.inkPrimary,
                            focusedBorderColor = journal.accent,
                            unfocusedBorderColor = journal.sheetBorder,
                            cursorColor = journal.accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diary_editor_title_input")
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(strings.diaryBodyHint, color = journal.inkMuted) },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Serif,
                            lineHeight = 22.sp
                        ),
                        minLines = 5,
                        maxLines = 12,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = journal.inkPrimary,
                            unfocusedTextColor = journal.inkPrimary,
                            focusedBorderColor = journal.accent,
                            unfocusedBorderColor = journal.sheetBorder,
                            cursorColor = journal.accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diary_editor_body_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            border = BorderStroke(1.dp, journal.sheetBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = journal.inkPrimary),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.diaryAddPhoto)
                        }
                        if (photoPath.isNotBlank()) {
                            TextButton(
                                onClick = { confirmRemovePhoto = true },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(strings.diaryRemovePhoto, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.cancel, color = journal.inkSecondary)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            enabled = body.isNotBlank() || title.isNotBlank() || photoPath.isNotBlank(),
                            onClick = {
                                val base = initial ?: DiaryEntryEntity(dateKey = HabitStatsHelper.todayDateKey())
                                onSave(
                                    base.copy(
                                        title = title.trim(),
                                        body = body.trim(),
                                        moodTag = mood,
                                        photoPath = photoPath,
                                        updatedAtMillis = System.currentTimeMillis()
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = journal.accent,
                                contentColor = journal.onAccent
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("diary_editor_save_button")
                        ) {
                            Text(strings.save)
                        }
                    }
            }
        }
    }

    if (confirmRemovePhoto) {
        ConfirmDeleteDialog(
            title = strings.photoRemoveConfirmTitle,
            body = strings.photoRemoveConfirmBody,
            confirmLabel = strings.diaryRemovePhoto,
            containerColor = journal.sheetBg,
            titleColor = journal.inkPrimary,
            bodyColor = journal.inkSecondary,
            fontFamily = FontFamily.Serif,
            onConfirm = {
                // Only clear the draft path here; Repository.saveDiaryEntry cleans up the old owned file on save
                // so tapping Cancel never destroys the existing photo.
                photoPath = ""
                confirmRemovePhoto = false
            },
            onDismiss = { confirmRemovePhoto = false }
        )
    }
}

@Composable
private fun DiaryLockSettingsDialog(
    journal: DiaryJournalPalette,
    pinEnabled: Boolean,
    deviceLockEnabled: Boolean,
    onChanged: (Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val deviceLockAvailable = remember { DiaryLockManager.isDeviceLockAvailable(context) }
    var newPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var confirmRemovePin by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = journal.sheetBg,
        title = {
            Text(
                strings.diaryLockSettings,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                color = journal.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = it.filter(Char::isDigit).take(6)
                        errorMsg = null
                    },
                    label = { Text(strings.diaryEnterPinHint, color = journal.inkMuted) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = journal.inkPrimary,
                        unfocusedTextColor = journal.inkPrimary,
                        focusedBorderColor = journal.accent,
                        unfocusedBorderColor = journal.sheetBorder,
                        cursorColor = journal.accent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("diary_set_pin_input")
                )
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (DiaryLockManager.setPin(context, newPin)) {
                                newPin = ""
                                onChanged(true, deviceLockEnabled)
                            } else {
                                errorMsg = strings.diaryPinInvalid
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = journal.accent,
                            contentColor = journal.onAccent
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(strings.diarySetPin)
                    }
                    if (pinEnabled) {
                        OutlinedButton(
                            onClick = { confirmRemovePin = true },
                            border = BorderStroke(1.dp, journal.sheetBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = journal.inkPrimary),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.diaryRemovePin)
                        }
                    }
                }
                HorizontalDivider(color = journal.ruleLine)
                if (deviceLockAvailable) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            strings.diaryUseDeviceLock,
                            fontSize = 13.sp,
                            color = journal.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = deviceLockEnabled,
                            onCheckedChange = { enabled ->
                                DiaryLockManager.setDeviceLockEnabled(context, enabled)
                                onChanged(pinEnabled, enabled)
                            }
                        )
                    }
                } else {
                    Text(strings.diaryNoDeviceLockNote, fontSize = 12.sp, color = journal.inkSecondary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close, color = journal.accent)
            }
        }
    )

    if (confirmRemovePin) {
        ConfirmDeleteDialog(
            title = strings.pinRemoveConfirmTitle,
            body = strings.pinRemoveConfirmBody,
            confirmLabel = strings.diaryRemovePin,
            containerColor = journal.sheetBg,
            titleColor = journal.inkPrimary,
            bodyColor = journal.inkSecondary,
            fontFamily = FontFamily.Serif,
            onConfirm = {
                DiaryLockManager.clearPin(context)
                onChanged(false, deviceLockEnabled)
                confirmRemovePin = false
            },
            onDismiss = { confirmRemovePin = false }
        )
    }
}
