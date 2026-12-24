package com.example.cloud

import android.content.Context
import com.example.BuildConfig
import com.example.data.AllowedVenue
import com.example.data.AppReleaseNote
import com.example.data.AppStreakState
import com.example.data.CatalogTimetableEntry
import com.example.data.FreeVenueSession
import com.example.data.FreeVenuesFinder
import com.example.data.UniversityTimetablesCatalog
import com.example.data.VenueCategory
import com.example.data.model.AnnouncementEntity
import com.example.data.model.ProgramEntity
import com.example.data.model.RoutineItem
import com.example.data.model.TimetableItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class CloudAppStreakSnapshot(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val totalVisitDays: Int = 0,
    val freezeCount: Int = 0,
    val lastVisitDate: String = "",
    val visitedDatesCsv: String = "",
    val frozenDatesCsv: String = ""
)

data class CloudUserProfile(
    val userId: String,
    val email: String,
    val phoneNumber: String = "",
    val termsAcceptedAtMillis: Long = 0L,
    val fullName: String,
    val university: String,
    val campus: String,
    val course: String,
    val yearLevel: Int,
    val stream: String,
    val groupName: String,
    val role: String,
    val accessToken: String,
    val refreshToken: String,
    val appStreak: CloudAppStreakSnapshot? = null,
    val graceEndsAtMillis: Long = 0L,
    val planTier: String = "GRACE",
    val createdAtIso: String = ""
)

data class CloudRoutineRow(
    val id: String,
    val title: String,
    val category: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val priority: String,
    val soundKey: String,
    val isCompleted: Boolean,
    val isDeleted: Boolean,
    val updatedAtMillis: Long,
    val daysCsv: String = "1,2,3,4,5,6,7",
    val lastCompletedDate: String = ""
) {
    fun toRoutineItem(existingLocalId: Long = 0L): RoutineItem = RoutineItem(
        id = existingLocalId,
        title = title,
        category = category,
        dayOfWeek = dayOfWeek,
        startTime = startTime,
        endTime = endTime,
        isCompleted = isCompleted,
        priority = priority,
        soundKey = soundKey,
        syncId = id,
        isDeleted = isDeleted,
        pendingSync = false,
        updatedAtMillis = updatedAtMillis,
        daysCsv = daysCsv.ifBlank { "1,2,3,4,5,6,7" },
        lastCompletedDate = lastCompletedDate
    )
}

data class CloudVersionInfo(
    val stream: String,
    val version: Int,
    val changeSummary: String,
    val minAppVersion: Int,
    val latestAppVersion: Int,
    val updateUrl: String,
    val isSuspended: Boolean = false,
    val suspensionMessage: String = "",
    val officialTestsEnabled: Boolean = true,
    val billingEnabled: Boolean = false
)

data class IfmReleaseMeta(
    val activeNonSuspendedStreams: List<String>,
    val allSuspended: Boolean,
    val venues: List<AllowedVenue>,
    val fingerprint: String
)

data class CloudTimetableRow(
    val id: Long,
    val stream: String,
    val groupName: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val type: String,
    val courseCode: String,
    val courseName: String,
    val room: String,
    val lecturer: String,
    val colorHex: String,
    val sessionDate: String = "",
    val isLegacyNotice: Boolean = false
) {
    fun isUsableClassRow(): Boolean =
        !isLegacyNotice &&
            dayOfWeek in 1..7 &&
            !courseCode.equals("SUSPENDED", ignoreCase = true)

    fun toTimetableItem(): TimetableItem = TimetableItem(
        stream = stream,
        groupName = groupName,
        dayOfWeek = dayOfWeek,
        startTime = startTime,
        endTime = endTime,
        type = type,
        courseCode = courseCode,
        courseName = courseName,
        room = room,
        lecturer = lecturer,
        colorHex = colorHex,
        isEnabled = true,
        isOfficialSynced = true
    )

    fun toFreeVenueSession(): FreeVenueSession = FreeVenueSession(
        stream = stream,
        groupName = groupName,
        dayOfWeek = dayOfWeek,
        startTime = startTime,
        endTime = endTime,
        type = type,
        courseCode = courseCode,
        courseName = courseName,
        room = room,
        sessionDate = sessionDate
    )
}

sealed class CloudAuthResult {
    data class Success(val profile: CloudUserProfile) : CloudAuthResult()
    data class EmailConfirmationRequired(val message: String) : CloudAuthResult()
    data class Error(val message: String) : CloudAuthResult()
}

data class CloudAnnouncementRow(
    val id: String,
    val title: String,
    val message: String,
    val priority: String,
    val targetUniversity: String,
    val targetStream: String,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
    val isActive: Boolean = true
) {
    fun matchesUser(university: String, stream: String): Boolean {
        val uniMatch = targetUniversity.equals("ALL", ignoreCase = true) ||
            targetUniversity.equals(university, ignoreCase = true)
        val streamMatch = CloudSyncClient.matchesTargetStream(targetStream, stream)
        return uniMatch && streamMatch
    }

    fun toEntity(isRead: Boolean = false): AnnouncementEntity = AnnouncementEntity(
        id = id,
        title = title,
        message = message,
        priority = priority,
        targetUniversity = targetUniversity,
        targetStream = targetStream,
        createdAtMillis = createdAtMillis,
        expiresAtMillis = expiresAtMillis,
        isRead = isRead
    )
}

data class CloudActiveUserRow(
    val id: String,
    val fullName: String,
    val university: String,
    val campus: String,
    val course: String,
    val yearLevel: Int,
    val stream: String,
    val groupName: String,
    val phoneNumber: String,
    val email: String,
    val contactType: String,
    val contactValue: String,
    val role: String,
    val createdAt: String,
    val lastSignInAt: String,
    val updatedAt: String
)

data class CloudPhoneReviewUser(
    val id: String,
    val fullName: String,
    val university: String,
    val campus: String,
    val course: String,
    val yearLevel: Int,
    val stream: String,
    val groupName: String,
    val phoneNumber: String,
    val contactType: String,
    val createdAt: String,
    val lastSignInAt: String,
    val reviewMonth: String,
    val isContactedThisMonth: Boolean,
    val channel: String,
    val messagePreview: String,
    val sentimentTag: String,
    val adminNote: String,
    val contactedAt: String,
    val optedOut: Boolean,
    val totalMonthsContacted: Int,
    val lastContactedAt: String,
    val previousSentimentTag: String,
    val previousAdminNote: String
)

data class CloudFeedbackMessageRow(
    val id: String,
    val message: String,
    val category: String,
    val university: String,
    val stream: String,
    val appVersion: String,
    val status: String,
    val adminReplyNote: String,
    val createdAtMillis: Long
)

data class CloudPasswordResetRequestRow(
    val id: String,
    val phoneNumber: String,
    val whatsappNumber: String = "",
    val fullNameHint: String,
    val universityHint: String,
    val note: String,
    val status: String,
    val adminNote: String,
    val createdAtMillis: Long,
    val resolvedAtMillis: Long?
) {
    val effectiveWhatsAppPhone: String
        get() = whatsappNumber.trim().ifBlank { phoneNumber.trim() }
}

class PhoneNotRegisteredException(message: String) : Exception(message)

object CloudSyncClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    const val APP_VERSION_HEADER = "X-App-Version"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(attachAppVersionHeader(chain.request()))
            }
            .build()
    }

    internal fun attachAppVersionHeader(request: Request): Request {
        return request.newBuilder()
            .header(APP_VERSION_HEADER, BuildConfig.VERSION_CODE.toString())
            .build()
    }

    private val baseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    private val apiKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    fun isConfigured(): Boolean {
        return baseUrl.startsWith("https://") &&
            !baseUrl.contains("YOUR_PROJECT_REF") &&
            apiKey.isNotEmpty() &&
            !apiKey.contains("YOUR_SUPABASE_ANON_KEY")
    }

    fun matchesTargetStream(targetStream: String, userStream: String?): Boolean {
        val targets = targetStream
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (targets.isEmpty() || targets.any { it.equals("ALL", ignoreCase = true) }) {
            return true
        }
        val normalizedUser = userStream?.trim().orEmpty()
        if (normalizedUser.isEmpty()) return true
        return targets.any { it.equals(normalizedUser, ignoreCase = true) }
    }

    /**
     * Executes a GET on public-read Supabase PostgREST endpoints.
     * If an expired/invalid user JWT returns non-2xx, immediately retries using only `apikey`
     * so public catalogs, version checks, app_releases, and announcements never silently fail.
     */
    private fun executePublicGet(
        url: String,
        accessToken: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): String? {
        val result = executePublicGetWithStatus(url, accessToken, extraHeaders) ?: return null
        return if (result.first in 200..299) result.second else null
    }

    private fun executePublicGetWithStatus(
        url: String,
        accessToken: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): Pair<Int, String>? {
        if (!accessToken.isNullOrBlank()) {
            val authBuilder = Request.Builder()
                .url(url)
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
            extraHeaders.forEach { (k, v) -> authBuilder.addHeader(k, v) }
            client.newCall(authBuilder.get().build()).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 416) {
                    return resp.code to resp.body?.string().orEmpty()
                }
            }
        }
        val anonBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
        extraHeaders.forEach { (k, v) -> anonBuilder.addHeader(k, v) }
        client.newCall(anonBuilder.get().build()).execute().use { resp ->
            return resp.code to resp.body?.string().orEmpty()
        }
    }

    private const val PREFS_UPDATES_CACHE = "app_updates_cache"
    private const val KEY_CACHED_RELEASES = "cached_app_releases_json"
    private const val KEY_CACHED_VERSION_INFO = "cached_version_info_json"

    fun cacheAppReleases(context: Context, releases: List<AppReleaseNote>) {
        try {
            val arr = JSONArray()
            releases.forEach { r ->
                arr.put(JSONObject().apply {
                    put("version_code", r.versionCode)
                    put("version_name", r.versionName)
                    put("title", r.title)
                    put("changes_summary", r.changesSummary)
                    put("released_at", r.releasedAt)
                    put("download_url", r.downloadUrl)
                })
            }
            context.applicationContext
                .getSharedPreferences(PREFS_UPDATES_CACHE, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CACHED_RELEASES, arr.toString())
                .apply()
        } catch (_: Exception) {
        }
    }

    fun loadCachedAppReleases(context: Context): List<AppReleaseNote> {
        return try {
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_UPDATES_CACHE, Context.MODE_PRIVATE)
                .getString(KEY_CACHED_RELEASES, null)
                ?: return emptyList()
            val arr = JSONArray(raw)
            val list = ArrayList<AppReleaseNote>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val code = obj.optInt("version_code", 0)
                val name = obj.optString("version_name", "").trim()
                if (code > 0 && name.isNotEmpty()) {
                    list.add(
                        AppReleaseNote(
                            versionCode = code,
                            versionName = name,
                            title = obj.optString("title", "Update v$name"),
                            changesSummary = obj.optString("changes_summary", ""),
                            releasedAt = obj.optString("released_at", ""),
                            downloadUrl = obj.optString("download_url", "")
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun cacheVersionInfo(context: Context, info: CloudVersionInfo) {
        try {
            val obj = JSONObject().apply {
                put("stream", info.stream)
                put("version", info.version)
                put("change_summary", info.changeSummary)
                put("min_app_version", info.minAppVersion)
                put("latest_app_version", info.latestAppVersion)
                put("update_url", info.updateUrl)
                put("is_suspended", info.isSuspended)
                put("suspension_message", info.suspensionMessage)
                put("official_tests_enabled", info.officialTestsEnabled)
                put("billing_enabled", info.billingEnabled)
            }
            context.applicationContext
                .getSharedPreferences(PREFS_UPDATES_CACHE, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CACHED_VERSION_INFO, obj.toString())
                .apply()
        } catch (_: Exception) {
        }
    }

    fun loadCachedVersionInfo(context: Context): CloudVersionInfo? {
        return try {
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_UPDATES_CACHE, Context.MODE_PRIVATE)
                .getString(KEY_CACHED_VERSION_INFO, null)
                ?: return null
            val obj = JSONObject(raw)
            CloudVersionInfo(
                stream = obj.optString("stream", ""),
                version = obj.optInt("version", 1),
                changeSummary = obj.optString("change_summary", ""),
                minAppVersion = obj.optInt("min_app_version", 1),
                latestAppVersion = obj.optInt("latest_app_version", 1),
                updateUrl = obj.optString("update_url", ""),
                isSuspended = obj.optBoolean("is_suspended", false),
                suspensionMessage = obj.optString("suspension_message", ""),
                officialTestsEnabled = obj.optBoolean("official_tests_enabled", true),
                billingEnabled = obj.optBoolean("billing_enabled", false)
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Registers a new student account using their phone number (no SMS OTP required)
     * and records Terms & Privacy acceptance + chosen academic programme & group.
     */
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
    ): CloudAuthResult = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext CloudAuthResult.Error(
                "Cloud sync service is not configured yet. Please try again later."
            )
        }
        val normalizedPhone = PhoneAuthHelper.normalizeTanzanianMobile(phoneNumber)
            ?: return@withContext CloudAuthResult.Error(
                PhoneAuthHelper.tanzanianMobileValidationError(phoneNumber, isSw = false)
                    ?: "Only Tanzanian mobile numbers (+255 6/7) are allowed for registration."
            )
        val authEmail = PhoneAuthHelper.toAuthEmail(normalizedPhone)
        try {
            val payload = JSONObject().apply {
                put("email", authEmail)
                put("password", password)
                put("data", JSONObject().apply {
                    put("full_name", fullName.trim())
                    put("phone_number", normalizedPhone)
                    put("terms_accepted_at_millis", termsAcceptedAtMillis)
                    put("university", university)
                    put("campus", campus)
                    put("course", course)
                    put("year_level", yearLevel)
                    put("stream", stream)
                    put("group_name", groupName)
                })
            }

            val req = Request.Builder()
                .url("$baseUrl/auth/v1/signup")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = parseFriendlyError(
                        bodyStr,
                        "Could not create account. Please check your phone number and password.",
                        isPhoneFlow = true
                    )
                    return@withContext CloudAuthResult.Error(msg)
                }

                val json = JSONObject(bodyStr)
                val accessToken = json.optString("access_token", "")
                val refreshToken = json.optString("refresh_token", "")
                val userObj = json.optJSONObject("user") ?: json
                val userId = userObj.optString("id", "")

                if (accessToken.isEmpty() || userId.isEmpty()) {
                    return@withContext CloudAuthResult.EmailConfirmationRequired(
                        "Account created for $normalizedPhone! If sign-in asks for verification, run the latest SQL migration on your database so phone accounts activate immediately."
                    )
                }

                upsertProfile(
                    accessToken = accessToken,
                    userId = userId,
                    fullName = fullName.trim(),
                    university = university,
                    campus = campus,
                    course = course,
                    yearLevel = yearLevel,
                    stream = stream,
                    groupName = groupName,
                    phoneNumber = normalizedPhone,
                    termsAcceptedAtMillis = termsAcceptedAtMillis
                )

                CloudAuthResult.Success(
                    CloudUserProfile(
                        userId = userId,
                        email = "",
                        phoneNumber = normalizedPhone,
                        termsAcceptedAtMillis = termsAcceptedAtMillis,
                        fullName = fullName.trim(),
                        university = university,
                        campus = campus,
                        course = course,
                        yearLevel = yearLevel,
                        stream = stream,
                        groupName = groupName,
                        role = "student",
                        accessToken = accessToken,
                        refreshToken = refreshToken
                    )
                )
            }
        } catch (_: Exception) {
            CloudAuthResult.Error("Connection failed. Please check your internet and try again.")
        }
    }

    /**
     * Signs in an existing user using either their Phone Number or Email Address
     * and retrieves their saved academic programme, Stream, Group, and role.
     */
    suspend fun signIn(identifier: String, password: String): CloudAuthResult = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext CloudAuthResult.Error(
                "Cloud sync service is not configured yet. Please try again later."
            )
        }
        val resolved = PhoneAuthHelper.resolveSignInIdentifier(identifier)
        val authEmail = when (resolved) {
            is PhoneAuthHelper.LoginIdentifier.Email -> resolved.email
            is PhoneAuthHelper.LoginIdentifier.Phone -> resolved.authEmail
            is PhoneAuthHelper.LoginIdentifier.Invalid -> {
                return@withContext CloudAuthResult.Error(resolved.reason)
            }
        }
        val isPhoneLogin = resolved is PhoneAuthHelper.LoginIdentifier.Phone
        val displayEmail = if (resolved is PhoneAuthHelper.LoginIdentifier.Email) resolved.email else ""
        val fallbackPhone = if (resolved is PhoneAuthHelper.LoginIdentifier.Phone) resolved.normalizedE164 else ""

        try {
            val payload = JSONObject().apply {
                put("email", authEmail)
                put("password", password)
            }

            val req = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=password")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = parseFriendlyError(
                        bodyStr,
                        "Incorrect phone number/email or password.",
                        isPhoneFlow = isPhoneLogin
                    )
                    return@withContext CloudAuthResult.Error(msg)
                }

                val json = JSONObject(bodyStr)
                val accessToken = json.optString("access_token", "")
                val refreshToken = json.optString("refresh_token", "")
                val userObj = json.optJSONObject("user")
                val userId = userObj?.optString("id", "") ?: ""
                val metadata = userObj?.optJSONObject("user_metadata")

                val fallbackName = metadata?.optString("full_name", "Student") ?: "Student"
                val metaPhone = metadata?.optString("phone_number", fallbackPhone)?.ifBlank { fallbackPhone } ?: fallbackPhone
                val metaTerms = metadata?.optLong("terms_accepted_at_millis", 0L) ?: 0L
                val fallbackUni = metadata?.optString("university", "IFM") ?: "IFM"
                val fallbackCampus = metadata?.optString("campus", "Main Campus") ?: "Main Campus"
                val fallbackStream = metadata?.optString("stream", "BEF 2A") ?: "BEF 2A"
                val fallbackCourse = metadata?.optString("course", inferCourseFromStream(fallbackStream))
                    ?: inferCourseFromStream(fallbackStream)
                val fallbackYear = metadata?.optInt("year_level", inferYearFromStream(fallbackStream))
                    ?: inferYearFromStream(fallbackStream)
                val fallbackGroup = metadata?.optString("group_name", "G1") ?: "G1"

                val profile = fetchProfile(accessToken, userId)
                if (profile != null) {
                    CloudAuthResult.Success(
                        profile.copy(
                            email = displayEmail,
                            phoneNumber = profile.phoneNumber.ifBlank { metaPhone },
                            termsAcceptedAtMillis = maxOf(profile.termsAcceptedAtMillis, metaTerms),
                            accessToken = accessToken,
                            refreshToken = refreshToken
                        )
                    )
                } else {
                    upsertProfile(
                        accessToken = accessToken,
                        userId = userId,
                        fullName = fallbackName,
                        university = fallbackUni,
                        campus = fallbackCampus,
                        course = fallbackCourse,
                        yearLevel = fallbackYear,
                        stream = fallbackStream,
                        groupName = fallbackGroup,
                        phoneNumber = metaPhone,
                        termsAcceptedAtMillis = metaTerms
                    )
                    CloudAuthResult.Success(
                        CloudUserProfile(
                            userId = userId,
                            email = displayEmail,
                            phoneNumber = metaPhone,
                            termsAcceptedAtMillis = metaTerms,
                            fullName = fallbackName,
                            university = fallbackUni,
                            campus = fallbackCampus,
                            course = fallbackCourse,
                            yearLevel = fallbackYear,
                            stream = fallbackStream,
                            groupName = fallbackGroup,
                            role = "student",
                            accessToken = accessToken,
                            refreshToken = refreshToken
                        )
                    )
                }
            }
        } catch (_: Exception) {
            CloudAuthResult.Error("Connection failed. Please check your internet and try again.")
        }
    }

    suspend fun refreshSession(refreshToken: String): Pair<String, String>? = withContext(Dispatchers.IO) {
        if (!isConfigured() || refreshToken.isBlank()) return@withContext null
        try {
            val payload = JSONObject().apply { put("refresh_token", refreshToken) }
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val json = JSONObject(resp.body?.string().orEmpty())
                val newAccess = json.optString("access_token", "")
                val newRefresh = json.optString("refresh_token", "")
                if (newAccess.isNotEmpty()) Pair(newAccess, newRefresh) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchProfile(accessToken: String, userId: String): CloudUserProfile? {
        return try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/profiles?id=eq.$userId&select=*")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val arr = JSONArray(resp.body?.string().orEmpty())
                if (arr.length() == 0) return null
                val obj = arr.getJSONObject(0)
                val streamVal = obj.optString("stream", "BEF 2A")
                CloudUserProfile(
                    userId = userId,
                    email = "",
                    phoneNumber = obj.optString("phone_number", ""),
                    termsAcceptedAtMillis = obj.optLong("terms_accepted_at_millis", 0L),
                    fullName = obj.optString("full_name", "Student"),
                    university = obj.optString("university", "IFM").ifBlank { "IFM" },
                    campus = obj.optString("campus", "Main Campus").ifBlank { "Main Campus" },
                    course = obj.optString("course", inferCourseFromStream(streamVal))
                        .ifBlank { inferCourseFromStream(streamVal) },
                    yearLevel = obj.optInt("year_level", inferYearFromStream(streamVal)),
                    stream = streamVal,
                    groupName = obj.optString("group_name", "G1"),
                    role = obj.optString("role", "student"),
                    accessToken = accessToken,
                    refreshToken = "",
                    appStreak = CloudAppStreakSnapshot(
                        currentStreak = obj.optInt("app_current_streak", 0),
                        bestStreak = obj.optInt("app_best_streak", 0),
                        totalVisitDays = obj.optInt("app_total_visit_days", 0),
                        freezeCount = obj.optInt("app_streak_freezes", 0),
                        lastVisitDate = obj.optString("app_last_visit_date", ""),
                        visitedDatesCsv = obj.optString("app_visited_dates_csv", ""),
                        frozenDatesCsv = obj.optString("app_frozen_dates_csv", "")
                    ),
                    graceEndsAtMillis = if (obj.isNull("grace_ends_at_millis")) 0L else obj.optLong("grace_ends_at_millis", 0L),
                    planTier = if (obj.isNull("plan_tier")) "GRACE" else obj.optString("plan_tier", "GRACE").ifBlank { "GRACE" },
                    createdAtIso = if (obj.isNull("created_at")) "" else obj.optString("created_at", "")
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchAppStreak(
        accessToken: String,
        userId: String
    ): CloudAppStreakSnapshot? = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank() || userId.isBlank()) return@withContext null
        try {
            val url = "$baseUrl/rest/v1/profiles?id=eq.$userId&select=app_current_streak,app_best_streak,app_total_visit_days,app_streak_freezes,app_last_visit_date,app_visited_dates_csv,app_frozen_dates_csv"
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val arr = JSONArray(resp.body?.string().orEmpty())
                if (arr.length() == 0) return@withContext null
                val obj = arr.getJSONObject(0)
                CloudAppStreakSnapshot(
                    currentStreak = obj.optInt("app_current_streak", 0),
                    bestStreak = obj.optInt("app_best_streak", 0),
                    totalVisitDays = obj.optInt("app_total_visit_days", 0),
                    freezeCount = obj.optInt("app_streak_freezes", 0),
                    lastVisitDate = obj.optString("app_last_visit_date", ""),
                    visitedDatesCsv = obj.optString("app_visited_dates_csv", ""),
                    frozenDatesCsv = obj.optString("app_frozen_dates_csv", "")
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun syncAppStreak(
        accessToken: String,
        userId: String,
        state: AppStreakState
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank() || userId.isBlank()) return@withContext false
        try {
            val payload = JSONObject().apply {
                put("app_current_streak", state.currentStreak)
                put("app_best_streak", state.bestStreak)
                put("app_total_visit_days", state.totalVisitDays)
                put("app_streak_freezes", state.freezeCount)
                put("app_last_visit_date", state.lastVisitDate)
                put("app_visited_dates_csv", state.visitedDates.sorted().joinToString(","))
                put("app_frozen_dates_csv", state.frozenDates.sorted().joinToString(","))
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/profiles?id=eq.$userId")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun upsertProfile(
        accessToken: String,
        userId: String,
        fullName: String,
        university: String,
        campus: String,
        course: String,
        yearLevel: Int,
        stream: String,
        groupName: String,
        phoneNumber: String = "",
        termsAcceptedAtMillis: Long = 0L
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank() || userId.isBlank()) return@withContext false
        try {
            val fullPayload = JSONObject().apply {
                put("id", userId)
                put("full_name", fullName)
                put("university", university)
                put("campus", campus)
                put("course", course)
                put("year_level", yearLevel)
                put("stream", stream)
                put("group_name", groupName)
                if (phoneNumber.isNotBlank()) put("phone_number", phoneNumber)
                if (termsAcceptedAtMillis > 0L) put("terms_accepted_at_millis", termsAcceptedAtMillis)
            }
            val fullReq = Request.Builder()
                .url("$baseUrl/rest/v1/profiles")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(fullPayload.toString().toRequestBody(jsonMediaType))
                .build()
            val fullOk = client.newCall(fullReq).execute().use { it.isSuccessful }
            if (fullOk) return@withContext true

            // Graceful fallback if phone_number/terms_accepted_at_millis columns are not yet migrated
            val v13Payload = JSONObject().apply {
                put("id", userId)
                put("full_name", fullName)
                put("university", university)
                put("campus", campus)
                put("course", course)
                put("year_level", yearLevel)
                put("stream", stream)
                put("group_name", groupName)
            }
            val v13Req = Request.Builder()
                .url("$baseUrl/rest/v1/profiles")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(v13Payload.toString().toRequestBody(jsonMediaType))
                .build()
            if (client.newCall(v13Req).execute().use { it.isSuccessful }) return@withContext true

            val legacyPayload = JSONObject().apply {
                put("id", userId)
                put("full_name", fullName)
                put("stream", stream)
                put("group_name", groupName)
            }
            val legacyReq = Request.Builder()
                .url("$baseUrl/rest/v1/profiles")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(legacyPayload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(legacyReq).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Fetches the dynamic list of active Universities, Campuses, Courses, Years & Streams.
     */
    suspend fun fetchProgramsCatalog(accessToken: String? = null): List<ProgramEntity>? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val url = "$baseUrl/rest/v1/programs?is_active=eq.true&order=university.asc,campus.asc,course.asc,year_level.asc,stream.asc"
            val body = executePublicGet(url, accessToken) ?: return@withContext null
            val arr = JSONArray(body)
            if (arr.length() == 0) return@withContext null
            val result = ArrayList<ProgramEntity>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val grpArr = obj.optJSONArray("available_groups")
                val groupsList = mutableListOf<String>()
                if (grpArr != null) {
                    for (g in 0 until grpArr.length()) {
                        groupsList.add(grpArr.getString(g))
                    }
                }
                result.add(
                    ProgramEntity(
                        stream = obj.getString("stream"),
                        university = obj.optString("university", "IFM"),
                        campus = obj.optString("campus", "Main Campus"),
                        course = obj.optString("course", "BEF"),
                        courseName = obj.optString("course_name", obj.optString("course", "Programme")),
                        yearLevel = obj.optInt("year_level", 1),
                        streamLabel = obj.optString("stream_label", "All Students"),
                        groupsCsv = groupsList.ifEmpty { listOf("ALL") }.joinToString(","),
                        isActive = obj.optBoolean("is_active", true)
                    )
                )
            }
            result
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Fetches all official classes for the given Stream (common ALL sessions + group-specific tutorials).
     */
    suspend fun fetchTimetableForStreamAndGroup(
        stream: String,
        groupName: String,
        accessToken: String? = null
    ): List<CloudTimetableRow>? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val encStream = URLEncoder.encode(stream, "UTF-8")
            val groupValues = if (groupName == "ALL") {
                listOf("ALL")
            } else {
                listOf("ALL", groupName)
            }.joinToString(",") { g -> "\"${g.replace("\"", "")}\"" }
            val encGroupFilter = URLEncoder.encode("($groupValues)", "UTF-8")
            val url = "$baseUrl/rest/v1/timetables?stream=eq.$encStream&group_name=in.$encGroupFilter&order=day_of_week.asc,start_time.asc"

            val body = executePublicGet(url, accessToken) ?: return@withContext null
            parseTimetableArray(body)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Fetches a compact release fingerprint, active non-suspended IFM Main Campus streams,
     * and the active IFM venue allowlist (`public.ifm_venues`, falling back to the built-in
     * 48-venue default if the table has not been migrated yet).
     * Returns `null` on network/server failure so callers can keep an existing cached snapshot.
     */
    suspend fun fetchIfmVenuesReleaseMeta(
        accessToken: String? = null
    ): IfmReleaseMeta? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val progUrl = "$baseUrl/rest/v1/programs?university=eq.IFM&campus=eq.Main%20Campus&is_active=eq.true&select=stream&order=stream.asc"
            val progBody = executePublicGet(progUrl, accessToken) ?: return@withContext null
            val progArr = JSONArray(progBody)
            val allActiveStreams = ArrayList<String>(progArr.length())
            for (i in 0 until progArr.length()) {
                val s = progArr.getJSONObject(i).optString("stream", "").trim()
                if (s.isNotEmpty()) allActiveStreams.add(s)
            }
            val distinctStreams = allActiveStreams.distinct().sorted()

            data class VerEntry(val version: Int, val updatedAt: String, val isSuspended: Boolean)
            val versionsByStream = HashMap<String, VerEntry>()
            for (chunk in distinctStreams.chunked(40)) {
                val joined = chunk.joinToString(",") { s -> "\"${s.replace("\"", "")}\"" }
                val encIn = URLEncoder.encode("($joined)", "UTF-8")
                val verUrl = "$baseUrl/rest/v1/timetable_versions?stream=in.$encIn&select=stream,version,updated_at,is_suspended"
                val verBody = executePublicGet(verUrl, accessToken) ?: return@withContext null
                val verArr = JSONArray(verBody)
                for (i in 0 until verArr.length()) {
                    val o = verArr.getJSONObject(i)
                    val s = o.optString("stream", "").trim()
                    if (s.isNotEmpty()) {
                        versionsByStream[s] = VerEntry(
                            version = o.optInt("version", 0),
                            updatedAt = if (o.isNull("updated_at")) "" else o.optString("updated_at", ""),
                            isSuspended = o.optBoolean("is_suspended", false)
                        )
                    }
                }
            }

            val nonSuspended = distinctStreams.filter { s ->
                versionsByStream[s]?.isSuspended != true
            }
            val allSuspended = distinctStreams.isNotEmpty() && nonSuspended.isEmpty()

            // Optional allowlist table; falls back cleanly to DEFAULT_IFM_VENUES until SQL migration runs
            val venuesUrl = "$baseUrl/rest/v1/ifm_venues?select=code,category,is_active,updated_at&order=code.asc"
            val venuesBody = runCatching { executePublicGet(venuesUrl, accessToken) }.getOrNull()
            val venues: List<AllowedVenue>
            val venuesSig: String
            if (venuesBody != null) {
                val vArr = JSONArray(venuesBody)
                val parsed = ArrayList<AllowedVenue>()
                val sigParts = ArrayList<String>(vArr.length())
                for (i in 0 until vArr.length()) {
                    val o = vArr.getJSONObject(i)
                    val code = o.optString("code", "").trim()
                    val cat = VenueCategory.fromWire(o.optString("category", "ROOM"))
                    val active = o.optBoolean("is_active", true)
                    val upd = if (o.isNull("updated_at")) "" else o.optString("updated_at", "")
                    if (code.isNotEmpty()) {
                        sigParts.add("$code:${cat.name}:${if (active) 1 else 0}:$upd")
                        if (active) parsed.add(AllowedVenue(code, cat))
                    }
                }
                venues = parsed
                venuesSig = "db:${sigParts.joinToString("|")}"
            } else {
                venues = FreeVenuesFinder.DEFAULT_IFM_VENUES
                venuesSig = "default:${venues.size}"
            }

            val streamsSig = nonSuspended.joinToString("|") { s ->
                val v = versionsByStream[s]
                "$s:${v?.version ?: 0}:${v?.updatedAt.orEmpty()}"
            }
            val rawSig = "v2::$allSuspended::$streamsSig::$venuesSig"
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(rawSig.toByteArray(Charsets.UTF_8))
                .joinToString("") { b -> "%02x".format(b) }

            IfmReleaseMeta(
                activeNonSuspendedStreams = nonSuspended,
                allSuspended = allSuspended,
                venues = venues,
                fingerprint = digest
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Fetches all usable timetable sessions across the supplied IFM streams using bounded
     * stream chunks + PostgREST Range pagination (500 rows/page) so Supabase's 1,000-row
     * default cap can never silently truncate occupancy. Returns `null` if any page fails.
     */
    suspend fun fetchTimetableSessionsForStreamsPaginated(
        streams: List<String>,
        accessToken: String? = null
    ): List<FreeVenueSession>? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        val distinct = streams.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (distinct.isEmpty()) return@withContext emptyList()
        try {
            val allSessions = ArrayList<FreeVenueSession>()
            val pageSize = 500
            for (chunk in distinct.chunked(15)) {
                val joined = chunk.joinToString(",") { s -> "\"${s.replace("\"", "")}\"" }
                val encIn = URLEncoder.encode("($joined)", "UTF-8")
                val url = "$baseUrl/rest/v1/timetables?stream=in.$encIn&order=id.asc"
                var offset = 0
                while (true) {
                    val rangeEnd = offset + pageSize - 1
                    val resp = executePublicGetWithStatus(
                        url = url,
                        accessToken = accessToken,
                        extraHeaders = mapOf(
                            "Range-Unit" to "items",
                            "Range" to "$offset-$rangeEnd"
                        )
                    ) ?: return@withContext null
                    val (code, body) = resp
                    if (code == 416) break
                    if (code !in 200..299) return@withContext null
                    val rows = parseTimetableArray(body)
                    rows.forEach { row ->
                        if (row.isUsableClassRow()) {
                            allSessions.add(row.toFreeVenueSession())
                        }
                    }
                    if (rows.size < pageSize) break
                    offset += pageSize
                }
            }
            allSessions
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Fetches version & app update metadata for the student's stream.
     */
    suspend fun fetchVersionInfo(
        stream: String,
        accessToken: String? = null
    ): CloudVersionInfo? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val encStream = URLEncoder.encode(stream, "UTF-8")
            val url = "$baseUrl/rest/v1/timetable_versions?stream=eq.$encStream&select=*"
            val body = executePublicGet(url, accessToken) ?: return@withContext null
            val arr = JSONArray(body)
            if (arr.length() == 0) return@withContext null
            val obj = arr.getJSONObject(0)
            CloudVersionInfo(
                stream = obj.optString("stream", stream),
                version = obj.optInt("version", 1),
                changeSummary = obj.optString("change_summary", ""),
                minAppVersion = obj.optInt("min_app_version", 1),
                latestAppVersion = obj.optInt("latest_app_version", 1),
                updateUrl = obj.optString("update_url", ""),
                isSuspended = obj.optBoolean("is_suspended", false),
                suspensionMessage = obj.optString("suspension_message", ""),
                officialTestsEnabled = obj.optBoolean("official_tests_enabled", true),
                billingEnabled = obj.optBoolean("billing_enabled", false)
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Submits a post-lecture check-in reflection to the cloud backend (best-effort).
     */
    suspend fun submitLectureCheckIn(
        accessToken: String,
        userId: String,
        stream: String,
        courseCode: String,
        courseName: String,
        sessionType: String,
        rating: String,
        note: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank() || userId.isBlank()) return@withContext false
        try {
            val payload = JSONObject().apply {
                put("user_id", userId)
                put("stream", stream)
                put("course_code", courseCode)
                put("course_name", courseName)
                put("session_type", sessionType)
                put("rating", rating)
                put("note", note)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/lecture_checkins")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    // =========================================================================
    // ADMIN PORTAL OPERATIONS
    // =========================================================================

    suspend fun adminFetchStreamRows(
        stream: String,
        accessToken: String
    ): List<CloudTimetableRow> = adminFetchTimetableRowsByStreams(listOf(stream), accessToken)

    suspend fun adminFetchStreamRowsResult(
        stream: String,
        accessToken: String
    ): Result<List<CloudTimetableRow>> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Cloud service not configured."))
        if (accessToken.isBlank()) return@withContext Result.failure(Exception("Admin session missing. Please sign in again."))
        try {
            val encStream = URLEncoder.encode(stream.trim(), "UTF-8")
            val url = "$baseUrl/rest/v1/timetables?stream=eq.$encStream&order=group_name.asc,day_of_week.asc,start_time.asc"
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    Result.success(parseTimetableArray(body).filterNot { it.isLegacyNotice })
                } else {
                    val msg = when (resp.code) {
                        401 -> "Admin session expired. Please sign in again."
                        403 -> "Permission denied. Admin role required."
                        else -> parseFriendlyError(body, "Failed to load sessions (${resp.code}).")
                    }
                    Result.failure(Exception(msg))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminFetchTimetableRowsByStreams(
        streams: List<String>,
        accessToken: String
    ): List<CloudTimetableRow> = withContext(Dispatchers.IO) {
        if (!isConfigured() || streams.isEmpty() || accessToken.isBlank()) return@withContext emptyList()
        try {
            val allRows = mutableListOf<CloudTimetableRow>()
            streams.distinct().chunked(25).forEach { chunk ->
                val encodedList = chunk.joinToString(",") { s ->
                    "\"${s.replace("\"", "")}\""
                }
                val encFilter = URLEncoder.encode("($encodedList)", "UTF-8")
                val url = "$baseUrl/rest/v1/timetables?stream=in.$encFilter&order=stream.asc,group_name.asc,day_of_week.asc,start_time.asc"
                val req = Request.Builder()
                    .url(url)
                    .addHeader("apikey", apiKey)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        allRows.addAll(parseTimetableArray(resp.body?.string().orEmpty()).filterNot { it.isLegacyNotice })
                    }
                }
            }
            allRows
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun adminUpsertProgram(
        accessToken: String,
        program: ProgramEntity
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Service not configured"))
        try {
            val payload = programToJson(program)
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/programs")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) Result.success(Unit)
                else Result.failure(Exception(parseFriendlyError(resp.body?.string().orEmpty(), "Failed to save programme (${resp.code}).")))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminInsertTimetableRow(
        accessToken: String,
        entry: CatalogTimetableEntry,
        autoBumpVersion: Boolean = true,
        sessionDate: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Service not configured"))
        try {
            val obj = entryToJson(entry, sessionDate)
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/timetables")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=representation")
                .post(obj.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(parseFriendlyError(body, "Permission denied. Admin role required (${resp.code})."))
                    )
                }
            }
            if (autoBumpVersion) {
                val bumpRes = bumpStreamsVersion(
                    accessToken = accessToken,
                    streams = listOf(entry.stream),
                    summary = "Added ${entry.courseName} (${entry.room}) to ${entry.stream}"
                )
                if (bumpRes.isFailure) return@withContext bumpRes
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminUpdateTimetableRow(
        accessToken: String,
        rowId: Long,
        entry: CatalogTimetableEntry,
        autoBumpVersion: Boolean = true,
        sessionDate: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Service not configured"))
        if (rowId <= 0L) return@withContext Result.failure(Exception("Invalid session ID. Refresh and try again."))
        try {
            val obj = entryToJson(entry, sessionDate)
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/timetables?id=eq.$rowId")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=representation")
                .patch(obj.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = when (resp.code) {
                        401 -> "Admin session expired. Please sign in again."
                        403 -> "Permission denied. Admin role required."
                        else -> parseFriendlyError(body, "Failed to update entry (${resp.code}).")
                    }
                    return@withContext Result.failure(Exception(msg))
                }
                val updatedArr = runCatching { JSONArray(body) }.getOrNull()
                if (updatedArr != null && updatedArr.length() == 0) {
                    return@withContext Result.failure(
                        Exception("No matching session updated. Check admin role, sign in again, or run the latest RLS SQL script.")
                    )
                }
            }
            if (autoBumpVersion) {
                val bumpRes = bumpStreamsVersion(
                    accessToken = accessToken,
                    streams = listOf(entry.stream),
                    summary = "Updated ${entry.courseName} • Venue: ${entry.room}"
                )
                if (bumpRes.isFailure) return@withContext bumpRes
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminBulkUpdateTimetableRows(
        accessToken: String,
        rowIds: List<Long>,
        affectedStreams: List<String>,
        newCourseCode: String? = null,
        newCourseName: String? = null,
        newRoom: String? = null,
        newLecturer: String? = null,
        summary: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Service not configured"))
        if (rowIds.isEmpty()) return@withContext Result.failure(Exception("No matching sessions selected."))

        val patchObj = JSONObject().apply {
            if (!newCourseCode.isNullOrBlank()) put("course_code", newCourseCode.trim())
            if (!newCourseName.isNullOrBlank()) put("course_name", newCourseName.trim())
            if (!newRoom.isNullOrBlank()) put("room", newRoom.trim())
            if (!newLecturer.isNullOrBlank()) put("lecturer", newLecturer.trim())
        }
        if (patchObj.length() == 0) {
            return@withContext Result.failure(Exception("Enter at least one updated field."))
        }

        try {
            var updatedCount = 0
            rowIds.distinct().filter { it > 0L }.chunked(80).forEach { chunk ->
                val idFilter = chunk.joinToString(",")
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/timetables?id=in.($idFilter)")
                    .addHeader("apikey", apiKey)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Prefer", "return=representation")
                    .patch(patchObj.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = when (resp.code) {
                            401 -> "Admin session expired. Please sign in again."
                            403 -> "Permission denied. Admin role required."
                            else -> parseFriendlyError(body, "Bulk update failed (${resp.code}).")
                        }
                        return@withContext Result.failure(Exception(msg))
                    }
                    val arr = runCatching { JSONArray(body) }.getOrNull()
                    updatedCount += arr?.length() ?: chunk.size
                }
            }
            if (updatedCount == 0) {
                return@withContext Result.failure(
                    Exception("0 sessions updated. Check admin role, sign in again, or run the latest RLS SQL script.")
                )
            }
            val bumpRes = bumpStreamsVersion(
                accessToken = accessToken,
                streams = affectedStreams.distinct(),
                summary = summary.ifBlank { "Updated module/venue details" }
            )
            if (bumpRes.isFailure) return@withContext Result.failure(bumpRes.exceptionOrNull() ?: Exception("Saved rows, but failed to bump sync version."))
            Result.success(updatedCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminDeleteTimetableRow(
        accessToken: String,
        rowId: Long,
        streamForVersionBump: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Service not configured"))
        if (rowId <= 0L) return@withContext Result.failure(Exception("Invalid session ID. Refresh and try again."))
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/timetables?id=eq.$rowId")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Prefer", "return=representation")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = when (resp.code) {
                        401 -> "Admin session expired. Please sign in again."
                        403 -> "Permission denied. Admin role required."
                        else -> parseFriendlyError(body, "Failed to delete entry (${resp.code}).")
                    }
                    return@withContext Result.failure(Exception(msg))
                }
                val deletedArr = runCatching { JSONArray(body) }.getOrNull()
                if (deletedArr != null && deletedArr.length() == 0) {
                    return@withContext Result.failure(
                        Exception("No matching session deleted. Check admin role or sign in again.")
                    )
                }
            }
            if (!streamForVersionBump.isNullOrBlank()) {
                val bumpRes = bumpStreamsVersion(
                    accessToken = accessToken,
                    streams = listOf(streamForVersionBump),
                    summary = "Removed a class session in $streamForVersionBump"
                )
                if (bumpRes.isFailure) return@withContext bumpRes
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun bumpStreamsVersion(
        accessToken: String,
        streams: List<String>,
        summary: String
    ): Result<Unit> {
        val uniqueStreams = streams.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (uniqueStreams.isEmpty()) return Result.success(Unit)

        return try {
            val existingVersions = fetchVersionsForStreams(uniqueStreams, accessToken)
            val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }.format(java.util.Date())
            val verArr = JSONArray()
            uniqueStreams.forEach { stream ->
                val currentInfo = existingVersions[stream]
                val nextVersion = (currentInfo?.version ?: 1) + 1
                verArr.put(
                    JSONObject().apply {
                        put("stream", stream)
                        put("version", nextVersion)
                        put("change_summary", summary)
                        put("min_app_version", currentInfo?.minAppVersion ?: 1)
                        put("latest_app_version", maxOf(currentInfo?.latestAppVersion ?: BuildConfig.VERSION_CODE, BuildConfig.VERSION_CODE))
                        put("update_url", currentInfo?.updateUrl ?: "")
                        put("updated_at", nowIso)
                    }
                )
            }
            val verReq = Request.Builder()
                .url("$baseUrl/rest/v1/timetable_versions")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(verArr.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(verReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    Result.failure(Exception("Session saved, but live sync bump failed: ${parseFriendlyError(body, "HTTP ${resp.code}")}"))
                } else {
                    Result.success(Unit)
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception("Session saved, but live sync bump failed: ${e.message}"))
        }
    }

    private fun fetchVersionsForStreams(
        streams: List<String>,
        accessToken: String
    ): Map<String, CloudVersionInfo> {
        val map = mutableMapOf<String, CloudVersionInfo>()
        try {
            streams.chunked(25).forEach { chunk ->
                val encodedList = chunk.joinToString(",") { "\"${it.replace("\"", "")}\"" }
                val encFilter = URLEncoder.encode("($encodedList)", "UTF-8")
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/timetable_versions?stream=in.$encFilter&select=*")
                    .addHeader("apikey", apiKey)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val arr = JSONArray(resp.body?.string().orEmpty())
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val s = obj.optString("stream", "")
                            if (s.isNotBlank()) {
                                map[s] = CloudVersionInfo(
                                    stream = s,
                                    version = obj.optInt("version", 1),
                                    changeSummary = obj.optString("change_summary", ""),
                                    minAppVersion = obj.optInt("min_app_version", 1),
                                    latestAppVersion = obj.optInt("latest_app_version", 1),
                                    updateUrl = obj.optString("update_url", ""),
                                    isSuspended = obj.optBoolean("is_suspended", false),
                                    suspensionMessage = obj.optString("suspension_message", ""),
                                    officialTestsEnabled = obj.optBoolean("official_tests_enabled", true),
                                    billingEnabled = obj.optBoolean("billing_enabled", false)
                                )
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return map
    }

    suspend fun adminSeedAllCatalogStreams(context: Context, accessToken: String): Result<Int> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Cloud backend keys not configured."))
        try {
            val programs = UniversityTimetablesCatalog.getPrograms(context)
            val entries = UniversityTimetablesCatalog.getAllEntries(context)

            // 1. Upsert all programmes into programs table
            val progArr = JSONArray()
            programs.forEach { progArr.put(programToJson(it)) }
            val progReq = Request.Builder()
                .url("$baseUrl/rest/v1/programs")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(progArr.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(progReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("Could not publish programmes (${resp.code}). Run v1.5 SQL migration first."))
                }
            }

            // 2. Clear old timetable rows cleanly
            val delReq = Request.Builder()
                .url("$baseUrl/rest/v1/timetables?id=gt.0")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            client.newCall(delReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("Admin permission required in database profile."))
                }
            }

            // 3. Batch insert all entries in chunks of 300
            entries.chunked(300).forEach { chunk ->
                val array = JSONArray()
                chunk.forEach { array.put(entryToJson(it)) }
                val insReq = Request.Builder()
                    .url("$baseUrl/rest/v1/timetables")
                    .addHeader("apikey", apiKey)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .addHeader("Content-Type", "application/json")
                    .post(array.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(insReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(Exception("Upload failed (${resp.code})."))
                    }
                }
            }

            // 4. Upsert timetable_versions for all streams (bump existing versions so clients sync)
            val existingVers = fetchVersionsForStreams(programs.map { it.stream }, accessToken)
            val verArr = JSONArray()
            programs.forEach { p ->
                val prev = existingVers[p.stream]?.version ?: 1
                verArr.put(
                    JSONObject().apply {
                        put("stream", p.stream)
                        put("version", maxOf(prev + 1, 3))
                        put("change_summary", "Synced Multi-University Catalog (${programs.size} Programmes)")
                        put("latest_app_version", BuildConfig.VERSION_CODE)
                        put("update_url", existingVers[p.stream]?.updateUrl ?: "")
                    }
                )
            }
            val verReq = Request.Builder()
                .url("$baseUrl/rest/v1/timetable_versions")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(verArr.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(verReq).execute().use { /* best effort */ }

            Result.success(entries.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminUpsertStreamVersion(
        accessToken: String,
        stream: String,
        newVersion: Int,
        summary: String,
        latestAppVersion: Int,
        updateUrl: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Not configured"))
        try {
            val payload = JSONObject().apply {
                put("stream", stream)
                put("version", newVersion)
                put("change_summary", summary)
                put("latest_app_version", latestAppVersion)
                put("update_url", updateUrl)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/timetable_versions")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) Result.success(Unit)
                else Result.failure(Exception("Failed to publish version (${resp.code})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMyAccount(accessToken: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Cloud service is not configured."))
        if (accessToken.isBlank()) return@withContext Result.failure(Exception("Active session expired. Please sign in again to delete your account."))
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/delete_my_account")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    Result.success(Unit)
                } else {
                    val bodyStr = resp.body?.string().orEmpty()
                    Result.failure(
                        Exception(
                            parseFriendlyError(
                                bodyStr,
                                "Could not delete cloud account (${resp.code}). Ensure you are online and try again."
                            )
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception("Network error while deleting account. Connect to the internet and try again."))
        }
    }

    suspend fun fetchActiveUsersCount(): Result<Int> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.success(0)
        try {
            val rpcReq = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/get_active_users_count")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(rpcReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val count = resp.body?.string()?.trim()?.toIntOrNull()
                    if (count != null) return@withContext Result.success(count)
                }
            }

            val queryReq = Request.Builder()
                .url("$baseUrl/rest/v1/profiles?select=id&limit=1")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Prefer", "count=exact")
                .get()
                .build()
            client.newCall(queryReq).execute().use { resp ->
                val cr = resp.header("Content-Range")
                val totalStr = cr?.substringAfter('/')?.trim()
                val parsed = totalStr?.toIntOrNull()
                if (parsed != null) return@withContext Result.success(parsed)
            }
            Result.success(0)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminFetchActiveUsers(
        accessToken: String
    ): Result<List<CloudActiveUserRow>> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/admin_get_users_summary")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        bodyStr,
                        "Could not load active users (${resp.code}). Run the v1.11 SQL migration on your database."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                val arr = JSONArray(bodyStr)
                val list = ArrayList<CloudActiveUserRow>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id", "").trim()
                    if (id.isEmpty()) continue
                    list.add(
                        CloudActiveUserRow(
                            id = id,
                            fullName = obj.optString("full_name", "Student").ifBlank { "Student" },
                            university = obj.optString("university", "IFM").ifBlank { "IFM" },
                            campus = obj.optString("campus", "Main Campus"),
                            course = obj.optString("course", ""),
                            yearLevel = obj.optInt("year_level", 1),
                            stream = obj.optString("stream", ""),
                            groupName = obj.optString("group_name", "ALL"),
                            phoneNumber = obj.optString("phone_number", ""),
                            email = obj.optString("email", ""),
                            contactType = obj.optString("contact_type", "Account"),
                            contactValue = obj.optString("contact_value", "Not provided"),
                            role = obj.optString("role", "student"),
                            createdAt = obj.optString("created_at", ""),
                            lastSignInAt = obj.optString("last_sign_in_at", ""),
                            updatedAt = obj.optString("updated_at", "")
                        )
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminDeleteUser(
        targetUserId: String,
        accessToken: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        val cleanId = targetUserId.trim()
        if (cleanId.isEmpty()) {
            return@withContext Result.failure(Exception("Invalid user ID."))
        }
        try {
            val payload = JSONObject().put("target_user_id", cleanId).toString()
            // SQL RPC admin_delete_user (deletes auth.users + cascades all linked student rows)
            val rpcReq = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/admin_delete_user")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(rpcReq).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val isSchemaCacheMissing =
                        bodyStr.contains("schema cache", ignoreCase = true) ||
                            bodyStr.contains("PGRST202", ignoreCase = true) ||
                            resp.code == 404
                    val friendly = if (isSchemaCacheMissing) {
                        "Delete user RPC is not installed yet. Run supabase_v1_42_admin_delete_user.sql in your Supabase SQL Editor."
                    } else {
                        parseFriendlyError(
                            bodyStr,
                            "Could not delete user (${resp.code})."
                        )
                    }
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAppReleases(
        accessToken: String? = null
    ): List<AppReleaseNote>? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val url = "$baseUrl/rest/v1/app_releases?select=*&order=version_code.desc"
            val body = executePublicGet(url, accessToken) ?: return@withContext null
            val arr = JSONArray(body)
            val list = ArrayList<AppReleaseNote>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val code = obj.optInt("version_code", 0)
                val name = obj.optString("version_name", "").trim()
                if (code <= 0 || name.isEmpty()) continue
                list.add(
                    AppReleaseNote(
                        versionCode = code,
                        versionName = name,
                        title = obj.optString("title", "Update v$name"),
                        changesSummary = obj.optString("changes_summary", ""),
                        releasedAt = obj.optString("released_at", ""),
                        downloadUrl = obj.optString("download_url", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    suspend fun adminUpsertAppRelease(
        accessToken: String,
        release: AppReleaseNote
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Not configured"))
        try {
            val payload = JSONObject().apply {
                put("version_code", release.versionCode)
                put("version_name", release.versionName)
                put("title", release.title)
                put("changes_summary", release.changesSummary)
                put("released_at", release.releasedAt)
                put("download_url", release.downloadUrl)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/app_releases")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) Result.success(Unit)
                else Result.failure(Exception("Could not save release note (${resp.code})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchActiveAnnouncements(
        university: String,
        stream: String,
        accessToken: String? = null
    ): List<CloudAnnouncementRow>? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val url = "$baseUrl/rest/v1/announcements?is_active=eq.true&order=created_at_millis.desc&limit=30"
            val body = executePublicGet(url, accessToken) ?: return@withContext null
            val arr = JSONArray(body)
            val now = System.currentTimeMillis()
            val list = ArrayList<CloudAnnouncementRow>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val expires = obj.optLong("expires_at_millis", 0L)
                if (expires > 0L && expires <= now) continue
                val row = CloudAnnouncementRow(
                    id = obj.optString("id", "ann_$i"),
                    title = obj.optString("title", "").trim(),
                    message = obj.optString("message", "").trim(),
                    priority = obj.optString("priority", "NORMAL").uppercase(),
                    targetUniversity = obj.optString("target_university", "ALL").ifBlank { "ALL" },
                    targetStream = obj.optString("target_stream", "ALL").ifBlank { "ALL" },
                    createdAtMillis = obj.optLong("created_at_millis", now),
                    expiresAtMillis = expires
                )
                if (row.title.isNotBlank() && row.matchesUser(university, stream)) {
                    list.add(row)
                }
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    suspend fun adminBroadcastAnnouncement(
        accessToken: String,
        title: String,
        message: String,
        priority: String,
        targetUniversity: String,
        targetStream: String,
        expiresInHours: Int
    ): Result<AnnouncementEntity> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Cloud service not configured"))
        try {
            val now = System.currentTimeMillis()
            val expiresAt = if (expiresInHours > 0) now + expiresInHours * 3600_000L else 0L
            val generatedId = java.util.UUID.randomUUID().toString()
            val payload = JSONObject().apply {
                put("id", generatedId)
                put("title", title.trim())
                put("message", message.trim())
                put("priority", priority.uppercase())
                put("target_university", targetUniversity.ifBlank { "ALL" })
                put("target_stream", targetStream.ifBlank { "ALL" })
                put("created_at_millis", now)
                put("expires_at_millis", expiresAt)
                put("is_active", true)
            }

            val req = Request.Builder()
                .url("$baseUrl/rest/v1/announcements")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not broadcast announcement (${resp.code}). Run v1.4 SQL migration first."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
            }

            val entity = AnnouncementEntity(
                id = generatedId,
                title = title.trim(),
                message = message.trim(),
                priority = priority.uppercase(),
                targetUniversity = targetUniversity.ifBlank { "ALL" },
                targetStream = targetStream.ifBlank { "ALL" },
                createdAtMillis = now,
                expiresAtMillis = expiresAt,
                isRead = true
            )
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminFetchAllAnnouncements(accessToken: String): Result<List<CloudAnnouncementRow>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) return@withContext Result.failure(Exception("Cloud service not configured"))
            try {
                val url = "$baseUrl/rest/v1/announcements?select=*&order=created_at_millis.desc&limit=50"
                val req = Request.Builder()
                    .url(url)
                    .addHeader("apikey", apiKey)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .get()
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val friendly = parseFriendlyError(
                            resp.body?.string().orEmpty(),
                            "Could not load announcements (${resp.code})."
                        )
                        return@withContext Result.failure(Exception(friendly))
                    }
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    val now = System.currentTimeMillis()
                    val list = ArrayList<CloudAnnouncementRow>(arr.length())
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val id = obj.optString("id", "").trim()
                        val title = obj.optString("title", "").trim()
                        if (id.isBlank() || title.isBlank()) continue
                        list.add(
                            CloudAnnouncementRow(
                                id = id,
                                title = title,
                                message = obj.optString("message", "").trim(),
                                priority = obj.optString("priority", "NORMAL").uppercase(),
                                targetUniversity = obj.optString("target_university", "ALL").ifBlank { "ALL" },
                                targetStream = obj.optString("target_stream", "ALL").ifBlank { "ALL" },
                                createdAtMillis = obj.optLong("created_at_millis", now),
                                expiresAtMillis = obj.optLong("expires_at_millis", 0L),
                                isActive = obj.optBoolean("is_active", true)
                            )
                        )
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun adminSetAnnouncementActive(
        accessToken: String,
        announcementId: String,
        isActive: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Cloud service not configured"))
        try {
            val encId = URLEncoder.encode(announcementId, "UTF-8")
            val payload = JSONObject().apply {
                put("is_active", isActive)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/announcements?id=eq.$encId")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not update announcement status (${resp.code})."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminDeleteAnnouncement(
        accessToken: String,
        announcementId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(Exception("Cloud service not configured"))
        try {
            val encId = URLEncoder.encode(announcementId, "UTF-8")
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/announcements?id=eq.$encId")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not delete announcement (${resp.code})."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun programToJson(program: ProgramEntity): JSONObject {
        val grpArr = JSONArray()
        program.availableGroups().forEach { grpArr.put(it) }
        return JSONObject().apply {
            put("stream", program.stream)
            put("university", program.university)
            put("campus", program.campus)
            put("course", program.course)
            put("course_name", program.courseName)
            put("year_level", program.yearLevel)
            put("stream_label", program.streamLabel)
            put("available_groups", grpArr)
            put("is_active", program.isActive)
        }
    }

    private fun entryToJson(entry: CatalogTimetableEntry, sessionDate: String? = null): JSONObject {
        return JSONObject().apply {
            put("stream", entry.stream)
            put("group_name", entry.groupName)
            put("day_of_week", entry.dayOfWeek)
            put("start_time", entry.startTime)
            put("end_time", entry.endTime)
            put("type", entry.type)
            put("course_code", entry.courseCode)
            put("course_name", entry.courseName)
            put("room", entry.room)
            put("lecturer", entry.lecturer)
            put("color_hex", entry.colorHex)
            if (!sessionDate.isNullOrBlank()) {
                put("session_date", sessionDate.trim())
            }
        }
    }

    private fun parseTimetableArray(body: String): List<CloudTimetableRow> {
        val arr = JSONArray(body)
        val list = ArrayList<CloudTimetableRow>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                CloudTimetableRow(
                    id = obj.optLong("id", 0L),
                    stream = obj.optString("stream", "BEF 2A"),
                    groupName = obj.optString("group_name", "ALL"),
                    dayOfWeek = obj.optInt("day_of_week", 1),
                    startTime = obj.optString("start_time", "09:00"),
                    endTime = obj.optString("end_time", "11:00"),
                    type = obj.optString("type", "Lecture"),
                    courseCode = obj.optString("course_code", ""),
                    courseName = obj.optString("course_name", ""),
                    room = obj.optString("room", "TBA"),
                    lecturer = obj.optString("lecturer", "TBA"),
                    colorHex = obj.optString("color_hex", "#6C5CE7"),
                    sessionDate = if (obj.isNull("session_date")) "" else obj.optString("session_date", "").trim(),
                    isLegacyNotice = obj.optBoolean("is_legacy_notice", false)
                )
            )
        }
        return list
    }

    private fun inferCourseFromStream(stream: String): String {
        val match = Regex("^(.+?)\\s+[123](?:[A-D]|(?:\\s*\\(.*\\)))?$").find(stream.trim())
        return match?.groupValues?.getOrNull(1) ?: "BEF"
    }

    private fun inferYearFromStream(stream: String): Int {
        val match = Regex("\\s([123])(?:[A-D]|(?:\\s*\\(.*\\)))?$").find(stream.trim())
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 2
    }

    // --- Cloud Sync for User-Owned Daily Routines ---

    suspend fun fetchUserRoutines(
        accessToken: String,
        userId: String
    ): List<CloudRoutineRow>? = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank() || userId.isBlank()) return@withContext null
        try {
            val encUser = URLEncoder.encode(userId, "UTF-8")
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/user_routines?user_id=eq.$encUser&select=*&order=start_time.asc")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val arr = JSONArray(resp.body?.string().orEmpty())
                val list = ArrayList<CloudRoutineRow>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id", "").trim()
                    if (id.isEmpty()) continue
                    list.add(
                        CloudRoutineRow(
                            id = id,
                            title = obj.optString("title", "").trim(),
                            category = obj.optString("category", "Personal"),
                            dayOfWeek = obj.optInt("day_of_week", 0),
                            startTime = obj.optString("start_time", "08:00"),
                            endTime = obj.optString("end_time", "09:00"),
                            priority = obj.optString("priority", "MEDIUM"),
                            soundKey = obj.optString("sound_key", "sound_morning_chime"),
                            isCompleted = obj.optBoolean("is_completed", false),
                            isDeleted = obj.optBoolean("is_deleted", false),
                            updatedAtMillis = obj.optLong("updated_at_millis", 0L),
                            daysCsv = obj.optString("days_csv", "1,2,3,4,5,6,7").ifBlank { "1,2,3,4,5,6,7" },
                            lastCompletedDate = obj.optString("last_completed_date", "")
                        )
                    )
                }
                list
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun upsertUserRoutine(
        accessToken: String,
        userId: String,
        routine: RoutineItem
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank() || userId.isBlank() || routine.syncId.isBlank()) {
            return@withContext false
        }
        try {
            val payload = JSONObject().apply {
                put("id", routine.syncId)
                put("user_id", userId)
                put("title", routine.title)
                put("category", routine.category)
                put("day_of_week", routine.dayOfWeek)
                put("start_time", routine.startTime)
                put("end_time", routine.endTime)
                put("priority", routine.priority)
                put("sound_key", routine.soundKey)
                put("is_completed", routine.isCompleted)
                put("is_deleted", routine.isDeleted)
                put("updated_at_millis", routine.updatedAtMillis)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/user_routines")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun adminFetchPhoneReviewQueue(
        accessToken: String,
        reviewMonth: String = ReviewOutreachHelper.currentEastAfricaMonthKey()
    ): Result<List<CloudPhoneReviewUser>> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        try {
            val payload = JSONObject().apply {
                put("p_review_month", reviewMonth)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/admin_get_phone_review_queue")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        bodyStr,
                        "Could not load phone review queue (${resp.code}). Run supabase_v1_28_review_outreach_migration.sql on Supabase."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                val arr = JSONArray(bodyStr)
                val list = ArrayList<CloudPhoneReviewUser>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id", "").trim()
                    val phone = obj.optString("phone_number", "").trim()
                    if (id.isEmpty() || phone.isEmpty()) continue
                    list.add(
                        CloudPhoneReviewUser(
                            id = id,
                            fullName = obj.optString("full_name", "Student").ifBlank { "Student" },
                            university = obj.optString("university", "IFM").ifBlank { "IFM" },
                            campus = obj.optString("campus", "Main Campus"),
                            course = obj.optString("course", ""),
                            yearLevel = obj.optInt("year_level", 1),
                            stream = obj.optString("stream", ""),
                            groupName = obj.optString("group_name", "ALL"),
                            phoneNumber = phone,
                            contactType = obj.optString("contact_type", "Phone"),
                            createdAt = obj.optString("created_at", ""),
                            lastSignInAt = obj.optString("last_sign_in_at", ""),
                            reviewMonth = obj.optString("review_month", reviewMonth),
                            isContactedThisMonth = obj.optBoolean("is_contacted_this_month", false),
                            channel = obj.optString("channel", ""),
                            messagePreview = obj.optString("message_preview", ""),
                            sentimentTag = obj.optString("sentiment_tag", "PENDING_REPLY"),
                            adminNote = obj.optString("admin_note", ""),
                            contactedAt = obj.optString("contacted_at", ""),
                            optedOut = obj.optBoolean("opted_out", false),
                            totalMonthsContacted = obj.optInt("total_months_contacted", 0),
                            lastContactedAt = obj.optString("last_contacted_at", ""),
                            previousSentimentTag = obj.optString("previous_sentiment_tag", ""),
                            previousAdminNote = obj.optString("previous_admin_note", "")
                        )
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminLogReviewOutreach(
        accessToken: String,
        targetUserId: String,
        reviewMonth: String,
        channel: String,
        messagePreview: String,
        sentimentTag: String = ReviewSentiment.PENDING_REPLY.key,
        adminNote: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        try {
            val payload = JSONObject().apply {
                put("p_target_user_id", targetUserId)
                put("p_review_month", reviewMonth)
                put("p_channel", channel)
                put("p_message_preview", messagePreview)
                put("p_sentiment_tag", sentimentTag)
                put("p_admin_note", adminNote)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/admin_upsert_review_outreach")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not save outreach log (${resp.code})."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminUndoReviewOutreach(
        accessToken: String,
        targetUserId: String,
        reviewMonth: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        try {
            val payload = JSONObject().apply {
                put("p_target_user_id", targetUserId)
                put("p_review_month", reviewMonth)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/admin_delete_review_outreach")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not undo outreach log (${resp.code})."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminSetReviewOptOut(
        accessToken: String,
        targetUserId: String,
        optedOut: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        try {
            val payload = JSONObject().apply {
                put("p_target_user_id", targetUserId)
                put("p_opted_out", optedOut)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/admin_set_review_opt_out")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not update opt-out preference (${resp.code})."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Native In-App Anonymous Feedback Box ---

    suspend fun submitAnonymousFeedback(
        accessToken: String?,
        message: String,
        category: String,
        university: String,
        stream: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(Exception("Cloud service is offline. Please try again when connected."))
        }
        val cleanMsg = message.trim()
        if (cleanMsg.length < 3) {
            return@withContext Result.failure(Exception("Please write at least a few words."))
        }
        try {
            val payload = JSONObject().apply {
                put("message", cleanMsg.take(1500))
                put("category", category.ifBlank { "General" })
                put("university", university.ifBlank { "ALL" })
                put("stream", stream.ifBlank { "ALL" })
                put("app_version", BuildConfig.VERSION_NAME)
                put("created_at_millis", System.currentTimeMillis())
            }
            val builder = Request.Builder()
                .url("$baseUrl/rest/v1/feedback_messages")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody(jsonMediaType))
            if (!accessToken.isNullOrBlank()) {
                builder.addHeader("Authorization", "Bearer $accessToken")
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not send anonymous message (${resp.code})."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(Exception("Connection failed. Please check your internet and try again."))
        }
    }

    suspend fun adminFetchFeedbackMessages(
        accessToken: String
    ): Result<List<CloudFeedbackMessageRow>> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/feedback_messages?select=*&order=created_at_millis.desc&limit=100")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        bodyStr,
                        "Could not load anonymous inbox (${resp.code}). Run supabase_v1_30_feedback.sql first."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                val arr = JSONArray(bodyStr)
                val list = ArrayList<CloudFeedbackMessageRow>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id", "").trim()
                    val msg = obj.optString("message", "").trim()
                    if (id.isEmpty() || msg.isEmpty()) continue
                    list.add(
                        CloudFeedbackMessageRow(
                            id = id,
                            message = msg,
                            category = obj.optString("category", "General").ifBlank { "General" },
                            university = obj.optString("university", "ALL").ifBlank { "ALL" },
                            stream = obj.optString("stream", "ALL").ifBlank { "ALL" },
                            appVersion = obj.optString("app_version", ""),
                            status = obj.optString("status", "NEW").uppercase(),
                            adminReplyNote = obj.optString("admin_reply_note", ""),
                            createdAtMillis = obj.optLong("created_at_millis", 0L)
                        )
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminUpdateFeedbackStatus(
        accessToken: String,
        feedbackId: String,
        status: String,
        adminNote: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        try {
            val encId = URLEncoder.encode(feedbackId, "UTF-8")
            val payload = JSONObject().apply {
                put("status", status.uppercase())
                if (adminNote != null) put("admin_reply_note", adminNote.trim())
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/feedback_messages?id=eq.$encId")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not update feedback status (${resp.code})."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Password Recovery, Change Password & Admin-Assisted Phone Resets ---

    /**
     * Triggers Supabase's built-in email password recovery flow (`POST /auth/v1/recover`).
     * Works for real Gmail/email accounts only (synthetic phone alias emails have no inbox).
     */
    suspend fun requestEmailPasswordReset(
        email: String,
        redirectTo: String? = "studysync://reset-password"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(Exception("Cloud service is not configured yet."))
        }
        val cleanEmail = email.trim()
        if (cleanEmail.length < 5 || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return@withContext Result.failure(Exception("Please enter a valid email address."))
        }
        if (PhoneAuthHelper.isSyntheticPhoneEmail(cleanEmail)) {
            return@withContext Result.failure(
                Exception("Phone-number accounts do not have an email inbox. Use the Phone Number tab to request an admin reset.")
            )
        }
        try {
            val payload = JSONObject().apply {
                put("email", cleanEmail)
            }
            val query = if (!redirectTo.isNullOrBlank()) {
                "?redirect_to=" + URLEncoder.encode(redirectTo, "UTF-8")
            } else ""
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/recover$query")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not send reset email (${resp.code}). Please try again."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (_: Exception) {
            Result.failure(Exception("Connection failed. Please check your internet and try again."))
        }
    }

    /**
     * Updates the currently signed-in (or recovery-token) user's password via `PUT /auth/v1/user`.
     */
    suspend fun updateMyPassword(
        accessToken: String,
        newPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(Exception("Cloud service is not configured yet."))
        }
        if (accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Your session expired. Please sign in again."))
        }
        if (newPassword.length < 6) {
            return@withContext Result.failure(Exception("New password must be at least 6 characters."))
        }
        try {
            val payload = JSONObject().apply {
                put("password", newPassword)
            }
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/user")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .put(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not update password (${resp.code})."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (_: Exception) {
            Result.failure(Exception("Connection failed. Please check your internet and try again."))
        }
    }

    /**
     * Submits a phone-number password reset request to `public.password_reset_requests`
     * via the SECURITY DEFINER RPC `submit_password_reset_request`.
     * Verifies server-side that the phone number is registered and stores the student's
     * active WhatsApp delivery number.
     */
    suspend fun submitPhonePasswordResetRequest(
        phoneNumber: String,
        whatsappNumber: String = "",
        fullNameHint: String,
        universityHint: String,
        note: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(Exception("Cloud service is not configured yet."))
        }
        val normalized = PhoneAuthHelper.normalizePhoneNumber(phoneNumber)
            ?: return@withContext Result.failure(
                Exception("Please enter a valid phone number (e.g. 0712 345 678 or +255712345678).")
            )
        val normalizedWa = if (whatsappNumber.isBlank()) {
            normalized
        } else {
            PhoneAuthHelper.normalizePhoneNumber(whatsappNumber)
                ?: return@withContext Result.failure(
                    Exception("Please enter a valid active WhatsApp number (e.g. 0712 345 678 or +255712345678).")
                )
        }
        try {
            val payload = JSONObject().apply {
                put("p_phone_number", normalized)
                put("p_whatsapp_number", normalizedWa)
                put("p_full_name_hint", fullNameHint.trim().take(120))
                put("p_university_hint", universityHint.trim().take(60))
                put("p_note", note.trim().take(500))
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/submit_password_reset_request")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val friendly = if (bodyStr.contains("submit_password_reset_request", ignoreCase = true) || resp.code == 404) {
                        "Reset request table is not updated yet. Please run supabase_v1_44_verified_reset_whatsapp.sql in Supabase SQL Editor."
                    } else {
                        parseFriendlyError(bodyStr, "Could not submit reset request (${resp.code}).")
                    }
                    return@withContext Result.failure(Exception(friendly))
                }
                val parsed = runCatching { JSONObject(bodyStr) }.getOrNull()
                if (parsed != null && parsed.has("ok") && !parsed.optBoolean("ok", true)) {
                    return@withContext when (parsed.optString("error", "").uppercase()) {
                        "NOT_REGISTERED" -> Result.failure(
                            PhoneNotRegisteredException("This phone number is not registered. Check the digits or create a new account.")
                        )
                        "INVALID_WHATSAPP" -> Result.failure(
                            Exception("Please enter a valid active WhatsApp number.")
                        )
                        "INVALID_PHONE" -> Result.failure(
                            Exception("Please enter a valid phone number.")
                        )
                        else -> Result.failure(Exception("Could not verify this phone number right now."))
                    }
                }
                Result.success(Unit)
            }
        } catch (_: Exception) {
            Result.failure(Exception("Connection failed. Please check your internet and try again."))
        }
    }

    suspend fun adminFetchPasswordResetRequests(
        accessToken: String
    ): Result<List<CloudPasswordResetRequestRow>> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/password_reset_requests?select=*&order=created_at_millis.desc&limit=200")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val friendly = if (bodyStr.contains("password_reset_requests", ignoreCase = true) || resp.code == 404) {
                        "Run supabase_v1_44_verified_reset_whatsapp.sql in Supabase SQL Editor first."
                    } else {
                        parseFriendlyError(bodyStr, "Could not load reset requests (${resp.code}).")
                    }
                    return@withContext Result.failure(Exception(friendly))
                }
                val arr = JSONArray(bodyStr)
                val list = ArrayList<CloudPasswordResetRequestRow>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val resolvedAt = if (obj.isNull("resolved_at_millis")) null else obj.optLong("resolved_at_millis")
                    list.add(
                        CloudPasswordResetRequestRow(
                            id = obj.optString("id"),
                            phoneNumber = obj.optString("phone_number"),
                            whatsappNumber = obj.optString("whatsapp_number", ""),
                            fullNameHint = obj.optString("full_name_hint", ""),
                            universityHint = obj.optString("university_hint", ""),
                            note = obj.optString("note", ""),
                            status = obj.optString("status", "PENDING").uppercase(),
                            adminNote = obj.optString("admin_note", ""),
                            createdAtMillis = obj.optLong("created_at_millis", 0L),
                            resolvedAtMillis = resolvedAt
                        )
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Calls the `admin-reset-password` Supabase Edge Function so the service role key
     * stays strictly server-side while setting a student's temporary password.
     */
    suspend fun adminResolvePasswordResetViaEdgeFunction(
        accessToken: String,
        requestId: String,
        phoneNumber: String,
        newPassword: String,
        adminNote: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        try {
            val payload = JSONObject().apply {
                put("request_id", requestId)
                put("phone_number", phoneNumber)
                put("new_password", newPassword)
                put("admin_note", adminNote.trim())
            }
            val req = Request.Builder()
                .url("$baseUrl/functions/v1/admin-reset-password")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val friendly = if (resp.code == 404) {
                        "Edge Function 'admin-reset-password' is not deployed yet. Deploy supabase/functions/admin-reset-password first, or reset manually in Supabase Auth."
                    } else {
                        val errJson = runCatching { JSONObject(bodyStr).optString("error") }.getOrDefault("")
                        errJson.ifBlank {
                            parseFriendlyError(bodyStr, "Could not reset password (${resp.code}).")
                        }
                    }
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminUpdatePasswordResetStatus(
        accessToken: String,
        requestId: String,
        status: String,
        adminNote: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) {
            return@withContext Result.failure(Exception("Admin session is not active."))
        }
        try {
            val encId = URLEncoder.encode(requestId, "UTF-8")
            val payload = JSONObject().apply {
                put("status", status.uppercase())
                put("admin_note", adminNote.trim())
                if (status.uppercase() != "PENDING") {
                    put("resolved_at_millis", System.currentTimeMillis())
                }
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/password_reset_requests?id=eq.$encId")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val friendly = parseFriendlyError(
                        resp.body?.string().orEmpty(),
                        "Could not update request status (${resp.code})."
                    )
                    return@withContext Result.failure(Exception(friendly))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseFriendlyError(
        rawBody: String,
        fallback: String,
        isPhoneFlow: Boolean = false
    ): String {
        return try {
            val obj = JSONObject(rawBody)
            val rawMsg = obj.optString("error_description")
                .ifEmpty { obj.optString("msg") }
                .ifEmpty { obj.optString("message") }
            when {
                rawMsg.contains("Invalid login credentials", ignoreCase = true) ->
                    if (isPhoneFlow) "Incorrect phone number or password." else "Incorrect phone/email or password."
                rawMsg.contains("User already registered", ignoreCase = true) ->
                    if (isPhoneFlow) "An account with this phone number already exists. Try signing in."
                    else "An account with this email already exists. Try signing in."
                rawMsg.contains("Password should be", ignoreCase = true) ->
                    "Password must be at least 6 characters."
                rawMsg.contains("Email not confirmed", ignoreCase = true) ->
                    if (isPhoneFlow) {
                        "Phone account awaits database auto-confirm trigger. Please run the latest SQL migration."
                    } else {
                        "Please verify your email address before signing in."
                    }
                rawMsg.isNotBlank() ->
                    rawMsg.replace("supabase", "server", ignoreCase = true)
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Verifies with Supabase Auth + public.profiles that the given access token
     * is currently active and belongs to a user whose server-side role is `admin`.
     */
    suspend fun verifyAdminSession(accessToken: String): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) return@withContext false
        try {
            val userReq = Request.Builder()
                .url("$baseUrl/auth/v1/user")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val userId = client.newCall(userReq).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                JSONObject(resp.body?.string().orEmpty()).optString("id", "").trim()
            }
            if (userId.isBlank()) return@withContext false
            val profile = fetchProfile(accessToken, userId) ?: return@withContext false
            profile.role.equals("admin", ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Revokes the current user's session on Supabase Auth upon sign-out.
     */
    suspend fun signOutRemote(accessToken: String): Unit = withContext(Dispatchers.IO) {
        if (!isConfigured() || accessToken.isBlank()) return@withContext
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/logout")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().close()
        }
    }
}
