package com.example.cloud

import com.example.BuildConfig
import com.example.data.model.AchievementStateEntity
import com.example.data.model.XpEventEntity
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
 * Offline-safe Supabase REST sync for Phase 4 Achievements & XP events.
 */
object ProgressCloudSync {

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

    suspend fun fetchAchievements(accessToken: String): Result<List<AchievementStateEntity>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured || accessToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in."))
            }
            try {
                val url = "$baseUrl/rest/v1/user_achievements?select=badge_id,unlocked_at_millis,progress_value,updated_at_millis&limit=100"
                val req = Request.Builder()
                    .url(url)
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Achievements sync unavailable (${resp.code})."))
                    }
                    val arr = JSONArray(bodyStr)
                    val rows = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("badge_id", "").trim()
                            if (id.isEmpty()) continue
                            add(
                                AchievementStateEntity(
                                    badgeId = id,
                                    unlockedAtMillis = obj.optLong("unlocked_at_millis", 0L),
                                    progressValue = obj.optInt("progress_value", 0),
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

    suspend fun upsertAchievement(
        accessToken: String,
        userId: String,
        state: AchievementStateEntity
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured || accessToken.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Not signed in."))
        }
        try {
            val payload = JSONObject().apply {
                put("user_id", userId)
                put("badge_id", state.badgeId)
                put("unlocked_at_millis", state.unlockedAtMillis)
                put("progress_value", state.progressValue)
                put("updated_at_millis", state.updatedAtMillis)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/user_achievements?on_conflict=user_id,badge_id")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Achievement upload failed (${resp.code})."))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertXpEvent(
        accessToken: String,
        userId: String,
        event: XpEventEntity
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured || accessToken.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Not signed in."))
        }
        try {
            val payload = JSONObject().apply {
                put("id", event.id)
                put("user_id", userId)
                put("source_type", event.sourceType)
                put("source_key", event.sourceKey)
                put("xp_amount", event.xpAmount)
                put("date_key", event.dateKey)
                put("created_at_millis", event.createdAtMillis)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/user_xp_events?on_conflict=id")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("XP event upload failed (${resp.code})."))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
