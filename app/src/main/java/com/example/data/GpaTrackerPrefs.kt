package com.example.data

import android.content.Context
import com.example.domain.GpaCourseEntry
import com.example.domain.GpaSemester
import com.example.domain.TcuGrade
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Lightweight local JSON persistence for TCU 5.0 GPA semesters and courses.
 * Stored in SharedPreferences to avoid destructive Room schema migrations.
 */
object GpaTrackerPrefs {
    private const val PREFS_NAME = "studysync_gpa_tracker_prefs"
    private const val KEY_SEMESTERS_JSON = "semesters_json_v1"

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
                            add(
                                GpaCourseEntry(
                                    id = c.optString("id").ifBlank { UUID.randomUUID().toString() },
                                    courseCode = c.optString("courseCode", ""),
                                    courseName = c.optString("courseName", ""),
                                    credits = c.optDouble("credits", 3.0).coerceIn(0.5, 30.0),
                                    grade = TcuGrade.fromStored(c.optString("grade", "PENDING"))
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
                cArr.put(
                    JSONObject()
                        .put("id", c.id)
                        .put("courseCode", c.courseCode)
                        .put("courseName", c.courseName)
                        .put("credits", c.credits)
                        .put("grade", c.grade.name)
                )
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

    private fun defaultSemesters(): List<GpaSemester> = listOf(
        GpaSemester(id = "sem_1", title = "Year 1 • Semester 1", courses = emptyList())
    )
}
