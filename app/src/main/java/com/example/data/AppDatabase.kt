package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.AppDao
import com.example.data.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        UserProfile::class,
        ProgramEntity::class,
        TimetableItem::class,
        AssignmentEntity::class,
        SessionCompletionEntity::class,
        RoutineItem::class,
        ReminderItem::class,
        AcademicNotificationSettings::class,
        LectureCheckInEntity::class,
        AnnouncementEntity::class,
        RoutineLogEntity::class,
        FocusSessionEntity::class
    ],
    version = 12,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN university TEXT NOT NULL DEFAULT 'IFM'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN campus TEXT NOT NULL DEFAULT 'Main Campus'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN course TEXT NOT NULL DEFAULT 'BEF'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN yearLevel INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE academic_notification_settings ADD COLUMN notifyAfterLectureEnd INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `programs` (
                        `stream` TEXT NOT NULL,
                        `university` TEXT NOT NULL,
                        `campus` TEXT NOT NULL,
                        `course` TEXT NOT NULL,
                        `courseName` TEXT NOT NULL,
                        `yearLevel` INTEGER NOT NULL,
                        `streamLabel` TEXT NOT NULL,
                        `groupsCsv` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        PRIMARY KEY(`stream`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lecture_checkins` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `stream` TEXT NOT NULL,
                        `courseCode` TEXT NOT NULL,
                        `courseName` TEXT NOT NULL,
                        `sessionType` TEXT NOT NULL,
                        `rating` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `announcements` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `targetUniversity` TEXT NOT NULL,
                        `targetStream` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `expiresAtMillis` INTEGER NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN phoneNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN termsAcceptedAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE routine_items ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE routine_items ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE routine_items ADD COLUMN pendingSync INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE routine_items ADD COLUMN updatedAtMillis INTEGER NOT NULL DEFAULT 0")
                // Remove only the 6 legacy built-in routines while preserving user-created ones
                db.execSQL(
                    """
                    DELETE FROM routine_items WHERE title IN (
                        'Morning Devotion & Reflection',
                        'Morning Routine & Healthy Breakfast',
                        'Fitness & Refreshment',
                        'Daily Review & Study Session',
                        'Personal Reading & Skill Building',
                        'Prepare Bags & Sleep Wind-down'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE routine_items
                    SET syncId = 'local_' || id || '_' || CAST(ABS(RANDOM()) AS TEXT),
                        updatedAtMillis = CASE WHEN updatedAtMillis = 0 THEN 1 ELSE updatedAtMillis END
                    WHERE syncId = ''
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN language TEXT NOT NULL DEFAULT 'en'")
                db.execSQL("ALTER TABLE preparation_items ADD COLUMN isRecurringWeekly INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE preparation_items ADD COLUMN lastResetWeekKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE routine_items ADD COLUMN daysCsv TEXT NOT NULL DEFAULT '1,2,3,4,5,6,7'")
                db.execSQL("ALTER TABLE routine_items ADD COLUMN lastCompletedDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE reminders ADD COLUMN repeatRule TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routine_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `routineSyncId` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `completedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `courseCode` TEXT NOT NULL,
                        `courseName` TEXT NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `completedAtMillis` INTEGER NOT NULL,
                        `modeLabel` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `preparation_items`")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `assignments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `courseCode` TEXT NOT NULL,
                        `courseName` TEXT NOT NULL,
                        `lecturer` TEXT NOT NULL,
                        `dueDateTimeMillis` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `notifyThreeDaysBefore` INTEGER NOT NULL,
                        `notifyOneDayBefore` INTEGER NOT NULL,
                        `notifySixHoursBefore` INTEGER NOT NULL,
                        `notifyOneHourBefore` INTEGER NOT NULL,
                        `notifyAtDueTime` INTEGER NOT NULL,
                        `soundKey` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `session_completions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timetableId` INTEGER NOT NULL,
                        `courseKey` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `completedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE assignments ADD COLUMN itemCategory TEXT NOT NULL DEFAULT 'ASSIGNMENT'")
                db.execSQL("ALTER TABLE assignments ADD COLUMN venue TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE assignments ADD COLUMN notifySevenDaysBefore INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE assignments ADD COLUMN notifyTwoHoursBefore INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE assignments ADD COLUMN officialKey TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN isTimetableSuspended INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN timetableSuspensionMessage TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN officialTestsEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN themeStyle TEXT NOT NULL DEFAULT 'CLASSIC'")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN graceEndsAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN planTier TEXT NOT NULL DEFAULT 'GRACE'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN billingEnabled INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "studysync_local.db"
                )
                    .addMigrations(
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12
                    )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                getInstance(context).populateInitialDefaults()
                            }
                        }
                    })
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    suspend fun populateInitialDefaults() {
        val dao = appDao()

        if (dao.getUserProfileSync() == null) {
            dao.saveUserProfile(
                UserProfile(
                    id = 1,
                    name = "",
                    email = "",
                    university = "IFM",
                    campus = "Main Campus",
                    course = "BEF",
                    yearLevel = 2,
                    stream = "BEF 2A",
                    groupName = "G1",
                    isLoggedIn = false,
                    isOnboarded = false
                )
            )
        }

        if (dao.getAcademicSettingsSync() == null) {
            dao.saveAcademicSettings(
                AcademicNotificationSettings(
                    id = 1,
                    autoAcademicNotificationsEnabled = true,
                    notifyPreviousEvening = true,
                    previousEveningTime = "19:00",
                    notifyDayMorning = true,
                    dayMorningTime = "07:00",
                    notifyOneHourBefore = true,
                    notifyThirtyMinBefore = true,
                    notifyAtStartTime = true,
                    notifyAfterLectureEnd = true,
                    lectureSoundKey = "sound_gentle_bell",
                    tutorialSoundKey = "sound_soft_piano",
                    assignmentSoundKey = "sound_cute_notification",
                    personalSoundKey = "sound_calm_melody"
                )
            )
        }
    }
}
