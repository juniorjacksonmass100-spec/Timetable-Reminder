package com.example.cloud

import com.example.BuildConfig
import com.example.data.model.HabitItemEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.PersonalGoalEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Offline-safe Supabase REST client for Phase 3 synced tables:
 * - `public.personal_goals`
 * - `public.habit_items`
 * - `public.habit_logs`
 *
 * NOTE: Personal Diary (`diary_entries`) is strictly device-only and intentionally has NO cloud sync.
 */
object GrowthCloudSync {

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val baseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    private val apiKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") &&
            apiKey.isNotBlank() &&
            !apiKey.contains("YOUR_SUPABASE_ANON_KEY")

    // --- Personal Goals ---

    suspend fun fetchGoals(accessToken: String): Result<List<PersonalGoalEntity>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured || accessToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in."))
            }
            try {
                val url = "$baseUrl/rest/v1/personal_goals?select=id,title,description,category,target_value,current_value,unit_label,milestones_json,deadline_millis,is_completed,is_deleted,updated_at_millis&order=updated_at_millis.desc&limit=300"
                val req = Request.Builder()
                    .url(url)
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Goals sync unavailable (${resp.code})."))
                    }
                    val arr = JSONArray(bodyStr)
                    val rows = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("id", "").trim()
                            if (id.isEmpty()) continue
                            add(
                                PersonalGoalEntity(
                                    id = id,
                                    title = obj.optString("title", ""),
                                    description = obj.optString("description", ""),
                                    category = obj.optString("category", PersonalGoalEntity.CATEGORY_ACADEMIC),
                                    targetValue = obj.optDouble("target_value", 100.0),
                                    currentValue = obj.optDouble("current_value", 0.0),
                                    unitLabel = obj.optString("unit_label", "%"),
                                    milestonesJson = obj.optString("milestones_json", "[]"),
                                    deadlineMillis = obj.optLong("deadline_millis", 0L),
                                    isCompleted = obj.optBoolean("is_completed", false),
                                    isDeleted = obj.optBoolean("is_deleted", false),
                                    pendingSync = false,
                                    updatedAtMillis = obj.optLong("updated_at_millis", 0L)
                                )
                            )
                        }
                    }
                    Result.success(rows)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun upsertGoal(accessToken: String, userId: String, goal: PersonalGoalEntity): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!isConfigured || accessToken.isBlank() || userId.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in."))
            }
            try {
                val payload = JSONObject().apply {
                    put("id", goal.id)
                    put("user_id", userId)
                    put("title", goal.title)
                    put("description", goal.description)
                    put("category", goal.category)
                    put("target_value", goal.targetValue)
                    put("current_value", goal.currentValue)
                    put("unit_label", goal.unitLabel)
                    put("milestones_json", goal.milestonesJson.ifBlank { "[]" })
                    put("deadline_millis", goal.deadlineMillis)
                    put("is_completed", goal.isCompleted)
                    put("is_deleted", goal.isDeleted)
                    put("updated_at_millis", goal.updatedAtMillis)
                }
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/personal_goals?on_conflict=id")
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $accessToken")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(payload.toString().toRequestBody(JSON_MEDIA))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Goal upload failed (${resp.code})."))
                    }
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // --- Habit Items ---

    suspend fun fetchHabits(accessToken: String): Result<List<HabitItemEntity>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured || accessToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in."))
            }
            try {
                val url = "$baseUrl/rest/v1/habit_items?select=id,title,category,days_csv,preferred_time,target_per_week,reminder_enabled,is_archived,is_deleted,updated_at_millis&order=updated_at_millis.desc&limit=300"
                val req = Request.Builder()
                    .url(url)
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Habits sync unavailable (${resp.code})."))
                    }
                    val arr = JSONArray(bodyStr)
                    val rows = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("id", "").trim()
                            if (id.isEmpty()) continue
                            add(
                                HabitItemEntity(
                                    id = id,
                                    title = obj.optString("title", ""),
                                    category = obj.optString("category", HabitItemEntity.CATEGORY_STUDY),
                                    daysCsv = obj.optString("days_csv", "1,2,3,4,5,6,7"),
                                    preferredTime = obj.optString("preferred_time", "07:00"),
                                    targetPerWeek = obj.optInt("target_per_week", 7),
                                    reminderEnabled = obj.optBoolean("reminder_enabled", false),
                                    isArchived = obj.optBoolean("is_archived", false),
                                    isDeleted = obj.optBoolean("is_deleted", false),
                                    pendingSync = false,
                                    updatedAtMillis = obj.optLong("updated_at_millis", 0L)
                                )
                            )
                        }
                    }
                    Result.success(rows)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun upsertHabit(accessToken: String, userId: String, habit: HabitItemEntity): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!isConfigured || accessToken.isBlank() || userId.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in."))
            }
            try {
                val payload = JSONObject().apply {
                    put("id", habit.id)
                    put("user_id", userId)
                    put("title", habit.title)
                    put("category", habit.category)
                    put("days_csv", habit.daysCsv.ifBlank { "1,2,3,4,5,6,7" })
                    put("preferred_time", habit.preferredTime.ifBlank { "07:00" })
                    put("target_per_week", habit.targetPerWeek)
                    put("reminder_enabled", habit.reminderEnabled)
                    put("is_archived", habit.isArchived)
                    put("is_deleted", habit.isDeleted)
                    put("updated_at_millis", habit.updatedAtMillis)
                }
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/habit_items?on_conflict=id")
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $accessToken")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(payload.toString().toRequestBody(JSON_MEDIA))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Habit upload failed (${resp.code})."))
                    }
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // --- Habit Logs ---

    suspend fun fetchHabitLogs(accessToken: String): Result<List<HabitLogEntity>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured || accessToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in."))
            }
            try {
                val url = "$baseUrl/rest/v1/habit_logs?select=id,habit_id,date_key,completed_at_millis,day_of_week,hour_of_day,is_deleted,updated_at_millis&order=completed_at_millis.desc&limit=1000"
                val req = Request.Builder()
                    .url(url)
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Habit logs sync unavailable (${resp.code})."))
                    }
                    val arr = JSONArray(bodyStr)
                    val rows = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("id", "").trim()
                            val habitId = obj.optString("habit_id", "").trim()
                            if (id.isEmpty() || habitId.isEmpty()) continue
                            add(
                                HabitLogEntity(
                                    id = id,
                                    habitId = habitId,
                                    dateKey = obj.optString("date_key", ""),
                                    completedAtMillis = obj.optLong("completed_at_millis", 0L),
                                    dayOfWeek = obj.optInt("day_of_week", 1),
                                    hourOfDay = obj.optInt("hour_of_day", 7),
                                    isDeleted = obj.optBoolean("is_deleted", false),
                                    pendingSync = false,
                                    updatedAtMillis = obj.optLong("updated_at_millis", 0L)
                                )
                            )
                        }
                    }
                    Result.success(rows)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun upsertHabitLog(accessToken: String, userId: String, log: HabitLogEntity): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!isConfigured || accessToken.isBlank() || userId.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in."))
            }
            try {
                val payload = JSONObject().apply {
                    put("id", log.id)
                    put("user_id", userId)
                    put("habit_id", log.habitId)
                    put("date_key", log.dateKey)
                    put("completed_at_millis", log.completedAtMillis)
                    put("day_of_week", log.dayOfWeek)
                    put("hour_of_day", log.hourOfDay)
                    put("is_deleted", log.isDeleted)
                    put("updated_at_millis", log.updatedAtMillis)
                }
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/habit_logs?on_conflict=id")
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $accessToken")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(payload.toString().toRequestBody(JSON_MEDIA))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Habit log upload failed (${resp.code})."))
                    }
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
