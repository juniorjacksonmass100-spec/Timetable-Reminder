package com.example.data

import android.content.Context
import com.example.domain.ManualSubjectOverride
import com.example.domain.SmartDailyObjective
import com.example.domain.SmartPlanThresholds
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Lightweight local persistence for Smart Plan intelligence settings, manual overrides,
 * daily academic objectives, and the once-per-account Smart Plan icon entrance flag.
 */
object SmartPlanPrefs {
    private const val PREFS_NAME = "studysync_smart_plan_prefs"
    private const val KEY_WEAK_THRESHOLD = "weak_threshold_pct_v1"
    private const val KEY_ATTENTION_CEILING = "attention_ceiling_pct_v1"
    private const val KEY_MIN_ASSESSMENTS = "min_graded_assessments_v1"
    private const val KEY_MANUAL_OVERRIDES_JSON = "manual_subject_overrides_v1"
    private const val KEY_OBJECTIVES_JSON = "daily_objectives_v1"
    private const val KEY_OBJECTIVES_DATE = "daily_objectives_date_v1"
    private const val KEY_INTRO_PLAYED_PREFIX = "smart_plan_intro_played_"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun todayKey(nowMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))

    // --- Once-only first sign-in Smart Plan icon intro ---
    fun introKeyForAccount(accountId: String): String {
        val clean = accountId.trim().lowercase(Locale.US).ifBlank { "default_local" }
        return "$KEY_INTRO_PLAYED_PREFIX$clean"
    }

    fun shouldPlayFirstSignInIntro(context: Context, accountId: String): Boolean {
        val key = introKeyForAccount(accountId)
        return !prefs(context).getBoolean(key, false)
    }

    fun markFirstSignInIntroPlayed(context: Context, accountId: String) {
        val key = introKeyForAccount(accountId)
        prefs(context).edit().putBoolean(key, true).apply()
    }

    // --- Configurable Thresholds ---
    fun loadThresholds(context: Context): SmartPlanThresholds {
        val p = prefs(context)
        return SmartPlanThresholds(
            weakThresholdPercent = p.getFloat(KEY_WEAK_THRESHOLD, 40f).toDouble(),
            attentionCeilingPercent = p.getFloat(KEY_ATTENTION_CEILING, 60f).toDouble(),
            strongThresholdPercent = 75.0,
            minGradedAssessments = p.getInt(KEY_MIN_ASSESSMENTS, 2)
        ).sanitized()
    }

    fun saveThresholds(context: Context, thresholds: SmartPlanThresholds) {
        val clean = thresholds.sanitized()
        prefs(context).edit()
            .putFloat(KEY_WEAK_THRESHOLD, clean.weakThresholdPercent.toFloat())
            .putFloat(KEY_ATTENTION_CEILING, clean.attentionCeilingPercent.toFloat())
            .putInt(KEY_MIN_ASSESSMENTS, clean.minGradedAssessments)
            .apply()
    }

    // --- Manual Subject Overrides ---
    fun loadManualOverrides(context: Context): Map<String, ManualSubjectOverride> {
        val raw = prefs(context).getString(KEY_MANUAL_OVERRIDES_JSON, null)?.takeIf { it.isNotBlank() }
            ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val key = o.optString("subjectKey").trim()
                    if (key.isEmpty()) continue
                    val customMin = if (o.has("customMinutes") && !o.isNull("customMinutes")) {
                        o.optInt("customMinutes").coerceIn(15, 240)
                    } else null
                    put(
                        key,
                        ManualSubjectOverride(
                            subjectKey = key,
                            customMinutes = customMin,
                            isPinned = o.optBoolean("isPinned", false),
                            priorityBoost = o.optInt("priorityBoost", 0).coerceIn(-1, 1)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveManualOverrides(context: Context, map: Map<String, ManualSubjectOverride>) {
        val arr = JSONArray()
        map.values.forEach { ov ->
            val o = JSONObject()
                .put("subjectKey", ov.subjectKey)
                .put("isPinned", ov.isPinned)
                .put("priorityBoost", ov.priorityBoost.coerceIn(-1, 1))
            if (ov.customMinutes != null) o.put("customMinutes", ov.customMinutes)
            arr.put(o)
        }
        prefs(context).edit().putString(KEY_MANUAL_OVERRIDES_JSON, arr.toString()).apply()
    }

    // --- Daily Academic Objectives (scoped to today) ---
    fun loadObjectivesForToday(context: Context, nowMillis: Long = System.currentTimeMillis()): List<SmartDailyObjective> {
        val p = prefs(context)
        val savedDate = p.getString(KEY_OBJECTIVES_DATE, "")
        val today = todayKey(nowMillis)
        if (savedDate != today) return emptyList()
        val raw = p.getString(KEY_OBJECTIVES_JSON, null)?.takeIf { it.isNotBlank() } ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        SmartDailyObjective(
                            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = o.optString("title", ""),
                            subjectKey = o.optString("subjectKey").takeIf { it.isNotBlank() },
                            isCompleted = o.optBoolean("isCompleted", false),
                            isAutoGenerated = o.optBoolean("isAutoGenerated", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveObjectivesForToday(
        context: Context,
        list: List<SmartDailyObjective>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val arr = JSONArray()
        list.forEach { obj ->
            val o = JSONObject()
                .put("id", obj.id)
                .put("title", obj.title)
                .put("isCompleted", obj.isCompleted)
                .put("isAutoGenerated", obj.isAutoGenerated)
            if (obj.subjectKey != null) o.put("subjectKey", obj.subjectKey)
            arr.put(o)
        }
        prefs(context).edit()
            .putString(KEY_OBJECTIVES_DATE, todayKey(nowMillis))
            .putString(KEY_OBJECTIVES_JSON, arr.toString())
            .apply()
    }
}
