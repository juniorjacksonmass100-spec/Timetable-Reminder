package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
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
import androidx.compose.foundation.clickable
import com.example.data.model.DiaryEntryEntity
import com.example.data.model.StudyNoteEntity
import com.example.domain.HabitStatsHelper
import com.example.domain.MarkdownLiteHelper
import com.example.i18n.LocalAppStrings
import com.example.media.LocalAttachmentRef
import com.example.media.LocalMediaStore
import com.example.media.ReminderMediaManager
import com.example.security.DiaryLockManager
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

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

internal fun moodEmoji(mood: String): String = when (mood.uppercase()) {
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
    val allNotes by viewModel.allStudyNotes.collectAsStateWithLifecycle()

    var pinEnabled by remember { mutableStateOf(DiaryLockManager.isPinEnabled(context)) }
    var deviceLockEnabled by remember { mutableStateOf(DiaryLockManager.isDeviceLockEnabled(context)) }
    var isUnlocked by remember { mutableStateOf(!DiaryLockManager.isAnyLockEnabled(context)) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var showThemeDialog by remember { mutableStateOf(false) }
    var showLockDialog by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<DiaryEntryEntity?>(null) }
    var newEntryDateKey by remember { mutableStateOf<String?>(null) }
    var entryPendingDelete by remember { mutableStateOf<DiaryEntryEntity?>(null) }

    var showCalendarView by remember { mutableStateOf(false) }
    var showInsights by remember { mutableStateOf(false) }
    var selectedDateFilter by remember { mutableStateOf<String?>(null) }
    var activeFilter by remember { mutableStateOf("ALL") } // ALL, FAV, PRIVATE, or mood code
    var isViewingFolderContent by remember { mutableStateOf(false) }
    val revealedPrivateIds = remember { mutableStateListOf<String>() }
    val todayKey = remember { HabitStatsHelper.todayDateKey() }

    val diaryBackHaptics = com.example.ui.theme.rememberAppHaptics()
    BackHandler(enabled = isUnlocked && isViewingFolderContent) {
        diaryBackHaptics.back()
        isViewingFolderContent = false
        showCalendarView = false
        selectedDateFilter = null
        activeFilter = "ALL"
    }

    val filteredEntries = remember(entries, activeFilter, selectedDateFilter) {
        entries.filter { e ->
            val dateOk = selectedDateFilter == null || e.dateKey == selectedDateFilter
            val filterOk = when (activeFilter) {
                "ALL" -> true
                "FAV" -> e.isFavorite
                "PRIVATE" -> e.isPrivate
                else -> e.moodTag == activeFilter
            }
            dateOk && filterOk
        }
    }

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
                        onClick = {
                            if (isUnlocked && isViewingFolderContent) {
                                isViewingFolderContent = false
                                showCalendarView = false
                                selectedDateFilter = null
                                activeFilter = "ALL"
                            } else {
                                viewModel.navigateTo(AppScreen.DASHBOARD)
                            }
                        },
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
                    shadowElevation = if (!journal.isDark && journal.sheetBg.alpha >= 0.99f) 2.dp else 0.dp,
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
                                        val res = DiaryLockManager.verifyPinDetailed(context, pinInput)
                                        if (res.success) {
                                            isUnlocked = true
                                            pinInput = ""
                                            pinError = null
                                        } else if (res.isLockedOut) {
                                            pinError = "Too many wrong PIN attempts. Wait ${res.lockoutSecondsRemaining}s before retrying."
                                        } else {
                                            pinError = "${strings.diaryPinWrong} (${res.remainingAttemptsBeforeLockout} left)"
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
                                        val activity = context as? FragmentActivity
                                        if (activity != null) {
                                            DiaryLockManager.authenticateWithBiometric(
                                                activity = activity,
                                                title = strings.diaryTitle,
                                                subtitle = strings.diaryUnlockBody,
                                                onSuccess = {
                                                    isUnlocked = true
                                                    pinError = null
                                                },
                                                onFallbackToKeyguardOrError = {
                                                    val fallback = DiaryLockManager.createDeviceUnlockIntent(
                                                        context,
                                                        strings.diaryTitle,
                                                        strings.diaryUnlockBody
                                                    )
                                                    if (fallback != null) {
                                                        runCatching { deviceUnlockLauncher.launch(fallback) }
                                                    }
                                                }
                                            )
                                        } else {
                                            val intent = DiaryLockManager.createDeviceUnlockIntent(
                                                context,
                                                strings.diaryTitle,
                                                strings.diaryUnlockBody
                                            )
                                            if (intent != null) {
                                                runCatching { deviceUnlockLauncher.launch(intent) }
                                            }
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
            } else if (!isViewingFolderContent) {
                val favCount = remember(entries) { entries.count { it.isFavorite } }
                val privateCount = remember(entries) { entries.count { it.isPrivate } }
                val moodCounts = remember(entries) {
                    entries.groupingBy { it.moodTag }.eachCount()
                }
                val diaryFolderBorder = if (journal.isDark) BorderStroke(0.5.dp, journal.sheetBorder.copy(alpha = 0.65f)) else null

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 112.dp + bottomNavPadding)
                ) {
                    item(key = "diary_collections_group") {
                        Text(
                            text = if (strings.languageCode == "sw") "Mikusanyiko" else "Collections",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = journal.inkMuted,
                            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
                        )
                        Surface(
                            color = journal.sheetBg,
                            shape = RoundedCornerShape(AppRadii.lg),
                            border = diaryFolderBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                DiaryFolderRow(
                                    icon = Icons.Rounded.AutoStories,
                                    title = if (strings.languageCode == "sw") "Kurasa Zote" else "All Entries",
                                    count = entries.size,
                                    journal = journal,
                                    testTag = "diary_folder_all",
                                    onClick = {
                                        activeFilter = "ALL"
                                        showCalendarView = false
                                        selectedDateFilter = null
                                        isViewingFolderContent = true
                                    }
                                )
                                HorizontalDivider(color = journal.ruleLine, modifier = Modifier.padding(start = 58.dp))
                                DiaryFolderRow(
                                    icon = Icons.Rounded.Star,
                                    title = if (strings.languageCode == "sw") "Pendwa" else "Favourites",
                                    count = favCount,
                                    journal = journal,
                                    testTag = "diary_folder_fav",
                                    onClick = {
                                        activeFilter = "FAV"
                                        showCalendarView = false
                                        selectedDateFilter = null
                                        isViewingFolderContent = true
                                    }
                                )
                                HorizontalDivider(color = journal.ruleLine, modifier = Modifier.padding(start = 58.dp))
                                DiaryFolderRow(
                                    icon = Icons.Rounded.VisibilityOff,
                                    title = if (strings.languageCode == "sw") "Binafsi" else "Private",
                                    count = privateCount,
                                    journal = journal,
                                    testTag = "diary_folder_private",
                                    onClick = {
                                        activeFilter = "PRIVATE"
                                        showCalendarView = false
                                        selectedDateFilter = null
                                        isViewingFolderContent = true
                                    }
                                )
                                HorizontalDivider(color = journal.ruleLine, modifier = Modifier.padding(start = 58.dp))
                                DiaryFolderRow(
                                    icon = Icons.Rounded.CalendarMonth,
                                    title = if (strings.languageCode == "sw") "Kalenda" else "Calendar",
                                    count = entries.map { it.dateKey }.distinct().size,
                                    journal = journal,
                                    testTag = "diary_folder_calendar",
                                    onClick = {
                                        activeFilter = "ALL"
                                        showCalendarView = true
                                        isViewingFolderContent = true
                                    }
                                )
                            }
                        }
                    }

                    item(key = "diary_moods_group") {
                        Text(
                            text = if (strings.languageCode == "sw") "Kwa Hisia" else "By Mood",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = journal.inkMuted,
                            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
                        )
                        Surface(
                            color = journal.sheetBg,
                            shape = RoundedCornerShape(AppRadii.lg),
                            border = diaryFolderBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                DiaryEntryEntity.ALL_MOODS.forEachIndexed { idx, mood ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                activeFilter = mood
                                                showCalendarView = false
                                                selectedDateFilter = null
                                                isViewingFolderContent = true
                                            }
                                            .padding(horizontal = 16.dp, vertical = 13.dp)
                                            .testTag("diary_folder_mood_${mood.lowercase()}")
                                    ) {
                                        Text(moodEmoji(mood), fontSize = 18.sp)
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Text(
                                            text = moodLabel(mood),
                                            fontWeight = FontWeight.SemiBold,
                                            color = journal.inkPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${moodCounts[mood] ?: 0}",
                                            color = journal.inkMuted,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = journal.inkMuted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    if (idx < DiaryEntryEntity.ALL_MOODS.lastIndex) {
                                        HorizontalDivider(
                                            color = journal.ruleLine,
                                            modifier = Modifier.padding(start = 48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (entries.size > 1) {
                        item(key = "diary_root_on_this_day") {
                            DiaryOnThisDayCard(
                                entries = entries,
                                todayKey = todayKey,
                                sheetBg = journal.sheetBg,
                                borderColor = journal.sheetBorder,
                                inkPrimary = journal.inkPrimary,
                                inkSecondary = journal.inkSecondary,
                                accentColor = journal.accent,
                                onOpenEntry = { mem ->
                                    editingEntry = mem
                                    newEntryDateKey = null
                                    showEditor = true
                                }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 112.dp + bottomNavPadding)
                ) {
                    // View & Filter Controls (Timeline / Calendar / Insights / Favourites / Private / Mood)
                    item(key = "diary_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = !showCalendarView,
                                        onClick = { showCalendarView = false },
                                        leadingIcon = { Icon(Icons.Rounded.ViewAgenda, null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Timeline", fontSize = 11.sp) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = showCalendarView,
                                        onClick = { showCalendarView = true },
                                        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Calendar", fontSize = 11.sp) },
                                        modifier = Modifier.testTag("diary_calendar_toggle")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = showInsights,
                                        onClick = { showInsights = !showInsights },
                                        leadingIcon = { Icon(Icons.Rounded.Insights, null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Insights", fontSize = 11.sp) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = activeFilter == "FAV",
                                        onClick = { activeFilter = if (activeFilter == "FAV") "ALL" else "FAV" },
                                        leadingIcon = { Icon(Icons.Rounded.Star, null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Favourites", fontSize = 11.sp) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = activeFilter == "PRIVATE",
                                        onClick = { activeFilter = if (activeFilter == "PRIVATE") "ALL" else "PRIVATE" },
                                        leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Private", fontSize = 11.sp) }
                                    )
                                }
                                items(DiaryEntryEntity.ALL_MOODS) { mood ->
                                    FilterChip(
                                        selected = activeFilter == mood,
                                        onClick = { activeFilter = if (activeFilter == mood) "ALL" else mood },
                                        label = { Text("${moodEmoji(mood)} ${moodLabel(mood)}", fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }

                    if (showCalendarView) {
                        item(key = "diary_calendar") {
                            DiaryMonthCalendarCard(
                                entries = entries,
                                selectedDateKey = selectedDateFilter,
                                sheetBg = journal.sheetBg,
                                borderColor = journal.sheetBorder,
                                inkPrimary = journal.inkPrimary,
                                inkMuted = journal.inkMuted,
                                accentColor = journal.accent,
                                onSelectDate = { selectedDateFilter = it },
                                onCreateForDate = { key ->
                                    editingEntry = null
                                    newEntryDateKey = key
                                    showEditor = true
                                }
                            )
                        }
                    }

                    if (showInsights && entries.isNotEmpty()) {
                        item(key = "diary_insights") {
                            DiaryMoodStatsCard(
                                entries = entries,
                                sheetBg = journal.sheetBg,
                                borderColor = journal.sheetBorder,
                                inkPrimary = journal.inkPrimary,
                                inkSecondary = journal.inkSecondary,
                                accentColor = journal.accent
                            )
                        }
                    }

                    if (entries.size > 1 && selectedDateFilter == null && activeFilter == "ALL") {
                        item(key = "diary_on_this_day") {
                            DiaryOnThisDayCard(
                                entries = entries,
                                todayKey = todayKey,
                                sheetBg = journal.sheetBg,
                                borderColor = journal.sheetBorder,
                                inkPrimary = journal.inkPrimary,
                                inkSecondary = journal.inkSecondary,
                                accentColor = journal.accent,
                                onOpenEntry = { mem ->
                                    editingEntry = mem
                                    newEntryDateKey = null
                                    showEditor = true
                                }
                            )
                        }
                    }

                    if (filteredEntries.isEmpty()) {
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
                                        text = if (entries.isEmpty()) strings.diaryEmptyTitle else "No matching entries",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                                        fontWeight = FontWeight.Bold,
                                        color = journal.inkPrimary
                                    )
                                    Text(
                                        text = if (entries.isEmpty()) strings.diaryEmptyBody else "Clear your date or mood filter to see all journal pages.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = journal.inkSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredEntries, key = { it.id }) { entry ->
                            val isRevealed = !entry.isPrivate || revealedPrivateIds.contains(entry.id)
                            DiaryEntryCard(
                                entry = entry,
                                journal = journal,
                                isRevealed = isRevealed,
                                onToggleReveal = {
                                    if (revealedPrivateIds.contains(entry.id)) revealedPrivateIds.remove(entry.id)
                                    else revealedPrivateIds.add(entry.id)
                                },
                                onToggleFavorite = {
                                    viewModel.saveDiaryEntry(entry.copy(isFavorite = !entry.isFavorite))
                                },
                                onClick = {
                                    editingEntry = entry
                                    newEntryDateKey = null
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
            initialDateKey = newEntryDateKey ?: todayKey,
            availableNotes = allNotes,
            onAutoSaveDraft = { draft ->
                viewModel.saveDiaryEntry(draft)
            },
            onSave = { saved ->
                viewModel.saveDiaryEntry(saved)
                showEditor = false
                editingEntry = null
                newEntryDateKey = null
            },
            onDismiss = {
                showEditor = false
                editingEntry = null
                newEntryDateKey = null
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
    isRevealed: Boolean,
    onToggleReveal: () -> Unit,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val photoPaths = remember(entry.photoPathsJson, entry.photoPath) {
        LocalMediaStore.decodeStringList(entry.photoPathsJson, entry.photoPath)
    }
    val attachments = remember(entry.attachmentPathsJson) {
        LocalMediaStore.decodeAttachments(entry.attachmentPathsJson)
    }
    val linkedNoteCount = remember(entry.linkedNoteIdsCsv) {
        MarkdownLiteHelper.parseCsv(entry.linkedNoteIdsCsv).size
    }
    val firstPhoto = photoPaths.firstOrNull().orEmpty()
    var thumb by remember(firstPhoto) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(firstPhoto) {
        if (firstPhoto.isNotBlank()) {
            thumb = withContext(Dispatchers.IO) {
                ReminderMediaManager.loadAlarmPhotoBitmap(firstPhoto, maxDimension = 480)
            }
        } else {
            thumb = null
        }
    }

    val sheetShape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)
    Surface(
        onClick = onClick,
        color = journal.sheetBg,
        border = BorderStroke(1.dp, journal.sheetBorder),
        shape = sheetShape,
        shadowElevation = if (!journal.isDark && journal.sheetBg.alpha >= 0.99f) 1.5.dp else 0.dp,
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
                .padding(start = 19.dp, end = 6.dp, top = 10.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                if (entry.isPrivate) {
                    IconButton(onClick = onToggleReveal) {
                        Icon(
                            imageVector = if (isRevealed) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = if (isRevealed) "Hide private entry" else "Reveal private entry",
                            tint = journal.accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (entry.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (entry.isFavorite) "Remove favourite" else "Mark favourite",
                        tint = if (entry.isFavorite) Color(0xFFD99526) else journal.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = strings.delete,
                        tint = journal.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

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

            if (!isRevealed) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = journal.inkMuted, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Private entry hidden. Tap eye icon to preview.",
                        fontSize = 12.sp,
                        fontStyle = FontStyle.Italic,
                        color = journal.inkMuted
                    )
                }
            } else {
                if (entry.body.isNotBlank()) {
                    Text(
                        text = remember(entry.body, journal.accent, journal.inkMuted) {
                            MarkdownLiteHelper.toAnnotatedString(entry.body, journal.accent, journal.inkMuted)
                        },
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

                val bmp = thumb
                if (bmp != null && !bmp.isRecycled) {
                    Box(modifier = Modifier.fillMaxWidth().padding(end = 6.dp, top = 2.dp)) {
                        Surface(
                            color = journal.polaroidBg,
                            border = BorderStroke(1.dp, journal.sheetBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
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
                        if (photoPaths.size > 1) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                            ) {
                                Text(
                                    text = "+${photoPaths.size - 1} more",
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (attachments.isNotEmpty() || linkedNoteCount > 0) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    if (attachments.isNotEmpty()) {
                        Text(
                            text = "📎 ${attachments.size} file${if (attachments.size == 1) "" else "s"}",
                            fontSize = 11.sp,
                            color = journal.inkMuted
                        )
                    }
                    if (linkedNoteCount > 0) {
                        Text(
                            text = "🔗 $linkedNoteCount note${if (linkedNoteCount == 1) "" else "s"}",
                            fontSize = 11.sp,
                            color = journal.accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryEditorDialog(
    journal: DiaryJournalPalette,
    initial: DiaryEntryEntity?,
    initialDateKey: String,
    availableNotes: List<StudyNoteEntity>,
    onAutoSaveDraft: (DiaryEntryEntity) -> Unit,
    onSave: (DiaryEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val draftId = remember(initial?.id) { initial?.id ?: UUID.randomUUID().toString() }
    val draftDateKey = remember(initial?.id, initialDateKey) { initial?.dateKey ?: initialDateKey }

    var title by remember(draftId) { mutableStateOf(initial?.title.orEmpty()) }
    var bodyValue by remember(draftId) {
        val text = initial?.body.orEmpty()
        mutableStateOf(
            androidx.compose.ui.text.input.TextFieldValue(
                text = text,
                selection = androidx.compose.ui.text.TextRange(text.length)
            )
        )
    }
    val body = bodyValue.text
    var mood by remember(draftId) { mutableStateOf(initial?.moodTag ?: DiaryEntryEntity.MOOD_CALM) }
    var templateType by remember(draftId) { mutableStateOf(initial?.templateType ?: DiaryEntryEntity.TEMPLATE_FREE) }
    var isFavorite by remember(draftId) { mutableStateOf(initial?.isFavorite ?: false) }
    var isPrivate by remember(draftId) { mutableStateOf(initial?.isPrivate ?: false) }
    var photoPaths by remember(draftId) {
        mutableStateOf(
            LocalMediaStore.decodeStringList(
                initial?.photoPathsJson.orEmpty(),
                initial?.photoPath.orEmpty()
            )
        )
    }
    var attachments by remember(draftId) {
        mutableStateOf(LocalMediaStore.decodeAttachments(initial?.attachmentPathsJson.orEmpty()))
    }
    var linkedNoteIds by remember(draftId) {
        mutableStateOf(MarkdownLiteHelper.parseCsv(initial?.linkedNoteIdsCsv.orEmpty()))
    }

    var isSavingPhoto by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<String?>(null) }
    var photoPendingRemove by remember { mutableStateOf<String?>(null) }
    var autoSavedHint by remember { mutableStateOf(false) }
    var showNoteLinkPicker by remember { mutableStateOf(false) }

    val wordCount = remember(body) { MarkdownLiteHelper.countWords(body) }

    fun buildCurrentEntity(): DiaryEntryEntity = DiaryEntryEntity(
        id = draftId,
        dateKey = draftDateKey,
        title = title.trim(),
        body = body.trim(),
        moodTag = mood,
        photoPath = photoPaths.firstOrNull().orEmpty(),
        photoPathsJson = LocalMediaStore.encodeStringList(photoPaths),
        attachmentPathsJson = LocalMediaStore.encodeAttachments(attachments),
        isFavorite = isFavorite,
        isPrivate = isPrivate,
        templateType = templateType,
        linkedNoteIdsCsv = MarkdownLiteHelper.encodeCsv(linkedNoteIds),
        createdAtMillis = initial?.createdAtMillis ?: System.currentTimeMillis(),
        updatedAtMillis = System.currentTimeMillis()
    )

    // Debounced auto-save draft (strictly device-local Room)
    LaunchedEffect(title, body, mood, photoPaths, attachments, isFavorite, isPrivate, linkedNoteIds) {
        if (title.isBlank() && body.isBlank() && photoPaths.isEmpty() && attachments.isEmpty()) return@LaunchedEffect
        delay(1200L)
        onAutoSaveDraft(buildCurrentEntity())
        autoSavedHint = true
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isSavingPhoto = true
                mediaError = null
                val res = DiaryLockManager.saveDiaryPhotoResult(context, uri)
                if (res.success && res.path.isNotBlank()) {
                    photoPaths = (photoPaths + res.path).distinct()
                } else {
                    mediaError = res.errorMessage.ifBlank { "Could not add photo. Please try another image." }
                }
                isSavingPhoto = false
            }
        }
    }

    val attachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isSavingPhoto = true
                mediaError = null
                val res = LocalMediaStore.saveLocalAttachmentFromUri(
                    context = context,
                    uri = uri,
                    subdirName = LocalMediaStore.DIR_DIARY_ATTACHMENTS,
                    encryptAtRest = true
                )
                if (res.success && res.path.isNotBlank()) {
                    attachments = (attachments + LocalAttachmentRef(res.path, res.displayName, res.mimeType))
                        .distinctBy { it.path }
                } else {
                    mediaError = res.errorMessage.ifBlank { "Could not attach file." }
                }
                isSavingPhoto = false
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
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 640.dp)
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
                    .padding(start = 22.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (initial == null) strings.diaryNewEntry else strings.diaryEditEntry,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                            fontWeight = FontWeight.Bold,
                            color = journal.inkPrimary
                        )
                        Text(
                            text = buildString {
                                append(draftDateKey)
                                append(" • $wordCount words")
                                if (autoSavedHint) append(" • Draft saved")
                            },
                            fontSize = 11.sp,
                            color = journal.inkMuted
                        )
                    }
                    IconButton(onClick = { isFavorite = !isFavorite }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Favourite entry",
                            tint = if (isFavorite) Color(0xFFD99526) else journal.inkSecondary
                        )
                    }
                    IconButton(onClick = { isPrivate = !isPrivate }) {
                        Icon(
                            imageVector = if (isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Private entry toggle",
                            tint = if (isPrivate) journal.accent else journal.inkSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = journal.inkSecondary)
                    }
                }

                // Daily reflection templates
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(DiaryEntryEntity.ALL_TEMPLATES) { tpl ->
                        FilterChip(
                            selected = templateType == tpl,
                            onClick = {
                                templateType = tpl
                                val scaffold = DiaryTemplateHelper.scaffoldBody(tpl)
                                if (scaffold.isNotBlank() && body.isBlank()) {
                                    bodyValue = androidx.compose.ui.text.input.TextFieldValue(
                                        text = scaffold,
                                        selection = androidx.compose.ui.text.TextRange(scaffold.length)
                                    )
                                }
                            },
                            label = { Text(DiaryTemplateHelper.label(tpl), fontSize = 11.sp) }
                        )
                    }
                }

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

                val liveTransform = remember(journal.accent, journal.inkMuted) {
                    MarkdownLiteHelper.liveVisualTransformation(
                        accentColor = journal.accent,
                        mutedColor = journal.inkMuted
                    )
                }

                MarkdownToolbarRow(
                    tint = journal.accent,
                    borderColor = journal.sheetBorder,
                    chipBg = journal.pageTop,
                    onInsertSnippet = { snippet ->
                        bodyValue = when (snippet) {
                            "**bold**" -> MarkdownLiteHelper.applyInlineFormat(bodyValue, "**", "bold")
                            "*italic*" -> MarkdownLiteHelper.applyInlineFormat(bodyValue, "*", "italic")
                            "__underline__" -> MarkdownLiteHelper.applyInlineFormat(bodyValue, "__", "underline")
                            "`code`" -> MarkdownLiteHelper.applyInlineFormat(bodyValue, "`", "code")
                            "# Heading" -> MarkdownLiteHelper.applyLinePrefix(bodyValue, "# ")
                            "- Item" -> MarkdownLiteHelper.applyLinePrefix(bodyValue, "- ")
                            "> Quote" -> MarkdownLiteHelper.applyLinePrefix(bodyValue, "> ")
                            else -> {
                                val next = MarkdownLiteHelper.appendSnippet(bodyValue.text, snippet)
                                androidx.compose.ui.text.input.TextFieldValue(
                                    text = next,
                                    selection = androidx.compose.ui.text.TextRange(next.length)
                                )
                            }
                        }
                    }
                )

                OutlinedTextField(
                    value = bodyValue,
                    onValueChange = { bodyValue = it },
                    label = { Text(strings.diaryBodyHint, color = journal.inkMuted) },
                    visualTransformation = liveTransform,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Serif,
                        lineHeight = 22.sp
                    ),
                    minLines = 5,
                    maxLines = 14,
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

                if (isSavingPhoto) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = journal.accent)
                        Text("Saving locally...", fontSize = 12.sp, color = journal.inkSecondary)
                    }
                }

                if (mediaError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(AppRadii.xs),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = mediaError.orEmpty(),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                LocalPhotoThumbnailStrip(
                    paths = photoPaths,
                    borderColor = journal.sheetBorder,
                    onRemove = { path -> photoPendingRemove = path }
                )

                LocalAttachmentsRow(
                    attachments = attachments,
                    containerColor = journal.pageTop,
                    borderColor = journal.sheetBorder,
                    textColor = journal.inkPrimary,
                    accentColor = journal.accent,
                    onRemove = { ref -> attachments = attachments.filterNot { it.path == ref.path } }
                )

                // Linked study notes chips
                if (linkedNoteIds.isNotEmpty()) {
                    val linkedMap = remember(availableNotes) { availableNotes.associateBy { it.id } }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(linkedNoteIds) { id ->
                            val label = linkedMap[id]?.title?.ifBlank { "Untitled Note" } ?: "Linked Note"
                            InputChip(
                                selected = true,
                                onClick = { linkedNoteIds = linkedNoteIds - id },
                                label = { Text("🔗 $label", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                trailingIcon = { Icon(Icons.Rounded.Close, null, modifier = Modifier.size(14.dp)) }
                            )
                        }
                    }
                }

                // Media & Link buttons (strictly NO voice notes!)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !isSavingPhoto,
                            border = BorderStroke(1.dp, journal.sheetBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = journal.inkPrimary),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("diary_add_photo_button")
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.diaryAddPhoto, fontSize = 12.sp)
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { attachmentPicker.launch(arrayOf("*/*")) },
                            enabled = !isSavingPhoto,
                            border = BorderStroke(1.dp, journal.sheetBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = journal.inkPrimary),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("diary_add_attachment_button")
                        ) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Attach", fontSize = 12.sp)
                        }
                    }
                    if (availableNotes.isNotEmpty()) {
                        item {
                            OutlinedButton(
                                onClick = { showNoteLinkPicker = true },
                                border = BorderStroke(1.dp, journal.sheetBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = journal.inkPrimary),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Link Note", fontSize = 12.sp)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(strings.cancel, color = journal.inkSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !isSavingPhoto && (body.isNotBlank() || title.isNotBlank() || photoPaths.isNotEmpty() || attachments.isNotEmpty()),
                        onClick = { onSave(buildCurrentEntity()) },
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

    val removePath = photoPendingRemove
    if (removePath != null) {
        ConfirmDeleteDialog(
            title = strings.photoRemoveConfirmTitle,
            body = strings.photoRemoveConfirmBody,
            confirmLabel = strings.diaryRemovePhoto,
            containerColor = journal.sheetBg,
            titleColor = journal.inkPrimary,
            bodyColor = journal.inkSecondary,
            fontFamily = FontFamily.Serif,
            onConfirm = {
                photoPaths = photoPaths.filterNot { it == removePath }
                photoPendingRemove = null
            },
            onDismiss = { photoPendingRemove = null }
        )
    }

    if (showNoteLinkPicker) {
        AlertDialog(
            onDismissRequest = { showNoteLinkPicker = false },
            containerColor = journal.sheetBg,
            title = { Text("Link Related Notes", fontFamily = FontFamily.Serif, color = journal.inkPrimary) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableNotes.forEach { n ->
                        val checked = linkedNoteIds.contains(n.id)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    linkedNoteIds = if (checked) linkedNoteIds - n.id else linkedNoteIds + n.id
                                }
                                .padding(vertical = 6.dp)
                        ) {
                            Checkbox(checked = checked, onCheckedChange = {
                                linkedNoteIds = if (it) linkedNoteIds + n.id else linkedNoteIds - n.id
                            })
                            Text(
                                text = n.title.ifBlank { n.body.take(36) }.ifBlank { "Untitled Note" },
                                fontSize = 13.sp,
                                color = journal.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNoteLinkPicker = false }) { Text("Done", color = journal.accent) }
            }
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

@Composable
private fun DiaryFolderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    count: Int,
    journal: DiaryJournalPalette,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .testTag(testTag)
    ) {
        Surface(
            color = journal.sealBg,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = journal.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            color = journal.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$count",
            color = journal.inkMuted,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(end = 4.dp)
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = journal.inkMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

