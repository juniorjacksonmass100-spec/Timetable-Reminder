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
    val themeMode: String = "AUTO_TIME",     // AUTO_TIME, PERMANENT_LIGHT, PERMANENT_DARK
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
    val repeatRule: String = "NONE" // "NONE", "DAILY", "WEEKLY"
)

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

