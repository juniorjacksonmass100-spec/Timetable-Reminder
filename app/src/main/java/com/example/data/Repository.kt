package com.example.data

import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.cloud.CloudAuthResult
import com.example.cloud.CloudLibraryDocumentRow
import com.example.cloud.CloudSyncClient
import com.example.cloud.CloudVersionInfo
import com.example.cloud.GrowthCloudSync
import com.example.cloud.ProgressCloudSync
import com.example.cloud.WorkspaceCloudSync
import com.example.domain.AchievementEngine
import com.example.domain.AchievementOverview
import com.example.domain.HabitStatsHelper
import com.example.domain.SmartCompanionEngine
import com.example.media.LibraryPdfManager
import com.example.media.PdfImportResult
import com.example.security.DiaryLockManager
import com.example.security.EncryptedTokenStore
import com.example.data.dao.AppDao
import com.example.data.model.*
import com.example.i18n.LanguagePrefs
import com.example.i18n.stringsFor
import com.example.notification.AlarmScheduler
import com.example.notification.NotificationHelper
import com.example.notification.SmartDailyWorker
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

sealed class AuthActionResult {
    data object Success : AuthActionResult()
    data class InfoMessage(val message: String) : AuthActionResult()
    data class Error(val message: String) : AuthActionResult()
}

class Repository(private val dao: AppDao, private val context: Context) {

    companion object {
        private val officialSyncMutex = Mutex()
        private val officialTestsSyncMutex = Mutex()
        private const val PREFS_UPDATES = "studysync_updates_cache"
        private const val KEY_LAST_NOTIFIED_APP_VERSION = "last_notified_app_version"
        private const val NOTIFICATION_ID_LEGACY_TIMETABLE_UPDATE = 8801
        private const val NOTIFICATION_ID_APP_UPDATE = 8802

        /**
         * Pure helper deciding whether a stream must re-sync from cloud, including forcing a purge
         * whenever remote says suspended while stale official rows are still cached locally.
         */
        fun shouldForceResyncForVersion(
            lastSyncedVersion: Int,
            localSuspended: Boolean,
            localOfficialTestsEnabled: Boolean,
            localSuspensionMessage: String,
            remoteVersion: Int,
            remoteSuspended: Boolean,
            remoteOfficialTestsEnabled: Boolean,
            remoteSuspensionMessage: String,
            hasCachedOfficialRows: Boolean
        ): Boolean {
            return remoteVersion > lastSyncedVersion ||
                remoteSuspended != localSuspended ||
                remoteOfficialTestsEnabled != localOfficialTestsEnabled ||
                (remoteSuspended && hasCachedOfficialRows) ||
                (remoteSuspended && remoteSuspensionMessage.isNotBlank() && remoteSuspensionMessage != localSuspensionMessage)
        }
    }

    private suspend fun hydrateAndMigrateProfile(raw: UserProfile?): UserProfile? {
        if (raw == null) return null
        if (raw.accessToken.isNotBlank() || raw.refreshToken.isNotBlank()) {
            EncryptedTokenStore.saveTokens(context, raw.accessToken, raw.refreshToken)
            dao.saveUserProfile(raw.copy(accessToken = "", refreshToken = ""))
            return raw
        }
        if (!raw.isLoggedIn) return raw
        val access = EncryptedTokenStore.getAccessToken(context)
        val refresh = EncryptedTokenStore.getRefreshToken(context)
        return raw.copy(accessToken = access, refreshToken = refresh)
    }

    // --- Profile, Catalog & Announcements ---
    val userProfile: Flow<UserProfile?> = dao.getUserProfile().map { raw ->
        hydrateAndMigrateProfile(raw)
    }
    val allPrograms: Flow<List<ProgramEntity>> = dao.getAllActivePrograms()
    val allLectureCheckIns: Flow<List<LectureCheckInEntity>> = dao.getAllLectureCheckIns()
    val allRoutineLogs: Flow<List<RoutineLogEntity>> = dao.getAllRoutineLogs()
    val allFocusSessions: Flow<List<FocusSessionEntity>> = dao.getAllFocusSessions()
    val allLibraryDocuments: Flow<List<LibraryDocumentEntity>> = dao.getAllLibraryDocuments()
    val allStudyNotes: Flow<List<StudyNoteEntity>> = dao.getAllActiveStudyNotes()
    val allGoals: Flow<List<PersonalGoalEntity>> = dao.getAllActiveGoals()
    val allHabits: Flow<List<HabitItemEntity>> = dao.getAllActiveHabits()
    val allHabitLogs: Flow<List<HabitLogEntity>> = dao.getAllActiveHabitLogs()
    val allDiaryEntries: Flow<List<DiaryEntryEntity>> = dao.getAllDiaryEntries()
    val allAchievements: Flow<List<AchievementStateEntity>> = dao.getAllAchievements()
    val allXpEvents: Flow<List<XpEventEntity>> = dao.getAllXpEvents()
    val smartPreferences: Flow<SmartPreferenceEntity?> = dao.getSmartPreferences()
    val activeAnnouncements: Flow<List<AnnouncementEntity>> =
        dao.getActiveAnnouncements(System.currentTimeMillis())

    suspend fun getUserProfileSync(): UserProfile? =
        hydrateAndMigrateProfile(dao.getUserProfileSync())

    suspend fun saveUserProfile(profile: UserProfile) {
        LanguagePrefs.setLanguage(context, profile.language)
        if (!profile.isLoggedIn) {
            EncryptedTokenStore.clear(context)
        } else if (profile.accessToken.isNotBlank() || profile.refreshToken.isNotBlank()) {
            EncryptedTokenStore.saveTokens(context, profile.accessToken, profile.refreshToken)
        }
        dao.saveUserProfile(profile.copy(accessToken = "", refreshToken = ""))
    }

    suspend fun updateLanguage(languageCode: String) = withContext(Dispatchers.IO) {
        val normalized = if (languageCode == "sw") "sw" else "en"
        LanguagePrefs.setLanguage(context, normalized)
        val current = getUserProfileSync() ?: UserProfile()
        saveUserProfile(current.copy(language = normalized))
        AlarmScheduler.rescheduleAll(context)
    }

    suspend fun ensureAndRefreshProgramsCatalog() = withContext(Dispatchers.IO) {
        val localBundled = UniversityTimetablesCatalog.getPrograms(context)
        val currentDb = dao.getAllActiveProgramsSync()
        if (currentDb.size < localBundled.size || currentDb.any { it.stream.equals("CE 2", ignoreCase = true) }) {
            dao.replacePrograms(localBundled)
        }
        val token = getUserProfileSync()?.accessToken?.takeIf { it.isNotBlank() }
        val cloudPrograms = CloudSyncClient.fetchProgramsCatalog(token)
        if (!cloudPrograms.isNullOrEmpty()) {
            // Merge bundled multi-university catalog with active cloud rows so newly bundled
            // streams/universities remain selectable and retired legacy IDs (e.g. "CE 2") stay hidden.
            val activeCloudPrograms = cloudPrograms.filterNot { it.stream.equals("CE 2", ignoreCase = true) }
            val merged = (localBundled.associateBy { it.stream } + activeCloudPrograms.associateBy { it.stream })
                .values
                .toList()
            dao.replacePrograms(merged)
        }
    }

    suspend fun copyImageToAppStorage(uri: Uri, filename: String): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "user_images").apply { mkdirs() }
            val file = File(dir, filename)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output ->
                    input.copyTo(output)
                }
            }
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // --- Cloud Authentication & Automatic Timetable Assignment ---
    suspend fun signUpWithPhone(
        phoneNumber: String,
        password: String,
        fullName: String,
        termsAcceptedAtMillis: Long,
        university: String,
        campus: String,
        course: String,
        yearLevel: Int,
        stream: String,
        groupName: String
    ): AuthActionResult = withContext(Dispatchers.IO) {
        when (
            val res = CloudSyncClient.signUpWithPhone(
                phoneNumber = phoneNumber,
                password = password,
                fullName = fullName,
                termsAcceptedAtMillis = termsAcceptedAtMillis,
                university = university,
                campus = campus,
                course = course,
                yearLevel = yearLevel,
                stream = stream,
                groupName = groupName
            )
        ) {
            is CloudAuthResult.Success -> {
                val cloudProfile = res.profile
                val currentLocal = getUserProfileSync() ?: UserProfile()
                if (currentLocal.authUserId.isNotBlank() && currentLocal.authUserId != cloudProfile.userId) {
                    dao.clearSyncedRoutines()
                    dao.clearSyncedStudyNotes()
                    dao.clearSyncedGoals()
                    dao.clearSyncedHabits()
                    dao.clearSyncedHabitLogs()
                    dao.clearSyncedAchievements()
                    dao.clearSyncedXpEvents()
                }
                val sameUser = currentLocal.authUserId.isNotBlank() && currentLocal.authUserId == cloudProfile.userId
                val resolvedGraceEnds = PlanEntitlementHelper.resolveGraceEndsAtMillis(
                    cloudGraceEndsAtMillis = cloudProfile.graceEndsAtMillis,
                    createdAtMillis = com.example.cloud.ReviewOutreachHelper.parseIsoToEpochMillis(cloudProfile.createdAtIso),
                    existingLocalGraceEndsAtMillis = if (sameUser) currentLocal.graceEndsAtMillis else 0L
                )
                saveUserProfile(
                    currentLocal.copy(
                        name = cloudProfile.fullName,
                        email = cloudProfile.email,
                        phoneNumber = cloudProfile.phoneNumber,
                        termsAcceptedAtMillis = cloudProfile.termsAcceptedAtMillis,
                        university = cloudProfile.university,
                        campus = cloudProfile.campus,
                        course = cloudProfile.course,
                        yearLevel = cloudProfile.yearLevel,
                        stream = cloudProfile.stream,
                        groupName = cloudProfile.groupName,
                        authUserId = cloudProfile.userId,
                        accessToken = cloudProfile.accessToken,
                        refreshToken = cloudProfile.refreshToken,
                        role = cloudProfile.role,
                        isLoggedIn = true,
                        isOnboarded = true,
                        graceEndsAtMillis = resolvedGraceEnds,
                        planTier = cloudProfile.planTier.ifBlank { "GRACE" }
                    )
                )
                provisionTimetableForUser(
                    stream = cloudProfile.stream,
                    groupName = cloudProfile.groupName,
                    accessToken = cloudProfile.accessToken,
                    notifyOnUpdate = false
                )
                syncOfficialTestsForUser(
                    university = cloudProfile.university,
                    stream = cloudProfile.stream
                )
                syncAnnouncements()
                syncRoutines(tokenOverride = cloudProfile.accessToken)
                recordAndSyncDailyAppVisit()
                AuthActionResult.Success
            }
            is CloudAuthResult.EmailConfirmationRequired -> {
                AuthActionResult.InfoMessage(res.message)
            }
            is CloudAuthResult.Error -> {
                AuthActionResult.Error(res.message)
            }
        }
    }

    suspend fun signIn(identifier: String, password: String): AuthActionResult = withContext(Dispatchers.IO) {
        when (val res = CloudSyncClient.signIn(identifier, password)) {
            is CloudAuthResult.Success -> {
                val cloudProfile = res.profile
                val normalizedStream = UniversityTimetablesCatalog.normalizeLegacyStream(cloudProfile.stream)
                val normalizedGroup = UniversityTimetablesCatalog.normalizeLegacyGroup(normalizedStream, cloudProfile.groupName)
                val currentLocal = getUserProfileSync() ?: UserProfile()
                if (currentLocal.authUserId.isNotBlank() && currentLocal.authUserId != cloudProfile.userId) {
                    dao.clearSyncedRoutines()
                    dao.clearSyncedStudyNotes()
                    dao.clearSyncedGoals()
                    dao.clearSyncedHabits()
                    dao.clearSyncedHabitLogs()
                    dao.clearSyncedAchievements()
                    dao.clearSyncedXpEvents()
                }
                val sameUser = currentLocal.authUserId.isNotBlank() && currentLocal.authUserId == cloudProfile.userId
                val resolvedGraceEnds = PlanEntitlementHelper.resolveGraceEndsAtMillis(
                    cloudGraceEndsAtMillis = cloudProfile.graceEndsAtMillis,
                    createdAtMillis = com.example.cloud.ReviewOutreachHelper.parseIsoToEpochMillis(cloudProfile.createdAtIso),
                    existingLocalGraceEndsAtMillis = if (sameUser) currentLocal.graceEndsAtMillis else 0L
                )
                saveUserProfile(
                    currentLocal.copy(
                        name = cloudProfile.fullName,
                        email = cloudProfile.email.ifBlank { currentLocal.email.takeIf { it.isNotBlank() && currentLocal.authUserId == cloudProfile.userId }.orEmpty() },
                        phoneNumber = cloudProfile.phoneNumber.ifBlank { currentLocal.phoneNumber },
                        termsAcceptedAtMillis = maxOf(cloudProfile.termsAcceptedAtMillis, currentLocal.termsAcceptedAtMillis),
                        university = cloudProfile.university,
                        campus = cloudProfile.campus,
                        course = cloudProfile.course,
                        yearLevel = cloudProfile.yearLevel,
                        stream = normalizedStream,
                        groupName = normalizedGroup,
                        authUserId = cloudProfile.userId,
                        accessToken = cloudProfile.accessToken,
                        refreshToken = cloudProfile.refreshToken,
                        role = cloudProfile.role,
                        isLoggedIn = true,
                        isOnboarded = true,
                        graceEndsAtMillis = resolvedGraceEnds,
                        planTier = cloudProfile.planTier.ifBlank { "GRACE" }
                    )
                )
                ensureAndRefreshProgramsCatalog()
                provisionTimetableForUser(
                    stream = normalizedStream,
                    groupName = normalizedGroup,
                    accessToken = cloudProfile.accessToken,
                    notifyOnUpdate = false
                )
                syncOfficialTestsForUser(
                    university = cloudProfile.university,
                    stream = normalizedStream
                )
                cloudProfile.appStreak?.let { cloudStreak ->
                    AppStreakPrefs.mergeCloudState(
                        context = context,
                        userId = cloudProfile.userId,
                        cloudCurrentStreak = cloudStreak.currentStreak,
                        cloudBestStreak = cloudStreak.bestStreak,
                        cloudTotalVisitDays = cloudStreak.totalVisitDays,
                        cloudFreezeCount = cloudStreak.freezeCount,
                        cloudLastVisitDate = cloudStreak.lastVisitDate,
                        cloudVisitedDatesCsv = cloudStreak.visitedDatesCsv,
                        cloudFrozenDatesCsv = cloudStreak.frozenDatesCsv
                    )
                }
                syncAnnouncements()
                syncRoutines(tokenOverride = cloudProfile.accessToken)
                recordAndSyncDailyAppVisit()
                AuthActionResult.Success
            }
            is CloudAuthResult.EmailConfirmationRequired -> {
                AuthActionResult.InfoMessage(res.message)
            }
            is CloudAuthResult.Error -> {
                AuthActionResult.Error(res.message)
            }
        }
    }

    suspend fun switchProgramSelection(
        university: String,
        campus: String,
        course: String,
        yearLevel: Int,
        newStream: String,
        newGroup: String
    ): Boolean = withContext(Dispatchers.IO) {
        val current = getUserProfileSync() ?: return@withContext false
        if (current.accessToken.isNotBlank() && current.authUserId.isNotBlank()) {
            CloudSyncClient.upsertProfile(
                accessToken = current.accessToken,
                userId = current.authUserId,
                fullName = current.name,
                university = university,
                campus = campus,
                course = course,
                yearLevel = yearLevel,
                stream = newStream,
                groupName = newGroup
            )
        }
        saveUserProfile(
            current.copy(
                university = university,
                campus = campus,
                course = course,
                yearLevel = yearLevel,
                stream = newStream,
                groupName = newGroup,
                lastSyncedVersion = 0
            )
        )
        provisionTimetableForUser(
            stream = newStream,
            groupName = newGroup,
            accessToken = current.accessToken,
            notifyOnUpdate = false
        )
        syncOfficialTestsForUser(
            university = university,
            stream = newStream
        )
        syncAnnouncements()
        true
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        val current = getUserProfileSync() ?: UserProfile()
        if (current.accessToken.isNotBlank()) {
            CloudSyncClient.signOutRemote(current.accessToken)
        }
        EncryptedTokenStore.clear(context)
        saveUserProfile(
            current.copy(
                isLoggedIn = false,
                accessToken = "",
                refreshToken = ""
            )
        )
    }

    /**
     * Updates the signed-in user's password, refreshing the access token once if needed.
     */
    suspend fun changePassword(newPassword: String): Result<Unit> = withContext(Dispatchers.IO) {
        var current = getUserProfileSync() ?: return@withContext Result.failure(
            Exception("No active account found.")
        )
        var token = current.accessToken
        if (token.isBlank() && current.refreshToken.isNotBlank()) {
            val refreshed = CloudSyncClient.refreshSession(current.refreshToken)
            if (refreshed != null) {
                token = refreshed.first
                current = current.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                saveUserProfile(current)
            }
        }
        var res = CloudSyncClient.updateMyPassword(token, newPassword)
        if (res.isFailure && current.refreshToken.isNotBlank()) {
            val refreshed = CloudSyncClient.refreshSession(current.refreshToken)
            if (refreshed != null) {
                token = refreshed.first
                current = current.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                saveUserProfile(current)
                res = CloudSyncClient.updateMyPassword(token, newPassword)
            }
        }
        res
    }

    /**
     * Permanently deletes the signed-in student's cloud account (`delete_my_account` RPC)
     * and wipes all local scheduled alarms, notifications, files, preferences, and Room records.
     */
    suspend fun deleteAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        var current = getUserProfileSync() ?: return@withContext Result.failure(
            Exception("No active account found.")
        )
        var token = current.accessToken
        if (token.isBlank() && current.refreshToken.isNotBlank()) {
            val refreshed = CloudSyncClient.refreshSession(current.refreshToken)
            if (refreshed != null) {
                token = refreshed.first
                current = current.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                saveUserProfile(current)
            }
        }

        var cloudResult = CloudSyncClient.deleteMyAccount(token)
        if (cloudResult.isFailure && current.refreshToken.isNotBlank()) {
            val refreshed = CloudSyncClient.refreshSession(current.refreshToken)
            if (refreshed != null) {
                token = refreshed.first
                current = current.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                saveUserProfile(current)
                cloudResult = CloudSyncClient.deleteMyAccount(token)
            }
        }
        if (cloudResult.isFailure) {
            return@withContext cloudResult
        }

        AlarmScheduler.cancelAllAlarmsForAccountWipe(context)
        NotificationHelper.setPriorityDnd(context, false)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        notificationManager?.cancelAll()

        val appCtx = context.applicationContext
        FocusSessionPrefs.clearSession(appCtx)
        appCtx.getSharedPreferences(PREFS_UPDATES, Context.MODE_PRIVATE).edit().clear().apply()
        appCtx.getSharedPreferences("studysync_app_streak_prefs", Context.MODE_PRIVATE).edit().clear().apply()
        appCtx.getSharedPreferences("studysync_alarm_dedup", Context.MODE_PRIVATE).edit().clear().apply()
        appCtx.getSharedPreferences("notification_status_prefs", Context.MODE_PRIVATE).edit().clear().apply()
        appCtx.getSharedPreferences("app_updates_cache", Context.MODE_PRIVATE).edit().clear().apply()
        runCatching { FreeVenuesFinder.clearCachedIfmTimetables(appCtx) }
        runCatching { File(context.filesDir, "user_images").deleteRecursively() }
        runCatching { File(context.filesDir, "custom_sounds").deleteRecursively() }
        runCatching { File(context.filesDir, "library_pdfs").deleteRecursively() }
        runCatching { File(context.filesDir, "diary_photos").deleteRecursively() }
        runCatching { File(context.filesDir, "diary_attachments").deleteRecursively() }
        runCatching { File(context.filesDir, "note_photos").deleteRecursively() }
        runCatching { File(context.filesDir, "note_attachments").deleteRecursively() }
        runCatching { File(context.cacheDir, "dec_preview").deleteRecursively() }
        EncryptedTokenStore.clear(appCtx)
        DiaryLockManager.clearAllLockPrefs(appCtx)

        dao.clearAllTimetableItems()
        dao.clearAllAssignments()
        dao.clearAllSessionCompletions()
        dao.clearAllRoutineItems()
        dao.clearAllRoutineLogs()
        dao.clearAllFocusSessions()
        dao.clearAllReminders()
        dao.clearAllLectureCheckIns()
        dao.clearAllAnnouncements()
        dao.clearAllLibraryDocuments()
        dao.clearAllStudyNotes()
        dao.clearAllGoals()
        dao.clearAllHabits()
        dao.clearAllHabitLogs()
        dao.clearAllDiaryEntries()
        dao.clearAllAchievements()
        dao.clearAllXpEvents()
        dao.clearSmartPreferences()
        SmartDailyWorker.cancel(appCtx)
        saveUserProfile(UserProfile(id = 1, language = current.language))

        Result.success(Unit)
    }

    /**
     * Fetches the official timetable for the student's stream and group from the cloud database
     * (honoring remote suspension flags or explicit empty cloud schedules to wipe cached data,
     * and falling back cleanly to saved Room schedules or the bundled catalog when offline & active)
     * and reschedules native Android alarms.
     */
    suspend fun provisionTimetableForUser(
        stream: String,
        groupName: String,
        accessToken: String?,
        notifyOnUpdate: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val resolvedStream = UniversityTimetablesCatalog.normalizeLegacyStream(stream)
        val resolvedGroup = UniversityTimetablesCatalog.normalizeLegacyGroup(resolvedStream, groupName)
        val cloudRows = CloudSyncClient.fetchTimetableForStreamAndGroup(resolvedStream, resolvedGroup, accessToken)
        val versionInfo = CloudSyncClient.fetchVersionInfo(resolvedStream, accessToken)
        if (versionInfo != null) {
            CloudSyncClient.cacheVersionInfo(context, versionInfo)
        }

        val currentProfile = getUserProfileSync()
        val usableCloudRows = cloudRows?.filter { it.isUsableClassRow() }
        val hasSuspendedPlaceholder = cloudRows?.any {
            !it.isUsableClassRow() && it.courseCode.equals("SUSPENDED", ignoreCase = true)
        } == true
        val remoteRequestsSuspension = versionInfo?.isSuspended == true ||
            hasSuspendedPlaceholder ||
            (versionInfo != null && usableCloudRows != null && usableCloudRows.isEmpty())

        val lang = currentProfile?.language ?: LanguagePrefs.getLanguage(context)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        notificationManager?.cancel(NOTIFICATION_ID_LEGACY_TIMETABLE_UPDATE)

        val isIfmTarget = FreeVenuesFinder.isSupportedForUniversity(currentProfile?.university) ||
            UniversityTimetablesCatalog.isIfmStream(context, resolvedStream)
        val cachedVersionForStream = CloudSyncClient.loadCachedVersionInfo(context)
            ?.takeIf { it.stream.equals(resolvedStream, ignoreCase = true) }

        if (remoteRequestsSuspension) {
            applyOfficialTimetableSync(emptyList())
            dao.clearOfficialSyncedAssignments()
            AlarmScheduler.rescheduleAll(context)
            if (isIfmTarget) {
                FreeVenuesFinder.clearCachedIfmTimetables(context)
            }
            val placeholderMsg = cloudRows?.firstOrNull { !it.isUsableClassRow() }?.courseName?.trim().orEmpty()
            val resolvedSuspensionMessage = versionInfo?.suspensionMessage?.trim().orEmpty()
                .ifBlank { placeholderMsg }
                .ifBlank { stringsFor(lang).timetableSuspendedDefaultBody }
            val baseProfile = currentProfile ?: UserProfile()
            saveUserProfile(
                baseProfile.copy(
                    stream = resolvedStream,
                    groupName = resolvedGroup,
                    lastSyncedVersion = versionInfo?.version ?: baseProfile.lastSyncedVersion,
                    isTimetableSuspended = true,
                    timetableSuspensionMessage = resolvedSuspensionMessage,
                    officialTestsEnabled = versionInfo?.officialTestsEnabled ?: false,
                    billingEnabled = versionInfo?.billingEnabled ?: baseProfile.billingEnabled
                )
            )
            return@withContext true
        }

        if (usableCloudRows != null && usableCloudRows.isNotEmpty()) {
            applyOfficialTimetableSync(usableCloudRows.map { it.toTimetableItem() })
            val baseProfile = currentProfile ?: UserProfile()
            saveUserProfile(
                baseProfile.copy(
                    stream = resolvedStream,
                    groupName = resolvedGroup,
                    lastSyncedVersion = versionInfo?.version ?: baseProfile.lastSyncedVersion,
                    isTimetableSuspended = false,
                    timetableSuspensionMessage = "",
                    officialTestsEnabled = versionInfo?.officialTestsEnabled ?: true,
                    billingEnabled = versionInfo?.billingEnabled ?: baseProfile.billingEnabled
                )
            )
            return@withContext true
        }

        // Offline / unreachable cloud path
        val offlineSuspended = currentProfile?.isTimetableSuspended == true ||
            (isIfmTarget && cachedVersionForStream?.isSuspended == true)
        if (offlineSuspended) {
            // Stay locked & wiped offline until remote cloud explicitly restores an active timetable
            applyOfficialTimetableSync(emptyList())
            dao.clearOfficialSyncedAssignments()
            AlarmScheduler.rescheduleAll(context)
            if (isIfmTarget) {
                FreeVenuesFinder.clearCachedIfmTimetables(context)
            }
            val baseProfile = currentProfile ?: UserProfile()
            val cachedMsg = cachedVersionForStream?.suspensionMessage?.trim().orEmpty()
            if (baseProfile.stream != resolvedStream ||
                baseProfile.groupName != resolvedGroup ||
                !baseProfile.isTimetableSuspended
            ) {
                saveUserProfile(
                    baseProfile.copy(
                        stream = resolvedStream,
                        groupName = resolvedGroup,
                        isTimetableSuspended = true,
                        timetableSuspensionMessage = baseProfile.timetableSuspensionMessage
                            .ifBlank { cachedMsg }
                            .ifBlank { stringsFor(lang).timetableSuspendedDefaultBody },
                        officialTestsEnabled = false
                    )
                )
            }
            return@withContext false
        }

        // Preserve newer cached official timetable in Room if offline for the same stream/group
        val existingOfficial = dao.getAllTimetableItemsSync().filter { it.isOfficialSynced }
        val hasMatchingCachedOffline = existingOfficial.isNotEmpty() && existingOfficial.all { item ->
            item.stream.equals(resolvedStream, ignoreCase = true) &&
                (resolvedGroup == "ALL" || item.groupName.equals("ALL", ignoreCase = true) || item.groupName.equals(resolvedGroup, ignoreCase = true))
        }
        if (hasMatchingCachedOffline) {
            if (currentProfile != null && (currentProfile.stream != resolvedStream || currentProfile.groupName != resolvedGroup)) {
                saveUserProfile(currentProfile.copy(stream = resolvedStream, groupName = resolvedGroup))
            }
            return@withContext true
        }

        val fallbackItems = UniversityTimetablesCatalog.getTimetableFor(context, resolvedStream, resolvedGroup)
        if (fallbackItems.isEmpty()) return@withContext false

        applyOfficialTimetableSync(fallbackItems)
        if (currentProfile != null) {
            saveUserProfile(
                currentProfile.copy(
                    stream = resolvedStream,
                    groupName = resolvedGroup,
                    lastSyncedVersion = versionInfo?.version ?: currentProfile.lastSyncedVersion,
                    isTimetableSuspended = false,
                    timetableSuspensionMessage = "",
                    officialTestsEnabled = versionInfo?.officialTestsEnabled ?: currentProfile.officialTestsEnabled,
                    billingEnabled = versionInfo?.billingEnabled ?: currentProfile.billingEnabled
                )
            )
        }
        true
    }

    /**
     * Synchronizes bundled IFM Bachelor official Dec 12 – Dec 21, 2026 test schedules into
     * `assignments` (`officialKey != ""`) without modifying user-created assignments or recurring lectures.
     * Clears official synced tests automatically when timetables or official tests are remotely suspended.
     */
    suspend fun syncOfficialTestsForUser(
        university: String = "",
        stream: String = "",
        rescheduleAlarms: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        officialTestsSyncMutex.withLock {
            val profile = getUserProfileSync()
            val resolvedUni = university.ifBlank { profile?.university.orEmpty() }
            val resolvedStream = UniversityTimetablesCatalog.normalizeLegacyStream(
                stream.ifBlank { profile?.stream.orEmpty() }
            )
            val existingRows = dao.getOfficialSyncedAssignmentsSync()
            val testsSuspended = profile?.isTimetableSuspended == true || profile?.officialTestsEnabled == false

            if (!FreeVenuesFinder.isSupportedForUniversity(resolvedUni) || resolvedStream.isBlank() || testsSuspended) {
                if (existingRows.isNotEmpty()) {
                    dao.clearOfficialSyncedAssignments()
                    if (rescheduleAlarms) AlarmScheduler.rescheduleAll(context)
                    return@withLock true
                }
                return@withLock false
            }

            val testEntries = IfmTestTimetableCatalog.getTestsForStream(context, resolvedStream)
            val desiredKeys = testEntries.map { it.officialKey }.toSet()

            val existingByKey = LinkedHashMap<String, AssignmentEntity>()
            val idsToDelete = mutableListOf<Long>()
            for (row in existingRows) {
                if (row.officialKey !in desiredKeys || existingByKey.containsKey(row.officialKey)) {
                    idsToDelete.add(row.id)
                } else {
                    existingByKey[row.officialKey] = row
                }
            }

            var changed = false
            if (idsToDelete.isNotEmpty()) {
                dao.deleteAssignmentsByIds(idsToDelete)
                changed = true
            }

            for (entry in testEntries) {
                val dueMillis = IfmTestTimetableCatalog.parseLocalDueMillis(entry.date, entry.startTime)
                val targetTitle = "${entry.courseName} (Test)"
                val targetVenue = entry.compactVenueLabel
                val timeLine = "Time: ${entry.startTime} – ${entry.endTime}"
                val targetNotes = if (entry.externalVenueNotes.isNotBlank()) {
                    "$timeLine\n${entry.externalVenueNotes}"
                } else {
                    timeLine
                }

                val existing = existingByKey[entry.officialKey]
                if (existing != null) {
                    val needsUpdate = existing.title != targetTitle ||
                        existing.courseCode != entry.courseCode ||
                        existing.courseName != entry.courseName ||
                        existing.dueDateTimeMillis != dueMillis ||
                        existing.venue != targetVenue ||
                        existing.notes != targetNotes ||
                        !existing.itemCategory.equals("CAT", ignoreCase = true)
                    if (needsUpdate) {
                        dao.updateAssignment(
                            existing.copy(
                                title = targetTitle,
                                courseCode = entry.courseCode,
                                courseName = entry.courseName,
                                dueDateTimeMillis = dueMillis,
                                venue = targetVenue,
                                notes = targetNotes,
                                itemCategory = "CAT"
                            )
                        )
                        changed = true
                    }
                } else {
                    dao.insertAssignment(
                        AssignmentEntity(
                            title = targetTitle,
                            courseCode = entry.courseCode,
                            courseName = entry.courseName,
                            lecturer = "",
                            dueDateTimeMillis = dueMillis,
                            notes = targetNotes,
                            notifySevenDaysBefore = true,
                            notifyThreeDaysBefore = true,
                            notifyOneDayBefore = true,
                            notifySixHoursBefore = false,
                            notifyTwoHoursBefore = true,
                            notifyOneHourBefore = true,
                            notifyAtDueTime = true,
                            soundKey = "sound_cute_notification",
                            isCompleted = false,
                            itemCategory = "CAT",
                            venue = targetVenue,
                            officialKey = entry.officialKey
                        )
                    )
                    changed = true
                }
            }

            if (changed && rescheduleAlarms) {
                AlarmScheduler.rescheduleAll(context)
            }
            changed
        }
    }

    private fun maybeNotifyAppUpdateAvailable(versionInfo: CloudVersionInfo?) {
        if (versionInfo == null || versionInfo.latestAppVersion <= BuildConfig.VERSION_CODE) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_UPDATES, Context.MODE_PRIVATE)
        val lastNotified = prefs.getInt(KEY_LAST_NOTIFIED_APP_VERSION, 0)
        if (lastNotified >= versionInfo.latestAppVersion) return

        val lang = LanguagePrefs.getLanguage(context)
        val title = if (lang == "sw") "Toleo Jipya Linapatikana" else "Update Available"
        val message = if (lang == "sw") {
            "Toleo jipya la Kumbusho la Ratiba linapatikana. Fungua programu kusasisha."
        } else {
            "A new update for Timetable Reminder is available. Open the app to update."
        }
        NotificationHelper.showNotification(
            context = context,
            notificationId = NOTIFICATION_ID_APP_UPDATE,
            title = title,
            message = message,
            channelId = NotificationHelper.CHANNEL_ANNOUNCEMENTS
        )
        prefs.edit().putInt(KEY_LAST_NOTIFIED_APP_VERSION, versionInfo.latestAppVersion).apply()
    }

    suspend fun restoreOfficialTimetable(): Boolean = withContext(Dispatchers.IO) {
        val profile = getUserProfileSync() ?: return@withContext false
        val ok = provisionTimetableForUser(
            stream = profile.stream,
            groupName = profile.groupName,
            accessToken = profile.accessToken.takeIf { it.isNotBlank() },
            notifyOnUpdate = false
        )
        syncOfficialTestsForUser(university = profile.university, stream = profile.stream)
        ok
    }

    suspend fun handleRemoteTimetableVersionBump(
        stream: String,
        newVersion: Int,
        isSuspended: Boolean? = null,
        officialTestsEnabled: Boolean? = null
    ): Boolean = withContext(Dispatchers.IO) {
        ensureAndRefreshProgramsCatalog()
        val profile = getUserProfileSync() ?: return@withContext false
        if (!profile.stream.equals(stream, ignoreCase = true)) return@withContext false
        val suspendChanged = isSuspended != null && isSuspended != profile.isTimetableSuspended
        val testsChanged = officialTestsEnabled != null && officialTestsEnabled != profile.officialTestsEnabled
        if (newVersion <= profile.lastSyncedVersion && !suspendChanged && !testsChanged) {
            return@withContext false
        }
        val provisioned = provisionTimetableForUser(
            stream = profile.stream,
            groupName = profile.groupName,
            accessToken = profile.accessToken.takeIf { it.isNotBlank() },
            notifyOnUpdate = true
        )
        syncOfficialTestsForUser(university = profile.university, stream = profile.stream)
        provisioned
    }

    private fun shouldResyncVersion(
        profile: UserProfile,
        info: CloudVersionInfo,
        hasCachedOfficialRows: Boolean = false
    ): Boolean {
        return shouldForceResyncForVersion(
            lastSyncedVersion = profile.lastSyncedVersion,
            localSuspended = profile.isTimetableSuspended,
            localOfficialTestsEnabled = profile.officialTestsEnabled,
            localSuspensionMessage = profile.timetableSuspensionMessage,
            remoteVersion = info.version,
            remoteSuspended = info.isSuspended,
            remoteOfficialTestsEnabled = info.officialTestsEnabled,
            remoteSuspensionMessage = info.suspensionMessage,
            hasCachedOfficialRows = hasCachedOfficialRows
        )
    }

    /**
     * Refreshes the dynamic programmes catalog & checks remote timetable/app version metadata
     * for both signed-in accounts and guest users.
     */
    suspend fun checkForRemoteUpdates(notifyOnUpdate: Boolean = true): CloudVersionInfo? = withContext(Dispatchers.IO) {
        ensureAndRefreshProgramsCatalog()
        val profile = getUserProfileSync() ?: return@withContext CloudSyncClient.loadCachedVersionInfo(context)
        val effectiveStream = UniversityTimetablesCatalog.normalizeLegacyStream(profile.stream)
        val effectiveGroup = UniversityTimetablesCatalog.normalizeLegacyGroup(effectiveStream, profile.groupName)
        val streamMigrated = effectiveStream != profile.stream || effectiveGroup != profile.groupName
        if (streamMigrated) {
            saveUserProfile(profile.copy(stream = effectiveStream, groupName = effectiveGroup))
        }

        if (!profile.isLoggedIn) {
            syncAnnouncements(notifyOnNewUnread = notifyOnUpdate)
            val publicVersion = CloudSyncClient.fetchVersionInfo(effectiveStream, null)
            if (publicVersion != null) {
                CloudSyncClient.cacheVersionInfo(context, publicVersion)
                if (profile.graceEndsAtMillis <= 0L || profile.billingEnabled != publicVersion.billingEnabled) {
                    val latest = getUserProfileSync() ?: profile
                    val resolvedGrace = if (latest.graceEndsAtMillis > 0L) {
                        latest.graceEndsAtMillis
                    } else {
                        PlanEntitlementHelper.resolveGraceEndsAtMillis(
                            createdAtMillis = latest.termsAcceptedAtMillis.takeIf { it > 0L }
                        )
                    }
                    saveUserProfile(
                        latest.copy(
                            graceEndsAtMillis = resolvedGrace,
                            billingEnabled = publicVersion.billingEnabled
                        )
                    )
                }
                val hasCachedOfficialRows = dao.getAllTimetableItemsSync().any { it.isOfficialSynced }
                if (streamMigrated || shouldResyncVersion(profile, publicVersion, hasCachedOfficialRows)) {
                    provisionTimetableForUser(
                        stream = effectiveStream,
                        groupName = effectiveGroup,
                        accessToken = null,
                        notifyOnUpdate = notifyOnUpdate
                    )
                    syncOfficialTestsForUser(
                        university = profile.university,
                        stream = effectiveStream
                    )
                }
                if (notifyOnUpdate) {
                    maybeNotifyAppUpdateAvailable(publicVersion)
                }
            } else if (streamMigrated) {
                provisionTimetableForUser(
                    stream = effectiveStream,
                    groupName = effectiveGroup,
                    accessToken = null,
                    notifyOnUpdate = false
                )
                syncOfficialTestsForUser(university = profile.university, stream = effectiveStream)
            }
            return@withContext publicVersion ?: CloudSyncClient.loadCachedVersionInfo(context)
        }

        var token = profile.accessToken
        val versionInfo = CloudSyncClient.fetchVersionInfo(effectiveStream, token)
            ?: run {
                if (profile.refreshToken.isNotBlank()) {
                    val refreshed = CloudSyncClient.refreshSession(profile.refreshToken)
                    if (refreshed != null) {
                        token = refreshed.first
                        saveUserProfile(
                            profile.copy(stream = effectiveStream, groupName = effectiveGroup, accessToken = refreshed.first, refreshToken = refreshed.second)
                        )
                        CloudSyncClient.fetchVersionInfo(effectiveStream, token)
                    } else null
                } else null
            } ?: run {
                if (streamMigrated) {
                    provisionTimetableForUser(
                        stream = effectiveStream,
                        groupName = effectiveGroup,
                        accessToken = token.takeIf { it.isNotBlank() },
                        notifyOnUpdate = false
                    )
                    syncOfficialTestsForUser(university = profile.university, stream = effectiveStream)
                }
                syncAnnouncements(tokenOverride = token.takeIf { it.isNotBlank() }, notifyOnNewUnread = notifyOnUpdate)
                syncRoutines(tokenOverride = token.takeIf { it.isNotBlank() })
                return@withContext CloudSyncClient.loadCachedVersionInfo(context)
            }

        CloudSyncClient.cacheVersionInfo(context, versionInfo)
        val latestSignedIn = getUserProfileSync() ?: profile
        if (latestSignedIn.graceEndsAtMillis <= 0L || latestSignedIn.billingEnabled != versionInfo.billingEnabled) {
            val resolvedGrace = if (latestSignedIn.graceEndsAtMillis > 0L) {
                latestSignedIn.graceEndsAtMillis
            } else {
                PlanEntitlementHelper.resolveGraceEndsAtMillis(
                    createdAtMillis = latestSignedIn.termsAcceptedAtMillis.takeIf { it > 0L }
                )
            }
            saveUserProfile(
                latestSignedIn.copy(
                    graceEndsAtMillis = resolvedGrace,
                    billingEnabled = versionInfo.billingEnabled
                )
            )
        }

        val hasCachedOfficialRowsSignedIn = dao.getAllTimetableItemsSync().any { it.isOfficialSynced }
        if (streamMigrated || shouldResyncVersion(profile, versionInfo, hasCachedOfficialRowsSignedIn)) {
            provisionTimetableForUser(
                stream = effectiveStream,
                groupName = effectiveGroup,
                accessToken = token,
                notifyOnUpdate = notifyOnUpdate
            )
            syncOfficialTestsForUser(
                university = profile.university,
                stream = effectiveStream
            )
        }

        if (notifyOnUpdate) {
            maybeNotifyAppUpdateAvailable(versionInfo)
        }
        syncAnnouncements(tokenOverride = token, notifyOnNewUnread = notifyOnUpdate)
        syncRoutines(tokenOverride = token)
        versionInfo
    }

    suspend fun syncAnnouncements(
        tokenOverride: String? = null,
        notifyOnNewUnread: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.pruneExpiredAnnouncements(now)
        val profile = getUserProfileSync() ?: return@withContext
        val token = tokenOverride ?: profile.accessToken.takeIf { it.isNotBlank() }
        val remote = CloudSyncClient.fetchActiveAnnouncements(
            university = profile.university,
            stream = profile.stream,
            accessToken = token
        ) ?: return@withContext

        val existingMap = dao.getActiveAnnouncementsSync(now).associateBy { it.id }
        val newlyArrived = mutableListOf<AnnouncementEntity>()
        val mapped = remote.map { row ->
            val wasSeen = existingMap.containsKey(row.id)
            val entity = row.toEntity(isRead = existingMap[row.id]?.isRead == true)
            if (!wasSeen) {
                newlyArrived.add(entity)
            }
            entity
        }
        val activeIds = remote.map { it.id }
        if (mapped.isNotEmpty()) {
            dao.upsertAnnouncements(mapped)
        }
        if (activeIds.isEmpty()) {
            dao.clearAllAnnouncements()
        } else {
            dao.deleteAnnouncementsNotIn(activeIds)
        }
        if (notifyOnNewUnread && newlyArrived.isNotEmpty()) {
            val strings = stringsFor(LanguagePrefs.getLanguage(context))
            newlyArrived.take(3).forEach { ann ->
                val prefix = if (ann.priority.equals("URGENT", true)) strings.notifUrgentPrefix else ""
                NotificationHelper.showNotification(
                    context = context,
                    notificationId = 9000 + abs(ann.id.hashCode() % 900),
                    title = "$prefix${ann.title}",
                    message = ann.message.ifBlank { ann.title },
                    channelId = NotificationHelper.CHANNEL_ANNOUNCEMENTS,
                    subText = if (ann.targetStream == "ALL") strings.notifCampusNewsSub else ann.targetStream,
                    openNewsSheet = true
                )
            }
        }
    }

    suspend fun removeCachedAnnouncement(id: String) = withContext(Dispatchers.IO) {
        if (id.isNotBlank()) {
            dao.deleteAnnouncementById(id)
        }
    }

    suspend fun handleIncomingAnnouncement(
        announcement: AnnouncementEntity,
        notifySystemShade: Boolean
    ) = withContext(Dispatchers.IO) {
        val profile = getUserProfileSync()
        val uniOk = announcement.targetUniversity.equals("ALL", true) ||
            profile == null ||
            announcement.targetUniversity.equals(profile.university, true)
        val streamOk = CloudSyncClient.matchesTargetStream(announcement.targetStream, profile?.stream)
        if (!uniOk || !streamOk) return@withContext

        val alreadyCached = dao.getActiveAnnouncementsSync(System.currentTimeMillis())
            .any { it.id == announcement.id }
        dao.upsertAnnouncement(announcement)

        if (notifySystemShade && !alreadyCached) {
            val strings = stringsFor(LanguagePrefs.getLanguage(context))
            val prefix = if (announcement.priority.equals("URGENT", true)) strings.notifUrgentPrefix else ""
            NotificationHelper.showNotification(
                context = context,
                notificationId = 9000 + abs(announcement.id.hashCode() % 900),
                title = "$prefix${announcement.title}",
                message = announcement.message.ifBlank { announcement.title },
                channelId = NotificationHelper.CHANNEL_ANNOUNCEMENTS,
                subText = if (announcement.targetStream == "ALL") strings.notifCampusNewsSub else announcement.targetStream,
                openNewsSheet = true
            )
        }
    }

    suspend fun markAnnouncementRead(id: String) = withContext(Dispatchers.IO) {
        if (id.isNotBlank()) {
            dao.markAnnouncementRead(id)
        }
    }

    suspend fun markAllAnnouncementsRead() = withContext(Dispatchers.IO) {
        dao.markAllAnnouncementsRead()
    }

    suspend fun submitLectureCheckIn(
        courseCode: String,
        courseName: String,
        sessionType: String,
        rating: String,
        note: String
    ) = withContext(Dispatchers.IO) {
        val profile = getUserProfileSync()
        val stream = profile?.stream ?: "BEF 2A"
        dao.insertLectureCheckIn(
            LectureCheckInEntity(
                stream = stream,
                courseCode = courseCode,
                courseName = courseName,
                sessionType = sessionType,
                rating = rating,
                note = note.trim()
            )
        )
        if (profile != null && profile.accessToken.isNotBlank() && profile.authUserId.isNotBlank()) {
            CloudSyncClient.submitLectureCheckIn(
                accessToken = profile.accessToken,
                userId = profile.authUserId,
                stream = stream,
                courseCode = courseCode,
                courseName = courseName,
                sessionType = sessionType,
                rating = rating,
                note = note.trim()
            )
        }
    }

    private suspend fun applyOfficialTimetableSync(newOfficialItems: List<TimetableItem>) = officialSyncMutex.withLock {
        val dedupedItems = newOfficialItems.distinctBy {
            "${it.stream}|${it.groupName}|${it.dayOfWeek}|${it.startTime}|${it.endTime}|${it.courseCode}"
        }
        val existingAll = dao.getAllTimetableItemsSync()
        AlarmScheduler.cancelAllAcademicAlarms(context, existingAll)
        dao.replaceOfficialSyncedTimetableItems(dedupedItems)
        AlarmScheduler.rescheduleAll(context)
    }

    // --- Timetable ---
    val allTimetableItems: Flow<List<TimetableItem>> = dao.getAllTimetableItems()

    suspend fun insertTimetableItem(item: TimetableItem): Long {
        val localItem = item.copy(isOfficialSynced = false)
        val id = dao.insertTimetableItem(localItem)
        AlarmScheduler.rescheduleAll(context)
        return id
    }

    suspend fun updateTimetableItem(item: TimetableItem) {
        dao.updateTimetableItem(item)
        AlarmScheduler.rescheduleAll(context)
    }

    suspend fun deleteTimetableItem(item: TimetableItem) {
        AlarmScheduler.cancelTimetableItemAlarms(context, item)
        dao.deleteTimetableItem(item)
    }

    suspend fun replaceTimetable(items: List<TimetableItem>) {
        val existing = dao.getAllTimetableItemsSync()
        AlarmScheduler.cancelAllAcademicAlarms(context, existing)
        dao.clearAllTimetableItems()
        dao.insertTimetableItems(items)
        AlarmScheduler.rescheduleAll(context)
    }

    // --- Daily Lecture & Tutorial "Done" Completions ---
    fun sessionCompletionsForDate(dateKey: String = todayDateKey()): Flow<List<SessionCompletionEntity>> =
        dao.getSessionCompletionsForDate(dateKey)

    suspend fun toggleSessionCompletion(item: TimetableItem, dateKey: String = todayDateKey()): Boolean =
        withContext(Dispatchers.IO) {
            val existing = dao.getSessionCompletion(item.id, dateKey)
            if (existing != null) {
                dao.deleteSessionCompletion(item.id, dateKey)
                false
            } else {
                dao.insertSessionCompletion(
                    SessionCompletionEntity(
                        timetableId = item.id,
                        courseKey = item.courseCode.ifBlank { item.courseName },
                        dateKey = dateKey
                    )
                )
                true
            }
        }

    // --- Assignments & Multi-Stage Deadline Alerts ---
    val allAssignments: Flow<List<AssignmentEntity>> = dao.getAllAssignments()

    suspend fun insertAssignment(item: AssignmentEntity): Long = withContext(Dispatchers.IO) {
        val id = dao.insertAssignment(item)
        AlarmScheduler.rescheduleAll(context)
        id
    }

    suspend fun updateAssignment(item: AssignmentEntity) = withContext(Dispatchers.IO) {
        dao.updateAssignment(item)
        AlarmScheduler.rescheduleAll(context)
    }

    suspend fun toggleAssignment(item: AssignmentEntity) = withContext(Dispatchers.IO) {
        dao.setAssignmentCompleted(item.id, !item.isCompleted)
        AlarmScheduler.rescheduleAll(context)
    }

    suspend fun markAssignmentCompleted(assignmentId: Long) = withContext(Dispatchers.IO) {
        dao.setAssignmentCompleted(assignmentId, true)
        AlarmScheduler.rescheduleAll(context)
    }

    suspend fun deleteAssignment(item: AssignmentEntity) = withContext(Dispatchers.IO) {
        dao.deleteAssignment(item)
        AlarmScheduler.rescheduleAll(context)
    }

    // --- Daily Routine (User-Owned, Weekday-Aware & History Logged) ---
    val allRoutineItems: Flow<List<RoutineItem>> = dao.getAllRoutineItems()

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    suspend fun rolloverRoutinesForNewDayIfNeeded() = withContext(Dispatchers.IO) {
        val today = todayDateKey()
        val now = System.currentTimeMillis()
        val all = dao.getAllRoutineItemsSync()
        for (routine in all) {
            if (routine.isCompleted && routine.lastCompletedDate != today) {
                dao.setRoutineCompletedForDate(
                    id = routine.id,
                    completed = false,
                    dateKey = today,
                    updatedAtMillis = now
                )
            }
        }
    }

    suspend fun insertRoutineItem(item: RoutineItem): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val prepared = item.copy(
            syncId = item.syncId.ifBlank { java.util.UUID.randomUUID().toString() },
            isDeleted = false,
            pendingSync = true,
            updatedAtMillis = now,
            daysCsv = item.daysCsv.ifBlank { "1,2,3,4,5,6,7" }
        )
        val id = dao.insertRoutineItem(prepared)
        AlarmScheduler.rescheduleAll(context)
        pushRoutineIfLoggedIn(prepared.copy(id = id))
        id
    }

    suspend fun updateRoutineItem(item: RoutineItem) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val updated = item.copy(
            syncId = item.syncId.ifBlank { java.util.UUID.randomUUID().toString() },
            pendingSync = true,
            updatedAtMillis = now,
            daysCsv = item.daysCsv.ifBlank { "1,2,3,4,5,6,7" }
        )
        dao.updateRoutineItem(updated)
        AlarmScheduler.rescheduleAll(context)
        pushRoutineIfLoggedIn(updated)
    }

    suspend fun toggleRoutine(item: RoutineItem) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val today = todayDateKey()
        val nextCompleted = !item.isCompleted
        val dateStamp = if (nextCompleted) today else ""
        dao.setRoutineCompletedForDate(item.id, nextCompleted, dateStamp, now)
        if (item.syncId.isNotBlank()) {
            dao.deleteRoutineLogForDate(item.syncId, today)
            if (nextCompleted) {
                dao.insertRoutineLog(
                    RoutineLogEntity(
                        routineSyncId = item.syncId,
                        dateKey = today,
                        completedAtMillis = now
                    )
                )
            }
        }
        pushRoutineIfLoggedIn(
            item.copy(
                isCompleted = nextCompleted,
                lastCompletedDate = dateStamp,
                pendingSync = true,
                updatedAtMillis = now
            )
        )
    }

    suspend fun resetAllRoutines() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val today = todayDateKey()
        val items = dao.getAllRoutineItemsSync()
        dao.resetAllRoutineCompletion(now)
        items.forEach {
            if (it.syncId.isNotBlank()) {
                dao.deleteRoutineLogForDate(it.syncId, today)
            }
        }
        syncRoutines()
    }

    suspend fun deleteRoutineItem(item: RoutineItem) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val profile = getUserProfileSync()
        if (profile != null && profile.isLoggedIn && profile.authUserId.isNotBlank()) {
            dao.softDeleteRoutineById(item.id, now)
            AlarmScheduler.rescheduleAll(context)
            pushRoutineIfLoggedIn(
                item.copy(
                    isDeleted = true,
                    pendingSync = true,
                    updatedAtMillis = now
                )
            )
        } else {
            dao.hardDeleteRoutineById(item.id)
            AlarmScheduler.rescheduleAll(context)
        }
    }

    private suspend fun pushRoutineIfLoggedIn(item: RoutineItem) {
        val profile = getUserProfileSync() ?: return
        if (!profile.isLoggedIn || profile.authUserId.isBlank() || profile.accessToken.isBlank()) return
        var token = profile.accessToken
        var ok = CloudSyncClient.upsertUserRoutine(token, profile.authUserId, item)
        if (!ok && profile.refreshToken.isNotBlank()) {
            val refreshed = CloudSyncClient.refreshSession(profile.refreshToken)
            if (refreshed != null) {
                token = refreshed.first
                saveUserProfile(
                    profile.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                )
                ok = CloudSyncClient.upsertUserRoutine(token, profile.authUserId, item)
            }
        }
        if (ok) {
            if (item.isDeleted) {
                dao.hardDeleteRoutineById(item.id)
            } else {
                dao.updateRoutineItem(item.copy(pendingSync = false))
            }
        }
    }

    suspend fun syncRoutines(tokenOverride: String? = null) = withContext(Dispatchers.IO) {
        val profile = getUserProfileSync() ?: return@withContext
        if (!profile.isLoggedIn || profile.authUserId.isBlank()) return@withContext
        var token = tokenOverride ?: profile.accessToken
        if (token.isBlank()) return@withContext

        // 1. Push any local offline creations, toggles, or deletions
        val allLocal = dao.getAllRoutineItemsIncludingDeletedSync()
        for (local in allLocal.filter { it.pendingSync }) {
            var pushed = CloudSyncClient.upsertUserRoutine(token, profile.authUserId, local)
            if (!pushed && profile.refreshToken.isNotBlank()) {
                val refreshed = CloudSyncClient.refreshSession(profile.refreshToken)
                if (refreshed != null) {
                    token = refreshed.first
                    saveUserProfile(
                        profile.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                    )
                    pushed = CloudSyncClient.upsertUserRoutine(token, profile.authUserId, local)
                }
            }
            if (pushed) {
                if (local.isDeleted) {
                    dao.hardDeleteRoutineById(local.id)
                } else {
                    dao.updateRoutineItem(local.copy(pendingSync = false))
                }
            }
        }

        // 2. Pull remote routines and reconcile cleanly
        val remoteRows = CloudSyncClient.fetchUserRoutines(token, profile.authUserId) ?: return@withContext
        var changed = false
        for (row in remoteRows) {
            val local = dao.getRoutineBySyncId(row.id)
            if (row.isDeleted) {
                if (local != null && (!local.pendingSync || row.updatedAtMillis >= local.updatedAtMillis)) {
                    dao.hardDeleteRoutineById(local.id)
                    changed = true
                }
            } else if (local == null) {
                dao.insertRoutineItem(row.toRoutineItem())
                changed = true
            } else if (!local.pendingSync || row.updatedAtMillis > local.updatedAtMillis) {
                dao.updateRoutineItem(row.toRoutineItem(existingLocalId = local.id))
                changed = true
            }
        }

        if (changed) {
            AlarmScheduler.rescheduleAll(context)
        }
    }

    // --- Study Focus Mode ---
    suspend fun logFocusSession(
        courseCode: String,
        courseName: String,
        durationMinutes: Int,
        modeLabel: String
    ) = withContext(Dispatchers.IO) {
        dao.insertFocusSession(
            FocusSessionEntity(
                courseCode = courseCode,
                courseName = courseName,
                durationMinutes = durationMinutes,
                completedAtMillis = System.currentTimeMillis(),
                modeLabel = modeLabel
            )
        )
    }

    // --- Reminders & Tasks ---
    val allReminders: Flow<List<ReminderItem>> = dao.getAllReminders()

    suspend fun insertReminder(item: ReminderItem): Long {
        val id = dao.insertReminder(item)
        val created = item.copy(id = id)
        AlarmScheduler.scheduleReminderAlarm(context, created)
        return id
    }

    suspend fun updateReminder(item: ReminderItem) {
        dao.updateReminder(item)
        AlarmScheduler.rescheduleAll(context)
    }

    suspend fun toggleReminder(item: ReminderItem) {
        if (!item.isCompleted) {
            completeOrAdvanceReminder(item.id)
        } else {
            dao.setReminderCompleted(item.id, false)
            AlarmScheduler.rescheduleAll(context)
        }
    }

    suspend fun snoozeReminder(reminderId: Long, minutes: Int) = withContext(Dispatchers.IO) {
        val existing = dao.getReminderById(reminderId) ?: return@withContext
        val nextDue = System.currentTimeMillis() + minutes * 60_000L
        dao.updateReminder(existing.copy(dueDateTimeMillis = nextDue, isCompleted = false))
        AlarmScheduler.rescheduleAll(context)
    }

    suspend fun completeOrAdvanceReminder(reminderId: Long) = withContext(Dispatchers.IO) {
        val existing = dao.getReminderById(reminderId) ?: return@withContext
        val now = System.currentTimeMillis()
        when (existing.repeatRule.uppercase()) {
            "DAILY" -> {
                var nextDue = existing.dueDateTimeMillis + 86_400_000L
                while (nextDue <= now + 5_000L) nextDue += 86_400_000L
                dao.updateReminder(existing.copy(dueDateTimeMillis = nextDue, isCompleted = false))
            }
            "WEEKLY" -> {
                var nextDue = existing.dueDateTimeMillis + 7L * 86_400_000L
                while (nextDue <= now + 5_000L) nextDue += 7L * 86_400_000L
                dao.updateReminder(existing.copy(dueDateTimeMillis = nextDue, isCompleted = false))
            }
            else -> {
                dao.setReminderCompleted(existing.id, true)
            }
        }
        AlarmScheduler.rescheduleAll(context)
    }

    suspend fun deleteReminder(item: ReminderItem) {
        if (item.customPhotoPath.isNotBlank()) {
            com.example.media.ReminderMediaManager.deleteOwnedAlarmPhoto(context, item.customPhotoPath)
        }
        dao.deleteReminder(item)
        AlarmScheduler.rescheduleAll(context)
    }

    // --- Academic Settings ---
    val academicSettings: Flow<AcademicNotificationSettings?> = dao.getAcademicSettings()

    suspend fun saveAcademicSettings(settings: AcademicNotificationSettings) {
        dao.saveAcademicSettings(settings)
        AlarmScheduler.rescheduleAll(context)
    }

    // --- Local Backup & Export (JSON v5, backwards-compatible with v4) ---
    suspend fun exportDataToJson(): String = withContext(Dispatchers.IO) {
        val profile = getUserProfileSync() ?: UserProfile()
        val timetables = dao.getAllTimetableItemsSync()
        val assignments = dao.getAllAssignmentsSync()
        val settings = dao.getAcademicSettingsSync() ?: AcademicNotificationSettings()
        val diaryEntries = dao.getAllDiaryEntries().first()
        BackupJsonCodec.encode(
            profile = profile,
            timetables = timetables,
            assignments = assignments,
            settings = settings,
            diaryEntries = diaryEntries
        )
    }

    suspend fun importDataFromJson(parsed: BackupJsonCodec.ParsedBackup): BackupJsonCodec.BackupPreview =
        withContext(Dispatchers.IO) {
            // Merge timetables safely without duplicating identical slots
            val existingTimetables = dao.getAllTimetableItemsSync()
            val existingKeys = existingTimetables.map {
                "${it.dayOfWeek}|${it.startTime}|${it.endTime}|${it.courseCode.lowercase()}|${it.courseName.lowercase()}"
            }.toMutableSet()
            var addedTimetables = 0
            val newTimetables = parsed.timetables.filter { item ->
                val key = "${item.dayOfWeek}|${item.startTime}|${item.endTime}|${item.courseCode.lowercase()}|${item.courseName.lowercase()}"
                if (existingKeys.add(key)) {
                    addedTimetables++
                    true
                } else false
            }
            if (newTimetables.isNotEmpty()) {
                dao.insertTimetableItems(newTimetables)
            }

            // Merge assignments safely without duplicating identical title + due time
            val existingAssignments = dao.getAllAssignmentsSync()
            val existingAssignKeys = existingAssignments.map {
                "${it.title.trim().lowercase()}|${it.dueDateTimeMillis}"
            }.toMutableSet()
            var addedAssignments = 0
            parsed.assignments.forEach { a ->
                val key = "${a.title.trim().lowercase()}|${a.dueDateTimeMillis}"
                if (existingAssignKeys.add(key)) {
                    dao.insertAssignment(a)
                    addedAssignments++
                }
            }

            // Upsert device-only diary entries by stable ID
            parsed.diaryEntries.forEach { entry ->
                dao.upsertDiaryEntry(entry)
            }

            // Restore academic notification toggles if present
            parsed.settingsPatch?.let { patch ->
                val current = dao.getAcademicSettingsSync() ?: AcademicNotificationSettings()
                dao.saveAcademicSettings(
                    current.copy(
                        autoAcademicNotificationsEnabled = patch.autoEnabled,
                        notifyPreviousEvening = patch.notifyPrevEvening,
                        notifyDayMorning = patch.notifyDayMorning,
                        notifyOneHourBefore = patch.notify1Hour,
                        notifyThirtyMinBefore = patch.notify30Min,
                        notifyAtStartTime = patch.notifyAtStart,
                        notifyAfterLectureEnd = patch.notifyAfterLectureEnd
                    )
                )
            }

            AlarmScheduler.rescheduleAll(context)
            parsed.preview.copy(
                timetableCount = addedTimetables,
                assignmentCount = addedAssignments
            )
        }

    // --- Daily App Visit Streak & Cloud Sync ---
    suspend fun recordAndSyncDailyAppVisit(): StreakVisitOutcome? = withContext(Dispatchers.IO) {
        val profile = getUserProfileSync() ?: return@withContext null
        if (!profile.isLoggedIn && !profile.isOnboarded) return@withContext null
        val userKey = profile.authUserId.ifBlank { "guest" }
        var token = profile.accessToken
        var currentProfile = profile

        val existingLocal = AppStreakPrefs.loadState(context, userKey)
        if (existingLocal.lastVisitDate.isBlank() && profile.authUserId.isNotBlank() && token.isNotBlank()) {
            var cloudStreak = CloudSyncClient.fetchAppStreak(token, profile.authUserId)
            if (cloudStreak == null && profile.refreshToken.isNotBlank()) {
                val refreshed = CloudSyncClient.refreshSession(profile.refreshToken)
                if (refreshed != null) {
                    token = refreshed.first
                    currentProfile = currentProfile.copy(
                        accessToken = refreshed.first,
                        refreshToken = refreshed.second
                    )
                    saveUserProfile(currentProfile)
                    cloudStreak = CloudSyncClient.fetchAppStreak(token, profile.authUserId)
                }
            }
            if (cloudStreak != null) {
                AppStreakPrefs.mergeCloudState(
                    context = context,
                    userId = userKey,
                    cloudCurrentStreak = cloudStreak.currentStreak,
                    cloudBestStreak = cloudStreak.bestStreak,
                    cloudTotalVisitDays = cloudStreak.totalVisitDays,
                    cloudFreezeCount = cloudStreak.freezeCount,
                    cloudLastVisitDate = cloudStreak.lastVisitDate,
                    cloudVisitedDatesCsv = cloudStreak.visitedDatesCsv,
                    cloudFrozenDatesCsv = cloudStreak.frozenDatesCsv
                )
            }
        }

        val outcome = AppStreakPrefs.recordVisitForDate(context, userKey)
        if (outcome.state.pendingSync && currentProfile.authUserId.isNotBlank() && token.isNotBlank()) {
            var synced = CloudSyncClient.syncAppStreak(token, currentProfile.authUserId, outcome.state)
            if (!synced && currentProfile.refreshToken.isNotBlank()) {
                val refreshed = CloudSyncClient.refreshSession(currentProfile.refreshToken)
                if (refreshed != null) {
                    token = refreshed.first
                    currentProfile = currentProfile.copy(
                        accessToken = refreshed.first,
                        refreshToken = refreshed.second
                    )
                    saveUserProfile(currentProfile)
                    synced = CloudSyncClient.syncAppStreak(token, currentProfile.authUserId, outcome.state)
                }
            }
            if (synced) {
                val cleanState = AppStreakPrefs.markSynced(context, userKey)
                return@withContext outcome.copy(state = cleanState)
            }
        }
        outcome
    }

    // --- Phase 2: Personal Library (Local PDFs + Admin Uploads) ---

    suspend fun importLocalPdf(
        uri: Uri,
        titleOverride: String? = null,
        category: String = LibraryDocumentEntity.CATEGORY_NOTES,
        courseCode: String = ""
    ): Result<LibraryDocumentEntity> = withContext(Dispatchers.IO) {
        when (val res = LibraryPdfManager.importPdfFromUri(context, uri)) {
            is PdfImportResult.Success -> {
                val doc = LibraryDocumentEntity(
                    title = titleOverride?.trim().takeUnless { it.isNullOrBlank() } ?: res.displayTitle,
                    category = category,
                    courseCode = courseCode.trim().uppercase(),
                    source = LibraryDocumentEntity.SOURCE_LOCAL,
                    localFilePath = res.filePath,
                    fileSizeBytes = res.sizeBytes,
                    createdAtMillis = System.currentTimeMillis()
                )
                dao.upsertLibraryDocument(doc)
                Result.success(doc)
            }
            is PdfImportResult.Failure -> {
                val msg = when (res.reason) {
                    PdfImportResult.Reason.TOO_LARGE -> "PDF exceeds the 50 MB limit."
                    PdfImportResult.Reason.INVALID_PDF -> "Selected file is not a valid PDF document."
                    PdfImportResult.Reason.READ_ERROR -> "Could not read the selected PDF."
                }
                Result.failure(IllegalStateException(msg))
            }
        }
    }

    suspend fun fetchAdminLibraryCatalog(): Result<List<CloudLibraryDocumentRow>> = withContext(Dispatchers.IO) {
        val profile = getUserProfileSync()
        val uni = profile?.university.orEmpty()
        val course = profile?.course.orEmpty()
        val year = profile?.yearLevel ?: 0
        WorkspaceCloudSync.fetchLibraryCatalog(accessToken = profile?.accessToken).map { rows ->
            rows.filter { row ->
                val uniMatch = row.university.equals("ALL", ignoreCase = true) ||
                    row.university.equals(uni, ignoreCase = true)
                val courseMatch = row.course.equals("ALL", ignoreCase = true) ||
                    row.course.equals(course, ignoreCase = true)
                val yearMatch = row.yearLevel == 0 || row.yearLevel == year
                uniMatch && courseMatch && yearMatch
            }
        }
    }

    suspend fun downloadAdminLibraryDoc(row: CloudLibraryDocumentRow): Result<LibraryDocumentEntity> =
        withContext(Dispatchers.IO) {
            val existing = dao.getLibraryDocumentById(row.id)
            if (existing != null && existing.isDownloadedLocally) {
                return@withContext Result.success(existing)
            }
            val profile = getUserProfileSync()
            val destFile = LibraryPdfManager.createCloudDownloadFile(context, row.id)
            val dlResult = WorkspaceCloudSync.downloadLibraryPdf(
                storagePath = row.storagePath,
                destFile = destFile,
                accessToken = profile?.accessToken
            )
            dlResult.map { sizeBytes ->
                val entity = LibraryDocumentEntity(
                    id = row.id,
                    title = row.title,
                    description = row.description,
                    category = row.category,
                    courseCode = row.courseCode,
                    source = LibraryDocumentEntity.SOURCE_ADMIN,
                    storagePath = row.storagePath,
                    localFilePath = destFile.absolutePath,
                    fileSizeBytes = sizeBytes,
                    lastOpenedPage = existing?.lastOpenedPage ?: 0,
                    lastOpenedAtMillis = existing?.lastOpenedAtMillis ?: 0L,
                    isBookmarked = existing?.isBookmarked ?: false,
                    createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis()
                )
                dao.upsertLibraryDocument(entity)
                entity
            }
        }

    suspend fun updateLibraryReadingProgress(docId: String, page: Int) = withContext(Dispatchers.IO) {
        dao.updateLibraryDocumentProgress(docId, page.coerceAtLeast(0), System.currentTimeMillis())
    }

    suspend fun toggleLibraryBookmark(docId: String, bookmarked: Boolean) = withContext(Dispatchers.IO) {
        dao.setLibraryDocumentBookmarked(docId, bookmarked)
    }

    suspend fun updateLibraryDocumentMetadata(
        docId: String,
        title: String,
        category: String,
        courseCode: String
    ) = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return@withContext
        dao.updateLibraryDocumentMetadata(
            id = docId,
            title = cleanTitle,
            category = category.trim().ifBlank { LibraryDocumentEntity.CATEGORY_NOTES },
            courseCode = courseCode.trim().uppercase()
        )
    }

    suspend fun deleteLibraryDocument(doc: LibraryDocumentEntity) = withContext(Dispatchers.IO) {
        LibraryPdfManager.deleteOwnedPdfFile(context, doc.localFilePath)
        dao.deleteLibraryDocumentById(doc.id)
    }

    // --- Phase 2: Synced Academic Study Notes (Offline-first Room + Supabase RLS) ---

    suspend fun saveStudyNote(note: StudyNoteEntity): StudyNoteEntity = withContext(Dispatchers.IO) {
        val updated = note.copy(
            pendingSync = true,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertStudyNote(updated)
        syncStudyNotes()
        updated
    }

    suspend fun toggleStudyNotePinned(noteId: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        dao.setStudyNotePinned(noteId, pinned, System.currentTimeMillis())
        syncStudyNotes()
    }

    suspend fun toggleStudyNoteFavorite(noteId: String, favorite: Boolean) = withContext(Dispatchers.IO) {
        val existing = dao.getStudyNoteById(noteId) ?: return@withContext
        val updated = existing.copy(
            isFavorite = favorite,
            pendingSync = true,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertStudyNote(updated)
        syncStudyNotes()
    }

    suspend fun markStudyNoteAccessed(noteId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getStudyNoteById(noteId) ?: return@withContext
        dao.upsertStudyNote(existing.copy(lastAccessedAtMillis = System.currentTimeMillis()))
    }

    suspend fun deleteStudyNote(noteId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getStudyNoteById(noteId)
        if (existing != null) {
            com.example.media.LocalMediaStore.decodeStringList(existing.photoPathsJson).forEach {
                com.example.media.LocalMediaStore.deleteOwnedFile(
                    context,
                    com.example.media.LocalMediaStore.DIR_NOTE_PHOTOS,
                    it
                )
            }
            com.example.media.LocalMediaStore.decodeAttachments(existing.attachmentPathsJson).forEach {
                com.example.media.LocalMediaStore.deleteOwnedFile(
                    context,
                    com.example.media.LocalMediaStore.DIR_NOTE_ATTACHMENTS,
                    it.path
                )
            }
        }
        dao.softDeleteStudyNoteById(noteId, System.currentTimeMillis())
        syncStudyNotes()
    }

    suspend fun syncStudyNotes(tokenOverride: String? = null): Result<Int> = withContext(Dispatchers.IO) {
        var profile = getUserProfileSync() ?: return@withContext Result.success(0)
        var token = tokenOverride?.takeIf { it.isNotBlank() } ?: profile.accessToken
        val userId = profile.authUserId
        if (!profile.isLoggedIn || token.isBlank() || userId.isBlank() || !WorkspaceCloudSync.isConfigured) {
            return@withContext Result.success(0)
        }

        // Push local pending changes first
        val localAll = dao.getAllStudyNotesIncludingDeletedSync()
        val pending = localAll.filter { it.pendingSync }
        var pushedCount = 0
        for (note in pending) {
            var res = WorkspaceCloudSync.upsertStudyNote(token, userId, note)
            if (res.isFailure && profile.refreshToken.isNotBlank()) {
                val refreshed = CloudSyncClient.refreshSession(profile.refreshToken)
                if (refreshed != null) {
                    token = refreshed.first
                    profile = profile.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                    saveUserProfile(profile)
                    res = WorkspaceCloudSync.upsertStudyNote(token, userId, note)
                }
            }
            if (res.isSuccess) {
                dao.upsertStudyNote(note.copy(pendingSync = false))
                pushedCount++
            }
        }

        // Pull latest cloud rows and merge by newest updatedAtMillis
        val remoteRes = WorkspaceCloudSync.fetchStudyNotes(token)
        if (remoteRes.isFailure) {
            return@withContext remoteRes.map { pushedCount }
        }
        val remoteRows = remoteRes.getOrDefault(emptyList())
        val localById = dao.getAllStudyNotesIncludingDeletedSync().associateBy { it.id }
        for (remote in remoteRows) {
            val local = localById[remote.id]
            if (local == null || remote.updatedAtMillis >= local.updatedAtMillis) {
                if (remote.isDeleted && local != null && !local.pendingSync) {
                    dao.hardDeleteStudyNoteById(remote.id)
                } else {
                    // Always preserve strictly device-local media paths & private diary cross-links
                    val merged = remote.toEntity().copy(
                        photoPathsJson = local?.photoPathsJson ?: "[]",
                        attachmentPathsJson = local?.attachmentPathsJson ?: "[]",
                        linkedDiaryEntryIdsCsv = local?.linkedDiaryEntryIdsCsv ?: "",
                        lastAccessedAtMillis = maxOf(remote.lastAccessedAtMillis, local?.lastAccessedAtMillis ?: 0L)
                    )
                    dao.upsertStudyNote(merged)
                }
            }
        }
        Result.success(remoteRows.size)
    }

    // --- Phase 3: Personal Goals (Offline-first Room + Supabase RLS) ---

    suspend fun saveGoal(goal: PersonalGoalEntity): PersonalGoalEntity = withContext(Dispatchers.IO) {
        val updated = goal.copy(pendingSync = true, updatedAtMillis = System.currentTimeMillis())
        dao.upsertGoal(updated)
        syncGoals()
        updated
    }

    suspend fun deleteGoal(goalId: String) = withContext(Dispatchers.IO) {
        dao.softDeleteGoalById(goalId, System.currentTimeMillis())
        syncGoals()
    }

    suspend fun syncGoals(): Result<Int> = withContext(Dispatchers.IO) {
        var profile = getUserProfileSync() ?: return@withContext Result.success(0)
        var token = profile.accessToken
        val userId = profile.authUserId
        if (!profile.isLoggedIn || token.isBlank() || userId.isBlank() || !GrowthCloudSync.isConfigured) {
            return@withContext Result.success(0)
        }
        val pending = dao.getAllGoalsIncludingDeletedSync().filter { it.pendingSync }
        for (goal in pending) {
            var res = GrowthCloudSync.upsertGoal(token, userId, goal)
            if (res.isFailure && profile.refreshToken.isNotBlank()) {
                val refreshed = CloudSyncClient.refreshSession(profile.refreshToken)
                if (refreshed != null) {
                    token = refreshed.first
                    profile = profile.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                    saveUserProfile(profile)
                    res = GrowthCloudSync.upsertGoal(token, userId, goal)
                }
            }
            if (res.isSuccess) dao.upsertGoal(goal.copy(pendingSync = false))
        }
        val remoteRes = GrowthCloudSync.fetchGoals(token)
        if (remoteRes.isFailure) return@withContext remoteRes.map { pending.size }
        val remoteRows = remoteRes.getOrDefault(emptyList())
        val localById = dao.getAllGoalsIncludingDeletedSync().associateBy { it.id }
        for (remote in remoteRows) {
            val local = localById[remote.id]
            if (local == null || remote.updatedAtMillis >= local.updatedAtMillis) {
                if (remote.isDeleted && local != null && !local.pendingSync) {
                    dao.hardDeleteGoalById(remote.id)
                } else {
                    dao.upsertGoal(remote)
                }
            }
        }
        Result.success(remoteRows.size)
    }

    // --- Phase 3: Habit Tracker & Logs (Offline-first Room + Supabase RLS) ---

    suspend fun saveHabit(habit: HabitItemEntity): HabitItemEntity = withContext(Dispatchers.IO) {
        val updated = habit.copy(pendingSync = true, updatedAtMillis = System.currentTimeMillis())
        dao.upsertHabit(updated)
        syncHabitsAndLogs()
        updated
    }

    suspend fun deleteHabit(habitId: String) = withContext(Dispatchers.IO) {
        dao.softDeleteHabitById(habitId, System.currentTimeMillis())
        syncHabitsAndLogs()
    }

    suspend fun toggleHabitCompletionForToday(habitId: String): Boolean = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val todayKey = HabitStatsHelper.todayDateKey(now)
        val existing = dao.getActiveHabitLogForDate(habitId, todayKey)
        val nowCompleted = if (existing != null) {
            dao.softDeleteHabitLogById(existing.id, now)
            false
        } else {
            dao.upsertHabitLog(
                HabitLogEntity(
                    habitId = habitId,
                    dateKey = todayKey,
                    completedAtMillis = now,
                    dayOfWeek = HabitStatsHelper.isoDayOfWeek(now),
                    hourOfDay = HabitStatsHelper.hourOfDay(now),
                    pendingSync = true,
                    updatedAtMillis = now
                )
            )
            true
        }
        syncHabitsAndLogs()
        nowCompleted
    }

    suspend fun syncHabitsAndLogs(): Result<Int> = withContext(Dispatchers.IO) {
        var profile = getUserProfileSync() ?: return@withContext Result.success(0)
        var token = profile.accessToken
        val userId = profile.authUserId
        if (!profile.isLoggedIn || token.isBlank() || userId.isBlank() || !GrowthCloudSync.isConfigured) {
            return@withContext Result.success(0)
        }
        for (habit in dao.getAllHabitsIncludingDeletedSync().filter { it.pendingSync }) {
            var res = GrowthCloudSync.upsertHabit(token, userId, habit)
            if (res.isFailure && profile.refreshToken.isNotBlank()) {
                val refreshed = CloudSyncClient.refreshSession(profile.refreshToken)
                if (refreshed != null) {
                    token = refreshed.first
                    profile = profile.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                    saveUserProfile(profile)
                    res = GrowthCloudSync.upsertHabit(token, userId, habit)
                }
            }
            if (res.isSuccess) dao.upsertHabit(habit.copy(pendingSync = false))
        }
        for (log in dao.getAllHabitLogsIncludingDeletedSync().filter { it.pendingSync }) {
            val res = GrowthCloudSync.upsertHabitLog(token, userId, log)
            if (res.isSuccess) dao.upsertHabitLog(log.copy(pendingSync = false))
        }

        val remoteHabitsRes = GrowthCloudSync.fetchHabits(token)
        if (remoteHabitsRes.isFailure) return@withContext remoteHabitsRes.map { 0 }
        val localHabits = dao.getAllHabitsIncludingDeletedSync().associateBy { it.id }
        for (remote in remoteHabitsRes.getOrDefault(emptyList())) {
            val local = localHabits[remote.id]
            if (local == null || remote.updatedAtMillis >= local.updatedAtMillis) {
                if (remote.isDeleted && local != null && !local.pendingSync) {
                    dao.hardDeleteHabitById(remote.id)
                } else {
                    dao.upsertHabit(remote)
                }
            }
        }
        val remoteLogsRes = GrowthCloudSync.fetchHabitLogs(token)
        if (remoteLogsRes.isSuccess) {
            val localLogs = dao.getAllHabitLogsIncludingDeletedSync().associateBy { it.id }
            for (remote in remoteLogsRes.getOrDefault(emptyList())) {
                val local = localLogs[remote.id]
                if (local == null || remote.updatedAtMillis >= local.updatedAtMillis) {
                    if (remote.isDeleted && local != null && !local.pendingSync) {
                        dao.hardDeleteHabitLogById(remote.id)
                    } else {
                        dao.upsertHabitLog(remote)
                    }
                }
            }
        }
        Result.success(remoteHabitsRes.getOrDefault(emptyList()).size)
    }

    // --- Phase 3: Personal Diary (strictly device-only, NEVER synced) ---

    suspend fun saveDiaryEntry(entry: DiaryEntryEntity) = withContext(Dispatchers.IO) {
        val existing = dao.getDiaryEntryById(entry.id)
        if (existing != null) {
            val oldPhotos = com.example.media.LocalMediaStore.decodeStringList(existing.photoPathsJson, existing.photoPath).toSet()
            val newPhotos = com.example.media.LocalMediaStore.decodeStringList(entry.photoPathsJson, entry.photoPath).toSet()
            (oldPhotos - newPhotos).forEach { DiaryLockManager.deleteOwnedDiaryPhoto(context, it) }

            val oldAtts = com.example.media.LocalMediaStore.decodeAttachments(existing.attachmentPathsJson).map { it.path }.toSet()
            val newAtts = com.example.media.LocalMediaStore.decodeAttachments(entry.attachmentPathsJson).map { it.path }.toSet()
            (oldAtts - newAtts).forEach {
                com.example.media.LocalMediaStore.deleteOwnedFile(
                    context,
                    com.example.media.LocalMediaStore.DIR_DIARY_ATTACHMENTS,
                    it
                )
            }
        }
        dao.upsertDiaryEntry(entry.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun deleteDiaryEntry(entry: DiaryEntryEntity) = withContext(Dispatchers.IO) {
        com.example.media.LocalMediaStore.decodeStringList(entry.photoPathsJson, entry.photoPath).forEach {
            DiaryLockManager.deleteOwnedDiaryPhoto(context, it)
        }
        com.example.media.LocalMediaStore.decodeAttachments(entry.attachmentPathsJson).forEach {
            com.example.media.LocalMediaStore.deleteOwnedFile(
                context,
                com.example.media.LocalMediaStore.DIR_DIARY_ATTACHMENTS,
                it.path
            )
        }
        dao.deleteDiaryEntryById(entry.id)
    }

    // --- Phase 4: On-Device Smart Companion Preferences ---

    suspend fun saveSmartPreferences(prefs: SmartPreferenceEntity) = withContext(Dispatchers.IO) {
        dao.saveSmartPreferences(prefs)
        if (prefs.smartNotificationsEnabled) {
            SmartDailyWorker.schedule(context)
        } else {
            SmartDailyWorker.cancel(context)
        }
    }

    suspend fun dismissSmartSuggestion(
        suggestionId: String,
        cooldownMillis: Long = 12L * 3_600_000L
    ) = withContext(Dispatchers.IO) {
        if (suggestionId.isBlank()) return@withContext
        val current = dao.getSmartPreferencesSync() ?: SmartPreferenceEntity()
        val now = System.currentTimeMillis()
        val map = SmartCompanionEngine.decodeCooldowns(current.dismissedCooldownsJson)
            .filterValues { it > now }
            .toMutableMap()
        map[suggestionId] = now + cooldownMillis
        dao.saveSmartPreferences(current.copy(dismissedCooldownsJson = SmartCompanionEngine.encodeCooldowns(map)))
    }

    // --- Phase 4: Achievements, XP Ledger & Streak Freeze Bonuses ---

    suspend fun evaluateAndPersistAchievements(
        streakState: AppStreakState,
        focusSessions: List<FocusSessionEntity>,
        habitLogs: List<HabitLogEntity>,
        goals: List<PersonalGoalEntity>,
        notes: List<StudyNoteEntity>,
        libraryDocs: List<LibraryDocumentEntity>
    ): AchievementOverview = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val todayKey = HabitStatsHelper.todayDateKey(now)
        val storedList = dao.getAllAchievementsSync()
        val storedMap = storedList.associateBy { it.badgeId }
        val xpEvents = dao.getAllXpEventsSync()
        val bonusXp = xpEvents
            .filter { it.sourceType != "BADGE" }
            .sumOf { it.xpAmount }

        val overview = AchievementEngine.evaluate(
            streak = streakState,
            focusSessions = focusSessions,
            habitLogs = habitLogs,
            goals = goals,
            notes = notes,
            libraryDocs = libraryDocs,
            storedStates = storedMap,
            bonusXpEventsTotal = bonusXp
        )

        val profile = getUserProfileSync()
        val userKey = profile?.authUserId?.ifBlank { "guest" } ?: "guest"
        var changed = false

        for (eval in overview.badges) {
            val prev = storedMap[eval.definition.id]
            val wasUnlocked = prev != null && prev.unlockedAtMillis > 0L
            if (eval.isUnlocked && !wasUnlocked) {
                dao.upsertAchievement(
                    AchievementStateEntity(
                        badgeId = eval.definition.id,
                        unlockedAtMillis = now,
                        progressValue = eval.currentValue,
                        pendingSync = true,
                        updatedAtMillis = now
                    )
                )
                dao.insertXpEventIgnore(
                    XpEventEntity(
                        id = "badge_${eval.definition.id}",
                        sourceType = "BADGE",
                        sourceKey = eval.definition.id,
                        xpAmount = eval.definition.xpReward,
                        dateKey = todayKey,
                        createdAtMillis = now,
                        pendingSync = true
                    )
                )
                if (eval.definition.grantsFreezeBonus) {
                    AppStreakPrefs.grantBonusFreeze(context, userKey)
                }
                changed = true
            } else if (prev == null || prev.progressValue != eval.currentValue) {
                dao.upsertAchievement(
                    AchievementStateEntity(
                        badgeId = eval.definition.id,
                        unlockedAtMillis = prev?.unlockedAtMillis ?: 0L,
                        progressValue = eval.currentValue,
                        pendingSync = wasUnlocked && (prev?.pendingSync == true),
                        updatedAtMillis = now
                    )
                )
            }
        }

        if (changed) {
            syncAchievementsAndXp()
        }
        overview
    }

    suspend fun syncAchievementsAndXp(): Result<Int> = withContext(Dispatchers.IO) {
        var profile = getUserProfileSync() ?: return@withContext Result.success(0)
        var token = profile.accessToken
        val userId = profile.authUserId
        if (!profile.isLoggedIn || token.isBlank() || userId.isBlank() || !ProgressCloudSync.isConfigured) {
            return@withContext Result.success(0)
        }

        for (state in dao.getAllAchievementsSync().filter { it.pendingSync }) {
            var res = ProgressCloudSync.upsertAchievement(token, userId, state)
            if (res.isFailure && profile.refreshToken.isNotBlank()) {
                val refreshed = CloudSyncClient.refreshSession(profile.refreshToken)
                if (refreshed != null) {
                    token = refreshed.first
                    profile = profile.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                    saveUserProfile(profile)
                    res = ProgressCloudSync.upsertAchievement(token, userId, state)
                }
            }
            if (res.isSuccess) {
                dao.upsertAchievement(state.copy(pendingSync = false))
            }
        }

        for (event in dao.getAllXpEventsSync().filter { it.pendingSync }) {
            var res = ProgressCloudSync.upsertXpEvent(token, userId, event)
            if (res.isFailure && profile.refreshToken.isNotBlank()) {
                val refreshed = CloudSyncClient.refreshSession(profile.refreshToken)
                if (refreshed != null) {
                    token = refreshed.first
                    profile = profile.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                    saveUserProfile(profile)
                    res = ProgressCloudSync.upsertXpEvent(token, userId, event)
                }
            }
            if (res.isSuccess) {
                dao.upsertXpEvent(event.copy(pendingSync = false))
            }
        }

        val remoteRes = ProgressCloudSync.fetchAchievements(token)
        if (remoteRes.isFailure) return@withContext remoteRes.map { 0 }
        val localById = dao.getAllAchievementsSync().associateBy { it.badgeId }
        val remoteRows = remoteRes.getOrDefault(emptyList())
        for (remote in remoteRows) {
            val local = localById[remote.badgeId]
            if (local == null || remote.updatedAtMillis >= local.updatedAtMillis) {
                val mergedUnlock = maxOf(local?.unlockedAtMillis ?: 0L, remote.unlockedAtMillis)
                val mergedProgress = maxOf(local?.progressValue ?: 0, remote.progressValue)
                dao.upsertAchievement(
                    remote.copy(
                        unlockedAtMillis = mergedUnlock,
                        progressValue = mergedProgress,
                        pendingSync = false
                    )
                )
            }
        }
        Result.success(remoteRows.size)
    }
}



