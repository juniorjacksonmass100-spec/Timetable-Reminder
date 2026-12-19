package com.example.data.dao

import androidx.room.*
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    // --- User Profile ---
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun getUserProfile(): Flow<UserProfile?>

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    suspend fun getUserProfileSync(): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveUserProfile(profile: UserProfile)

    // --- Programs Catalog ---
    @Query("SELECT * FROM programs WHERE isActive = 1 ORDER BY university ASC, campus ASC, course ASC, yearLevel ASC, stream ASC")
    fun getAllActivePrograms(): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM programs WHERE isActive = 1 ORDER BY university ASC, campus ASC, course ASC, yearLevel ASC, stream ASC")
    suspend fun getAllActiveProgramsSync(): List<ProgramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrograms(programs: List<ProgramEntity>)

    @Query("DELETE FROM programs")
    suspend fun clearPrograms()

    @Transaction
    suspend fun replacePrograms(programs: List<ProgramEntity>) {
        clearPrograms()
        upsertPrograms(programs)
    }

    // --- Timetable Items ---
    @Query("SELECT * FROM timetable_items ORDER BY dayOfWeek ASC, startTime ASC")
    fun getAllTimetableItems(): Flow<List<TimetableItem>>

    @Query("SELECT * FROM timetable_items ORDER BY dayOfWeek ASC, startTime ASC")
    suspend fun getAllTimetableItemsSync(): List<TimetableItem>

    @Query("SELECT * FROM timetable_items WHERE dayOfWeek = :dayOfWeek ORDER BY startTime ASC")
    fun getTimetableForDay(dayOfWeek: Int): Flow<List<TimetableItem>>

    @Query("SELECT * FROM timetable_items WHERE id = :id LIMIT 1")
    suspend fun getTimetableItemById(id: Long): TimetableItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimetableItem(item: TimetableItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimetableItems(items: List<TimetableItem>): List<Long>

    @Update
    suspend fun updateTimetableItem(item: TimetableItem)

    @Delete
    suspend fun deleteTimetableItem(item: TimetableItem)

    @Query("DELETE FROM timetable_items")
    suspend fun clearAllTimetableItems()

    @Query("DELETE FROM timetable_items WHERE isOfficialSynced = 1")
    suspend fun clearOfficialSyncedTimetableItems()

    @Transaction
    suspend fun replaceOfficialSyncedTimetableItems(items: List<TimetableItem>): List<Long> {
        clearOfficialSyncedTimetableItems()
        return insertTimetableItems(items)
    }

    // --- Assignments ---
    @Query("SELECT * FROM assignments ORDER BY isCompleted ASC, dueDateTimeMillis ASC")
    fun getAllAssignments(): Flow<List<AssignmentEntity>>

    @Query("SELECT * FROM assignments ORDER BY isCompleted ASC, dueDateTimeMillis ASC")
    suspend fun getAllAssignmentsSync(): List<AssignmentEntity>

    @Query("SELECT * FROM assignments WHERE id = :id LIMIT 1")
    suspend fun getAssignmentById(id: Long): AssignmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssignment(item: AssignmentEntity): Long

    @Update
    suspend fun updateAssignment(item: AssignmentEntity)

    @Delete
    suspend fun deleteAssignment(item: AssignmentEntity)

    @Query("UPDATE assignments SET isCompleted = :completed WHERE id = :id")
    suspend fun setAssignmentCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM assignments")
    suspend fun clearAllAssignments()

    @Query("SELECT * FROM assignments WHERE officialKey != ''")
    suspend fun getOfficialSyncedAssignmentsSync(): List<AssignmentEntity>

    @Query("DELETE FROM assignments WHERE officialKey != ''")
    suspend fun clearOfficialSyncedAssignments()

    @Query("DELETE FROM assignments WHERE id IN (:ids)")
    suspend fun deleteAssignmentsByIds(ids: List<Long>)

    // --- Daily Session Completions ("Done" Tick) ---
    @Query("SELECT * FROM session_completions WHERE dateKey = :dateKey")
    fun getSessionCompletionsForDate(dateKey: String): Flow<List<SessionCompletionEntity>>

    @Query("SELECT * FROM session_completions WHERE dateKey = :dateKey")
    suspend fun getSessionCompletionsForDateSync(dateKey: String): List<SessionCompletionEntity>

    @Query("SELECT * FROM session_completions WHERE timetableId = :timetableId AND dateKey = :dateKey LIMIT 1")
    suspend fun getSessionCompletion(timetableId: Long, dateKey: String): SessionCompletionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionCompletion(item: SessionCompletionEntity): Long

    @Query("DELETE FROM session_completions WHERE timetableId = :timetableId AND dateKey = :dateKey")
    suspend fun deleteSessionCompletion(timetableId: Long, dateKey: String)

    @Query("DELETE FROM session_completions")
    suspend fun clearAllSessionCompletions()

    // --- Daily Routine Items ---
    @Query("SELECT * FROM routine_items WHERE isDeleted = 0 ORDER BY startTime ASC")
    fun getAllRoutineItems(): Flow<List<RoutineItem>>

    @Query("SELECT * FROM routine_items WHERE isDeleted = 0 ORDER BY startTime ASC")
    suspend fun getAllRoutineItemsSync(): List<RoutineItem>

    @Query("SELECT * FROM routine_items ORDER BY startTime ASC")
    suspend fun getAllRoutineItemsIncludingDeletedSync(): List<RoutineItem>

    @Query("SELECT * FROM routine_items WHERE id = :id LIMIT 1")
    suspend fun getRoutineById(id: Long): RoutineItem?

    @Query("SELECT * FROM routine_items WHERE syncId = :syncId LIMIT 1")
    suspend fun getRoutineBySyncId(syncId: String): RoutineItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineItem(item: RoutineItem): Long

    @Update
    suspend fun updateRoutineItem(item: RoutineItem)

    @Delete
    suspend fun deleteRoutineItem(item: RoutineItem)

    @Query("DELETE FROM routine_items WHERE id = :id")
    suspend fun hardDeleteRoutineById(id: Long)

    @Query("DELETE FROM routine_items WHERE pendingSync = 0")
    suspend fun clearSyncedRoutines()

    @Query("DELETE FROM routine_items")
    suspend fun clearAllRoutineItems()

    @Query("UPDATE routine_items SET isDeleted = 1, pendingSync = 1, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun softDeleteRoutineById(id: Long, updatedAtMillis: Long)

    @Query("UPDATE routine_items SET isCompleted = :completed, lastCompletedDate = :dateKey, pendingSync = 1, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun setRoutineCompletedForDate(id: Long, completed: Boolean, dateKey: String, updatedAtMillis: Long)

    @Query("UPDATE routine_items SET isCompleted = 0, pendingSync = 1, updatedAtMillis = :updatedAtMillis WHERE isDeleted = 0")
    suspend fun resetAllRoutineCompletion(updatedAtMillis: Long)

    // --- Routine History Logs ---
    @Query("SELECT * FROM routine_logs ORDER BY completedAtMillis DESC")
    fun getAllRoutineLogs(): Flow<List<RoutineLogEntity>>

    @Query("SELECT * FROM routine_logs WHERE dateKey = :dateKey")
    suspend fun getRoutineLogsForDateSync(dateKey: String): List<RoutineLogEntity>

    @Query("DELETE FROM routine_logs WHERE routineSyncId = :routineSyncId AND dateKey = :dateKey")
    suspend fun deleteRoutineLogForDate(routineSyncId: String, dateKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineLog(log: RoutineLogEntity): Long

    @Query("DELETE FROM routine_logs")
    suspend fun clearAllRoutineLogs()

    // --- Study Focus Sessions ---
    @Query("SELECT * FROM focus_sessions ORDER BY completedAtMillis DESC")
    fun getAllFocusSessions(): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSession(session: FocusSessionEntity): Long

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAllFocusSessions()

    // --- Reminders & Tasks ---
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, dueDateTimeMillis ASC")
    fun getAllReminders(): Flow<List<ReminderItem>>

    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, dueDateTimeMillis ASC")
    suspend fun getAllRemindersSync(): List<ReminderItem>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getReminderById(id: Long): ReminderItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(item: ReminderItem): Long

    @Update
    suspend fun updateReminder(item: ReminderItem)

    @Delete
    suspend fun deleteReminder(item: ReminderItem)

    @Query("UPDATE reminders SET isCompleted = :completed WHERE id = :id")
    suspend fun setReminderCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM reminders")
    suspend fun clearAllReminders()

    // --- Academic Notification Settings ---
    @Query("SELECT * FROM academic_notification_settings WHERE id = 1 LIMIT 1")
    fun getAcademicSettings(): Flow<AcademicNotificationSettings?>

    @Query("SELECT * FROM academic_notification_settings WHERE id = 1 LIMIT 1")
    suspend fun getAcademicSettingsSync(): AcademicNotificationSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAcademicSettings(settings: AcademicNotificationSettings)

    // --- Post-Lecture Check-Ins ---
    @Query("SELECT * FROM lecture_checkins ORDER BY createdAtMillis DESC")
    fun getAllLectureCheckIns(): Flow<List<LectureCheckInEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLectureCheckIn(checkIn: LectureCheckInEntity): Long

    @Query("DELETE FROM lecture_checkins")
    suspend fun clearAllLectureCheckIns()

    // --- Admin News Announcements ---
    @Query(
        """
        SELECT * FROM announcements
        WHERE (expiresAtMillis = 0 OR expiresAtMillis > :nowMillis)
        ORDER BY CASE WHEN priority = 'URGENT' THEN 0 ELSE 1 END, createdAtMillis DESC
        """
    )
    fun getActiveAnnouncements(nowMillis: Long): Flow<List<AnnouncementEntity>>

    @Query(
        """
        SELECT * FROM announcements
        WHERE (expiresAtMillis = 0 OR expiresAtMillis > :nowMillis)
        ORDER BY CASE WHEN priority = 'URGENT' THEN 0 ELSE 1 END, createdAtMillis DESC
        """
    )
    suspend fun getActiveAnnouncementsSync(nowMillis: Long): List<AnnouncementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnnouncement(item: AnnouncementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnnouncements(items: List<AnnouncementEntity>)

    @Query("UPDATE announcements SET isRead = 1 WHERE id = :id")
    suspend fun markAnnouncementRead(id: String)

    @Query("UPDATE announcements SET isRead = 1")
    suspend fun markAllAnnouncementsRead()

    @Query("DELETE FROM announcements WHERE expiresAtMillis > 0 AND expiresAtMillis <= :nowMillis")
    suspend fun pruneExpiredAnnouncements(nowMillis: Long)

    @Query("DELETE FROM announcements WHERE id = :id")
    suspend fun deleteAnnouncementById(id: String)

    @Query("DELETE FROM announcements WHERE id NOT IN (:activeIds)")
    suspend fun deleteAnnouncementsNotIn(activeIds: List<String>)

    @Query("DELETE FROM announcements")
    suspend fun clearAllAnnouncements()

    // --- Personal Library Documents ---
    @Query("SELECT * FROM library_documents ORDER BY isBookmarked DESC, lastOpenedAtMillis DESC, createdAtMillis DESC")
    fun getAllLibraryDocuments(): Flow<List<LibraryDocumentEntity>>

    @Query("SELECT * FROM library_documents ORDER BY createdAtMillis DESC")
    suspend fun getAllLibraryDocumentsSync(): List<LibraryDocumentEntity>

    @Query("SELECT * FROM library_documents WHERE id = :id LIMIT 1")
    suspend fun getLibraryDocumentById(id: String): LibraryDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLibraryDocument(doc: LibraryDocumentEntity)

    @Query("UPDATE library_documents SET lastOpenedPage = :page, lastOpenedAtMillis = :openedAtMillis WHERE id = :id")
    suspend fun updateLibraryDocumentProgress(id: String, page: Int, openedAtMillis: Long)

    @Query("UPDATE library_documents SET isBookmarked = :bookmarked WHERE id = :id")
    suspend fun setLibraryDocumentBookmarked(id: String, bookmarked: Boolean)

    @Query("UPDATE library_documents SET title = :title, category = :category, courseCode = :courseCode WHERE id = :id")
    suspend fun updateLibraryDocumentMetadata(id: String, title: String, category: String, courseCode: String)

    @Query("DELETE FROM library_documents WHERE id = :id")
    suspend fun deleteLibraryDocumentById(id: String)

    @Query("DELETE FROM library_documents")
    suspend fun clearAllLibraryDocuments()

    // --- Synced Academic Study Notes ---
    @Query("SELECT * FROM study_notes WHERE isDeleted = 0 ORDER BY isPinned DESC, updatedAtMillis DESC")
    fun getAllActiveStudyNotes(): Flow<List<StudyNoteEntity>>

    @Query("SELECT * FROM study_notes ORDER BY updatedAtMillis DESC")
    suspend fun getAllStudyNotesIncludingDeletedSync(): List<StudyNoteEntity>

    @Query("SELECT * FROM study_notes WHERE id = :id LIMIT 1")
    suspend fun getStudyNoteById(id: String): StudyNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyNote(note: StudyNoteEntity)

    @Query("UPDATE study_notes SET isDeleted = 1, pendingSync = 1, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun softDeleteStudyNoteById(id: String, updatedAtMillis: Long)

    @Query("DELETE FROM study_notes WHERE id = :id")
    suspend fun hardDeleteStudyNoteById(id: String)

    @Query("UPDATE study_notes SET isPinned = :pinned, pendingSync = 1, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun setStudyNotePinned(id: String, pinned: Boolean, updatedAtMillis: Long)

    @Query("DELETE FROM study_notes WHERE pendingSync = 0")
    suspend fun clearSyncedStudyNotes()

    @Query("DELETE FROM study_notes")
    suspend fun clearAllStudyNotes()

    // --- Phase 3: Personal Goals (synced) ---
    @Query("SELECT * FROM personal_goals WHERE isDeleted = 0 ORDER BY isCompleted ASC, updatedAtMillis DESC")
    fun getAllActiveGoals(): Flow<List<PersonalGoalEntity>>

    @Query("SELECT * FROM personal_goals ORDER BY updatedAtMillis DESC")
    suspend fun getAllGoalsIncludingDeletedSync(): List<PersonalGoalEntity>

    @Query("SELECT * FROM personal_goals WHERE id = :id LIMIT 1")
    suspend fun getGoalById(id: String): PersonalGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: PersonalGoalEntity)

    @Query("UPDATE personal_goals SET isDeleted = 1, pendingSync = 1, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun softDeleteGoalById(id: String, updatedAtMillis: Long)

    @Query("DELETE FROM personal_goals WHERE id = :id")
    suspend fun hardDeleteGoalById(id: String)

    @Query("DELETE FROM personal_goals WHERE pendingSync = 0")
    suspend fun clearSyncedGoals()

    @Query("DELETE FROM personal_goals")
    suspend fun clearAllGoals()

    // --- Phase 3: Habit Tracker (synced) ---
    @Query("SELECT * FROM habit_items WHERE isDeleted = 0 AND isArchived = 0 ORDER BY preferredTime ASC, updatedAtMillis DESC")
    fun getAllActiveHabits(): Flow<List<HabitItemEntity>>

    @Query("SELECT * FROM habit_items ORDER BY updatedAtMillis DESC")
    suspend fun getAllHabitsIncludingDeletedSync(): List<HabitItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(habit: HabitItemEntity)

    @Query("UPDATE habit_items SET isDeleted = 1, pendingSync = 1, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun softDeleteHabitById(id: String, updatedAtMillis: Long)

    @Query("DELETE FROM habit_items WHERE id = :id")
    suspend fun hardDeleteHabitById(id: String)

    @Query("DELETE FROM habit_items WHERE pendingSync = 0")
    suspend fun clearSyncedHabits()

    @Query("DELETE FROM habit_items")
    suspend fun clearAllHabits()

    // --- Phase 3: Habit Logs (synced) ---
    @Query("SELECT * FROM habit_logs WHERE isDeleted = 0 ORDER BY completedAtMillis DESC")
    fun getAllActiveHabitLogs(): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs ORDER BY updatedAtMillis DESC")
    suspend fun getAllHabitLogsIncludingDeletedSync(): List<HabitLogEntity>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND dateKey = :dateKey AND isDeleted = 0 LIMIT 1")
    suspend fun getActiveHabitLogForDate(habitId: String, dateKey: String): HabitLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitLog(log: HabitLogEntity)

    @Query("UPDATE habit_logs SET isDeleted = 1, pendingSync = 1, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun softDeleteHabitLogById(id: String, updatedAtMillis: Long)

    @Query("DELETE FROM habit_logs WHERE id = :id")
    suspend fun hardDeleteHabitLogById(id: String)

    @Query("DELETE FROM habit_logs WHERE pendingSync = 0")
    suspend fun clearSyncedHabitLogs()

    @Query("DELETE FROM habit_logs")
    suspend fun clearAllHabitLogs()

    // --- Phase 3: Personal Diary (strictly device-only, NEVER synced) ---
    @Query("SELECT * FROM diary_entries ORDER BY dateKey DESC, createdAtMillis DESC")
    fun getAllDiaryEntries(): Flow<List<DiaryEntryEntity>>

    @Query("SELECT * FROM diary_entries WHERE id = :id LIMIT 1")
    suspend fun getDiaryEntryById(id: String): DiaryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiaryEntry(entry: DiaryEntryEntity)

    @Query("DELETE FROM diary_entries WHERE id = :id")
    suspend fun deleteDiaryEntryById(id: String)

    @Query("DELETE FROM diary_entries")
    suspend fun clearAllDiaryEntries()

    // --- Phase 4: Achievements & XP Events (synced) ---
    @Query("SELECT * FROM achievement_states ORDER BY unlockedAtMillis DESC")
    fun getAllAchievements(): Flow<List<AchievementStateEntity>>

    @Query("SELECT * FROM achievement_states")
    suspend fun getAllAchievementsSync(): List<AchievementStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievement(state: AchievementStateEntity)

    @Query("DELETE FROM achievement_states WHERE pendingSync = 0")
    suspend fun clearSyncedAchievements()

    @Query("DELETE FROM achievement_states")
    suspend fun clearAllAchievements()

    @Query("SELECT * FROM xp_events ORDER BY createdAtMillis DESC")
    fun getAllXpEvents(): Flow<List<XpEventEntity>>

    @Query("SELECT * FROM xp_events ORDER BY createdAtMillis DESC")
    suspend fun getAllXpEventsSync(): List<XpEventEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertXpEventIgnore(event: XpEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertXpEvent(event: XpEventEntity)

    @Query("DELETE FROM xp_events WHERE pendingSync = 0")
    suspend fun clearSyncedXpEvents()

    @Query("DELETE FROM xp_events")
    suspend fun clearAllXpEvents()

    // --- Phase 4: Local Smart Companion Preferences ---
    @Query("SELECT * FROM smart_preferences WHERE id = 1 LIMIT 1")
    fun getSmartPreferences(): Flow<SmartPreferenceEntity?>

    @Query("SELECT * FROM smart_preferences WHERE id = 1 LIMIT 1")
    suspend fun getSmartPreferencesSync(): SmartPreferenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSmartPreferences(prefs: SmartPreferenceEntity)

    @Query("DELETE FROM smart_preferences")
    suspend fun clearSmartPreferences()
}
