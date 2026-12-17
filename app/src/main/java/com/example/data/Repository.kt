package com.example.data

import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.cloud.CloudAuthResult
import com.example.cloud.CloudSyncClient
import com.example.cloud.CloudVersionInfo
import com.example.data.dao.AppDao
import com.example.data.model.*
import com.example.i18n.LanguagePrefs
import com.example.i18n.stringsFor
import com.example.notification.AlarmScheduler
import com.example.notification.NotificationHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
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
    }

    // --- Profile, Catalog & Announcements ---
    val userProfile: Flow<UserProfile?> = dao.getUserProfile()
    val allPrograms: Flow<List<ProgramEntity>> = dao.getAllActivePrograms()
    val allLectureCheckIns: Flow<List<LectureCheckInEntity>> = dao.getAllLectureCheckIns()
    val allRoutineLogs: Flow<List<RoutineLogEntity>> = dao.getAllRoutineLogs()
    val allFocusSessions: Flow<List<FocusSessionEntity>> = dao.getAllFocusSessions()
    val activeAnnouncements: Flow<List<AnnouncementEntity>> =
        dao.getActiveAnnouncements(System.currentTimeMillis())

    suspend fun getUserProfileSync(): UserProfile? = dao.getUserProfileSync()

    suspend fun saveUserProfile(profile: UserProfile) {
        LanguagePrefs.setLanguage(context, profile.language)
        dao.saveUserProfile(profile)
    }

    suspend fun updateLanguage(languageCode: String) = withContext(Dispatchers.IO) {
        val normalized = if (languageCode == "sw") "sw" else "en"
        LanguagePrefs.setLanguage(context, normalized)
        val current = dao.getUserProfileSync() ?: UserProfile()
        dao.saveUserProfile(current.copy(language = normalized))
        AlarmScheduler.rescheduleAll(context)
    }

    suspend fun ensureAndRefreshProgramsCatalog() = withContext(Dispatchers.IO) {
        val localBundled = UniversityTimetablesCatalog.getPrograms(context)
        val currentDb = dao.getAllActiveProgramsSync()
        if (currentDb.size < localBundled.size || currentDb.any { it.stream.equals("CE 2", ignoreCase = true) }) {
            dao.replacePrograms(localBundled)
        }
        val token = dao.getUserProfileSync()?.accessToken?.takeIf { it.isNotBlank() }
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
                val currentLocal = dao.getUserProfileSync() ?: UserProfile()
                if (currentLocal.authUserId.isNotBlank() && currentLocal.authUserId != cloudProfile.userId) {
                    dao.clearSyncedRoutines()
                }
                val sameUser = currentLocal.authUserId.isNotBlank() && currentLocal.authUserId == cloudProfile.userId
                val resolvedGraceEnds = PlanEntitlementHelper.resolveGraceEndsAtMillis(
                    cloudGraceEndsAtMillis = cloudProfile.graceEndsAtMillis,
                    createdAtMillis = com.example.cloud.ReviewOutreachHelper.parseIsoToEpochMillis(cloudProfile.createdAtIso),
                    existingLocalGraceEndsAtMillis = if (sameUser) currentLocal.graceEndsAtMillis else 0L
                )
                dao.saveUserProfile(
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
                val currentLocal = dao.getUserProfileSync() ?: UserProfile()
                if (currentLocal.authUserId.isNotBlank() && currentLocal.authUserId != cloudProfile.userId) {
                    dao.clearSyncedRoutines()
                }
                val sameUser = currentLocal.authUserId.isNotBlank() && currentLocal.authUserId == cloudProfile.userId
                val resolvedGraceEnds = PlanEntitlementHelper.resolveGraceEndsAtMillis(
                    cloudGraceEndsAtMillis = cloudProfile.graceEndsAtMillis,
                    createdAtMillis = com.example.cloud.ReviewOutreachHelper.parseIsoToEpochMillis(cloudProfile.createdAtIso),
                    existingLocalGraceEndsAtMillis = if (sameUser) currentLocal.graceEndsAtMillis else 0L
                )
                dao.saveUserProfile(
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
        val current = dao.getUserProfileSync() ?: return@withContext false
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
        dao.saveUserProfile(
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
        val current = dao.getUserProfileSync() ?: UserProfile()
        dao.saveUserProfile(
            current.copy(
                isLoggedIn = false,
                accessToken = "",
                refreshToken = ""
            )
        )
    }

    /**
     * Permanently deletes the signed-in student's cloud account (`delete_my_account` RPC)
     * and wipes all local scheduled alarms, notifications, files, preferences, and Room records.
     */
    suspend fun deleteAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        var current = dao.getUserProfileSync() ?: return@withContext Result.failure(
            Exception("No active account found.")
        )
        var token = current.accessToken
        if (token.isBlank() && current.refreshToken.isNotBlank()) {
            val refreshed = CloudSyncClient.refreshSession(current.refreshToken)
            if (refreshed != null) {
                token = refreshed.first
                current = current.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                dao.saveUserProfile(current)
            }
        }

        var cloudResult = CloudSyncClient.deleteMyAccount(token)
        if (cloudResult.isFailure && current.refreshToken.isNotBlank()) {
            val refreshed = CloudSyncClient.refreshSession(current.refreshToken)
            if (refreshed != null) {
                token = refreshed.first
                current = current.copy(accessToken = refreshed.first, refreshToken = refreshed.second)
                dao.saveUserProfile(current)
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

        dao.clearAllTimetableItems()
        dao.clearAllAssignments()
        dao.clearAllSessionCompletions()
        dao.clearAllRoutineItems()
        dao.clearAllRoutineLogs()
        dao.clearAllFocusSessions()
        dao.clearAllReminders()
        dao.clearAllLectureCheckIns()
        dao.clearAllAnnouncements()
        dao.saveUserProfile(UserProfile(id = 1, language = current.language))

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

        val currentProfile = dao.getUserProfileSync()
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

        if (remoteRequestsSuspension) {
            applyOfficialTimetableSync(emptyList())
            dao.clearOfficialSyncedAssignments()
            AlarmScheduler.rescheduleAll(context)
            val university = currentProfile?.university.orEmpty()
            if (FreeVenuesFinder.isSupportedForUniversity(university)) {
                FreeVenuesFinder.clearCachedIfmTimetables(context)
            }
            val placeholderMsg = cloudRows?.firstOrNull { !it.isUsableClassRow() }?.courseName?.trim().orEmpty()
            val resolvedSuspensionMessage = versionInfo?.suspensionMessage?.trim().orEmpty()
                .ifBlank { placeholderMsg }
                .ifBlank { stringsFor(lang).timetableSuspendedDefaultBody }
            val baseProfile = currentProfile ?: UserProfile()
            dao.saveUserProfile(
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
            dao.saveUserProfile(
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
        if (currentProfile?.isTimetableSuspended == true) {
            // Stay locked & wiped offline until remote cloud explicitly restores an active timetable
            applyOfficialTimetableSync(emptyList())
            dao.clearOfficialSyncedAssignments()
            AlarmScheduler.rescheduleAll(context)
            if (FreeVenuesFinder.isSupportedForUniversity(currentProfile.university)) {
                FreeVenuesFinder.clearCachedIfmTimetables(context)
            }
            if (currentProfile.stream != resolvedStream || currentProfile.groupName != resolvedGroup) {
                dao.saveUserProfile(currentProfile.copy(stream = resolvedStream, groupName = resolvedGroup))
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
                dao.saveUserProfile(currentProfile.copy(stream = resolvedStream, groupName = resolvedGroup))
            }
            return@withContext true
        }

        val fallbackItems = UniversityTimetablesCatalog.getTimetableFor(context, resolvedStream, resolvedGroup)
        if (fallbackItems.isEmpty()) return@withContext false

        applyOfficialTimetableSync(fallbackItems)
        if (currentProfile != null) {
            dao.saveUserProfile(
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
            val profile = dao.getUserProfileSync()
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
        val profile = dao.getUserProfileSync() ?: return@withContext false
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
        val profile = dao.getUserProfileSync() ?: return@withContext false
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

    private fun shouldResyncVersion(profile: UserProfile, info: CloudVersionInfo): Boolean {
        return info.version > profile.lastSyncedVersion ||
            info.isSuspended != profile.isTimetableSuspended ||
            info.officialTestsEnabled != profile.officialTestsEnabled ||
            (info.isSuspended && info.suspensionMessage.isNotBlank() && info.suspensionMessage != profile.timetableSuspensionMessage)
    }

    /**
     * Refreshes the dynamic programmes catalog & checks remote timetable/app version metadata
     * for both signed-in accounts and guest users.
     */
    suspend fun checkForRemoteUpdates(notifyOnUpdate: Boolean = true): CloudVersionInfo? = withContext(Dispatchers.IO) {
        ensureAndRefreshProgramsCatalog()
        val profile = dao.getUserProfileSync() ?: return@withContext CloudSyncClient.loadCachedVersionInfo(context)
        val effectiveStream = UniversityTimetablesCatalog.normalizeLegacyStream(profile.stream)
        val effectiveGroup = UniversityTimetablesCatalog.normalizeLegacyGroup(effectiveStream, profile.groupName)
        val streamMigrated = effectiveStream != profile.stream || effectiveGroup != profile.groupName
        if (streamMigrated) {
            dao.saveUserProfile(profile.copy(stream = effectiveStream, groupName = effectiveGroup))
        }

        if (!profile.isLoggedIn) {
            syncAnnouncements(notifyOnNewUnread = notifyOnUpdate)
            val publicVersion = CloudSyncClient.fetchVersionInfo(effectiveStream, null)
            if (publicVersion != null) {
                CloudSyncClient.cacheVersionInfo(context, publicVersion)
                if (profile.graceEndsAtMillis <= 0L || profile.billingEnabled != publicVersion.billingEnabled) {
                    val latest = dao.getUserProfileSync() ?: profile
                    val resolvedGrace = if (latest.graceEndsAtMillis > 0L) {
                        latest.graceEndsAtMillis
                    } else {
                        PlanEntitlementHelper.resolveGraceEndsAtMillis(
                            createdAtMillis = latest.termsAcceptedAtMillis.takeIf { it > 0L }
                        )
                    }
                    dao.saveUserProfile(
                        latest.copy(
                            graceEndsAtMillis = resolvedGrace,
                            billingEnabled = publicVersion.billingEnabled
                        )
                    )
                }
                if (streamMigrated || shouldResyncVersion(profile, publicVersion)) {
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
                        dao.saveUserProfile(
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
        val latestSignedIn = dao.getUserProfileSync() ?: profile
        if (latestSignedIn.graceEndsAtMillis <= 0L || latestSignedIn.billingEnabled != versionInfo.billingEnabled) {
            val resolvedGrace = if (latestSignedIn.graceEndsAtMillis > 0L) {
                latestSignedIn.graceEndsAtMillis
            } else {
                PlanEntitlementHelper.resolveGraceEndsAtMillis(
                    createdAtMillis = latestSignedIn.termsAcceptedAtMillis.takeIf { it > 0L }
                )
            }
            dao.saveUserProfile(
                latestSignedIn.copy(
                    graceEndsAtMillis = resolvedGrace,
                    billingEnabled = versionInfo.billingEnabled
                )
            )
        }

        if (streamMigrated || shouldResyncVersion(profile, versionInfo)) {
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
        val profile = dao.getUserProfileSync() ?: return@withContext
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
        val profile = dao.getUserProfileSync()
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
        val profile = dao.getUserProfileSync()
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
        val profile = dao.getUserProfileSync()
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
        val profile = dao.getUserProfileSync() ?: return
        if (!profile.isLoggedIn || profile.authUserId.isBlank() || profile.accessToken.isBlank()) return
        var token = profile.accessToken
        var ok = CloudSyncClient.upsertUserRoutine(token, profile.authUserId, item)
        if (!ok && profile.refreshToken.isNotBlank()) {
            val refreshed = CloudSyncClient.refreshSession(profile.refreshToken)
            if (refreshed != null) {
                token = refreshed.first
                dao.saveUserProfile(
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
        val profile = dao.getUserProfileSync() ?: return@withContext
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
                    dao.saveUserProfile(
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
        dao.deleteReminder(item)
        AlarmScheduler.rescheduleAll(context)
    }

    // --- Academic Settings ---
    val academicSettings: Flow<AcademicNotificationSettings?> = dao.getAcademicSettings()

    suspend fun saveAcademicSettings(settings: AcademicNotificationSettings) {
        dao.saveAcademicSettings(settings)
        AlarmScheduler.rescheduleAll(context)
    }

    // --- Local Backup & Export (JSON) ---
    suspend fun exportDataToJson(): String = withContext(Dispatchers.IO) {
        val profile = dao.getUserProfileSync() ?: UserProfile()
        val timetables = dao.getAllTimetableItemsSync()
        val assignments = dao.getAllAssignmentsSync()
        val settings = dao.getAcademicSettingsSync() ?: AcademicNotificationSettings()

        val root = JSONObject().apply {
            put("version", 4)
            put("timestamp", System.currentTimeMillis())
            put("profile", JSONObject().apply {
                put("name", profile.name)
                put("university", profile.university)
                put("campus", profile.campus)
                put("course", profile.course)
                put("yearLevel", profile.yearLevel)
                put("stream", profile.stream)
                put("groupName", profile.groupName)
                put("themeMode", profile.themeMode)
                put("reducedMotion", profile.reducedMotion)
                put("defaultSoundKey", profile.defaultSoundKey)
            })
            val tArray = JSONArray()
            timetables.forEach { item ->
                tArray.put(JSONObject().apply {
                    put("stream", item.stream)
                    put("groupName", item.groupName)
                    put("dayOfWeek", item.dayOfWeek)
                    put("startTime", item.startTime)
                    put("endTime", item.endTime)
                    put("type", item.type)
                    put("courseCode", item.courseCode)
                    put("courseName", item.courseName)
                    put("room", item.room)
                    put("lecturer", item.lecturer)
                    put("colorHex", item.colorHex)
                })
            }
            put("timetables", tArray)
            val aArray = JSONArray()
            assignments.forEach { a ->
                aArray.put(JSONObject().apply {
                    put("title", a.title)
                    put("courseCode", a.courseCode)
                    put("courseName", a.courseName)
                    put("lecturer", a.lecturer)
                    put("dueDateTimeMillis", a.dueDateTimeMillis)
                    put("notes", a.notes)
                    put("isCompleted", a.isCompleted)
                })
            }
            put("assignments", aArray)
            put("settings", JSONObject().apply {
                put("autoEnabled", settings.autoAcademicNotificationsEnabled)
                put("notifyPrevEvening", settings.notifyPreviousEvening)
                put("notifyDayMorning", settings.notifyDayMorning)
                put("notify1Hour", settings.notifyOneHourBefore)
                put("notify30Min", settings.notifyThirtyMinBefore)
                put("notifyAtStart", settings.notifyAtStartTime)
                put("notifyAfterLectureEnd", settings.notifyAfterLectureEnd)
            })
        }
        root.toString(2)
    }

    // --- Daily App Visit Streak & Cloud Sync ---
    suspend fun recordAndSyncDailyAppVisit(): StreakVisitOutcome? = withContext(Dispatchers.IO) {
        val profile = dao.getUserProfileSync() ?: return@withContext null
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
                    dao.saveUserProfile(currentProfile)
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
                    dao.saveUserProfile(currentProfile)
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
}

