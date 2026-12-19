package com.example.data

import android.content.Context
import android.os.Build
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.AppDao
import com.example.data.model.*
import com.example.security.AppCryptoHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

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
        FocusSessionEntity::class,
        LibraryDocumentEntity::class,
        StudyNoteEntity::class,
        PersonalGoalEntity::class,
        HabitItemEntity::class,
        HabitLogEntity::class,
        DiaryEntryEntity::class,
        AchievementStateEntity::class,
        XpEventEntity::class,
        SmartPreferenceEntity::class
    ],
    version = 17,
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

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminders ADD COLUMN alertMode TEXT NOT NULL DEFAULT 'FULL_SCREEN'")
                db.execSQL("ALTER TABLE reminders ADD COLUMN customPhotoPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE reminders ADD COLUMN customAudioLabel TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `library_documents` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `courseCode` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `storagePath` TEXT NOT NULL,
                        `localFilePath` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `lastOpenedPage` INTEGER NOT NULL,
                        `lastOpenedAtMillis` INTEGER NOT NULL,
                        `isBookmarked` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_notes` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `checklistJson` TEXT NOT NULL,
                        `colorTag` TEXT NOT NULL,
                        `courseCode` TEXT NOT NULL,
                        `linkedDocId` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `pendingSync` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `personal_goals` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `targetValue` REAL NOT NULL,
                        `currentValue` REAL NOT NULL,
                        `unitLabel` TEXT NOT NULL,
                        `milestonesJson` TEXT NOT NULL,
                        `deadlineMillis` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `pendingSync` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `habit_items` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `daysCsv` TEXT NOT NULL,
                        `preferredTime` TEXT NOT NULL,
                        `targetPerWeek` INTEGER NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `pendingSync` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `habit_logs` (
                        `id` TEXT NOT NULL,
                        `habitId` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `completedAtMillis` INTEGER NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `hourOfDay` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `pendingSync` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `diary_entries` (
                        `id` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `moodTag` TEXT NOT NULL,
                        `photoPath` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `achievement_states` (
                        `badgeId` TEXT NOT NULL,
                        `unlockedAtMillis` INTEGER NOT NULL,
                        `progressValue` INTEGER NOT NULL,
                        `pendingSync` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`badgeId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `xp_events` (
                        `id` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceKey` TEXT NOT NULL,
                        `xpAmount` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `pendingSync` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `smart_preferences` (
                        `id` INTEGER NOT NULL,
                        `smartNotificationsEnabled` INTEGER NOT NULL,
                        `morningPlanHour` INTEGER NOT NULL,
                        `eveningSummaryHour` INTEGER NOT NULL,
                        `quietStartHour` INTEGER NOT NULL,
                        `quietEndHour` INTEGER NOT NULL,
                        `dismissedCooldownsJson` TEXT NOT NULL,
                        `lastMorningNotifDate` TEXT NOT NULL,
                        `lastEveningNotifDate` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Enriched Notes & Personal Library columns
                db.execSQL("ALTER TABLE study_notes ADD COLUMN categoryType TEXT NOT NULL DEFAULT 'ACADEMIC'")
                db.execSQL("ALTER TABLE study_notes ADD COLUMN notebookName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE study_notes ADD COLUMN tagsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE study_notes ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE study_notes ADD COLUMN templateType TEXT NOT NULL DEFAULT 'BLANK'")
                db.execSQL("ALTER TABLE study_notes ADD COLUMN photoPathsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE study_notes ADD COLUMN attachmentPathsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE study_notes ADD COLUMN linkedNoteIdsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE study_notes ADD COLUMN linkedDiaryEntryIdsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE study_notes ADD COLUMN lastAccessedAtMillis INTEGER NOT NULL DEFAULT 0")

                // Enriched device-only Diary columns
                db.execSQL("ALTER TABLE diary_entries ADD COLUMN photoPathsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE diary_entries ADD COLUMN attachmentPathsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE diary_entries ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE diary_entries ADD COLUMN isPrivate INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE diary_entries ADD COLUMN templateType TEXT NOT NULL DEFAULT 'FREE'")
                db.execSQL("ALTER TABLE diary_entries ADD COLUMN linkedNoteIdsCsv TEXT NOT NULL DEFAULT ''")
            }
        }

        private fun isRobolectricRuntime(): Boolean =
            Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

        private fun isPlaintextSqliteFile(dbFile: File): Boolean {
            if (!dbFile.exists() || !dbFile.isFile || dbFile.length() < 16L) return false
            val header = ByteArray(16)
            return runCatching {
                dbFile.inputStream().use { it.read(header) == 16 } &&
                    String(header, Charsets.US_ASCII) == "SQLite format 3\u0000"
            }.getOrDefault(false)
        }

        /**
         * Atomically migrates a legacy unencrypted SQLite file (`SQLite format 3\0`) to
         * SQLCipher AES-256 encryption using the exact same PBKDF2 key derivation as
         * [SupportOpenHelperFactory], while checkpointing WAL journals and preserving
         * PRAGMA user_version so existing students keep all local timetable, notes,
         * diary, and routine data cleanly on app update.
         */
        private fun migratePlaintextDbIfNeeded(
            context: Context,
            dbName: String,
            passphrase: ByteArray
        ): Boolean {
            val dbFile = context.getDatabasePath(dbName)
            if (!isPlaintextSqliteFile(dbFile)) return true

            val tempEncrypted = File(dbFile.parentFile, "${dbName}_enc_tmp")
            val backupPlain = File(dbFile.parentFile, "${dbName}_plain_bak")
            fun cleanupTempFiles(base: File) {
                if (base.exists()) base.delete()
                File("${base.absolutePath}-wal").delete()
                File("${base.absolutePath}-shm").delete()
                File("${base.absolutePath}-journal").delete()
            }
            cleanupTempFiles(tempEncrypted)

            return try {
                var userVersion = 0
                var plainTableCount = 0
                val plainDb = SQLiteDatabase.openDatabase(
                    dbFile.absolutePath,
                    ByteArray(0),
                    null,
                    SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                    null,
                    null
                )
                try {
                    plainDb.rawQuery("PRAGMA wal_checkpoint(TRUNCATE);", null)?.use { c ->
                        c.moveToFirst()
                    }
                    plainDb.rawQuery("PRAGMA journal_mode=DELETE;", null)?.use { c ->
                        c.moveToFirst()
                    }
                    plainDb.rawQuery("PRAGMA user_version;", null)?.use { c ->
                        if (c.moveToFirst()) userVersion = c.getInt(0)
                    }
                    plainDb.rawQuery("SELECT count(*) FROM sqlite_master;", null)?.use { c ->
                        if (c.moveToFirst()) plainTableCount = c.getInt(0)
                    }
                } finally {
                    plainDb.close()
                }

                val safePlainPath = dbFile.absolutePath.replace("'", "''")
                val encDb = SQLiteDatabase.openDatabase(
                    tempEncrypted.absolutePath,
                    passphrase,
                    null,
                    SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                    null,
                    null
                )
                try {
                    encDb.rawExecSQL("DROP TABLE IF EXISTS android_metadata;")
                    encDb.rawExecSQL("ATTACH DATABASE '$safePlainPath' AS plaintext KEY '';")
                    encDb.rawQuery("SELECT sqlcipher_export('main', 'plaintext');", null)?.use { c ->
                        c.moveToFirst()
                    }
                    if (userVersion > 0) {
                        encDb.rawExecSQL("PRAGMA main.user_version = $userVersion;")
                    }
                    encDb.rawExecSQL("DETACH DATABASE plaintext;")
                } finally {
                    encDb.close()
                }

                var verifiedTableCount = 0
                var verifiedVersion = 0
                val verifyDb = SQLiteDatabase.openDatabase(
                    tempEncrypted.absolutePath,
                    passphrase,
                    null,
                    SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                    null,
                    null
                )
                try {
                    verifyDb.rawQuery("SELECT count(*) FROM sqlite_master;", null)?.use { c ->
                        if (c.moveToFirst()) verifiedTableCount = c.getInt(0)
                    }
                    verifyDb.rawQuery("PRAGMA user_version;", null)?.use { c ->
                        if (c.moveToFirst()) verifiedVersion = c.getInt(0)
                    }
                } finally {
                    verifyDb.close()
                }
                check(
                    tempEncrypted.exists() &&
                        tempEncrypted.length() > 0L &&
                        verifiedTableCount >= plainTableCount &&
                        verifiedVersion == userVersion
                )

                cleanupTempFiles(backupPlain)
                File("${dbFile.absolutePath}-wal").delete()
                File("${dbFile.absolutePath}-shm").delete()
                File("${dbFile.absolutePath}-journal").delete()
                File("${tempEncrypted.absolutePath}-wal").delete()
                File("${tempEncrypted.absolutePath}-shm").delete()
                File("${tempEncrypted.absolutePath}-journal").delete()

                val backedUp = dbFile.renameTo(backupPlain)
                if (!backedUp) {
                    dbFile.copyTo(backupPlain, overwrite = true)
                    dbFile.delete()
                }
                val promoted = tempEncrypted.renameTo(dbFile) || run {
                    tempEncrypted.copyTo(dbFile, overwrite = true)
                    tempEncrypted.delete()
                    true
                }
                if (promoted) {
                    backupPlain.delete()
                } else {
                    backupPlain.renameTo(dbFile)
                    return false
                }
                true
            } catch (t: Throwable) {
                android.util.Log.e("AppDatabase", "SQLCipher plaintext migration failed", t)
                cleanupTempFiles(tempEncrypted)
                if (!dbFile.exists() && backupPlain.exists()) {
                    backupPlain.renameTo(dbFile)
                }
                false
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val appCtx = context.applicationContext
                val builder = Room.databaseBuilder(
                    appCtx,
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
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17
                    )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                getInstance(appCtx).populateInitialDefaults()
                            }
                        }
                    })
                    .fallbackToDestructiveMigration()

                if (!isRobolectricRuntime()) {
                    val sqlCipherLoaded = runCatching {
                        System.loadLibrary("sqlcipher")
                        true
                    }.getOrDefault(false)
                    if (sqlCipherLoaded) {
                        val passphrase = AppCryptoHelper.getOrCreateDatabasePassphrase(appCtx)
                        val readyForSqlCipher = migratePlaintextDbIfNeeded(appCtx, "studysync_local.db", passphrase)
                        if (readyForSqlCipher) {
                            builder.openHelperFactory(SupportOpenHelperFactory(passphrase))
                        }
                    }
                }

                val instance = builder.build()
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
