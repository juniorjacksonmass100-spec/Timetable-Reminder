package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import android.view.WindowManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.BuildConfig
import com.example.cloud.CloudActiveUserRow
import com.example.cloud.CloudAuthResult
import com.example.cloud.CloudLibrarySubmissionRow
import com.example.cloud.CloudPhoneReviewUser
import com.example.cloud.CloudSyncClient
import com.example.cloud.CloudTimetableRow
import com.example.cloud.LibrarySubmissionsCloudSync
import com.example.cloud.ReviewOutreachHelper
import com.example.data.AppReleaseNote
import com.example.data.CatalogTimetableEntry
import com.example.data.model.ProgramEntity
import androidx.compose.foundation.BorderStroke
import com.example.ui.MainViewModel
import com.example.ui.components.CascadingProgramSelector
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ProgramSelection
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import com.example.security.DiaryLockManager
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AdminTab(val label: String) {
    USERS("Users"),
    RESETS("Resets"),
    REVIEWS("Reviews"),
    BULK_EDIT("Bulk"),
    SESSIONS("Sessions"),
    CATALOG("Catalog"),
    NEWS("News"),
    LIBRARY("Library"),
    SUBMISSIONS("Review"),
    FEEDBACK("Inbox")
}

@Composable
fun AdminPortalDialog(
    viewModel: MainViewModel,
    openResetsInitially: Boolean = false,
    openSubmissionsInitially: Boolean = false,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val profile by viewModel.userProfile.collectAsState()
    val programs by viewModel.allPrograms.collectAsState()
    val scope = rememberCoroutineScope()

    var isVerifyingSession by remember { mutableStateOf(false) }
    var adminToken by remember(profile.accessToken, profile.role) {
        mutableStateOf(
            if (profile.isLoggedIn && profile.role.equals("admin", ignoreCase = true)) {
                profile.accessToken
            } else {
                ""
            }
        )
    }
    var adminEmail by remember { mutableStateOf(profile.email) }
    var adminPassword by remember { mutableStateOf("") }

    var activeTab by remember(openResetsInitially, openSubmissionsInitially) {
        mutableStateOf(
            when {
                openSubmissionsInitially -> AdminTab.SUBMISSIONS
                openResetsInitially -> AdminTab.RESETS
                else -> AdminTab.USERS
            }
        )
    }
    val adminUsersRefreshTick by viewModel.adminUsersRefreshTick.collectAsState()
    var activeUsers by remember { mutableStateOf<List<CloudActiveUserRow>>(emptyList()) }
    var isLoadingUsers by remember { mutableStateOf(false) }
    var deletingUserId by remember { mutableStateOf<String?>(null) }
    var usersLoadError by remember { mutableStateOf<String?>(null) }
    var isBiometricUnlocked by remember { mutableStateOf(false) }
    var biometricPromptError by remember { mutableStateOf<String?>(null) }
    var biometricAttemptCount by remember { mutableIntStateOf(0) }
    val requiresBiometricGate = adminToken.isNotBlank() && !isBiometricUnlocked
    var pendingResetCount by remember { mutableIntStateOf(0) }
    var pendingSubmissionCount by remember { mutableIntStateOf(0) }

    val currentReviewMonthKey = remember { ReviewOutreachHelper.currentEastAfricaMonthKey() }
    var phoneReviewQueue by remember { mutableStateOf<List<CloudPhoneReviewUser>>(emptyList()) }
    var isLoadingReviewQueue by remember { mutableStateOf(false) }
    var reviewQueueError by remember { mutableStateOf<String?>(null) }

    var selection by remember {
        mutableStateOf(
            ProgramSelection(
                university = "IFM",
                campus = "Main Campus",
                course = "BEF",
                yearLevel = 2,
                stream = "BEF 2A",
                groupName = "ALL"
            )
        )
    }
    val selectedStream = selection.stream
    var selectedGroup by remember { mutableStateOf("ALL") }
    var cloudRows by remember { mutableStateOf<List<CloudTimetableRow>>(emptyList()) }
    var rowToEdit by remember { mutableStateOf<CloudTimetableRow?>(null) }
    var rowPendingDelete by remember { mutableStateOf<CloudTimetableRow?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    LaunchedEffect(adminToken.isNotBlank(), biometricAttemptCount) {
        if (adminToken.isNotBlank() && !isBiometricUnlocked) {
            val activity = context as? FragmentActivity
            if (activity != null && DiaryLockManager.isDeviceLockAvailable(context)) {
                biometricPromptError = null
                DiaryLockManager.authenticateWithBiometric(
                    activity = activity,
                    title = "Unlock Admin Console",
                    subtitle = "Confirm your fingerprint or device PIN to continue",
                    onSuccess = {
                        isBiometricUnlocked = true
                        biometricPromptError = null
                    },
                    onFallbackToKeyguardOrError = { err ->
                        biometricPromptError = err.ifBlank { "Authentication required to open Admin Console." }
                    }
                )
            } else {
                // Device has no screen lock / biometric — require explicit password sign-in instead of auto-opening.
                adminToken = ""
                statusMessage = "Set up a device screen lock or sign in with your Admin password."
            }
        }
    }

    // Add / edit programme fields
    var showAddProgramForm by remember { mutableStateOf(false) }
    var progUni by remember { mutableStateOf("DIT") }
    var progCampus by remember { mutableStateOf("Main Campus") }
    var progCourse by remember { mutableStateOf("CE") }
    var progCourseName by remember { mutableStateOf("Civil Engineering") }
    var progYear by remember { mutableIntStateOf(2) }
    var progStream by remember { mutableStateOf("CE 2A") }
    var progLabel by remember { mutableStateOf("Stream A (BENG25CE-1)") }
    var progGroupsCsv by remember { mutableStateOf("ALL") }

    // Add session fields (supports Mon-Sun 1..7)
    var showAddRowForm by remember { mutableStateOf(false) }
    var newDay by remember { mutableIntStateOf(1) }
    var newStart by remember { mutableStateOf("14:00") }
    var newEnd by remember { mutableStateOf("16:00") }
    var newType by remember { mutableStateOf("Lecture") }
    var newCode by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newRoom by remember { mutableStateOf("TBA") }
    var newLecturer by remember { mutableStateOf("TBA") }

    // Version bump & app release control
    var updateSummary by remember { mutableStateOf("Updated modules, lecture rooms & venues") }
    var latestAppVersionText by remember { mutableStateOf(BuildConfig.VERSION_CODE.toString()) }
    var latestAppVersionNameText by remember { mutableStateOf(BuildConfig.VERSION_NAME) }
    var releaseTitleText by remember { mutableStateOf("Timetable Reminder Maintenance & Catalog Release") }
    var updateUrlText by remember { mutableStateOf("") }

    fun loadStreamRows() {
        if (adminToken.isBlank()) return
        scope.launch {
            isBusy = true
            CloudSyncClient.adminFetchStreamRowsResult(selectedStream, adminToken)
                .onSuccess { cloudRows = it }
                .onFailure { err ->
                    statusMessage = err.message ?: "Failed to load sessions for $selectedStream."
                }
            isBusy = false
        }
    }

    fun loadActiveUsers() {
        if (adminToken.isBlank()) return
        scope.launch {
            isLoadingUsers = true
            usersLoadError = null
            CloudSyncClient.adminFetchActiveUsers(adminToken)
                .onSuccess { activeUsers = it }
                .onFailure { usersLoadError = it.message ?: "Failed to load active users." }
            isLoadingUsers = false
        }
    }

    fun loadPhoneReviewQueue() {
        if (adminToken.isBlank()) return
        scope.launch {
            isLoadingReviewQueue = true
            reviewQueueError = null
            CloudSyncClient.adminFetchPhoneReviewQueue(adminToken, currentReviewMonthKey)
                .onSuccess { phoneReviewQueue = it }
                .onFailure { reviewQueueError = it.message ?: "Failed to load phone review queue." }
            isLoadingReviewQueue = false
        }
    }

    LaunchedEffect(adminToken, isBiometricUnlocked) {
        if (adminToken.isNotBlank() && isBiometricUnlocked) {
            isVerifyingSession = true
            val stillAdmin = CloudSyncClient.verifyAdminSession(adminToken)
            isVerifyingSession = false
            if (!stillAdmin) {
                adminToken = ""
                statusMessage = "Admin session expired or lacks server privileges. Sign in again."
            }
        }
    }

    LaunchedEffect(adminToken, selectedStream, isBiometricUnlocked) {
        if (adminToken.isNotBlank() && isBiometricUnlocked) {
            loadStreamRows()
        }
    }

    LaunchedEffect(adminToken, adminUsersRefreshTick, isBiometricUnlocked) {
        if (adminToken.isNotBlank() && isBiometricUnlocked) {
            loadActiveUsers()
            loadPhoneReviewQueue()
            CloudSyncClient.adminFetchPasswordResetRequests(adminToken)
                .onSuccess { rows -> pendingResetCount = rows.count { it.status == "PENDING" } }
            LibrarySubmissionsCloudSync.adminFetchSubmissions(adminToken)
                .onSuccess { rows ->
                    pendingSubmissionCount = rows.count { it.status == CloudLibrarySubmissionRow.STATUS_PENDING }
                }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogView = LocalView.current
        DisposableEffect(dialogView) {
            val window = (dialogView.parent as? DialogWindowProvider)?.window
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            onDispose {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            border = BorderStroke(1.dp, palette.cardStrokeBrush),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 720.dp)
                .fillMaxHeight(0.90f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Admin Timetable Console",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (adminToken.isNotBlank()) {
                                "${activeUsers.size} active students • Live cloud sync"
                            } else {
                                "Edit modules, rooms & news — syncs live to online & offline devices"
                            },
                            fontSize = 11.sp,
                            color = palette.textSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = palette.textPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (statusMessage != null) {
                    Surface(
                        color = palette.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Text(
                            text = statusMessage!!,
                            fontSize = 12.sp,
                            color = palette.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (adminToken.isBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Sign in with your Admin account",
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            OutlinedTextField(
                                value = adminEmail,
                                onValueChange = { adminEmail = it },
                                label = { Text("Admin Email or Phone") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = adminPassword,
                                onValueChange = { adminPassword = it },
                                label = { Text("Password") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        isBusy = true
                                        when (val res = CloudSyncClient.signIn(adminEmail, adminPassword)) {
                                            is CloudAuthResult.Success -> {
                                                if (res.profile.role == "admin") {
                                                    adminToken = res.profile.accessToken
                                                    isBiometricUnlocked = true
                                                    statusMessage = "Authenticated as Administrator."
                                                } else {
                                                    statusMessage = "Signed in, but this account does not have role='admin' in profiles."
                                                }
                                            }
                                            is CloudAuthResult.Error -> statusMessage = res.message
                                            is CloudAuthResult.EmailConfirmationRequired -> statusMessage = res.message
                                        }
                                        isBusy = false
                                    }
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isBusy) "Verifying..." else "Sign In as Admin", color = palette.onPrimary)
                            }
                        }
                    }
                } else if (requiresBiometricGate) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = "Unlock Admin Console",
                                tint = palette.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "Admin Console Locked",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = palette.textPrimary
                            )
                            Text(
                                text = biometricPromptError ?: "Verify your fingerprint or device PIN every time you open the Admin Console.",
                                fontSize = 12.sp,
                                color = palette.textSecondary
                            )
                            Button(
                                onClick = { biometricAttemptCount++ },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_biometric_unlock_button")
                            ) {
                                Text("Unlock with Fingerprint or PIN", color = palette.onPrimary)
                            }
                            TextButton(
                                onClick = { adminToken = "" },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Sign in with password instead", color = palette.textSecondary)
                            }
                        }
                    }
                } else {
                    val pendingReviewCount = remember(phoneReviewQueue) {
                        phoneReviewQueue.count { !it.optedOut && !it.isContactedThisMonth }
                    }
                    // Clean Scrollable Tab Bar
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(AdminTab.entries, key = { it.name }) { tab ->
                            val selected = activeTab == tab
                            val labelText = when (tab) {
                                AdminTab.USERS -> if (activeUsers.isNotEmpty()) "${tab.label} (${activeUsers.size})" else tab.label
                                AdminTab.RESETS -> if (pendingResetCount > 0) "${tab.label} ($pendingResetCount)" else tab.label
                                AdminTab.REVIEWS -> if (pendingReviewCount > 0) "${tab.label} ($pendingReviewCount)" else tab.label
                                AdminTab.SUBMISSIONS -> if (pendingSubmissionCount > 0) "${tab.label} ($pendingSubmissionCount)" else tab.label
                                else -> tab.label
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { activeTab = tab },
                                label = {
                                    Text(
                                        text = labelText,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primary,
                                    selectedLabelColor = palette.onPrimary
                                )
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (activeTab) {
                            AdminTab.USERS -> {
                                AdminUsersTab(
                                    users = activeUsers,
                                    isLoading = isLoadingUsers,
                                    loadError = usersLoadError,
                                    onRefresh = { loadActiveUsers() },
                                    isDeletingUserId = deletingUserId,
                                    onDeleteUser = { target ->
                                        scope.launch {
                                            deletingUserId = target.id
                                            CloudSyncClient.adminDeleteUser(target.id, adminToken)
                                                .onSuccess {
                                                    activeUsers = activeUsers.filterNot { it.id == target.id }
                                                    statusMessage = "Deleted ${target.fullName}."
                                                }
                                                .onFailure { err ->
                                                    statusMessage = err.message ?: "Failed to delete ${target.fullName}."
                                                }
                                            deletingUserId = null
                                        }
                                    }
                                )
                            }

                            AdminTab.RESETS -> {
                                AdminResetsTab(
                                    adminToken = adminToken,
                                    onPendingCountChanged = { pendingResetCount = it },
                                    onStatusMessage = { statusMessage = it }
                                )
                            }

                            AdminTab.REVIEWS -> {
                                AdminReviewsTab(
                                    queueUsers = phoneReviewQueue,
                                    isLoading = isLoadingReviewQueue,
                                    loadError = reviewQueueError,
                                    adminToken = adminToken,
                                    currentMonthKey = currentReviewMonthKey,
                                    onRefresh = { loadPhoneReviewQueue() },
                                    onStatusMessage = { statusMessage = it }
                                )
                            }

                            AdminTab.BULK_EDIT -> {
                                AdminBulkEditTab(
                                    programs = programs,
                                    adminToken = adminToken,
                                    isBusy = isBusy,
                                    onBusyChange = { isBusy = it },
                                    onStatusMessage = { statusMessage = it },
                                    onSyncTriggered = {
                                        viewModel.checkForUpdates(manual = false)
                                        loadStreamRows()
                                    }
                                )
                            }

                            AdminTab.SESSIONS -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 16.dp)
                                ) {
                                    item {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Select Programme & Group",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = palette.textPrimary
                                                )
                                                CascadingProgramSelector(
                                                    programs = programs,
                                                    selection = selection,
                                                    onSelectionChange = { next ->
                                                        val streamChanged = next.stream != selection.stream
                                                        selection = next
                                                        val validGroups = listOf("ALL") + (programs.find { it.stream == next.stream }?.availableGroups().orEmpty())
                                                        selectedGroup = when {
                                                            next.groupName == "ALL" -> "ALL"
                                                            streamChanged && selectedGroup !in validGroups -> "ALL"
                                                            next.groupName in validGroups -> next.groupName
                                                            else -> "ALL"
                                                        }
                                                    }
                                                )
                                                val filterGroups = (listOf("ALL") + (programs.find { it.stream == selectedStream }?.availableGroups().orEmpty()))
                                                    .distinct()
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    filterGroups.forEach { g ->
                                                        FilterChip(
                                                            selected = selectedGroup == g,
                                                            onClick = { selectedGroup = g },
                                                            label = { Text(g, fontSize = 11.sp) },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                        ) {
                                            Text(
                                                text = "Cloud Sessions ($selectedStream • $selectedGroup)",
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary
                                            )
                                            TextButton(onClick = { showAddRowForm = !showAddRowForm }) {
                                                Text(if (showAddRowForm) "Hide Form" else "+ Add Session", color = palette.primary)
                                            }
                                        }
                                    }

                                    if (showAddRowForm) {
                                        item {
                                            Card(
                                                colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedTextField(
                                                            value = newCode,
                                                            onValueChange = { newCode = it },
                                                            label = { Text("Code") },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        OutlinedTextField(
                                                            value = newName,
                                                            onValueChange = { newName = it },
                                                            label = { Text("Module Name") },
                                                            modifier = Modifier.weight(2f)
                                                        )
                                                    }
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedTextField(
                                                            value = newStart,
                                                            onValueChange = { newStart = it },
                                                            label = { Text("Start") },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        OutlinedTextField(
                                                            value = newEnd,
                                                            onValueChange = { newEnd = it },
                                                            label = { Text("End") },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        OutlinedTextField(
                                                            value = newRoom,
                                                            onValueChange = { newRoom = it },
                                                            label = { Text("Room/Venue") },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        items(listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")) { (d, lbl) ->
                                                            FilterChip(
                                                                selected = newDay == d,
                                                                onClick = { newDay = d },
                                                                label = { Text(lbl, fontSize = 11.sp) }
                                                            )
                                                        }
                                                    }
                                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        items(listOf("Lecture", "Tutorial", "Practical", "Workshop Practical")) { t ->
                                                            FilterChip(
                                                                selected = newType == t,
                                                                onClick = { newType = t },
                                                                label = { Text(t, fontSize = 11.sp) }
                                                            )
                                                        }
                                                    }
                                                    OutlinedTextField(
                                                        value = newLecturer,
                                                        onValueChange = { newLecturer = it },
                                                        label = { Text("Lecturer") },
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    Button(
                                                        onClick = {
                                                            scope.launch {
                                                                isBusy = true
                                                                val res = CloudSyncClient.adminInsertTimetableRow(
                                                                    accessToken = adminToken,
                                                                    entry = CatalogTimetableEntry(
                                                                        stream = selectedStream,
                                                                        groupName = selectedGroup,
                                                                        dayOfWeek = newDay,
                                                                        startTime = newStart.trim(),
                                                                        endTime = newEnd.trim(),
                                                                        type = newType,
                                                                        courseCode = newCode.trim().ifBlank { "MOD" },
                                                                        courseName = newName.trim(),
                                                                        room = newRoom.trim().ifBlank { "TBA" },
                                                                        lecturer = newLecturer.trim().ifBlank { "TBA" },
                                                                        colorHex = "#6C5CE7"
                                                                    )
                                                                )
                                                                if (res.isSuccess) {
                                                                    statusMessage = "Session added & live-synced for $selectedStream ($selectedGroup)."
                                                                    showAddRowForm = false
                                                                    loadStreamRows()
                                                                    viewModel.checkForUpdates(manual = false)
                                                                } else {
                                                                    statusMessage = res.exceptionOrNull()?.message
                                                                }
                                                                isBusy = false
                                                            }
                                                        },
                                                        enabled = !isBusy && newName.isNotBlank(),
                                                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text("Save Session & Sync Live", color = Color.White)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    val filtered = cloudRows.filter { it.groupName == selectedGroup }
                                    items(filtered, key = { it.id }) { row ->
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(12.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Day ${row.dayOfWeek} • ${row.startTime}-${row.endTime} • ${row.type}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = palette.primary
                                                    )
                                                    Text(
                                                        text = if (row.courseCode.isNotBlank()) "${row.courseName} (${row.courseCode})" else row.courseName,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = palette.textPrimary
                                                    )
                                                    Text(
                                                        text = "Venue: ${row.room} • ${row.lecturer}",
                                                        fontSize = 11.sp,
                                                        color = palette.textSecondary
                                                    )
                                                }
                                                IconButton(onClick = { rowToEdit = row }) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Session", tint = palette.primary)
                                                }
                                                IconButton(
                                                    onClick = { rowPendingDelete = row }
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete Session", tint = Color(0xFFD63031))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            AdminTab.CATALOG -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(bottom = 16.dp)
                                ) {
                                    item {
                                        val uniCount = remember(programs) { programs.map { it.university }.distinct().size }
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = palette.primaryContainer.copy(alpha = 0.7f)),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Text(
                                                    text = "Master Catalog Sync (${programs.size} Programmes • $uniCount Universities)",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = palette.onPrimaryContainer
                                                )
                                                Text(
                                                    text = "Publishes all bundled IFM, DIT & DMI timetables to the cloud without requiring an APK rebuild.",
                                                    fontSize = 11.sp,
                                                    color = palette.onPrimaryContainer.copy(alpha = 0.85f),
                                                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                                                )
                                                Button(
                                                    onClick = {
                                                        scope.launch {
                                                            isBusy = true
                                                            val result = CloudSyncClient.adminSeedAllCatalogStreams(context, adminToken)
                                                            result.onSuccess { count ->
                                                                statusMessage = "Published $count sessions across ${programs.size} programmes!"
                                                                viewModel.checkForUpdates(manual = false)
                                                                loadStreamRows()
                                                            }.onFailure { err ->
                                                                statusMessage = err.message ?: "Upload failed."
                                                            }
                                                            isBusy = false
                                                        }
                                                    },
                                                    enabled = !isBusy,
                                                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = if (isBusy) "Publishing..." else "Publish Full Catalog to Cloud",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "Add University / Campus / Course",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp,
                                                        color = palette.textPrimary
                                                    )
                                                    TextButton(onClick = { showAddProgramForm = !showAddProgramForm }) {
                                                        Text(
                                                            text = if (showAddProgramForm) "Hide" else "+ Add Programme",
                                                            color = palette.primary
                                                        )
                                                    }
                                                }
                                                if (showAddProgramForm) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedTextField(
                                                            value = progUni,
                                                            onValueChange = { progUni = it },
                                                            label = { Text("University") },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        OutlinedTextField(
                                                            value = progCampus,
                                                            onValueChange = { progCampus = it },
                                                            label = { Text("Campus") },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedTextField(
                                                            value = progCourse,
                                                            onValueChange = { progCourse = it },
                                                            label = { Text("Course Code") },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        OutlinedTextField(
                                                            value = progYear.toString(),
                                                            onValueChange = { progYear = it.toIntOrNull()?.coerceIn(1, 6) ?: 1 },
                                                            label = { Text("Year") },
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                            modifier = Modifier.weight(0.6f)
                                                        )
                                                    }
                                                    OutlinedTextField(
                                                        value = progCourseName,
                                                        onValueChange = { progCourseName = it },
                                                        label = { Text("Full Course Name") },
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedTextField(
                                                            value = progStream,
                                                            onValueChange = { progStream = it },
                                                            label = { Text("Stream ID") },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        OutlinedTextField(
                                                            value = progGroupsCsv,
                                                            onValueChange = { progGroupsCsv = it },
                                                            label = { Text("Groups CSV") },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    Button(
                                                        onClick = {
                                                            scope.launch {
                                                                isBusy = true
                                                                val res = CloudSyncClient.adminUpsertProgram(
                                                                    accessToken = adminToken,
                                                                    program = ProgramEntity(
                                                                        stream = progStream.trim(),
                                                                        university = progUni.trim(),
                                                                        campus = progCampus.trim(),
                                                                        course = progCourse.trim(),
                                                                        courseName = progCourseName.trim(),
                                                                        yearLevel = progYear,
                                                                        streamLabel = progLabel.trim().ifBlank { progStream.trim() },
                                                                        groupsCsv = progGroupsCsv.trim().ifBlank { "ALL" },
                                                                        isActive = true
                                                                    )
                                                                )
                                                                if (res.isSuccess) {
                                                                    statusMessage = "Saved ${progStream.trim()} to cloud catalog!"
                                                                    showAddProgramForm = false
                                                                    viewModel.checkForUpdates(manual = false)
                                                                } else {
                                                                    statusMessage = res.exceptionOrNull()?.message ?: "Failed to save programme."
                                                                }
                                                                isBusy = false
                                                            }
                                                        },
                                                        enabled = !isBusy && progStream.isNotBlank(),
                                                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text("Save Programme to Cloud", color = Color.White)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Push Schedule / App Update ($selectedStream)",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = palette.textPrimary
                                                )
                                                OutlinedTextField(
                                                    value = updateSummary,
                                                    onValueChange = { updateSummary = it },
                                                    label = { Text("Update Notification Message") },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedTextField(
                                                        value = latestAppVersionText,
                                                        onValueChange = { latestAppVersionText = it },
                                                        label = { Text("Latest APK Code") },
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    OutlinedTextField(
                                                        value = latestAppVersionNameText,
                                                        onValueChange = { latestAppVersionNameText = it },
                                                        label = { Text("Version Name") },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                OutlinedTextField(
                                                    value = releaseTitleText,
                                                    onValueChange = { releaseTitleText = it },
                                                    label = { Text("Release Title (for App Updates History)") },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                OutlinedTextField(
                                                    value = updateUrlText,
                                                    onValueChange = { updateUrlText = it },
                                                    label = { Text("APK / Download URL") },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Button(
                                                    onClick = {
                                                        scope.launch {
                                                            isBusy = true
                                                            val current = CloudSyncClient.fetchVersionInfo(selectedStream, adminToken)?.version ?: 0
                                                            val appVer = latestAppVersionText.toIntOrNull() ?: BuildConfig.VERSION_CODE
                                                            val res = CloudSyncClient.adminUpsertStreamVersion(
                                                                accessToken = adminToken,
                                                                stream = selectedStream,
                                                                newVersion = current + 1,
                                                                summary = updateSummary,
                                                                latestAppVersion = appVer,
                                                                updateUrl = updateUrlText.trim()
                                                            )
                                                            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
                                                            CloudSyncClient.adminUpsertAppRelease(
                                                                accessToken = adminToken,
                                                                release = AppReleaseNote(
                                                                    versionCode = appVer,
                                                                    versionName = latestAppVersionNameText.trim().ifBlank { "1.$appVer" },
                                                                    title = releaseTitleText.trim().ifBlank { "Update v${latestAppVersionNameText.trim()}" },
                                                                    changesSummary = updateSummary.trim(),
                                                                    releasedAt = dateStr,
                                                                    downloadUrl = updateUrlText.trim()
                                                                )
                                                            )
                                                            statusMessage = if (res.isSuccess) {
                                                                "Pushed v${current + 1} update to all $selectedStream devices!"
                                                            } else {
                                                                res.exceptionOrNull()?.message ?: "Failed to push update."
                                                            }
                                                            isBusy = false
                                                        }
                                                    },
                                                    enabled = !isBusy,
                                                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text("Bump $selectedStream Version & Sync All Apps", color = Color.White)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            AdminTab.NEWS -> {
                                AdminNewsTabContent(
                                    programs = programs,
                                    selectedStream = selectedStream,
                                    adminToken = adminToken,
                                    isBusy = isBusy,
                                    viewModel = viewModel,
                                    onBusyChange = { isBusy = it },
                                    onStatusMessage = { statusMessage = it }
                                )
                            }

                            AdminTab.LIBRARY -> {
                                AdminLibraryTab(
                                    adminToken = adminToken,
                                    programs = programs,
                                    onStatusMessage = { statusMessage = it }
                                )
                            }

                            AdminTab.SUBMISSIONS -> {
                                AdminSubmissionsTab(
                                    adminToken = adminToken,
                                    programs = programs,
                                    onPendingCountChanged = { pendingSubmissionCount = it },
                                    onStatusMessage = { statusMessage = it }
                                )
                            }

                            AdminTab.FEEDBACK -> {
                                AdminFeedbackTab(
                                    adminToken = adminToken,
                                    onStatusMessage = { statusMessage = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val editTarget = rowToEdit
    if (editTarget != null) {
        EditTimetableRowDialog(
            row = editTarget,
            isBusy = isBusy,
            onDismiss = { rowToEdit = null },
            onSave = { updatedEntry ->
                scope.launch {
                    isBusy = true
                    val res = CloudSyncClient.adminUpdateTimetableRow(
                        accessToken = adminToken,
                        rowId = editTarget.id,
                        entry = updatedEntry,
                        autoBumpVersion = true,
                        sessionDate = editTarget.sessionDate.ifBlank { null }
                    )
                    if (res.isSuccess) {
                        statusMessage = "Updated ${updatedEntry.courseName} (${updatedEntry.room}) & synced live!"
                        rowToEdit = null
                        loadStreamRows()
                        viewModel.checkForUpdates(manual = false)
                    } else {
                        statusMessage = res.exceptionOrNull()?.message ?: "Update failed."
                    }
                    isBusy = false
                }
            }
        )
    }

    val deleteTarget = rowPendingDelete
    if (deleteTarget != null) {
        ConfirmDeleteDialog(
            title = "Delete Timetable Session?",
            body = "Remove \"${deleteTarget.courseName}\" (${deleteTarget.stream}) from the published schedule?",
            confirmTestTag = "admin_session_delete_confirm_button",
            onConfirm = {
                rowPendingDelete = null
                scope.launch {
                    isBusy = true
                    val delRes = CloudSyncClient.adminDeleteTimetableRow(
                        accessToken = adminToken,
                        rowId = deleteTarget.id,
                        streamForVersionBump = deleteTarget.stream
                    )
                    if (delRes.isSuccess) {
                        statusMessage = "Deleted session & synced ${deleteTarget.stream}."
                        loadStreamRows()
                        viewModel.checkForUpdates(manual = false)
                    } else {
                        statusMessage = delRes.exceptionOrNull()?.message
                    }
                    isBusy = false
                }
            },
            onDismiss = { rowPendingDelete = null }
        )
    }
}
