package com.example.data

import android.content.Context
import com.example.domain.CourseDifficulty
import com.example.domain.EstimatorCoursePlan
import com.example.domain.GpaAssessmentItem
import com.example.domain.GpaCourseEntry
import com.example.domain.GpaSemester
import com.example.domain.TcuGpaCalculator
import com.example.domain.TcuGrade
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Lightweight local JSON persistence for TCU 5.0 GPA semesters, courses, and Smart Estimator plan.
 * Stored in SharedPreferences to avoid destructive Room schema migrations.
 */
object GpaTrackerPrefs {
    private const val PREFS_NAME = "studysync_gpa_tracker_prefs"
    private const val KEY_SEMESTERS_JSON = "semesters_json_v1"
    private const val KEY_DEFAULT_CW_WEIGHT = "default_cw_weight_v1"
    private const val KEY_ESTIMATOR_SOURCES_JSON = "estimator_sources_json_v1"
    private const val KEY_ESTIMATOR_COURSES_JSON = "estimator_courses_json_v1"
    private const val KEY_ESTIMATOR_TARGET_GPA = "estimator_target_gpa_v1"
    private const val KEY_ESTIMATOR_INCLUDE_CGPA = "estimator_include_cgpa_v1"
    private const val KEY_ESTIMATOR_MIN_UE_PASS = "estimator_min_ue_pass_v1"

    fun loadDefaultCwWeight(context: Context): Double =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_DEFAULT_CW_WEIGHT, 40f)
            .toDouble()
            .coerceIn(0.0, 100.0)

    fun saveDefaultCwWeight(context: Context, cwWeight: Double) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_DEFAULT_CW_WEIGHT, cwWeight.coerceIn(0.0, 100.0).toFloat())
            .apply()
    }

    /**
     * Loads estimator coursework mark sources. Returns starter defaults (Individual Assignments 10%,
     * Tutorials 10%) only when never saved before; if the user explicitly deletes all sources ("[]"),
     * the empty list is preserved.
     */
    fun loadEstimatorSources(context: Context): List<GpaAssessmentItem> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_ESTIMATOR_SOURCES_JSON)) {
            return TcuGpaCalculator.defaultCourseworkSources()
        }
        val raw = prefs.getString(KEY_ESTIMATOR_SOURCES_JSON, null) ?: return emptyList()
        return runCatching {
            parseAssessments(JSONArray(raw))
        }.getOrDefault(emptyList())
    }

    fun saveEstimatorSources(context: Context, sources: List<GpaAssessmentItem>) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ESTIMATOR_SOURCES_JSON, serializeAssessments(sources).toString())
            .apply()
    }

    fun loadEstimatorTargetGpa(context: Context): Double =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_ESTIMATOR_TARGET_GPA, 4.5f)
            .toDouble()
            .coerceIn(0.0, 5.0)

    fun saveEstimatorTargetGpa(context: Context, targetGpa: Double) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_ESTIMATOR_TARGET_GPA, targetGpa.coerceIn(0.0, 5.0).toFloat())
            .apply()
    }

    fun loadEstimatorIncludeCurrentCgpa(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ESTIMATOR_INCLUDE_CGPA, false)

    fun saveEstimatorIncludeCurrentCgpa(context: Context, include: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ESTIMATOR_INCLUDE_CGPA, include)
            .apply()
    }

    fun loadEstimatorMinUePass(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ESTIMATOR_MIN_UE_PASS, true)

    fun saveEstimatorMinUePass(context: Context, enforce: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ESTIMATOR_MIN_UE_PASS, enforce)
            .apply()
    }

    fun loadEstimatorCourses(context: Context): List<EstimatorCoursePlan> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ESTIMATOR_COURSES_JSON, null)
            ?.takeIf { it.isNotBlank() }
            ?: return emptyList()

        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        EstimatorCoursePlan(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            courseCode = obj.optString("courseCode", ""),
                            courseName = obj.optString("courseName", ""),
                            credits = obj.optDouble("credits", 3.0).takeIf { it.isFinite() }?.coerceIn(0.5, 30.0) ?: 3.0,
                            difficulty = CourseDifficulty.fromStored(obj.optString("difficulty", "MEDIUM")),
                            cwWeight = obj.optDouble("cwWeight", 40.0).takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 40.0,
                            assessments = obj.optJSONArray("assessments")?.let { parseAssessments(it) } ?: emptyList()
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveEstimatorCourses(context: Context, courses: List<EstimatorCoursePlan>) {
        val arr = JSONArray()
        for (c in courses) {
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("courseCode", c.courseCode)
                    .put("courseName", c.courseName)
                    .put("credits", c.credits.coerceIn(0.5, 30.0))
                    .put("difficulty", c.difficulty.name)
                    .put("cwWeight", c.cwWeight.coerceIn(0.0, 100.0))
                    .put("assessments", serializeAssessments(c.assessments))
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ESTIMATOR_COURSES_JSON, arr.toString())
            .apply()
    }

    fun loadSemesters(context: Context): List<GpaSemester> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SEMESTERS_JSON, null)
            ?.takeIf { it.isNotBlank() }
            ?: return defaultSemesters()

        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val semObj = arr.getJSONObject(i)
                    val coursesArr = semObj.optJSONArray("courses") ?: JSONArray()
                    val courses = buildList {
                        for (j in 0 until coursesArr.length()) {
                            val c = coursesArr.getJSONObject(j)
                            val cwScore = if (c.has("courseworkScore") && !c.isNull("courseworkScore")) {
                                c.optDouble("courseworkScore")
                            } else null
                            val minUe = if (c.has("minUePassPercent") && !c.isNull("minUePassPercent")) {
                                c.optDouble("minUePassPercent")
                            } else null
                            val assessments = c.optJSONArray("assessments")?.let { parseAssessments(it) } ?: emptyList()
                            add(
                                GpaCourseEntry(
                                    id = c.optString("id").ifBlank { UUID.randomUUID().toString() },
                                    courseCode = c.optString("courseCode", ""),
                                    courseName = c.optString("courseName", ""),
                                    credits = c.optDouble("credits", 3.0).coerceIn(0.5, 30.0),
                                    grade = TcuGrade.fromStored(c.optString("grade", "PENDING")),
                                    cwWeight = c.optDouble("cwWeight", 40.0).coerceIn(0.0, 100.0),
                                    courseworkScore = cwScore,
                                    minUePassPercent = minUe,
                                    assessments = assessments
                                )
                            )
                        }
                    }
                    add(
                        GpaSemester(
                            id = semObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = semObj.optString("title", "Semester ${i + 1}"),
                            courses = courses
                        )
                    )
                }
            }.ifEmpty { defaultSemesters() }
        }.getOrDefault(defaultSemesters())
    }

    fun saveSemesters(context: Context, semesters: List<GpaSemester>) {
        val arr = JSONArray()
        for (sem in semesters) {
            val cArr = JSONArray()
            for (c in sem.courses) {
                val obj = JSONObject()
                    .put("id", c.id)
                    .put("courseCode", c.courseCode)
                    .put("courseName", c.courseName)
                    .put("credits", c.credits)
                    .put("grade", c.grade.name)
                    .put("cwWeight", c.cwWeight)
                    .put("assessments", serializeAssessments(c.assessments))
                if (c.courseworkScore != null) obj.put("courseworkScore", c.courseworkScore)
                if (c.minUePassPercent != null) obj.put("minUePassPercent", c.minUePassPercent)
                cArr.put(obj)
            }
            arr.put(
                JSONObject()
                    .put("id", sem.id)
                    .put("title", sem.title)
                    .put("courses", cArr)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SEMESTERS_JSON, arr.toString())
            .apply()
    }

    private fun parseAssessments(arr: JSONArray): List<GpaAssessmentItem> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val label = obj.optString("label", "")
            val weight = obj.optDouble("weightPercent", 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 0.0
            val scorePct: Double? = when {
                obj.has("scorePercent") && !obj.isNull("scorePercent") ->
                    obj.optDouble("scorePercent").takeIf { it.isFinite() }?.coerceIn(0.0, 100.0)
                obj.has("scoreObtained") && !obj.isNull("scoreObtained") && weight > 0.0 -> {
                    val legacy = obj.optDouble("scoreObtained").takeIf { it.isFinite() }
                    legacy?.let { ((it / weight) * 100.0).coerceIn(0.0, 100.0) }
                }
                else -> null
            }
            add(GpaAssessmentItem(label = label, weightPercent = weight, scorePercent = scorePct))
        }
    }

    private fun serializeAssessments(items: List<GpaAssessmentItem>): JSONArray {
        val arr = JSONArray()
        for (item in items) {
            val obj = JSONObject()
                .put("label", item.label)
                .put("weightPercent", item.weightPercent.coerceIn(0.0, 100.0))
            val pct = item.resolvedScorePercent()
            if (pct != null) {
                obj.put("scorePercent", pct.coerceIn(0.0, 100.0))
            }
            arr.put(obj)
        }
        return arr
    }

    private fun defaultSemesters(): List<GpaSemester> = listOf(
        GpaSemester(id = "sem_1", title = "Year 1 • Semester 1", courses = emptyList())
    )
}
