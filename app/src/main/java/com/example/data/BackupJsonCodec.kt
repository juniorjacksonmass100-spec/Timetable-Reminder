package com.example.data

import com.example.data.model.AcademicNotificationSettings
import com.example.data.model.AssignmentEntity
import com.example.data.model.DiaryEntryEntity
import com.example.data.model.TimetableItem
import com.example.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JSON codec for offline local backups (v5, backwards-compatible with v4).
 * Uses zero storage permissions — paired with Android Storage Access Framework in Settings.
 */
object BackupJsonCodec {

    const val CURRENT_VERSION = 5

    data class BackupPreview(
        val version: Int,
        val timestampMillis: Long,
        val profileName: String,
        val university: String,
        val timetableCount: Int,
        val assignmentCount: Int,
        val diaryCount: Int,
        val hasSettings: Boolean
    )

    data class ParsedBackup(
        val preview: BackupPreview,
        val timetables: List<TimetableItem>,
        val assignments: List<AssignmentEntity>,
        val diaryEntries: List<DiaryEntryEntity>,
        val settingsPatch: SettingsPatch?
    )

    data class SettingsPatch(
        val autoEnabled: Boolean,
        val notifyPrevEvening: Boolean,
        val notifyDayMorning: Boolean,
        val notify1Hour: Boolean,
        val notify30Min: Boolean,
        val notifyAtStart: Boolean,
        val notifyAfterLectureEnd: Boolean
    )

    fun encode(
        profile: UserProfile,
        timetables: List<TimetableItem>,
        assignments: List<AssignmentEntity>,
        settings: AcademicNotificationSettings,
        diaryEntries: List<DiaryEntryEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("version", CURRENT_VERSION)
            put("timestamp", nowMillis)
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
                    put("itemCategory", a.itemCategory)
                    put("venue", a.venue)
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
            val dArray = JSONArray()
            diaryEntries.forEach { d ->
                dArray.put(JSONObject().apply {
                    put("id", d.id)
                    put("dateKey", d.dateKey)
                    put("title", d.title)
                    put("body", d.body)
                    put("moodTag", d.moodTag)
                    put("createdAtMillis", d.createdAtMillis)
                    put("updatedAtMillis", d.updatedAtMillis)
                    put("isFavorite", d.isFavorite)
                    put("isPrivate", d.isPrivate)
                    put("templateType", d.templateType)
                    put("linkedNoteIdsCsv", d.linkedNoteIdsCsv)
                })
            }
            put("diaryEntries", dArray)
        }
        return root.toString(2)
    }

    fun decode(rawJson: String): Result<ParsedBackup> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("The selected backup file is empty."))
        }
        return runCatching {
            val root = JSONObject(trimmed)
            val version = root.optInt("version", 0)
            if (version < 1 || version > CURRENT_VERSION + 2) {
                throw IllegalArgumentException("Unrecognized backup file format (missing or unsupported version).")
            }
            val hasRecognizedSection =
                root.has("timetables") || root.has("assignments") || root.has("diaryEntries") || root.has("profile")
            if (!hasRecognizedSection) {
                throw IllegalArgumentException("This JSON file does not look like a Timetable Reminder backup.")
            }

            val timestamp = root.optLong("timestamp", 0L)
            val profileObj = root.optJSONObject("profile")
            val profileName = profileObj?.optString("name", "").orEmpty()
            val university = profileObj?.optString("university", "").orEmpty()

            val timetables = mutableListOf<TimetableItem>()
            val tArray = root.optJSONArray("timetables")
            if (tArray != null) {
                for (i in 0 until tArray.length()) {
                    val obj = tArray.optJSONObject(i) ?: continue
                    val startTime = obj.optString("startTime", "").trim()
                    val endTime = obj.optString("endTime", "").trim()
                    val courseCode = obj.optString("courseCode", "").trim()
                    val courseName = obj.optString("courseName", "").trim()
                    val dayOfWeek = obj.optInt("dayOfWeek", 0)
                    if (dayOfWeek !in 1..7 || startTime.isEmpty() || (courseCode.isEmpty() && courseName.isEmpty())) {
                        continue
                    }
                    timetables.add(
                        TimetableItem(
                            stream = obj.optString("stream", "DEFAULT").ifBlank { "DEFAULT" },
                            groupName = obj.optString("groupName", "ALL").ifBlank { "ALL" },
                            dayOfWeek = dayOfWeek,
                            startTime = startTime,
                            endTime = endTime.ifBlank { startTime },
                            type = obj.optString("type", "Lecture").ifBlank { "Lecture" },
                            courseCode = courseCode,
                            courseName = courseName,
                            room = obj.optString("room", ""),
                            lecturer = obj.optString("lecturer", ""),
                            colorHex = obj.optString("colorHex", "#6C5CE7").ifBlank { "#6C5CE7" },
                            isOfficialSynced = false
                        )
                    )
                }
            }

            val assignments = mutableListOf<AssignmentEntity>()
            val aArray = root.optJSONArray("assignments")
            if (aArray != null) {
                for (i in 0 until aArray.length()) {
                    val obj = aArray.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    if (title.isEmpty()) continue
                    assignments.add(
                        AssignmentEntity(
                            title = title,
                            courseCode = obj.optString("courseCode", ""),
                            courseName = obj.optString("courseName", ""),
                            lecturer = obj.optString("lecturer", ""),
                            dueDateTimeMillis = obj.optLong("dueDateTimeMillis", System.currentTimeMillis()),
                            notes = obj.optString("notes", ""),
                            isCompleted = obj.optBoolean("isCompleted", false),
                            itemCategory = obj.optString("itemCategory", "ASSIGNMENT").ifBlank { "ASSIGNMENT" },
                            venue = obj.optString("venue", "")
                        )
                    )
                }
            }

            val diaryEntries = mutableListOf<DiaryEntryEntity>()
            val dArray = root.optJSONArray("diaryEntries")
            if (dArray != null) {
                for (i in 0 until dArray.length()) {
                    val obj = dArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val dateKey = obj.optString("dateKey", "").trim()
                    if (id.isEmpty() || dateKey.isEmpty()) continue
                    diaryEntries.add(
                        DiaryEntryEntity(
                            id = id,
                            dateKey = dateKey,
                            title = obj.optString("title", ""),
                            body = obj.optString("body", ""),
                            moodTag = obj.optString("moodTag", DiaryEntryEntity.MOOD_CALM).ifBlank { DiaryEntryEntity.MOOD_CALM },
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis()),
                            isFavorite = obj.optBoolean("isFavorite", false),
                            isPrivate = obj.optBoolean("isPrivate", false),
                            templateType = obj.optString("templateType", DiaryEntryEntity.TEMPLATE_FREE).ifBlank { DiaryEntryEntity.TEMPLATE_FREE },
                            linkedNoteIdsCsv = obj.optString("linkedNoteIdsCsv", "")
                        )
                    )
                }
            }

            val sObj = root.optJSONObject("settings")
            val settingsPatch = sObj?.let {
                SettingsPatch(
                    autoEnabled = it.optBoolean("autoEnabled", true),
                    notifyPrevEvening = it.optBoolean("notifyPrevEvening", true),
                    notifyDayMorning = it.optBoolean("notifyDayMorning", true),
                    notify1Hour = it.optBoolean("notify1Hour", true),
                    notify30Min = it.optBoolean("notify30Min", true),
                    notifyAtStart = it.optBoolean("notifyAtStart", true),
                    notifyAfterLectureEnd = it.optBoolean("notifyAfterLectureEnd", false)
                )
            }

            ParsedBackup(
                preview = BackupPreview(
                    version = version,
                    timestampMillis = timestamp,
                    profileName = profileName,
                    university = university,
                    timetableCount = timetables.size,
                    assignmentCount = assignments.size,
                    diaryCount = diaryEntries.size,
                    hasSettings = settingsPatch != null
                ),
                timetables = timetables,
                assignments = assignments,
                diaryEntries = diaryEntries,
                settingsPatch = settingsPatch
            )
        }
    }
}
