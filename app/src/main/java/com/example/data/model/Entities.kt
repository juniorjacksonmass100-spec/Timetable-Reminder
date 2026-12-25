package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * User profile information, auth session, cascading academic programme selection, and personalisation.
 */
@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val termsAcceptedAtMillis: Long = 0L,
    val university: String = "IFM",
    val campus: String = "Main Campus",
    val course: String = "BEF",
    val yearLevel: Int = 2,
    val stream: String = "BEF 2A",
    val groupName: String = "G1",
    val authUserId: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val role: String = "student",
    val lastSyncedVersion: Int = 0,
    val isLoggedIn: Boolean = false,
    val avatarUri: String? = null,
    val customBackgroundUri: String? = null,
    val backgroundBlur: Float = 0f,
    val backgroundBrightness: Float = 0.85f,
    val themeMode: String = "PERMANENT_DARK", // AUTO_TIME, PERMANENT_LIGHT, PERMANENT_DARK
    val themeStyle: String = "GENTS",        // GENTS, LADIES, CLASSIC
    val reducedMotion: Boolean = false,
    val defaultSoundKey: String = "sound_cute_notification",
    val vibrationEnabled: Boolean = true,
    val isOnboarded: Boolean = false,
    val language: String = "en",
    val isTimetableSuspended: Boolean = false,
    val timetableSuspensionMessage: String = "",
    val officialTestsEnabled: Boolean = true,
    val graceEndsAtMillis: Long = 0L,
    val planTier: String = "GRACE",
    val billingEnabled: Boolean = false
)

/**
 * Dynamic academic programme entry cached locally from cloud / bundled catalog.
 */
@Entity(tableName = "programs")
data class ProgramEntity(
    @PrimaryKey val stream: String,
    val university: String = "IFM",
    val campus: String = "Main Campus",
    val course: String,
    val courseName: String,
    val yearLevel: Int,
    val streamLabel: String = "All Students",
    val groupsCsv: String = "ALL",
    val isActive: Boolean = true
) {
    fun availableGroups(): List<String> =
        groupsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("ALL") }
}

/**
 * University lecture and tutorial timetable item.
 */
@Entity(tableName = "timetable_items")
data class TimetableItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val stream: String = "BEF 2A",
    val groupName: String = "ALL",
    val dayOfWeek: Int, // 1 = Monday, 2 = Tuesday, ..., 7 = Sunday
    val startTime: String, // e.g. "10:00"
    val endTime: String,   // e.g. "12:00"
    val type: String,      // "Lecture", "Tutorial", "Practical Lab", "Self Study"
    val courseCode: String,
    val courseName: String,
    val room: String,
    val lecturer: String,
    val colorHex: String = "#6C5CE7",
    val isEnabled: Boolean = true,
    val isOfficialSynced: Boolean = true
)

/**
 * Student assignment linked to a course/module with multi-stage deadline reminders.
 */
@Entity(tableName = "assignments")
data class AssignmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val courseCode: String = "",
    val courseName: String,
    val lecturer: String = "",
    val dueDateTimeMillis: Long,
    val notes: String = "",
    val notifyThreeDaysBefore: Boolean = true,
    val notifyOneDayBefore: Boolean = true,
    val notifySixHoursBefore: Boolean = false,
    val notifyOneHourBefore: Boolean = true,
    val notifyAtDueTime: Boolean = false,
    val soundKey: String = "sound_cute_notification",
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val itemCategory: String = "ASSIGNMENT", // "ASSIGNMENT", "CAT", "UE_EXAM"
    val venue: String = "",
    val notifySevenDaysBefore: Boolean = false,
    val notifyTwoHoursBefore: Boolean = false,
    val officialKey: String = "" // Non-empty for synced official tests/exams
)

/**
 * Daily lecture/tutorial completion marker ("Done" tick) per dateKey (yyyy-MM-dd).
 */
@Entity(tableName = "session_completions")
data class SessionCompletionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timetableId: Long,
    val courseKey: String,
    val dateKey: String,
    val completedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Daily routine activity (wake up, devotion, study, exercise, sleep, etc.)
 */
@Entity(tableName = "routine_items")
data class RoutineItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val dayOfWeek: Int = 0,
    val startTime: String,
    val endTime: String,
    val isCompleted: Boolean = false,
    val priority: String = "MEDIUM",
    val soundKey: String = "sound_morning_chime",
    val syncId: String = java.util.UUID.randomUUID().toString(),
    val isDeleted: Boolean = false,
    val pendingSync: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val daysCsv: String = "1,2,3,4,5,6,7",
    val lastCompletedDate: String = ""
) {
    fun enabledDaysSet(): Set<Int> =
        daysCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
            .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }

    fun isActiveOnDay(isoDay: Int): Boolean = isoDay in enabledDaysSet()
}

/**
 * Personal academic reminder and task item (assignments, exams, deadlines).
 */
@Entity(tableName = "reminders")
data class ReminderItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: String = "Assignment",
    val dueDateTimeMillis: Long,
    val priority: String = "HIGH",
    val isCompleted: Boolean = false,
    val soundKey: String = "sound_cute_notification",
    val repeatRule: String = "NONE", // "NONE", "DAILY", "WEEKLY"
    val alertMode: String = ALERT_MODE_FULL_SCREEN, // "FULL_SCREEN", "POP_UP"
    val customPhotoPath: String = "",
    val customAudioLabel: String = ""
) {
    companion object {
        const val ALERT_MODE_FULL_SCREEN = "FULL_SCREEN"
        const val ALERT_MODE_POP_UP = "POP_UP"
    }

    val isFullScreenAlert: Boolean
        get() = !alertMode.equals(ALERT_MODE_POP_UP, ignoreCase = true)
}

/**
 * Academic notification settings for automatic lecture, tutorial & post-lecture scheduling.
 */
@Entity(tableName = "academic_notification_settings")
data class AcademicNotificationSettings(
    @PrimaryKey val id: Int = 1,
    val autoAcademicNotificationsEnabled: Boolean = true,
    val notifyPreviousEvening: Boolean = true,
    val previousEveningTime: String = "19:00",
    val notifyDayMorning: Boolean = true,
    val dayMorningTime: String = "07:00",
    val notifyOneHourBefore: Boolean = true,
    val notifyThirtyMinBefore: Boolean = true,
    val notifyAtStartTime: Boolean = true,
    val notifyAfterLectureEnd: Boolean = true,
    val lectureSoundKey: String = "sound_gentle_bell",
    val tutorialSoundKey: String = "sound_soft_piano",
    val assignmentSoundKey: String = "sound_cute_notification",
    val personalSoundKey: String = "sound_calm_melody"
)

/**
 * Post-lecture reflection / check-in logged by the student after a session ends.
 */
@Entity(tableName = "lecture_checkins")
data class LectureCheckInEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val stream: String,
    val courseCode: String,
    val courseName: String,
    val sessionType: String = "Lecture",
    val rating: String, // "Great", "Okay", "Tough"
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Admin-published campus announcement or urgent notice cached locally for offline ticker display.
 */
@Entity(tableName = "announcements")
data class AnnouncementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val message: String,
    val priority: String = "NORMAL", // "URGENT", "NORMAL"
    val targetUniversity: String = "ALL",
    val targetStream: String = "ALL",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val expiresAtMillis: Long = 0L, // 0L means no expiration
    val isRead: Boolean = false
)

/**
 * Daily completion log for routine consistency & streak analytics.
 */
@Entity(tableName = "routine_logs")
data class RoutineLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineSyncId: String,
    val dateKey: String, // yyyy-MM-dd
    val completedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Completed Study Focus Mode sessions for deep-work tracking & progress analytics.
 */
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseCode: String = "",
    val courseName: String = "",
    val durationMinutes: Int,
    val completedAtMillis: Long = System.currentTimeMillis(),
    val modeLabel: String = "25m Pomodoro"
)

/**
 * Local or downloaded admin-curated PDF study document in the Personal Library.
 */
@Entity(tableName = "library_documents")
data class LibraryDocumentEntity(
    @PrimaryKey val id: String = "local_${java.util.UUID.randomUUID()}",
    val title: String,
    val description: String = "",
    val category: String = CATEGORY_NOTES, // EXAM, ASSIGNMENT, NOTES, GUIDE, BOOK
    val courseCode: String = "",
    val source: String = SOURCE_LOCAL, // LOCAL, ADMIN
    val storagePath: String = "",
    val localFilePath: String = "",
    val fileSizeBytes: Long = 0L,
    val lastOpenedPage: Int = 0,
    val lastOpenedAtMillis: Long = 0L,
    val isBookmarked: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val SOURCE_LOCAL = "LOCAL"
        const val SOURCE_ADMIN = "ADMIN"

        const val CATEGORY_EXAM = "EXAM"
        const val CATEGORY_ASSIGNMENT = "ASSIGNMENT"
        const val CATEGORY_NOTES = "NOTES"
        const val CATEGORY_GUIDE = "GUIDE"
        const val CATEGORY_BOOK = "BOOK"

        val ALL_CATEGORIES = listOf(
            CATEGORY_EXAM,
            CATEGORY_ASSIGNMENT,
            CATEGORY_NOTES,
            CATEGORY_GUIDE,
            CATEGORY_BOOK
        )
    }

    val isDownloadedLocally: Boolean
        get() = localFilePath.isNotBlank() && java.io.File(localFilePath).exists()
}

/**
 * Student academic note with optional checklist items, color tag, course code, and library PDF link.
 * Synced to Supabase per user via RLS (`public.study_notes`).
 */
@Entity(tableName = "study_notes")
data class StudyNoteEntity(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = "",
    val checklistJson: String = "[]",
    val colorTag: String = COLOR_DEFAULT,
    val courseCode: String = "",
    val linkedDocId: String = "",
    val isPinned: Boolean = false,
    val isDeleted: Boolean = false,
    val pendingSync: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    // v17 structured Notes & Personal Library fields (synced except local file paths & diary links)
    val categoryType: String = CATEGORY_ACADEMIC, // ACADEMIC or PERSONAL
    val notebookName: String = "",
    val tagsCsv: String = "",
    val isFavorite: Boolean = false,
    val templateType: String = TEMPLATE_BLANK,
    val photoPathsJson: String = "[]", // strictly device-local
    val attachmentPathsJson: String = "[]", // strictly device-local
    val linkedNoteIdsCsv: String = "",
    val linkedDiaryEntryIdsCsv: String = "", // strictly device-local cross-link
    val lastAccessedAtMillis: Long = 0L
) {
    companion object {
        const val COLOR_DEFAULT = "DEFAULT"
        const val COLOR_LAVENDER = "LAVENDER"
        const val COLOR_SAGE = "SAGE"
        const val COLOR_AMBER = "AMBER"
        const val COLOR_ROSE = "ROSE"
        const val COLOR_SKY = "SKY"

        const val CATEGORY_ACADEMIC = "ACADEMIC"
        const val CATEGORY_PERSONAL = "PERSONAL"

        const val TEMPLATE_BLANK = "BLANK"
        const val TEMPLATE_LECTURE = "LECTURE"
        const val TEMPLATE_CORNELL = "CORNELL"
        const val TEMPLATE_EXAM = "EXAM"
        const val TEMPLATE_CHECKLIST = "CHECKLIST"

        val ALL_COLOR_TAGS = listOf(
            COLOR_DEFAULT,
            COLOR_LAVENDER,
            COLOR_SAGE,
            COLOR_AMBER,
            COLOR_ROSE,
            COLOR_SKY
        )

        val ALL_TEMPLATES = listOf(
            TEMPLATE_BLANK,
            TEMPLATE_LECTURE,
            TEMPLATE_CORNELL,
            TEMPLATE_EXAM,
            TEMPLATE_CHECKLIST
        )
    }
}

data class NoteChecklistItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String,
    val checked: Boolean = false
)

object NoteChecklistCodec {
    fun decode(json: String): List<NoteChecklistItem> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val text = obj.optString("text", "").trim()
                    if (text.isNotEmpty()) {
                        add(
                            NoteChecklistItem(
                                id = obj.optString("id", "").ifBlank { "chk_$i" },
                                text = text,
                                checked = obj.optBoolean("checked", false)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encode(items: List<NoteChecklistItem>): String {
        val arr = org.json.JSONArray()
        items.forEach { item ->
            val trimmed = item.text.trim()
            if (trimmed.isNotEmpty()) {
                arr.put(
                    org.json.JSONObject().apply {
                        put("id", item.id.ifBlank { java.util.UUID.randomUUID().toString() })
                        put("text", trimmed)
                        put("checked", item.checked)
                    }
                )
            }
        }
        return arr.toString()
    }
}

/**
 * Personal goal with optional numeric target, milestones JSON, deadline, and cloud sync status.
 * Synced to Supabase per user via RLS (`public.personal_goals`).
 */
@Entity(tableName = "personal_goals")
data class PersonalGoalEntity(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val category: String = CATEGORY_ACADEMIC, // ACADEMIC, PERSONAL, FITNESS, SKILL, FINANCE
    val targetValue: Double = 100.0,
    val currentValue: Double = 0.0,
    val unitLabel: String = "%",
    val milestonesJson: String = "[]",
    val deadlineMillis: Long = 0L,
    val isCompleted: Boolean = false,
    val isDeleted: Boolean = false,
    val pendingSync: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val CATEGORY_ACADEMIC = "ACADEMIC"
        const val CATEGORY_PERSONAL = "PERSONAL"
        const val CATEGORY_FITNESS = "FITNESS"
        const val CATEGORY_SKILL = "SKILL"
        const val CATEGORY_FINANCE = "FINANCE"

        val ALL_CATEGORIES = listOf(
            CATEGORY_ACADEMIC,
            CATEGORY_PERSONAL,
            CATEGORY_FITNESS,
            CATEGORY_SKILL,
            CATEGORY_FINANCE
        )
    }

    /**
     * Computes progress in `0f..1f` using milestones when present, otherwise numeric target.
     */
    fun progressFraction(): Float {
        if (isCompleted) return 1f
        val milestones = GoalMilestoneCodec.decode(milestonesJson)
        if (milestones.isNotEmpty()) {
            val done = milestones.count { it.completed }
            return (done.toFloat() / milestones.size.toFloat()).coerceIn(0f, 1f)
        }
        return if (targetValue > 0.0) {
            (currentValue / targetValue).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
    }
}

data class GoalMilestone(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val completed: Boolean = false
)

object GoalMilestoneCodec {
    fun decode(json: String): List<GoalMilestone> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    if (title.isNotEmpty()) {
                        add(
                            GoalMilestone(
                                id = obj.optString("id", "").ifBlank { "ms_$i" },
                                title = title,
                                completed = obj.optBoolean("completed", false)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encode(items: List<GoalMilestone>): String {
        val arr = org.json.JSONArray()
        items.forEach { item ->
            val trimmed = item.title.trim()
            if (trimmed.isNotEmpty()) {
                arr.put(
                    org.json.JSONObject().apply {
                        put("id", item.id.ifBlank { java.util.UUID.randomUUID().toString() })
                        put("title", trimmed)
                        put("completed", item.completed)
                    }
                )
            }
        }
        return arr.toString()
    }
}

/**
 * Repeatable personal habit definition synced to Supabase (`public.habit_items`).
 * Records scheduled weekdays and preferred time-of-day for on-device pattern learning.
 */
@Entity(tableName = "habit_items")
data class HabitItemEntity(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val category: String = CATEGORY_STUDY, // STUDY, HEALTH, MINDSET, ROUTINE, SOCIAL
    val daysCsv: String = "1,2,3,4,5,6,7", // 1 = Mon .. 7 = Sun
    val preferredTime: String = "07:00",
    val targetPerWeek: Int = 7,
    val reminderEnabled: Boolean = false,
    val isArchived: Boolean = false,
    val isDeleted: Boolean = false,
    val pendingSync: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val CATEGORY_STUDY = "STUDY"
        const val CATEGORY_HEALTH = "HEALTH"
        const val CATEGORY_MINDSET = "MINDSET"
        const val CATEGORY_ROUTINE = "ROUTINE"
        const val CATEGORY_SOCIAL = "SOCIAL"

        val ALL_CATEGORIES = listOf(
            CATEGORY_STUDY,
            CATEGORY_HEALTH,
            CATEGORY_MINDSET,
            CATEGORY_ROUTINE,
            CATEGORY_SOCIAL
        )
    }

    fun scheduledDaysSet(): Set<Int> =
        daysCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
            .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }

    fun isScheduledOn(isoDay: Int): Boolean = isoDay in scheduledDaysSet()
}

/**
 * Habit completion log synced to Supabase (`public.habit_logs`).
 * Captures exact completion timestamp, weekday, and hour for Phase 4's Smart Companion Engine.
 */
@Entity(tableName = "habit_logs")
data class HabitLogEntity(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val habitId: String,
    val dateKey: String, // yyyy-MM-dd
    val completedAtMillis: Long = System.currentTimeMillis(),
    val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val hourOfDay: Int, // 0..23
    val isDeleted: Boolean = false,
    val pendingSync: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Strictly device-only Personal Diary entry.
 * NEVER uploaded to Supabase or cloud backups.
 */
@Entity(tableName = "diary_entries")
data class DiaryEntryEntity(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val dateKey: String, // yyyy-MM-dd
    val title: String = "",
    val body: String = "",
    val moodTag: String = MOOD_CALM, // GREAT, GOOD, CALM, TIRED, STRESSED
    val photoPath: String = "", // legacy single photo inside filesDir/diary_photos/
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    // v17 enriched device-only Diary fields
    val photoPathsJson: String = "[]",
    val attachmentPathsJson: String = "[]",
    val isFavorite: Boolean = false,
    val isPrivate: Boolean = false,
    val templateType: String = TEMPLATE_FREE,
    val linkedNoteIdsCsv: String = ""
) {
    companion object {
        const val MOOD_GREAT = "GREAT"
        const val MOOD_GOOD = "GOOD"
        const val MOOD_CALM = "CALM"
        const val MOOD_TIRED = "TIRED"
        const val MOOD_STRESSED = "STRESSED"

        const val TEMPLATE_FREE = "FREE"
        const val TEMPLATE_MORNING = "MORNING"
        const val TEMPLATE_EVENING = "EVENING"
        const val TEMPLATE_STUDY = "STUDY"

        val ALL_MOODS = listOf(
            MOOD_GREAT,
            MOOD_GOOD,
            MOOD_CALM,
            MOOD_TIRED,
            MOOD_STRESSED
        )

        val ALL_TEMPLATES = listOf(
            TEMPLATE_FREE,
            TEMPLATE_MORNING,
            TEMPLATE_EVENING,
            TEMPLATE_STUDY
        )
    }
}

/**
 * Unlocked milestone badge state synced to Supabase (`public.user_achievements`).
 */
@Entity(tableName = "achievement_states")
data class AchievementStateEntity(
    @PrimaryKey val badgeId: String,
    val unlockedAtMillis: Long = 0L,
    val progressValue: Int = 0,
    val pendingSync: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Idempotent XP event ledger synced to Supabase (`public.user_xp_events`).
 */
@Entity(tableName = "xp_events")
data class XpEventEntity(
    @PrimaryKey val id: String,
    val sourceType: String,
    val sourceKey: String,
    val xpAmount: Int,
    val dateKey: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = true
)

/**
 * Local-only Smart Companion Engine settings, quiet hours, and dismissed suggestion cooldowns.
 */
@Entity(tableName = "smart_preferences")
data class SmartPreferenceEntity(
    @PrimaryKey val id: Int = 1,
    val smartNotificationsEnabled: Boolean = true,
    val morningPlanHour: Int = 7,
    val eveningSummaryHour: Int = 20,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 6,
    val dismissedCooldownsJson: String = "{}",
    val lastMorningNotifDate: String = "",
    val lastEveningNotifDate: String = ""
)




