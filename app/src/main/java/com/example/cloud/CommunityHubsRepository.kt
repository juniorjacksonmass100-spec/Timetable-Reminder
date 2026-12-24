package com.example.cloud

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/**
 * Admin-managed campus community links (WhatsApp announcement channels & Telegram study groups).
 * Links are never fabricated — null/blank URLs gracefully fall back to contacting Admin on WhatsApp.
 */
data class CommunityHubItem(
    val universityKey: String,
    val displayName: String,
    val whatsappUrl: String? = null,
    val telegramUrl: String? = null,
    val channelNote: String = ""
) {
    val hasAnyVerifiedLink: Boolean
        get() = !whatsappUrl.isNullOrBlank() || !telegramUrl.isNullOrBlank()
}

object CommunityHubsRepository {
    private const val PREFS_NAME = "community_hubs_cache"
    private const val KEY_JSON = "cached_hubs_json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val baseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    private val apiKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    fun isConfigured(): Boolean =
        baseUrl.startsWith("https://") &&
            apiKey.isNotBlank() &&
            !apiKey.contains("YOUR_SUPABASE_ANON_KEY")

    fun loadCached(context: Context): List<CommunityHubItem> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null)
            .orEmpty()
        return if (raw.isBlank()) emptyList() else parseJson(raw)
    }

    suspend fun fetchHubs(context: Context): Result<List<CommunityHubItem>> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.success(loadCached(context))
        }
        runCatching {
            val url = "$baseUrl/rest/v1/community_hubs" +
                "?select=university_key,display_name,whatsapp_url,telegram_url,channel_note" +
                "&is_active=eq.true&order=display_name.asc&limit=100"
            val req = Request.Builder()
                .url(url)
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $apiKey")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    // If the optional table is not yet created, keep app smooth with cache / empty state
                    if (resp.code == 404 || body.contains("community_hubs", ignoreCase = true)) {
                        return@runCatching loadCached(context)
                    }
                    error("Could not load community hubs (${resp.code}).")
                }
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_JSON, body)
                    .apply()
                parseJson(body)
            }
        }
    }

    fun isSafeCommunityUrl(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        if (!clean.startsWith("https://")) return false
        return clean.startsWith("https://chat.whatsapp.com/") ||
            clean.startsWith("https://whatsapp.com/channel/") ||
            clean.startsWith("https://t.me/") ||
            clean.startsWith("https://telegram.me/")
    }

    internal fun parseJson(raw: String): List<CommunityHubItem> = runCatching {
        val arr = JSONArray(raw)
        val out = ArrayList<CommunityHubItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val key = obj.optString("university_key", "").trim()
            val name = obj.optString("display_name", "").trim()
            if (key.isEmpty() || name.isEmpty()) continue
            val wa = obj.optString("whatsapp_url", "").trim().takeIf { isSafeCommunityUrl(it) }
            val tg = obj.optString("telegram_url", "").trim().takeIf { isSafeCommunityUrl(it) }
            out.add(
                CommunityHubItem(
                    universityKey = key,
                    displayName = name,
                    whatsappUrl = wa,
                    telegramUrl = tg,
                    channelNote = obj.optString("channel_note", "").trim()
                )
            )
        }
        out
    }.getOrDefault(emptyList())
}
