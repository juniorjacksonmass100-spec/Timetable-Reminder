package com.example.i18n

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

object LanguagePrefs {
    private const val PREFS_NAME = "studysync_lang_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun getLanguage(context: Context): String {
        val lang = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, "en")
            ?: "en"
        return if (lang == "sw") "sw" else "en"
    }

    fun setLanguage(context: Context, lang: String) {
        val normalized = if (lang == "sw") "sw" else "en"
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, normalized)
            .apply()
    }
}

interface AppStrings {
    val languageCode: String
    val languageEnglishName: String
    val languageSwahiliName: String

    // App & General
    val appName: String
    val back: String
    val save: String
    val cancel: String
    val delete: String
    val edit: String
    val close: String
    val ok: String
    val confirm: String
    val add: String
    val done: String
    val clearAll: String
    val reset: String
    val today: String
    val tomorrow: String
    val all: String
    val none: String
    val offlineMode: String
    val loading: String
    val guestStudent: String
    val studentDefault: String

    // Days of Week
    val monday: String
    val tuesday: String
    val wednesday: String
    val thursday: String
    val friday: String
    val saturday: String
    val sunday: String
    val monShort: String
    val tueShort: String
    val wedShort: String
    val thuShort: String
    val friShort: String
    val satShort: String
    val sunShort: String
    val everyDay: String
    val weekdaysOnly: String

    // Navigation & Screens
    val navHome: String
    val navTimetable: String
    val navFocus: String
    val navAssignments: String
    val navReminders: String
    val navRoutine: String
    val navCalendar: String
    val navProgress: String
    val navPersonalise: String
    val navSettings: String
    val navAppUpdates: String
    val navStatusUpdates: String
    val navMore: String
    val navTasksShort: String
    val moreHubTitle: String
    val moreHubSubtitle: String
    val moreHubToolsSection: String
    val moreHubCampusSection: String
    val moreHubSystemSection: String
    val perfModeTitle: String
    val perfModeAutoLowEnd: String
    val perfModeFullEffects: String
    val perfModeReducedMotion: String

    // Time of Day Labels
    val timeDawn: String
    val timeMorning: String
    val timeAfternoon: String
    val timeEvening: String
    val timeNight: String

    // Dashboard
    val quickActionsTitle: String
    val quickActionsMenuDesc: String
    val cardNextUp: String
    val cardLiveNow: String
    val cardAllDoneToday: String
    val cardNoClassesToday: String
    val completedTodayLabel: (Int) -> String
    val nextClassLabel: (String, String, String, String) -> String
    val sessionDoneToggle: String
    val sessionCompletedBadge: String
    val finishedAddAssignmentPrompt: String
    val finishedPendingAssignmentsPrompt: (Int) -> String
    val noClassScheduledEnjoy: String
    val todayRoutinesProgress: (Int, Int) -> String
    val activeRemindersCount: (Int) -> String
    val tapToViewUpdates: String
    val quickActionTimetableSub: String
    val quickActionAssignmentsSub: String
    val quickActionRemindersSub: String
    val quickActionRoutineSub: String
    val quickActionProgressSub: String
    val quickActionCalendarSub: String
    val quickActionPersonaliseSub: String
    val quickActionSettingsSub: String
    val quickActionFocusSub: String
    val quickActionStatusSub: String
    val statusUpdatesUnreadBadge: (Int) -> String
    val statusUpdatesAllCaughtUp: String
    val studyFocusCardTitle: String
    val studyFocusCardIdleSub: String
    val studyFocusCardRunningSub: (String) -> String
    val studyFocusCardPausedSub: (String) -> String
    val studyFocusStartNow: String
    val studyFocusResumeNow: String
    val studyFocusOpenMode: String
    val appUpdatesBannerNew: (String) -> String
    val appUpdatesBannerTap: String
    val appUpdatesTileTitle: String
    val appUpdatesTileCurrent: (String) -> String
    val appUpdatesTileAvailable: (String) -> String

    // Reliability Card
    val alertReliabilityTitle: String
    val alertReliabilitySubtitle: String
    val alertReliabilityAllSet: String
    val fixNotifications: String
    val fixExactAlarms: String
    val fixBattery: String

    // Status Updates Categories & Viewer
    val statusUpdatesSheetTitle: String
    val statusUpdatesSheetSubtitle: String
    val statusCategoryUrgent: String
    val statusCategoryAppUpdates: String
    val statusCategoryCampusNews: (String) -> String
    val statusCategoryToday: String
    val statusStoriesCount: (Int) -> String
    val statusNoActiveStories: String
    val statusTapBubbleHint: String
    val statusMarkAllRead: String
    val statusSwipeDownToClose: String
    val statusNextStoryHint: String
    val statusNoUrgentTitle: String
    val statusNoUrgentBody: String
    val statusAppUpToDateTitle: (String) -> String
    val statusAppUpToDateBody: String
    val statusNewVersionTitle: (String, String) -> String
    val statusNoCampusNewsTitle: String
    val statusNoCampusNewsBody: String
    val statusNoClassesTodayTitle: String
    val statusNoClassesTodayBody: String
    val statusTodayClassTitle: (String, String) -> String
    val statusTodayClassBody: (String, String, String, String) -> String

    // News Ticker & Bottom Sheet
    val campusNewsTitle: String
    val urgentBadge: String
    val noticeBadge: String
    val tickerTapToRead: String
    val markAsRead: String
    val alreadyRead: String
    val noAnnouncementsEmpty: String

    // Focus Mode
    val focusModeTitle: String
    val focusModeSubtitle: String
    val focusPresetSprint: String
    val focusPresetPomodoro: String
    val focusPresetDeep: String
    val focusPresetCustom: String
    val focusCustomMinutesLabel: (Int) -> String
    val focusLinkCourseLabel: String
    val focusGeneralStudy: String
    val focusSoundModeLabel: String
    val focusSoundChimeOnly: String
    val focusSoundAmbientAndChime: String
    val focusSoundVibrateOnly: String
    val focusAmbientTrackLabel: String
    val focusStartButton: String
    val focusPauseButton: String
    val focusResumeButton: String
    val focusStopButton: String
    val focusRunningStatus: String
    val focusPausedStatus: String
    val focusReadyStatus: String
    val focusCompletedBanner: (Int) -> String
    val focusRecentSessionsTitle: String
    val focusNoSessionsYet: String
    val focusStatsSummary: (Int, Int) -> String
    val focusMinutesUnit: String

    // Assignments Screen
    val assignmentsScreenTitle: String
    val assignmentsScreenSubtitle: String
    val assignmentsPendingSection: String
    val assignmentsCompletedSection: String
    val assignmentsEmptyTitle: String
    val assignmentsEmptyBody: String
    val assignmentsAddButton: String
    val assignmentsDialogAddTitle: String
    val assignmentsDialogEditTitle: String
    val assignmentsTitleLabel: String
    val assignmentsModuleLabel: String
    val assignmentsLecturerLabel: String
    val assignmentsDueDateLabel: String
    val assignmentsReminderStagesLabel: String
    val assignmentsStage3d: String
    val assignmentsStage1d: String
    val assignmentsStage6h: String
    val assignmentsStage1h: String
    val assignmentsStageDue: String
    val assignmentsDueAt: (String) -> String
    val assignmentsOverdueBadge: String

    // Reminders & Full-Screen Alarm
    val remindersTitle: String
    val remindersSubtitle: String
    val remindersPendingSection: String
    val remindersCompletedSection: String
    val remindersEmptyTitle: String
    val remindersEmptyBody: String
    val remindersAddButton: String
    val remindersDialogAddTitle: String
    val remindersDialogEditTitle: String
    val remindersTitleField: String
    val remindersNotesField: String
    val remindersCategoryLabel: String
    val remindersPriorityLabel: String
    val remindersDateTimeLabel: String
    val remindersPickDate: String
    val remindersPickTime: String
    val remindersQuick30m: String
    val remindersQuick1h: String
    val remindersQuickTomorrow8: String
    val remindersQuickNextWeek: String
    val remindersRepeatLabel: String
    val repeatNone: String
    val repeatDaily: String
    val repeatWeekly: String
    val remindersSoundLabel: String
    val remindersDueAt: (String) -> String
    val remindersFullAlarmBadge: String
    val remindersPopUpBadge: String
    val remindersAlertModeLabel: String
    val remindersAlertFullScreen: String
    val remindersAlertPopUp: String
    val remindersFullScreenPermissionNote: String
    val remindersEnableFullScreen: String
    val remindersChooseDeviceAudio: String
    val remindersAudioImportFailed: String
    val remindersStopPreview: String
    val remindersAlarmPhotoLabel: String
    val remindersChooseAlarmPhoto: String
    val remindersRemovePhoto: String
    val remindersPhotoFailed: String
    val calendarTapToOpenHint: String

    // Phase 2: Personal Library & Academic Notes
    val navLibrary: String
    val quickActionLibrarySub: String
    val navNotes: String
    val quickActionNotesSub: String
    val libraryTitle: String
    val librarySubtitle: String
    val libraryTabMyPdfs: String
    val libraryTabAdminUploads: String
    val libraryTabModules: String
    val libraryTabPersonal: String
    val libraryAllModules: String
    val libraryEditMoveTitle: String
    val libraryEditMoveAction: String
    val libraryCourseModuleHint: String
    val libraryMoveToPersonal: String
    val librarySharedCatalogLabel: String
    val libraryEmptyModuleTitle: String
    val libraryEmptyModuleBody: String
    val libraryImportPdf: String
    val librarySearchHint: String
    val libraryEmptyLocalTitle: String
    val libraryEmptyLocalBody: String
    val libraryEmptyAdminTitle: String
    val libraryEmptyAdminBody: String
    val libraryCatAll: String
    val libraryCatExam: String
    val libraryCatAssignment: String
    val libraryCatNotes: String
    val libraryCatGuide: String
    val libraryCatBook: String
    val libraryDownload: String
    val librarySavedOffline: String
    val libraryOpenExternal: String
    val libraryPageLabel: (Int, Int) -> String
    val libraryJumpToPage: String
    val libraryPdfErrorTitle: String
    val libraryPdfErrorBody: String
    val libraryNoExternalApp: String
    val libraryDeleteTitle: String
    val libraryDeleteBody: String
    val libraryImportDetailsTitle: String
    val libraryDocTitleLabel: String
    val libraryCourseCodeLabel: String
    val libraryCategoryLabel: String
    val libraryOfflineCatalogNote: String
    val libraryResumePage: (Int) -> String
    val notesTitle: String
    val notesSubtitle: String
    val notesNewNote: String
    val notesEditNote: String
    val notesSearchHint: String
    val notesEmptyTitle: String
    val notesEmptyBody: String
    val notesPinnedSection: String
    val notesOthersSection: String
    val notesTitleHint: String
    val notesBodyHint: String
    val notesChecklistLabel: String
    val notesAddChecklistItem: String
    val notesCourseCodeLabel: String
    val notesLinkedDocLabel: String
    val notesNoLinkedDoc: String
    val notesColorLabel: String
    val notesSyncLabel: String
    val notesSyncDone: String
    val notesPendingSyncBadge: String
    val notesDeleteTitle: String
    val notesDeleteBody: String
    val notesPin: String
    val notesUnpin: String

    // Phase 3: Personal Goals, Private Diary & Habit Tracker
    val navGoals: String
    val quickActionGoalsSub: String
    val navDiary: String
    val quickActionDiarySub: String
    val navHabits: String
    val quickActionHabitsSub: String
    val goalsTitle: String
    val goalsSubtitle: String
    val goalsNew: String
    val goalsEdit: String
    val goalsEmptyTitle: String
    val goalsEmptyBody: String
    val goalsTitleHint: String
    val goalsDescHint: String
    val goalsCategoryLabel: String
    val goalsTargetLabel: String
    val goalsCurrentLabel: String
    val goalsUnitLabel: String
    val goalsMilestonesLabel: String
    val goalsAddMilestone: String
    val goalsMarkDone: String
    val goalsCompletedSection: String
    val goalsActiveSection: String
    val goalsSyncDone: String
    val goalsOfflineNote: String
    val goalsDeleteTitle: String
    val goalsDeleteBody: String
    val diaryTitle: String
    val diarySubtitle: String
    val diaryDeviceOnlyBadge: String
    val diaryNewEntry: String
    val diaryEditEntry: String
    val diaryEmptyTitle: String
    val diaryEmptyBody: String
    val diaryTitleHint: String
    val diaryBodyHint: String
    val diaryMoodLabel: String
    val diaryAddPhoto: String
    val diaryRemovePhoto: String
    val diaryLockSettings: String
    val diaryUnlockTitle: String
    val diaryUnlockBody: String
    val diaryEnterPinHint: String
    val diaryPinInvalid: String
    val diaryPinWrong: String
    val diarySetPin: String
    val diaryRemovePin: String
    val diaryUseDeviceLock: String
    val diaryUseDeviceLockButton: String
    val diaryNoDeviceLockNote: String
    val diaryUnlockButton: String
    val diaryDeleteTitle: String
    val diaryDeleteBody: String
    val habitsTitle: String
    val habitsSubtitle: String
    val habitsNew: String
    val habitsEdit: String
    val habitsEmptyTitle: String
    val habitsEmptyBody: String
    val habitsTitleHint: String
    val habitsCategoryLabel: String
    val habitsPreferredTimeLabel: String
    val habitsDaysLabel: String
    val habitsStreakLabel: (Int) -> String
    val habitsBestLabel: (Int) -> String
    val habitsLast7Label: (Int) -> String
    val habitsBestHourLearned: (String) -> String
    val habitsSyncDone: String
    val habitsDeleteTitle: String
    val habitsDeleteBody: String
    // Phase 4: Smart Companion & Achievements
    val navSmartPlan: String
    val quickActionSmartPlanSub: String
    val navAchievements: String
    val quickActionAchievementsSub: String
    val smartPlanTitle: String
    val smartPlanSubtitle: String
    val smartNextActivityLabel: String
    val smartPeakHourLabel: String
    val smartPeakHourLearning: String
    val smartStudyWindowsTitle: String
    val smartNoWindows: String
    val smartSuggestionsTitle: String
    val smartNoSuggestions: String
    val smartMorningSummaryTitle: String
    val smartEveningSummaryTitle: String
    val smartNotificationsToggle: String
    val smartNotificationsSub: String
    val smartDismiss: String
    val smartOpen: String
    val achievementsTitle: String
    val achievementsSubtitle: String
    val achievementsTotalXp: String
    val achievementsRankLabel: String
    val achievementsBadgesTitle: String
    val achievementsUnlockedCount: (Int, Int) -> String
    val achievementsStreakCardTitle: String
    val achievementsFreezesLabel: (Int, Int) -> String
    val achievementsFreezeRewardNote: String
    val achievementsSyncDone: String
    val catAssignment: String
    val catExam: String
    val catMeeting: String
    val catPersonal: String
    val priorityHigh: String
    val priorityMedium: String
    val priorityLow: String
    val alarmScreenBadge: String
    val alarmSnooze5: String
    val alarmSnooze10: String
    val alarmSnooze15: String
    val alarmSnoozeMinutesLabel: (Int) -> String
    val alarmStop: String
    val alarmDismissDone: String
    val alarmSnoozedToast: (Int) -> String

    // Daily Routine Screen
    val routineTitle: String
    val routineSubtitle: String
    val routineFilterToday: String
    val routineFilterAll: String
    val routineCompletedTodayBanner: (Int, Int) -> String
    val routineEmptyTitle: String
    val routineEmptyBody: String
    val routineAddButton: String
    val routineDialogAddTitle: String
    val routineDialogEditTitle: String
    val routineNameLabel: String
    val routineStartTimeLabel: String
    val routineEndTimeLabel: String
    val routineActiveDaysLabel: String
    val routineSoundLabel: String
    val routineResetToday: String
    val catDevotion: String
    val catStudy: String
    val catHealth: String
    val catRest: String

    // Progress Screen
    val progressTitle: String
    val progressSubtitle: String
    val progressNoItemsYet: String
    val progressAssignmentsCompleted: String
    val progressRoutineConsistency: String
    val progressFocusStudyTime: String
    val progressRemindersCompleted: String
    val progressRoutineStreakLabel: (Int) -> String
    val progressSevenDayRateLabel: (Int) -> String
    val progressFocusTotalsLabel: (Int, Int) -> String
    val progressCheckInsTitle: String
    val progressNoCheckInsYet: String
    val progressCoursesSummary: (Int, Int) -> String

    // Timetable Screen
    val timetableTitle: String
    val timetableSubtitle: String
    val timetableRestoreOfficial: String
    val timetableRestoring: String
    val timetableAddClass: String
    val timetableDeleteConfirmTitle: String
    val timetableDeleteConfirmBody: (String) -> String
    val reminderDeleteTitle: String
    val reminderDeleteBody: (String) -> String
    val assignmentDeleteTitle: String
    val assignmentDeleteBody: (String) -> String
    val routineDeleteTitle: String
    val routineDeleteBody: (String) -> String
    val photoRemoveConfirmTitle: String
    val photoRemoveConfirmBody: String
    val pinRemoveConfirmTitle: String
    val pinRemoveConfirmBody: String
    val timetableNoClassesDay: String
    val timetableCourseCodeLabel: String
    val timetableCourseNameLabel: String
    val timetableVenueLabel: String
    val timetableLecturerLabel: String
    val timetableSessionTypeLabel: String
    val typeLecture: String
    val typeTutorial: String
    val typePractical: String
    val typeSelfStudy: String

    // Calendar Screen
    val calendarTitle: String
    val calendarSubtitle: String
    val calendarClassesSection: String
    val calendarRemindersSection: String
    val calendarAssignmentsSection: String
    val calendarNothingScheduled: String

    // Personalisation Screen
    val personaliseTitle: String
    val personaliseSubtitle: String
    val personaliseThemeModeTitle: String
    val themeStyleTitle: String
    val themeStyleSubtitle: String
    val themeStyleGents: String
    val themeStyleLadies: String
    val themeStyleClassic: String
    val themeAutoTime: String
    val themeLight: String
    val themeDark: String
    val personaliseWallpaperTitle: String
    val personaliseChooseGallery: String
    val personaliseResetWallpaper: String
    val personaliseBlurLabel: String
    val personaliseBrightnessLabel: String
    val personaliseReducedMotion: String
    val personaliseDefaultSound: String

    // Settings Screen
    val settingsTitle: String
    val settingsSubtitle: String
    val settingsLanguageTitle: String
    val settingsLanguageSubtitle: String
    val settingsFullScreenAlarmTitle: String
    val settingsFullScreenAlarmGranted: String
    val settingsFullScreenAlarmMissing: String
    val settingsFullScreenAlarmAction: String
    val settingsAcademicNotifTitle: String
    val settingsAutoAlertsToggle: String
    val settingsPrevEvening: String
    val settingsDayMorning: String
    val settingsOneHourBefore: String
    val settingsThirtyMinBefore: String
    val settingsAtStartTime: String
    val settingsAfterLectureEnd: String
    val settingsAccountProgrammeTitle: String
    val settingsChangeProgramme: String
    val settingsSyncNow: String
    val settingsTestNotification: String
    val settingsExportBackup: String
    val settingsSignOut: String
    val settingsDeleteAccount: String
    val settingsDeleteAccountConfirmTitle: String
    val settingsDeleteAccountConfirmBody: String
    val settingsDeleteAccountAction: String
    val settingsDeletingAccount: String

    // App Updates Dialog
    val updatesDialogTitle: String
    val updatesInstalledBadge: String
    val updatesDownloadLatest: String
    val updatesRequiredTitle: (String) -> String
    val updatesRecommendedTitle: (String) -> String
    val updatesUpdateNow: String
    val updatesLater: String

    // Auth & Program Selection & Support Cards
    val authWelcomeTitle: String
    val authSignInTab: String
    val authSignUpTab: String
    val authFullNameLabel: String
    val authPhoneLabel: String
    val authPhoneOrEmailLabel: String
    val authPasswordLabel: String
    val authSignInButton: String
    val authCreateAccountButton: String
    val authTermsAgreePrefix: String
    val authTermsAgreeLink: String
    val selectorUniversity: String
    val selectorCampus: String
    val selectorCourse: String
    val selectorYear: String
    val selectorStream: String
    val selectorGroup: String
    val reportErrorTitle: String
    val reportErrorAction: String
    val developerContactTitle: String
    val timetableRequestTitle: String
    val checkInHowWasClass: (String) -> String
    val checkInRateGreat: String
    val checkInRateOkay: String
    val checkInRateTough: String
    val checkInNotePlaceholder: String
    val checkInSubmit: String

    // Notifications & Background Receivers
    val notifScheduleUpdatedTitle: String
    val notifScheduleUpdatedBody: (String, String) -> String
    val notifTomorrowSingleTitle: (String, String) -> String
    val notifTomorrowMultiTitle: (String, Int) -> String
    val notifTomorrowSingleBody: (String, String) -> String
    val notifTomorrowMultiBody: (String, String, String) -> String
    val notifMorningTitle: (Int) -> String
    val notifMorningBody: (String, String, String, Int) -> String
    val notifOneHourTitle: (String) -> String
    val notifOneHourBody: (String, String, String) -> String
    val notifThirtyMinTitle: (String) -> String
    val notifThirtyMinBodyWithRoom: (String) -> String
    val notifThirtyMinBodyNoRoom: (String) -> String
    val notifStartNowTitle: (String) -> String
    val notifFocusCompleteTitle: String
    val notifFocusCompleteBody: (Int, String) -> String
    val notifReminderTitle: (String) -> String
    val notifReminderDueBody: (String) -> String
    val notifPostLectureTitle: (String) -> String
    val notifPostLectureBody: (String, String) -> String
    val notifTestTitle: String
    val notifTestBody: String
    val notifActionRateClass: String
    val notifActionDismiss: String
    val notifActionStopAlarm: String
    val notifActionSnooze5m: String
    val notifMutedSubText: String
    val notifUrgentPrefix: String
    val notifCampusNewsSub: String
    val errorGenericOffline: String

    // Extended UI Localization
    val helloUser: (String, String) -> String
    val yearLabel: (Int) -> String
    val groupLabel: (String) -> String
    val changeStreamBtn: String
    val syncingText: String
    val viewTimetableBtn: String
    val todaysOverviewTitle: String
    val statLectures: String
    val statTutLab: String
    val statTasks: String
    val statDone: String
    val lecturerPrefix: (String) -> String
    val wellDoneToday: (String) -> String
    val allDoneBody: (Int) -> String
    val nextScheduledLine: (String, String, String) -> String
    val freeDayBadge: String
    val freeDayHeadline: String
    val freeDaySubBody: String
    val upNextLine: (String, String, String) -> String
    val todaysTimelineTitle: String
    val viewFullWeek: String
    val emptyTimelineBody: String
    val switchProgrammeTitle: String
    val switchAndView: String
    val applyLabel: String
    val signOutTitle: String
    val signOutConfirmBody: (String) -> String
    val roomPrefix: (String) -> String
    val freeVenuesTitle: String
    val comingSoonBadge: String
    val freeVenuesDialogTitle: String
    val freeVenuesDialogBody: String
    val gotItLabel: String
    val reportErrorBadge: String
    val reportErrorCardLabel: String
    val appUpdatesBadgeUpdate: String
    val openAppUpdatesBtn: String
    val viewFullTimetableBtn: String
    val viewAllNewsBtn: String
    val tapHoldSwipeHint: String
    val tickerFreeDayLine: String
    val adminAnnouncementsHeader: String
    val todaysLecturesHeader: String
    val statusInProgress: String
    val statusUpcoming: String
    val statusCompleted: String
    val audienceAllStudents: String
    val audienceStream: (String) -> String
    val updatesLatestBadge: String
    val updatesCurrentBadge: String
    val updatesNewBadge: String
    val updatesChecking: String
    val updatesCheckNow: String
    val updatesUpToDateTitle: String
    val updatesHistoryCount: (Int) -> String
    val updatesInstalledLine: (String, Int) -> String
    val devCardTitle: String
    val devCardSubtitle: (String) -> String
    val reportDialogTitle: String
    val reportDialogSubtitle: String
    val reportSelectCategory: String
    val reportDetailsLabel: String
    val reportCopyBtn: String
    val reportCopiedToast: String
    val reportEmptyError: String
    val authTagline: String
    val authMotto: String
    val authPhoneSupport: String
    val authIdentifierSupport: String
    val authViewTerms: String
    val authAcademicProgTitle: String
    val selectorChooseUniversity: String
    val selectorSelectedUni: (String) -> String
    val selectorTapToBrowse: String
    val selectorSearchUniHint: String
    val selectorSearchCourseHint: String
    val selectorAllIncluded: (String) -> String
    val termsTitle: String
    val termsAcceptClose: String
    val timetableImportBtn: String
    val timetableClassCount: (Int) -> String
    val timetableAddDialogTitle: String
    val timetableEditDialogTitle: String
    val timetableEmptyTip: String
    val personaliseTabProfile: String
    val personaliseTabBackground: String
    val personaliseChangePhoto: String
    val personaliseDisplayName: String
    val personaliseDisplayNameSub: String
    val personaliseBuiltinWallpapers: String
    val settingsAudioTitle: String
    val settingsAudioSub: String
    val settingsUploadMp3: String
    val settingsSoundAssignTitle: String
    val settingsSoundAssignSub: String
    val settingsLecturesSound: String
    val settingsTutorialsSound: String
    val settingsAssignmentsSound: String
    val settingsPersonalSound: String
    val settingsAppearanceTitle: String
    val settingsBackupTitle: String
    val settingsBackupSub: String
    val settingsActiveLabel: String
    val settingsEnableLabel: String
    val settingsAllowLabel: String
    val settingsUnrestrictLabel: String
    val settingsEngineTitle: String
    val settingsSysNotifTitle: String
    val settingsSysNotifSub: String
    val settingsExactAlarmTitle: String
    val settingsExactAlarmSub: String
    val settingsBatteryTitle: String
    val settingsBatterySub: String
    val progressSemesterReadiness: String
    val progressReadinessDesc: String
    val progressBreakdownTitle: String
    val progressWisdomTitle: String
    val progressWisdomQuote: String
    val routineOverlapWarning: String
    val checkInSubtitle: String
    val checkInSkip: String
    val timetableRequestSubtitle: String
    val timetableRequestSendBtn: String
    val notifActionMarkDone: String
    val notifAssignmentStage3d: String
    val notifAssignmentStage1d: String
    val notifAssignmentStage6h: String
    val notifAssignmentStage1h: String
    val notifAssignmentStageDue: String
    val notifAssignmentTitle: (String, String) -> String
    val playMigrationTitle: String
    val playMigrationBody: String
    val playMigrationCta: String

    // Daily App Visit Streak
    val appStreakTitle: String
    val appStreakDayCount: (Int) -> String
    val appStreakBestLabel: (Int) -> String
    val appStreakTotalDaysLabel: (Int) -> String
    val appStreakFreezesPill: (Int, Int) -> String
    val appStreakSavedByFreeze: (Int) -> String
    val appStreakEarnedFreeze: (Int, Int) -> String
    val appStreakFreshStartTitle: String
    val appStreakFreshStartSub: (Int) -> String
    val appStreakDayOneWelcome: String
    val appStreakKeepGoingSub: (Int) -> String
    val appStreakMaxFreezeSub: String
    val appStreakNextFreezeHint: (Int) -> String
    val appStreakCelebrationBtn: String
    val appStreakDetailsTitle: String
    val appStreakFreezeRuleTitle: String
    val appStreakFreezeRuleDesc: String
    val appStreakStageSpark: String
    val appStreakStageFlame: String
    val appStreakStageScholar: String
    val appStreakStageChampion: String
    val appStreakStatCurrent: String
    val appStreakStatBest: String
    val appStreakStatTotal: String
    val appStreakCardCta: String

    // CAT & Exam Countdowns + 7d/2h Alerts
    val notifCatTitle: (String, String) -> String
    val notifExamTitle: (String, String) -> String
    val notifAssignmentStage7d: String
    val notifAssignmentStage2h: String
    val assignmentsStage7d: String
    val assignmentsStage2h: String
    val assignmentsFilterAll: String
    val assignmentsFilterTasks: String
    val assignmentsFilterExams: String
    val assignmentTypeLabel: String
    val assignmentTypeTask: String
    val assignmentTypeCat: String
    val assignmentTypeExam: String
    val assignmentVenueLabel: String
    val countdownToday: String
    val countdownTomorrow: String
    val countdownOverdue: String
    val countdownDaysHours: (Int, Int) -> String
    val countdownHoursLeft: (Int) -> String
    val countdownUnderHour: String

    // Real Free Venues Finder
    val freeVenuesDayLabel: String
    val freeVenuesTimeSlotLabel: String
    val freeVenuesSearchHint: String
    val freeVenuesNowChip: String
    val freeVenuesFreeCount: (Int) -> String
    val freeVenuesOccupiedCount: (Int) -> String
    val freeVenuesShowOccupied: (Int) -> String
    val freeVenuesHideOccupied: String
    val freeVenuesFreeAllDay: String
    val freeVenuesFreeUntil: (String) -> String
    val freeVenuesBusyUntil: (String) -> String
    val freeVenuesNoData: String
    val freeVenuesCatAll: String
    val freeVenuesCatRooms: String
    val freeVenuesCatHalls: String
    val freeVenuesCatTheatres: String
    val freeVenuesCatLabs: String
    val freeVenuesFreeForDuration: (String, String?) -> String
    val freeVenuesTightWindow: (String) -> String
    val freeVenuesLiveSynced: String
    val freeVenuesOfflineFallback: String
    val freeVenuesSyncing: String
    val freeVenuesOfflineNeedSyncTitle: String
    val freeVenuesOfflineNeedSync: String
    val freeVenuesSyncFailedUsingCache: String
    val freeVenuesRetry: String
    val freeVenuesTodayLabel: String
    val freeVenuesSyncedStreams: (String, Int) -> String
    val freeVenuesJustNow: String
    val freeVenuesMinutesAgo: (Long) -> String
    val freeVenuesHoursAgo: (Long) -> String
    val freeVenuesDaysAgo: (Long) -> String
    val freeVenuesSlotFree: (String, String) -> String
    val freeVenuesNextAt: (String) -> String
    val freeVenuesExpiredTitle: String
    val freeVenuesExpiredBody: String
    val freeVenuesExamScheduleActive: String
    val freeVenuesFooterNote: String

    // Native Anonymous Feedback & Invite Classmates Share
    val feedbackButtonLabel: String
    val feedbackButtonSub: String
    val feedbackDialogTitle: String
    val feedbackDialogSubtitle: String
    val feedbackCategoryLabel: String
    val feedbackCatSuggestion: String
    val feedbackCatTimetable: String
    val feedbackCatIdea: String
    val feedbackCatOther: String
    val feedbackInputHint: String
    val feedbackSendBtn: String
    val feedbackSendingBtn: String
    val feedbackSentSuccess: String
    val feedbackEmptyError: String
    val inviteClassmatesTitle: String
    val inviteClassmatesSub: String

    // Official Dec 12–21 IFM Test Timetable
    val officialBadge: String
    val nextOfficialTestTitle: String
    val tapForTestsAndVenues: String
    val officialVenuesMore: (String, Int) -> String
    val freeVenuesTestWeekActive: String

    // Remote Timetable Suspension / Maintenance Control
    val timetableSuspendedTitle: String
    val timetableSuspendedDefaultBody: String
    val timetableSuspendedHint: String
    val timetableSuspendedVenueNotice: String
    val timetableSuspendedTestsNotice: String
    val timetableLiveUpdatedToast: (String) -> String
    val timetableRestoreOfficialSuccess: String
}

object EnglishStrings : AppStrings {
    override val languageCode = "en"
    override val languageEnglishName = "English"
    override val languageSwahiliName = "Kiswahili"

    override val appName = "Timetable Reminder"
    override val back = "Back"
    override val save = "Save"
    override val cancel = "Cancel"
    override val delete = "Delete"
    override val edit = "Edit"
    override val close = "Close"
    override val ok = "OK"
    override val confirm = "Confirm"
    override val add = "Add"
    override val done = "Done"
    override val clearAll = "Clear All"
    override val reset = "Reset"
    override val today = "Today"
    override val tomorrow = "Tomorrow"
    override val all = "All"
    override val none = "None"
    override val offlineMode = "Offline mode active. Using saved schedule."
    override val loading = "Loading..."
    override val guestStudent = "Guest"
    override val studentDefault = "Student"

    override val monday = "Monday"
    override val tuesday = "Tuesday"
    override val wednesday = "Wednesday"
    override val thursday = "Thursday"
    override val friday = "Friday"
    override val saturday = "Saturday"
    override val sunday = "Sunday"
    override val monShort = "Mon"
    override val tueShort = "Tue"
    override val wedShort = "Wed"
    override val thuShort = "Thu"
    override val friShort = "Fri"
    override val satShort = "Sat"
    override val sunShort = "Sun"
    override val everyDay = "Every day"
    override val weekdaysOnly = "Weekdays"

    override val navHome = "Home"
    override val navTimetable = "Timetable"
    override val navFocus = "Focus Mode"
    override val navAssignments = "Assignments"
    override val navReminders = "Reminders"
    override val navRoutine = "My Routine"
    override val navCalendar = "Calendar"
    override val navProgress = "Progress"
    override val navPersonalise = "Personalise"
    override val navSettings = "Settings"
    override val navAppUpdates = "App Updates"
    override val navStatusUpdates = "Status Updates"
    override val navMore = "More"
    override val navTasksShort = "Tasks"
    override val moreHubTitle = "More Tools & Features"
    override val moreHubSubtitle = "Jump to routines, analytics, campus venues & settings"
    override val moreHubToolsSection = "Study & Planning"
    override val moreHubCampusSection = "Campus & Support"
    override val moreHubSystemSection = "Appearance & System"
    override val perfModeTitle = "Visual Performance Profile"
    override val perfModeAutoLowEnd = "Optimized Mode active (tuned for smooth 60 FPS on this device)"
    override val perfModeFullEffects = "Full Hardware Visuals active (GPU gradients & effects)"
    override val perfModeReducedMotion = "Reduced Motion active (minimal transitions)"

    override val timeDawn = "Dawn"
    override val timeMorning = "Morning"
    override val timeAfternoon = "Afternoon"
    override val timeEvening = "Evening"
    override val timeNight = "Night"

    override val quickActionsTitle = "Quick Actions"
    override val quickActionsMenuDesc = "Quick Actions Menu"
    override val cardNextUp = "NEXT UP"
    override val cardLiveNow = "LIVE NOW"
    override val cardAllDoneToday = "ALL DONE TODAY"
    override val cardNoClassesToday = "NO CLASSES TODAY"
    override val completedTodayLabel: (Int) -> String = { n ->
        "You've completed all $n session${if (n == 1) "" else "s"} today!"
    }
    override val nextClassLabel: (String, String, String, String) -> String = { day, name, time, room ->
        "Next class: $day • $name at $time in $room"
    }
    override val sessionDoneToggle = "Done"
    override val sessionCompletedBadge = "Done"
    override val finishedAddAssignmentPrompt = "Got an assignment from this class?"
    override val finishedPendingAssignmentsPrompt: (Int) -> String = { n -> "$n pending • + Add" }
    override val noClassScheduledEnjoy = "No classes scheduled today. Enjoy your study or rest time!"
    override val todayRoutinesProgress: (Int, Int) -> String = { done, total -> "$done/$total routines done today" }
    override val activeRemindersCount: (Int) -> String = { n -> "$n active" }
    override val tapToViewUpdates = "Tap to view alerts & stories"
    override val quickActionTimetableSub = "View & manage classes"
    override val quickActionAssignmentsSub = "Coursework & due alerts"
    override val quickActionRemindersSub = "Alarms & deadlines"
    override val quickActionRoutineSub = "Daily habits & streak"
    override val quickActionProgressSub = "Study & task analytics"
    override val quickActionCalendarSub = "Monthly academic view"
    override val quickActionPersonaliseSub = "Themes & wallpapers"
    override val quickActionSettingsSub = "Language, alerts & sync"
    override val quickActionFocusSub = "Timed study sessions"
    override val quickActionStatusSub = "Alerts, news & today"
    override val statusUpdatesUnreadBadge: (Int) -> String = { n -> "$n new" }
    override val statusUpdatesAllCaughtUp = "Caught up"
    override val studyFocusCardTitle = "Study Focus Mode"
    override val studyFocusCardIdleSub = "Pick 15m, 25m Pomodoro, 50m Deep Study or custom duration"
    override val studyFocusCardRunningSub: (String) -> String = { rem -> "Focusing now • $rem remaining" }
    override val studyFocusCardPausedSub: (String) -> String = { rem -> "Paused • $rem remaining" }
    override val studyFocusStartNow = "Start Focus"
    override val studyFocusResumeNow = "Resume"
    override val studyFocusOpenMode = "Open"
    override val appUpdatesBannerNew: (String) -> String = { v -> "Update v$v available!" }
    override val appUpdatesBannerTap = "Tap to view release notes & download"
    override val appUpdatesTileTitle = "App Updates"
    override val appUpdatesTileCurrent: (String) -> String = { v -> "v$v • Latest" }
    override val appUpdatesTileAvailable: (String) -> String = { v -> "v$v ready" }

    override val alertReliabilityTitle = "Keep Alerts Reliable"
    override val alertReliabilitySubtitle = "Allow permissions so lecture alarms never miss."
    override val alertReliabilityAllSet = "All alert permissions active"
    override val fixNotifications = "Notifications"
    override val fixExactAlarms = "Exact Alarms"
    override val fixBattery = "Battery"

    override val statusUpdatesSheetTitle = "Status Updates"
    override val statusUpdatesSheetSubtitle = "Tap any story bubble to view updates"
    override val statusCategoryUrgent = "Urgent"
    override val statusCategoryAppUpdates = "App Updates"
    override val statusCategoryCampusNews: (String) -> String = { uni -> "$uni News" }
    override val statusCategoryToday = "Today"
    override val statusStoriesCount: (Int) -> String = { n -> "$n ${if (n == 1) "story" else "stories"}" }
    override val statusNoActiveStories = "No stories right now"
    override val statusTapBubbleHint = "Tap any category above to launch full stories"
    override val statusMarkAllRead = "Mark All Read"
    override val statusSwipeDownToClose = "Swipe down to close"
    override val statusNextStoryHint = "Tap right for next • Left for previous"
    override val statusNoUrgentTitle = "No Urgent Alerts"
    override val statusNoUrgentBody = "Everything in your timetable and campus feed is running smoothly."
    override val statusAppUpToDateTitle: (String) -> String = { v -> "You're on v$v" }
    override val statusAppUpToDateBody = "Your Timetable Reminder app is up to date with offline support & alarms."
    override val statusNewVersionTitle: (String, String) -> String = { v, title -> "New v$v: $title" }
    override val statusNoCampusNewsTitle = "No Campus Notices Yet"
    override val statusNoCampusNewsBody = "Published announcements and updates for your stream will appear here live."
    override val statusNoClassesTodayTitle = "Free Day Today"
    override val statusNoClassesTodayBody = "You have no scheduled lectures or tutorials today. Try a Study Focus session!"
    override val statusTodayClassTitle: (String, String) -> String = { code, name ->
        if (code.isNotBlank()) "$code — $name" else name
    }
    override val statusTodayClassBody: (String, String, String, String) -> String = { type, start, end, room ->
        "$type • $start – $end\nVenue: $room"
    }

    override val campusNewsTitle = "Campus News & Announcements"
    override val urgentBadge = "URGENT"
    override val noticeBadge = "NOTICE"
    override val tickerTapToRead = "Tap to read all notices"
    override val markAsRead = "Mark Read"
    override val alreadyRead = "Read"
    override val noAnnouncementsEmpty = "No active announcements right now."

    override val focusModeTitle = "Study Focus Mode"
    override val focusModeSubtitle = "Stay locked in with ambient audio, completion chimes & progress tracking"
    override val focusPresetSprint = "15m Quick Sprint"
    override val focusPresetPomodoro = "25m Pomodoro"
    override val focusPresetDeep = "50m Deep Study"
    override val focusPresetCustom = "Custom"
    override val focusCustomMinutesLabel: (Int) -> String = { m -> "Custom duration: $m minutes" }
    override val focusLinkCourseLabel = "Link to Course (Optional)"
    override val focusGeneralStudy = "General Study"
    override val focusSoundModeLabel = "Focus Audio Mode"
    override val focusSoundChimeOnly = "Chime on Finish"
    override val focusSoundAmbientAndChime = "Ambient + Chime"
    override val focusSoundVibrateOnly = "Vibrate Only"
    override val focusAmbientTrackLabel = "Ambient Sound Track"
    override val focusStartButton = "Start Focus Session"
    override val focusPauseButton = "Pause"
    override val focusResumeButton = "Resume"
    override val focusStopButton = "Stop"
    override val focusRunningStatus = "Stay focused — you've got this!"
    override val focusPausedStatus = "Session paused"
    override val focusReadyStatus = "Ready when you are"
    override val focusCompletedBanner: (Int) -> String = { m ->
        "Great work! You completed a $m-minute study focus session."
    }
    override val focusRecentSessionsTitle = "Recent Focus Sessions"
    override val focusNoSessionsYet = "Complete your first focus timer to start tracking deep study hours."
    override val focusStatsSummary: (Int, Int) -> String = { count, mins -> "$count sessions • $mins min total" }
    override val focusMinutesUnit = "min"

    override val assignmentsScreenTitle = "Assignments"
    override val assignmentsScreenSubtitle = "Track coursework by module with smart deadline reminders"
    override val assignmentsPendingSection = "Pending Assignments"
    override val assignmentsCompletedSection = "Submitted / Done"
    override val assignmentsEmptyTitle = "No assignments yet"
    override val assignmentsEmptyBody = "Tap + or add straight from a finished class card to get reminded 3 days, 1 day & 1 hour before deadline."
    override val assignmentsAddButton = "New Assignment"
    override val assignmentsDialogAddTitle = "New Assignment"
    override val assignmentsDialogEditTitle = "Edit Assignment"
    override val assignmentsTitleLabel = "Assignment Name"
    override val assignmentsModuleLabel = "Module / Course"
    override val assignmentsLecturerLabel = "Lecturer"
    override val assignmentsDueDateLabel = "Submission Deadline"
    override val assignmentsReminderStagesLabel = "Automatic Reminder Alerts"
    override val assignmentsStage3d = "3 days before"
    override val assignmentsStage1d = "1 day before"
    override val assignmentsStage6h = "6 hours before"
    override val assignmentsStage1h = "1 hour before"
    override val assignmentsStageDue = "At due time"
    override val assignmentsDueAt: (String) -> String = { formatted -> "Due: $formatted" }
    override val assignmentsOverdueBadge = "Overdue"

    override val remindersTitle = "Custom Reminders"
    override val remindersSubtitle = "Exact date & time alarms with full-screen ringing"
    override val remindersPendingSection = "Upcoming Reminders"
    override val remindersCompletedSection = "Completed"
    override val remindersEmptyTitle = "No reminders yet"
    override val remindersEmptyBody = "Tap + to set an assignment deadline, exam alert, or personal alarm with exact date & time."
    override val remindersAddButton = "New Reminder"
    override val remindersDialogAddTitle = "New Custom Reminder"
    override val remindersDialogEditTitle = "Edit Custom Reminder"
    override val remindersTitleField = "Reminder Title"
    override val remindersNotesField = "Notes / Details (Optional)"
    override val remindersCategoryLabel = "Category"
    override val remindersPriorityLabel = "Priority"
    override val remindersDateTimeLabel = "Exact Date & Time"
    override val remindersPickDate = "Pick Date"
    override val remindersPickTime = "Pick Time"
    override val remindersQuick30m = "+30 min"
    override val remindersQuick1h = "+1 hr"
    override val remindersQuickTomorrow8 = "Tomorrow 08:00"
    override val remindersQuickNextWeek = "Next Week"
    override val remindersRepeatLabel = "Repeat"
    override val repeatNone = "Once"
    override val repeatDaily = "Daily"
    override val repeatWeekly = "Weekly"
    override val remindersSoundLabel = "Alarm Ringtone"
    override val remindersDueAt: (String) -> String = { formatted -> "Due: $formatted" }
    override val remindersFullAlarmBadge = "Full-Screen Alarm"
    override val remindersPopUpBadge = "Pop-up Alert"
    override val remindersAlertModeLabel = "Alert style"
    override val remindersAlertFullScreen = "Full-screen alarm"
    override val remindersAlertPopUp = "Pop-up notification"
    override val remindersFullScreenPermissionNote = "Allow full-screen alerts in Android settings so this alarm can open over the lock screen. Otherwise it will show as a pop-up."
    override val remindersEnableFullScreen = "Allow full-screen"
    override val remindersChooseDeviceAudio = "Choose audio from device"
    override val remindersAudioImportFailed = "Couldn't use that audio file. Try an MP3, WAV, M4A, or OGG under 20 MB."
    override val remindersStopPreview = "Stop preview"
    override val remindersAlarmPhotoLabel = "Alarm background photo (optional)"
    override val remindersChooseAlarmPhoto = "Choose photo"
    override val remindersRemovePhoto = "Remove photo"
    override val remindersPhotoFailed = "Couldn't load that image. Please choose another photo."
    override val calendarTapToOpenHint = "Tap any item to open"

    // Phase 2: Personal Library & Academic Notes
    override val navLibrary = "Library"
    override val quickActionLibrarySub = "Local PDFs & admin resources"
    override val navNotes = "Notes"
    override val quickActionNotesSub = "Synced notes & checklists"
    override val libraryTitle = "Personal Library"
    override val librarySubtitle = "Your PDFs & curated study materials"
    override val libraryTabMyPdfs = "My PDFs"
    override val libraryTabAdminUploads = "Admin Uploads"
    override val libraryTabModules = "Course Modules"
    override val libraryTabPersonal = "Personal"
    override val libraryAllModules = "All Modules"
    override val libraryEditMoveTitle = "Edit or Move PDF"
    override val libraryEditMoveAction = "Edit / Move"
    override val libraryCourseModuleHint = "Leave blank to keep in Personal Library"
    override val libraryMoveToPersonal = "Move to Personal Library"
    override val librarySharedCatalogLabel = "Shared Admin Catalog"
    override val libraryEmptyModuleTitle = "No PDFs in this module yet"
    override val libraryEmptyModuleBody = "Import notes, slides, or past papers and tag them with a course module to keep everything neatly grouped."
    override val libraryImportPdf = "Import PDF"
    override val librarySearchHint = "Search title or course code..."
    override val libraryEmptyLocalTitle = "Your library is empty"
    override val libraryEmptyLocalBody = "Import lecture slides, past papers, or assignments from your device to read offline anytime."
    override val libraryEmptyAdminTitle = "No shared PDFs yet"
    override val libraryEmptyAdminBody = "Curated exams, guides, and notes uploaded by your admin will appear here."
    override val libraryCatAll = "All"
    override val libraryCatExam = "Exams"
    override val libraryCatAssignment = "Assignments"
    override val libraryCatNotes = "Notes"
    override val libraryCatGuide = "Guides"
    override val libraryCatBook = "Books"
    override val libraryDownload = "Save offline"
    override val librarySavedOffline = "Saved offline"
    override val libraryOpenExternal = "Open externally"
    override val libraryPageLabel = { current: Int, total: Int -> "Page $current of $total" }
    override val libraryJumpToPage = "Jump to page"
    override val libraryPdfErrorTitle = "Can't preview this PDF"
    override val libraryPdfErrorBody = "This file may be password-protected or corrupted. You can still try opening it in another PDF app."
    override val libraryNoExternalApp = "No PDF viewer app found on this device."
    override val libraryDeleteTitle = "Remove PDF?"
    override val libraryDeleteBody = "This removes the saved copy from your device library."
    override val libraryImportDetailsTitle = "Save PDF to Library"
    override val libraryDocTitleLabel = "Document title"
    override val libraryCourseCodeLabel = "Course code (optional)"
    override val libraryCategoryLabel = "Category"
    override val libraryOfflineCatalogNote = "Could not refresh shared uploads right now. Showing your offline library."
    override val libraryResumePage = { page: Int -> "Resume p.$page" }
    override val notesTitle = "Study Notes"
    override val notesSubtitle = "Checklists, course tags & PDF links"
    override val notesNewNote = "New note"
    override val notesEditNote = "Edit note"
    override val notesSearchHint = "Search notes or course code..."
    override val notesEmptyTitle = "No notes yet"
    override val notesEmptyBody = "Capture lecture summaries, checklists, and link them to your courses or PDFs."
    override val notesPinnedSection = "Pinned"
    override val notesOthersSection = "All notes"
    override val notesTitleHint = "Note title"
    override val notesBodyHint = "Write key points, formulas, or reminders..."
    override val notesChecklistLabel = "Checklist"
    override val notesAddChecklistItem = "Add item"
    override val notesCourseCodeLabel = "Course code (optional)"
    override val notesLinkedDocLabel = "Link library PDF (optional)"
    override val notesNoLinkedDoc = "None"
    override val notesColorLabel = "Color tag"
    override val notesSyncLabel = "Sync notes"
    override val notesSyncDone = "Notes synced"
    override val notesPendingSyncBadge = "Offline"
    override val notesDeleteTitle = "Delete note?"
    override val notesDeleteBody = "This note will be removed from your account."
    override val notesPin = "Pin note"
    override val notesUnpin = "Unpin note"

    // Phase 3: Personal Goals, Private Diary & Habit Tracker
    override val navGoals = "Goals"
    override val quickActionGoalsSub = "Milestones & progress"
    override val navDiary = "Diary"
    override val quickActionDiarySub = "Private, device-only journal"
    override val navHabits = "Habits"
    override val quickActionHabitsSub = "Daily streaks & learning"
    override val goalsTitle = "Personal Goals"
    override val goalsSubtitle = "Track targets, milestones & growth"
    override val goalsNew = "New goal"
    override val goalsEdit = "Edit goal"
    override val goalsEmptyTitle = "No goals yet"
    override val goalsEmptyBody = "Set academic, fitness, or personal goals with milestones and watch your progress climb."
    override val goalsTitleHint = "Goal title"
    override val goalsDescHint = "Why does this matter? (optional)"
    override val goalsCategoryLabel = "Category"
    override val goalsTargetLabel = "Target"
    override val goalsCurrentLabel = "Current"
    override val goalsUnitLabel = "Unit"
    override val goalsMilestonesLabel = "Milestones"
    override val goalsAddMilestone = "Add step"
    override val goalsMarkDone = "Mark completed"
    override val goalsCompletedSection = "Completed"
    override val goalsActiveSection = "Active goals"
    override val goalsSyncDone = "Goals synced"
    override val goalsOfflineNote = "Offline"
    override val goalsDeleteTitle = "Delete goal?"
    override val goalsDeleteBody = "This goal will be removed from your account."
    override val diaryTitle = "Personal Diary"
    override val diarySubtitle = "Private reflections stored only on this phone"
    override val diaryDeviceOnlyBadge = "Device-only · Never uploaded"
    override val diaryNewEntry = "New entry"
    override val diaryEditEntry = "Edit entry"
    override val diaryEmptyTitle = "Your private diary is empty"
    override val diaryEmptyBody = "Write freely — entries and photos never leave your device."
    override val diaryTitleHint = "Entry title (optional)"
    override val diaryBodyHint = "How was your day? What's on your mind?"
    override val diaryMoodLabel = "Mood"
    override val diaryAddPhoto = "Add photo"
    override val diaryRemovePhoto = "Remove photo"
    override val diaryLockSettings = "Diary lock"
    override val diaryUnlockTitle = "Diary locked"
    override val diaryUnlockBody = "Enter your PIN or use your device screen lock to open your private entries."
    override val diaryEnterPinHint = "4–6 digit PIN"
    override val diaryPinInvalid = "PIN must be 4 to 6 digits."
    override val diaryPinWrong = "Incorrect PIN. Try again."
    override val diarySetPin = "Set PIN"
    override val diaryRemovePin = "Remove PIN"
    override val diaryUseDeviceLock = "Require device screen lock / fingerprint"
    override val diaryUseDeviceLockButton = "Unlock with device lock"
    override val diaryNoDeviceLockNote = "No screen lock is set on this device. You can still protect your diary with a PIN above."
    override val diaryUnlockButton = "Unlock"
    override val diaryDeleteTitle = "Delete entry?"
    override val diaryDeleteBody = "This private entry will be permanently deleted from this device."
    override val habitsTitle = "Habit Tracker"
    override val habitsSubtitle = "Build consistency & learn your best hours"
    override val habitsNew = "New habit"
    override val habitsEdit = "Edit habit"
    override val habitsEmptyTitle = "No habits yet"
    override val habitsEmptyBody = "Create daily habits — the app learns your best times to help you stay consistent."
    override val habitsTitleHint = "Habit name"
    override val habitsCategoryLabel = "Category"
    override val habitsPreferredTimeLabel = "Preferred time (HH:mm)"
    override val habitsDaysLabel = "Repeat days"
    override val habitsStreakLabel = { days: Int -> "${days}d streak" }
    override val habitsBestLabel = { days: Int -> "Best ${days}d" }
    override val habitsLast7Label = { done: Int -> "$done/7 days" }
    override val habitsBestHourLearned = { hour: String -> "Best around $hour" }
    override val habitsSyncDone = "Habits synced"
    override val habitsDeleteTitle = "Delete habit?"
    override val habitsDeleteBody = "This habit will be removed from your account."
    // Phase 4: Smart Companion & Achievements
    override val navSmartPlan = "Smart Plan"
    override val quickActionSmartPlanSub = "Daily plan, free gaps & nudges"
    override val navAchievements = "Achievements"
    override val quickActionAchievementsSub = "XP, ranks, badges & streak freezes"
    override val smartPlanTitle = "Smart Plan"
    override val smartPlanSubtitle = "On-device schedule insights & focus windows"
    override val smartNextActivityLabel = "Predicted Next Activity"
    override val smartPeakHourLabel = "Peak productivity hour"
    override val smartPeakHourLearning = "Still learning your rhythm (3+ logs needed)"
    override val smartStudyWindowsTitle = "Free Study Windows"
    override val smartNoWindows = "No open 45+ min gaps left today."
    override val smartSuggestionsTitle = "Smart Suggestions"
    override val smartNoSuggestions = "You're all caught up right now."
    override val smartMorningSummaryTitle = "Morning Plan Preview"
    override val smartEveningSummaryTitle = "Evening Summary Preview"
    override val smartNotificationsToggle = "Smart daily notifications"
    override val smartNotificationsSub = "Max 1 morning plan & 1 evening summary (quiet 22:00–06:00)"
    override val smartDismiss = "Dismiss"
    override val smartOpen = "Open"
    override val achievementsTitle = "Achievements"
    override val achievementsSubtitle = "XP, student ranks & streak freeze bonuses"
    override val achievementsTotalXp = "Total XP"
    override val achievementsRankLabel = "Current rank"
    override val achievementsBadgesTitle = "Milestone Badges"
    override val achievementsUnlockedCount = { unlocked: Int, total: Int -> "$unlocked/$total unlocked" }
    override val achievementsStreakCardTitle = "Streak & Freeze Shield"
    override val achievementsFreezesLabel = { count: Int, max: Int -> "$count/$max freezes ready" }
    override val achievementsFreezeRewardNote = "Unlocking 7-day & 14-day badges awards a bonus Streak Freeze."
    override val achievementsSyncDone = "Progress synced"
    override val catAssignment = "Assignment"
    override val catExam = "Exam"
    override val catMeeting = "Meeting"
    override val catPersonal = "Personal"
    override val priorityHigh = "High"
    override val priorityMedium = "Medium"
    override val priorityLow = "Low"
    override val alarmScreenBadge = "CUSTOM REMINDER ALARM"
    override val alarmSnooze5 = "Snooze 5m"
    override val alarmSnooze10 = "Snooze 10m"
    override val alarmSnooze15 = "Snooze 15m"
    override val alarmSnoozeMinutesLabel: (Int) -> String = { m -> "Snooze $m minutes" }
    override val alarmStop = "Stop Alarm"
    override val alarmDismissDone = "Dismiss & Mark Done"
    override val alarmSnoozedToast: (Int) -> String = { m -> "Snoozed for $m minutes" }

    override val routineTitle = "My Daily Routine"
    override val routineSubtitle = "Build consistent daily habits with automatic day-by-day history"
    override val routineFilterToday = "Today"
    override val routineFilterAll = "All Routines"
    override val routineCompletedTodayBanner: (Int, Int) -> String = { done, total ->
        "$done of $total habits done today"
    }
    override val routineEmptyTitle = "No daily routines yet"
    override val routineEmptyBody = "Add morning wake-up, study blocks, fitness, or wind-down habits."
    override val routineAddButton = "Add Routine"
    override val routineDialogAddTitle = "New Daily Routine"
    override val routineDialogEditTitle = "Edit Daily Routine"
    override val routineNameLabel = "Routine Title"
    override val routineStartTimeLabel = "Start Time"
    override val routineEndTimeLabel = "End Time"
    override val routineActiveDaysLabel = "Active Days"
    override val routineSoundLabel = "Alert Sound"
    override val routineResetToday = "Reset Today"
    override val catDevotion = "Devotion"
    override val catStudy = "Study"
    override val catHealth = "Health"
    override val catRest = "Rest"

    override val progressTitle = "Study Progress"
    override val progressSubtitle = "Real activity across focus sessions, routines, assignments & check-ins"
    override val progressNoItemsYet = "No items yet"
    override val progressAssignmentsCompleted = "Assignments Completed"
    override val progressRoutineConsistency = "Daily Routine Habits"
    override val progressFocusStudyTime = "Study Focus Time"
    override val progressRemindersCompleted = "Reminders Completed"
    override val progressRoutineStreakLabel: (Int) -> String = { d ->
        "Current streak: $d day${if (d == 1) "" else "s"}"
    }
    override val progressSevenDayRateLabel: (Int) -> String = { pct -> "7-day consistency: $pct%" }
    override val progressFocusTotalsLabel: (Int, Int) -> String = { count, mins ->
        "$count completed sessions • $mins min"
    }
    override val progressCheckInsTitle = "Recent Lecture Check-Ins"
    override val progressNoCheckInsYet = "Your post-lecture reflections will appear here after classes end."
    override val progressCoursesSummary: (Int, Int) -> String = { courses, sessions ->
        "$courses modules • $sessions weekly sessions"
    }

    override val timetableTitle = "Weekly Timetable"
    override val timetableSubtitle = "Swipe days or restore your published stream schedule"
    override val timetableRestoreOfficial = "Restore Published"
    override val timetableRestoring = "Restoring..."
    override val timetableAddClass = "Add Class"
    override val timetableDeleteConfirmTitle = "Remove Class Session?"
    override val timetableDeleteConfirmBody: (String) -> String = { name ->
        "Remove \"$name\" from your timetable? You can restore published classes anytime with Restore Published."
    }
    override val reminderDeleteTitle = "Delete Reminder?"
    override val reminderDeleteBody: (String) -> String = { name ->
        "Are you sure you want to delete \"$name\"? Its alarm will be cancelled."
    }
    override val assignmentDeleteTitle = "Delete Assignment / Exam?"
    override val assignmentDeleteBody: (String) -> String = { name ->
        "Are you sure you want to delete \"$name\"? Scheduled alerts for it will be removed."
    }
    override val routineDeleteTitle = "Delete Routine?"
    override val routineDeleteBody: (String) -> String = { name ->
        "Are you sure you want to delete \"$name\"? Its recurring alarms will be turned off."
    }
    override val photoRemoveConfirmTitle = "Remove Photo?"
    override val photoRemoveConfirmBody = "Are you sure you want to remove this attached photo?"
    override val pinRemoveConfirmTitle = "Remove Diary PIN?"
    override val pinRemoveConfirmBody = "Anyone with access to this phone will be able to open your diary unless Device Lock is enabled."
    override val timetableNoClassesDay = "No classes scheduled for this day."
    override val timetableCourseCodeLabel = "Course Code"
    override val timetableCourseNameLabel = "Course Name"
    override val timetableVenueLabel = "Venue / Room"
    override val timetableLecturerLabel = "Lecturer"
    override val timetableSessionTypeLabel = "Session Type"
    override val typeLecture = "Lecture"
    override val typeTutorial = "Tutorial"
    override val typePractical = "Practical Lab"
    override val typeSelfStudy = "Self Study"

    override val calendarTitle = "Academic Calendar"
    override val calendarSubtitle = "Tap any date to view scheduled lectures, assignments and reminders"
    override val calendarClassesSection = "Classes on This Day"
    override val calendarRemindersSection = "Reminders Due"
    override val calendarAssignmentsSection = "Assignments Due"
    override val calendarNothingScheduled = "No classes, assignments, or reminders on this date."

    override val personaliseTitle = "Personalisation"
    override val personaliseSubtitle = "Customise themes, wallpapers & visual comfort"
    override val personaliseThemeModeTitle = "Theme Mode"
    override val themeStyleTitle = "Theme Style & Avatar"
    override val themeStyleSubtitle = "Consistent colour identity across every time of day"
    override val themeStyleGents = "Gents"
    override val themeStyleLadies = "Ladies"
    override val themeStyleClassic = "Dynamic"
    override val themeAutoTime = "Auto (Time of Day)"
    override val themeLight = "Light"
    override val themeDark = "Dark"
    override val personaliseWallpaperTitle = "Dashboard Wallpaper"
    override val personaliseChooseGallery = "Choose from Gallery"
    override val personaliseResetWallpaper = "Reset Default"
    override val personaliseBlurLabel = "Wallpaper Blur"
    override val personaliseBrightnessLabel = "Wallpaper Brightness"
    override val personaliseReducedMotion = "Reduced Motion"
    override val personaliseDefaultSound = "Default Notification Sound"

    override val settingsTitle = "Settings & Sync"
    override val settingsSubtitle = "Language, lecture alerts, programme & cloud sync"
    override val settingsLanguageTitle = "App Language"
    override val settingsLanguageSubtitle = "Switch instantly between English and Kiswahili"
    override val settingsFullScreenAlarmTitle = "Full-Screen Reminder Alarms"
    override val settingsFullScreenAlarmGranted = "Allowed — custom reminders ring over lock screen."
    override val settingsFullScreenAlarmMissing = "Permission needed so custom reminders ring on full screen when locked."
    override val settingsFullScreenAlarmAction = "Allow Full-Screen Alarms"
    override val settingsAcademicNotifTitle = "Academic Notifications"
    override val settingsAutoAlertsToggle = "Automatic Class Alerts"
    override val settingsPrevEvening = "Evening Briefing"
    override val settingsDayMorning = "Morning Briefing"
    override val settingsOneHourBefore = "1 Hour Before Class"
    override val settingsThirtyMinBefore = "30 Minutes Before"
    override val settingsAtStartTime = "At Class Start Time"
    override val settingsAfterLectureEnd = "Post-Lecture Check-In"
    override val settingsAccountProgrammeTitle = "Account & Programme"
    override val settingsChangeProgramme = "Change Programme / Stream"
    override val settingsSyncNow = "Sync Cloud Schedule Now"
    override val settingsTestNotification = "Send Test Notification Now"
    override val settingsExportBackup = "Export Schedule Backup (JSON)"
    override val settingsSignOut = "Sign Out"
    override val settingsDeleteAccount = "Delete Account & Data"
    override val settingsDeleteAccountConfirmTitle = "Permanently Delete Account?"
    override val settingsDeleteAccountConfirmBody = "This will permanently delete your account, profile, saved daily routines, lecture check-ins, and local reminders from our servers and this device. This action cannot be undone."
    override val settingsDeleteAccountAction = "Delete Permanently"
    override val settingsDeletingAccount = "Deleting Account..."

    override val updatesDialogTitle = "App Updates & Changelog"
    override val updatesInstalledBadge = "Installed"
    override val updatesDownloadLatest = "Open on Google Play"
    override val updatesRequiredTitle: (String) -> String = { v -> "Update Required (v$v)" }
    override val updatesRecommendedTitle: (String) -> String = { v -> "New Update Available (v$v)" }
    override val updatesUpdateNow = "Update Now"
    override val updatesLater = "Later"

    override val authWelcomeTitle = "Timetable Reminder"
    override val authSignInTab = "Sign In"
    override val authSignUpTab = "Create Account"
    override val authFullNameLabel = "Full Name"
    override val authPhoneLabel = "Phone Number"
    override val authPhoneOrEmailLabel = "Phone Number or Email"
    override val authPasswordLabel = "Password"
    override val authSignInButton = "Sign In"
    override val authCreateAccountButton = "Create Account & Load Timetable"
    override val authTermsAgreePrefix = "I accept the "
    override val authTermsAgreeLink = "Terms & Privacy Policy"
    override val selectorUniversity = "University"
    override val selectorCampus = "Campus"
    override val selectorCourse = "Programme / Course"
    override val selectorYear = "Year of Study"
    override val selectorStream = "Stream"
    override val selectorGroup = "Group"
    override val reportErrorTitle = "Spot a Timetable Error?"
    override val reportErrorAction = "Report via WhatsApp"
    override val developerContactTitle = "Contact Developer"
    override val timetableRequestTitle = "Programme Missing?"
    override val checkInHowWasClass: (String) -> String = { name -> "How was $name?" }
    override val checkInRateGreat = "Great"
    override val checkInRateOkay = "Okay"
    override val checkInRateTough = "Tough"
    override val checkInNotePlaceholder = "Quick note for next week's prep (optional)..."
    override val checkInSubmit = "Save Check-In"

    override val notifScheduleUpdatedTitle = "Schedule Updated"
    override val notifScheduleUpdatedBody: (String, String) -> String = { stream, group ->
        "Your $stream ($group) class schedule has been updated."
    }
    override val notifTomorrowSingleTitle: (String, String) -> String = { day, course ->
        "Tomorrow ($day): $course"
    }
    override val notifTomorrowMultiTitle: (String, Int) -> String = { day, count ->
        "Tomorrow ($day): $count classes"
    }
    override val notifTomorrowSingleBody: (String, String) -> String = { time, room ->
        "Starts tomorrow at $time in $room. Review your upcoming assignments and notes."
    }
    override val notifTomorrowMultiBody: (String, String, String) -> String = { course, time, room ->
        "First session: $course at $time in $room."
    }
    override val notifMorningTitle: (Int) -> String = { count ->
        "Today's Schedule: $count class${if (count == 1) "" else "es"}"
    }
    override val notifMorningBody: (String, String, String, Int) -> String = { course, time, room, total ->
        val extra = if (total > 1) " (+ ${total - 1} more today)" else ""
        "First session: $course at $time in $room$extra."
    }
    override val notifOneHourTitle: (String) -> String = { course -> "$course in 1 Hour" }
    override val notifOneHourBody: (String, String, String) -> String = { type, time, roomClause ->
        "$type starts at $time$roomClause."
    }
    override val notifThirtyMinTitle: (String) -> String = { course -> "$course in 30 Minutes" }
    override val notifThirtyMinBodyWithRoom: (String) -> String = { room ->
        "Starts soon in $room. Have your materials ready."
    }
    override val notifThirtyMinBodyNoRoom: (String) -> String = { course ->
        "Get ready for $course. Have your materials ready."
    }
    override val notifStartNowTitle: (String) -> String = { course -> "$course is Starting Now" }
    override val notifFocusCompleteTitle = "Focus Session Complete"
    override val notifFocusCompleteBody: (Int, String) -> String = { mins, label ->
        "Completed $mins minutes of study ($label)."
    }
    override val notifReminderTitle: (String) -> String = { title -> "Reminder: $title" }
    override val notifReminderDueBody: (String) -> String = { cat -> "Due now ($cat)" }
    override val notifPostLectureTitle: (String) -> String = { course -> "Check in: $course" }
    override val notifPostLectureBody: (String, String) -> String = { type, endTime ->
        "Your ${type.lowercase()} ended at $endTime. Tap to add a quick note."
    }
    override val notifTestTitle = "Timetable Reminders Active"
    override val notifTestBody = "Academic reminders, lecture check-ins, and daily alarms are synced."
    override val notifActionRateClass = "Rate Class"
    override val notifActionDismiss = "Dismiss"
    override val notifActionStopAlarm = "Stop"
    override val notifActionSnooze5m = "Snooze 5m"
    override val notifMutedSubText = "Muted during ongoing class"
    override val notifUrgentPrefix = "URGENT: "
    override val notifCampusNewsSub = "Campus News"
    override val errorGenericOffline = "Offline mode active. Using saved schedule."

    override val helloUser: (String, String) -> String = { name, _ -> "Hello, $name" }
    override val yearLabel: (Int) -> String = { yr -> "Year $yr" }
    override val groupLabel: (String) -> String = { grp -> "Group $grp" }
    override val changeStreamBtn = "Change Stream"
    override val syncingText = "Syncing..."
    override val viewTimetableBtn = "View Timetable"
    override val todaysOverviewTitle = "Today's Overview"
    override val statLectures = "Lectures"
    override val statTutLab = "Tut / Lab"
    override val statTasks = "Tasks"
    override val statDone = "Done"
    override val lecturerPrefix: (String) -> String = { name -> "Lecturer: $name" }
    override val wellDoneToday: (String) -> String = { name -> "All clear for today, $name" }
    override val allDoneBody: (Int) -> String = { n ->
        "Completed all $n scheduled ${if (n == 1) "session" else "sessions"} today."
    }
    override val nextScheduledLine: (String, String, String) -> String = { day, time, name ->
        "Next scheduled: $day at $time • $name"
    }
    override val freeDayBadge = "FREE DAY"
    override val freeDayHeadline = "No Classes Scheduled Today"
    override val freeDaySubBody = "Open schedule for independent revision or coursework."
    override val upNextLine: (String, String, String) -> String = { day, time, name ->
        "Up next: $day at $time • $name"
    }
    override val todaysTimelineTitle = "Today's Timeline"
    override val viewFullWeek = "View Full Week"
    override val emptyTimelineBody = "No university classes on the schedule for today."
    override val switchProgrammeTitle = "Switch Academic Programme"
    override val switchAndView = "Switch & View"
    override val applyLabel = "Apply"
    override val signOutTitle = "Sign Out"
    override val signOutConfirmBody: (String) -> String = { acct -> "Are you sure you want to sign out of $acct?" }
    override val roomPrefix: (String) -> String = { r -> "Room $r" }
    override val freeVenuesTitle = "IFM Free Venues"
    override val comingSoonBadge = "IFM"
    override val freeVenuesDialogTitle = "IFM Free Venues"
    override val freeVenuesDialogBody = "IFM Main Campus classrooms, Maktaba halls & theatres from the latest timetable release."
    override val gotItLabel = "Got It"
    override val reportErrorBadge = "DIRECT"
    override val reportErrorCardLabel = "Report Error"
    override val appUpdatesBadgeUpdate = "UPDATE"
    override val openAppUpdatesBtn = "Open App Updates"
    override val viewFullTimetableBtn = "View Full Timetable"
    override val viewAllNewsBtn = "View All News & Details"
    override val tapHoldSwipeHint = "Tap edges to navigate • Hold to pause • Swipe down to close"
    override val tickerFreeDayLine = "No lectures or tutorials scheduled today • Offline schedule ready"
    override val adminAnnouncementsHeader = "Admin Announcements"
    override val todaysLecturesHeader = "Today's Lectures & Tutorials (Offline Ready)"
    override val statusInProgress = "In Progress"
    override val statusUpcoming = "Upcoming"
    override val statusCompleted = "Completed"
    override val audienceAllStudents = "Audience: All Students"
    override val audienceStream: (String) -> String = { s -> "Audience: $s" }
    override val updatesLatestBadge = "LATEST"
    override val updatesCurrentBadge = "CURRENT"
    override val updatesNewBadge = "NEW"
    override val updatesChecking = "Checking..."
    override val updatesCheckNow = "Check Updates"
    override val updatesUpToDateTitle = "You're on the Latest Version"
    override val updatesHistoryCount: (Int) -> String = { n -> "Release History ($n versions)" }
    override val updatesInstalledLine: (String, Int) -> String = { ver, code ->
        "Installed: v$ver (Build $code)"
    }
    override val devCardTitle = "Developed by CEO Junior Massawe"
    override val devCardSubtitle: (String) -> String = { p -> "WhatsApp: $p • Tap to chat" }
    override val reportDialogTitle = "Report Error or Adjustment"
    override val reportDialogSubtitle = "Sends directly to CEO Junior Massawe on WhatsApp"
    override val reportSelectCategory = "Select Issue Category"
    override val reportDetailsLabel = "Describe the error or adjustment..."
    override val reportCopyBtn = "Copy"
    override val reportCopiedToast = "Feedback copied to clipboard!"
    override val reportEmptyError = "Please write a brief description of the error or adjustment."
    override val authTagline = "University Schedule & Exam Planner"
    override val authMotto = "Timetables • Deadlines • Focus"
    override val authPhoneSupport = "Tanzanian mobile numbers only: 06/07XXXXXXXX or +255 6/7XXXXXXXX (no SMS code needed)."
    override val authIdentifierSupport = "Use your phone number, or your email if you registered earlier."
    override val authViewTerms = "View Terms & Privacy Policy"
    override val authAcademicProgTitle = "Academic Programme"
    override val selectorChooseUniversity = "Choose Your University"
    override val selectorSelectedUni: (String) -> String = { abbr -> "Selected University • $abbr" }
    override val selectorTapToBrowse = "Tap to view abbreviations & full names"
    override val selectorSearchUniHint = "Search abbreviation or university name..."
    override val selectorSearchCourseHint = "Search course code or title..."
    override val selectorAllIncluded: (String) -> String = { s -> "All Lectures & Sessions Included ($s)" }
    override val termsTitle = "Terms & Privacy Conditions"
    override val termsAcceptClose = "Accept & Close"
    override val timetableImportBtn = "Import"
    override val timetableClassCount: (Int) -> String = { n -> "$n class${if (n == 1) "" else "es"}" }
    override val timetableAddDialogTitle = "Add Academic Session"
    override val timetableEditDialogTitle = "Edit Academic Session"
    override val timetableEmptyTip = "Use the '+' button below or tap Restore Published to reload your stream timetable."
    override val personaliseTabProfile = "Profile"
    override val personaliseTabBackground = "Background"
    override val personaliseChangePhoto = "Change Photo"
    override val personaliseDisplayName = "Display Name"
    override val personaliseDisplayNameSub = "Used in all personal greetings and daily routines."
    override val personaliseBuiltinWallpapers = "Or choose built-in theme wallpapers:"
    override val settingsAudioTitle = "Notification & Focus Audio"
    override val settingsAudioSub = "Tap any sound below to listen to its real audio waveform."
    override val settingsUploadMp3 = "Upload Audio"
    override val settingsSoundAssignTitle = "Sound Assignments"
    override val settingsSoundAssignSub = "Assign distinct melodic chimes for different academic categories."
    override val settingsLecturesSound = "Lectures Sound"
    override val settingsTutorialsSound = "Tutorials Sound"
    override val settingsAssignmentsSound = "Assignments Sound"
    override val settingsPersonalSound = "Personal Reminders Sound"
    override val settingsAppearanceTitle = "Appearance & Motion"
    override val settingsBackupTitle = "Offline Backup & Local Export"
    override val settingsBackupSub = "100% offline local storage. Export all timetables, assignments and routines to JSON."
    override val settingsActiveLabel = "Active"
    override val settingsEnableLabel = "Enable"
    override val settingsAllowLabel = "Allow"
    override val settingsUnrestrictLabel = "Unrestrict"
    override val settingsEngineTitle = "Zero-Delay Notification Engine"
    override val settingsSysNotifTitle = "System Notifications"
    override val settingsSysNotifSub = "Allows instant lecture & campus news alerts"
    override val settingsExactAlarmTitle = "Exact Alarm Precision"
    override val settingsExactAlarmSub = "Fires alerts on the exact minute without delay"
    override val settingsBatteryTitle = "Unrestricted Battery Usage"
    override val settingsBatterySub = "Prevents phone battery savers from pausing alarms"
    override val progressSemesterReadiness = "Study Readiness"
    override val progressReadinessDesc = "Real score computed from completed assignments, daily routines, reminders, and study focus."
    override val progressBreakdownTitle = "Detailed Breakdown"
    override val progressWisdomTitle = "Daily Academic Wisdom"
    override val progressWisdomQuote = "“Success is the sum of small efforts, repeated day in and day out. Consistent progress turns stress into confidence.”"
    override val routineOverlapWarning = "Schedule overlap detected with university timetable slot"
    override val checkInSubtitle = "Quick check-in helps track which modules need extra review before exams."
    override val checkInSkip = "Skip"
    override val timetableRequestSubtitle = "Send a personalised WhatsApp request to add your timetable"
    override val timetableRequestSendBtn = "Send Request on WhatsApp"
    override val notifActionMarkDone = "Mark Done"
    override val notifAssignmentStage3d = "Due in 3 days"
    override val notifAssignmentStage1d = "Due tomorrow"
    override val notifAssignmentStage6h = "Due in 6 hours"
    override val notifAssignmentStage1h = "Due in 1 hour"
    override val notifAssignmentStageDue = "Due now"
    override val notifAssignmentTitle: (String, String) -> String = { course, title ->
        "$course: $title"
    }
    override val playMigrationTitle = "We've Moved to Google Play Store"
    override val playMigrationBody = "This early test version has been discontinued. Please install the latest release on Google Play Store to continue receiving live timetable updates. Your profile, streak, and saved data remain safely preserved in your account. If Play Store shows a conflict, uninstall this test build first and sign back in."
    override val playMigrationCta = "Update on Google Play"

    // Daily App Visit Streak
    override val appStreakTitle = "Daily App Streak"
    override val appStreakDayCount: (Int) -> String = { days ->
        if (days == 1) "1-Day Streak" else "$days-Day Streak"
    }
    override val appStreakBestLabel: (Int) -> String = { best -> "Best: ${best}d" }
    override val appStreakTotalDaysLabel: (Int) -> String = { total -> "$total active days" }
    override val appStreakFreezesPill: (Int, Int) -> String = { count, max -> "$count/$max Freeze" }
    override val appStreakSavedByFreeze: (Int) -> String = { used ->
        if (used == 1) "1-day Streak Freeze protected your streak." else "$used-day Streak Freeze protected your streak."
    }
    override val appStreakEarnedFreeze: (Int, Int) -> String = { count, max ->
        "+1 Streak Freeze unlocked ($count/$max)"
    }
    override val appStreakFreshStartTitle = "Day 1 Streak"
    override val appStreakFreshStartSub: (Int) -> String = { prev ->
        if (prev > 1) "Previous best run was $prev days. Start a new streak today." else "Check in daily to keep your study streak active."
    }
    override val appStreakDayOneWelcome = "Day 1 recorded. Open daily to build your streak."
    override val appStreakKeepGoingSub: (Int) -> String = { daysLeft ->
        if (daysLeft == 1) "1 more day to earn a Streak Freeze" else "$daysLeft days until your next Streak Freeze"
    }
    override val appStreakMaxFreezeSub = "Max 2-day Streak Freeze active"
    override val appStreakNextFreezeHint: (Int) -> String = { daysLeft ->
        "$daysLeft more consecutive day(s) for +1 Freeze"
    }
    override val appStreakCelebrationBtn = "Continue"
    override val appStreakDetailsTitle = "App Visit Streak"
    override val appStreakFreezeRuleTitle = "Streak Freeze Protection (Max 2)"
    override val appStreakFreezeRuleDesc = "Earn +1 Freeze every 7 consecutive visit days (up to 2 max). If you miss 1 or 2 days, your Freeze protects your streak automatically."
    override val appStreakStageSpark = "Starter"
    override val appStreakStageFlame = "Consistent"
    override val appStreakStageScholar = "Dedicated"
    override val appStreakStageChampion = "Mastery"
    override val appStreakStatCurrent = "Current"
    override val appStreakStatBest = "Best"
    override val appStreakStatTotal = "Total Days"
    override val appStreakCardCta = "View milestones and freeze status"

    override val notifCatTitle: (String, String) -> String = { course, title ->
        "CAT ($course): $title"
    }
    override val notifExamTitle: (String, String) -> String = { course, title ->
        "UE Exam ($course): $title"
    }
    override val notifAssignmentStage7d = "7 days remaining"
    override val notifAssignmentStage2h = "Starts in 2 hours"
    override val assignmentsStage7d = "7 days before"
    override val assignmentsStage2h = "2 hours before"
    override val assignmentsFilterAll = "All"
    override val assignmentsFilterTasks = "Assignments"
    override val assignmentsFilterExams = "CAT & Exams"
    override val assignmentTypeLabel = "Category"
    override val assignmentTypeTask = "Assignment"
    override val assignmentTypeCat = "CAT / Test"
    override val assignmentTypeExam = "UE Exam"
    override val assignmentVenueLabel = "Venue / Room (Optional)"
    override val countdownToday = "Today"
    override val countdownTomorrow = "Tomorrow"
    override val countdownOverdue = "Past due"
    override val countdownDaysHours: (Int, Int) -> String = { d, h -> "${d}d ${h}h left" }
    override val countdownHoursLeft: (Int) -> String = { h -> "${h}h left" }
    override val countdownUnderHour = "< 1h left"

    override val freeVenuesDayLabel = "Day"
    override val freeVenuesTimeSlotLabel = "Time Window"
    override val freeVenuesSearchHint = "Filter room or building..."
    override val freeVenuesNowChip = "Now"
    override val freeVenuesFreeCount: (Int) -> String = { n -> "Free Venues ($n)" }
    override val freeVenuesOccupiedCount: (Int) -> String = { n -> "Occupied ($n)" }
    override val freeVenuesShowOccupied: (Int) -> String = { n -> "Show occupied ($n)" }
    override val freeVenuesHideOccupied = "Hide occupied"
    override val freeVenuesFreeAllDay = "Free rest of the day"
    override val freeVenuesFreeUntil: (String) -> String = { t -> "Free until $t" }
    override val freeVenuesBusyUntil: (String) -> String = { t -> "Busy until $t" }
    override val freeVenuesNoData = "No scheduled venue data found for IFM yet."
    override val freeVenuesCatAll = "All"
    override val freeVenuesCatRooms = "Rooms"
    override val freeVenuesCatHalls = "Halls"
    override val freeVenuesCatTheatres = "Theatres"
    override val freeVenuesCatLabs = "Labs"
    override val freeVenuesFreeForDuration: (String, String?) -> String = { dur, until ->
        if (until != null) "Free for $dur (until $until)" else "Free for $dur"
    }
    override val freeVenuesTightWindow: (String) -> String = { dur -> "Next class in $dur" }
    override val freeVenuesLiveSynced = "Latest IFM release"
    override val freeVenuesOfflineFallback = "Cached snapshot"
    override val freeVenuesSyncing = "Syncing..."
    override val freeVenuesOfflineNeedSyncTitle = "Internet needed for first load"
    override val freeVenuesOfflineNeedSync = "Connect to the internet once to download the latest IFM Main Campus timetable snapshot."
    override val freeVenuesSyncFailedUsingCache = "Offline — showing your last synced IFM snapshot."
    override val freeVenuesRetry = "Retry"
    override val freeVenuesTodayLabel = "Today"
    override val freeVenuesSyncedStreams: (String, Int) -> String = { ago, count ->
        "Synced $ago • $count active streams"
    }
    override val freeVenuesJustNow = "just now"
    override val freeVenuesMinutesAgo: (Long) -> String = { m -> "${m}m ago" }
    override val freeVenuesHoursAgo: (Long) -> String = { h -> "${h}h ago" }
    override val freeVenuesDaysAgo: (Long) -> String = { d -> "${d}d ago" }
    override val freeVenuesSlotFree: (String, String) -> String = { start, end -> "Free $start–$end" }
    override val freeVenuesNextAt: (String) -> String = { t -> "Next at $t" }
    override val freeVenuesExpiredTitle = "Awaiting updated timetable"
    override val freeVenuesExpiredBody = "The latest exam schedule has ended and regular lectures have not been restored yet. Tap refresh once the new timetable is published."
    override val freeVenuesExamScheduleActive = "Exact-date exam schedule"
    override val freeVenuesFooterNote = "Based on scheduled sessions across active IFM Main Campus streams. Unscheduled meetings or last-minute room swaps may not appear."

    override val feedbackButtonLabel = "Send Anonymous Feedback"
    override val feedbackButtonSub = "Share honest ideas or concerns privately — no name or phone is sent"
    override val feedbackDialogTitle = "Anonymous Feedback Box"
    override val feedbackDialogSubtitle = "Your message is sent without your name, phone, or email. Only the app admin reads this inbox."
    override val feedbackCategoryLabel = "Topic"
    override val feedbackCatSuggestion = "Suggestion"
    override val feedbackCatTimetable = "Timetable"
    override val feedbackCatIdea = "App Idea"
    override val feedbackCatOther = "Other"
    override val feedbackInputHint = "Write your honest feedback, suggestion, or issue..."
    override val feedbackSendBtn = "Send Anonymously"
    override val feedbackSendingBtn = "Sending..."
    override val feedbackSentSuccess = "Thank you! Your anonymous message has been delivered."
    override val feedbackEmptyError = "Please write at least a few words before sending."
    override val inviteClassmatesTitle = "Invite Classmates"
    override val inviteClassmatesSub = "Share the Google Play Store link"

    override val officialBadge = "PUBLISHED"
    override val nextOfficialTestTitle = "Next Scheduled Test"
    override val tapForTestsAndVenues = "Tap for all tests & venues"
    override val officialVenuesMore: (String, Int) -> String = { first, extra -> "$first (+$extra more)" }
    override val freeVenuesTestWeekActive = "Dec 12–21 test schedule"

    override val timetableSuspendedTitle = "Published Timetable Paused"
    override val timetableSuspendedDefaultBody = "Published timetables are temporarily paused due to a technical issue. Your custom classes and personal reminders remain untouched."
    override val timetableSuspendedHint = "Your schedule will automatically reappear as soon as updates resume."
    override val timetableSuspendedVenueNotice = "Campus Free Venues are temporarily paused while published timetables are suspended."
    override val timetableSuspendedTestsNotice = "Scheduled test timetables are temporarily paused while schedules are being updated. Your personal assignments remain safe."
    override val timetableLiveUpdatedToast: (String) -> String = { stream ->
        "Schedule updated live for $stream! Saved offline."
    }
    override val timetableRestoreOfficialSuccess = "Published stream classes restored! Your custom classes were kept."
}

// 100% Pure Kiswahili Sanifu — hakuna mchanganyiko wa Kiingereza
object SwahiliStrings : AppStrings {
    override val languageCode = "sw"
    override val languageEnglishName = "Kiingereza"
    override val languageSwahiliName = "Kiswahili"

    override val appName = "Kumbusho la Ratiba"
    override val back = "Rudi"
    override val save = "Hifadhi"
    override val cancel = "Ghairi"
    override val delete = "Futa"
    override val edit = "Hariri"
    override val close = "Funga"
    override val ok = "Sawa"
    override val confirm = "Thibitisha"
    override val add = "Ongeza"
    override val done = "Imekamilika"
    override val clearAll = "Futa Zote"
    override val reset = "Weka Upya"
    override val today = "Leo"
    override val tomorrow = "Kesho"
    override val all = "Zote"
    override val none = "Hakuna"
    override val offlineMode = "Hali ya nje ya mtandao inatumika. Ratiba iliyohifadhiwa inatumika."
    override val loading = "Inapakia..."
    override val guestStudent = "Mgeni"
    override val studentDefault = "Mwanafunzi"

    override val monday = "Jumatatu"
    override val tuesday = "Jumanne"
    override val wednesday = "Jumatano"
    override val thursday = "Alhamisi"
    override val friday = "Ijumaa"
    override val saturday = "Jumamosi"
    override val sunday = "Jumapili"
    override val monShort = "Jtt"
    override val tueShort = "Jnn"
    override val wedShort = "Jtn"
    override val thuShort = "Alh"
    override val friShort = "Ijm"
    override val satShort = "Jms"
    override val sunShort = "Jmp"
    override val everyDay = "Kila siku"
    override val weekdaysOnly = "Siku za kazi"

    override val navHome = "Nyumbani"
    override val navTimetable = "Ratiba"
    override val navFocus = "Modi ya Umakini"
    override val navAssignments = "Kazi za Masomo"
    override val navReminders = "Vikumbusho"
    override val navRoutine = "Ratiba Yangu ya Siku"
    override val navCalendar = "Kalenda"
    override val navProgress = "Maendeleo"
    override val navPersonalise = "Muonekano"
    override val navSettings = "Mipangilio"
    override val navAppUpdates = "Matoleo Mapya"
    override val navStatusUpdates = "Taarifa Fupi"
    override val navMore = "Zaidi"
    override val navTasksShort = "Kazi"
    override val moreHubTitle = "Zana na Huduma Zaidi"
    override val moreHubSubtitle = "Fungua mazoea, takwimu, kumbi za chuo na mipangilio"
    override val moreHubToolsSection = "Masomo na Mipango"
    override val moreHubCampusSection = "Chuo na Msaada"
    override val moreHubSystemSection = "Muonekano na Mfumo"
    override val perfModeTitle = "Ufanisi wa Picha"
    override val perfModeAutoLowEnd = "Modi Nyepesi Imewashwa (laini kwa kifaa hiki)"
    override val perfModeFullEffects = "Picha Kamili za GPU Zinatumika"
    override val perfModeReducedMotion = "Mijongeo ya Skrini Imepunguzwa"

    override val timeDawn = "Alfajiri"
    override val timeMorning = "Asubuhi"
    override val timeAfternoon = "Mchana"
    override val timeEvening = "Jioni"
    override val timeNight = "Usiku"

    override val quickActionsTitle = "Hatua za Haraka"
    override val quickActionsMenuDesc = "Orodha ya Hatua za Haraka"
    override val cardNextUp = "KINACHOFUATA"
    override val cardLiveNow = "INAENDELEA SASA"
    override val cardAllDoneToday = "VIPINDI VYOTE VIMEISHA LEO"
    override val cardNoClassesToday = "HAKUNA VIPINDI LEO"
    override val completedTodayLabel: (Int) -> String = { n ->
        if (n == 1) "Umekamilisha kipindi 1 cha leo!"
        else "Umekamilisha vipindi vyote $n vya leo!"
    }
    override val nextClassLabel: (String, String, String, String) -> String = { day, name, time, room ->
        "Kipindi kijacho: $day • $name saa $time, chumba $room"
    }
    override val sessionDoneToggle = "Tayari"
    override val sessionCompletedBadge = "Tayari"
    override val finishedAddAssignmentPrompt = "Kuna kazi ya somo hili?"
    override val finishedPendingAssignmentsPrompt: (Int) -> String = { n -> "$n zinasubiri • + Ongeza" }
    override val noClassScheduledEnjoy = "Hakuna vipindi vilivyopangwa leo. Tumia muda huu kujisomea au kupumzika!"
    override val todayRoutinesProgress: (Int, Int) -> String = { done, total ->
        "Mazoea $done kati ya $total yamekamilika leo"
    }
    override val activeRemindersCount: (Int) -> String = { n -> "Vikumbusho $n vinavyoendelea" }
    override val tapToViewUpdates = "Gusa kutazama arifa na taarifa"
    override val quickActionTimetableSub = "Tazama na panga vipindi"
    override val quickActionAssignmentsSub = "Kazi za masomo na muda wa mwisho"
    override val quickActionRemindersSub = "Kengele na muda wa mwisho"
    override val quickActionRoutineSub = "Mazoea na mfululizo wa siku"
    override val quickActionProgressSub = "Takwimu za masomo na kazi"
    override val quickActionCalendarSub = "Muonekano wa kalenda"
    override val quickActionPersonaliseSub = "Mandhari na picha za nyuma"
    override val quickActionSettingsSub = "Lugha, arifa na usawazishaji"
    override val quickActionFocusSub = "Vipindi vya kujisomea kwa umakini"
    override val quickActionStatusSub = "Taarifa muhimu na za leo"
    override val statusUpdatesUnreadBadge: (Int) -> String = { n -> "$n mpya" }
    override val statusUpdatesAllCaughtUp = "Zote zimesomwa"
    override val studyFocusCardTitle = "Modi ya Umakini wa Kusoma"
    override val studyFocusCardIdleSub = "Chagua dakika 15, dakika 25, dakika 50 za kusoma kwa kina au muda maalum"
    override val studyFocusCardRunningSub: (String) -> String = { rem -> "Umakini unaendelea • zimebaki $rem" }
    override val studyFocusCardPausedSub: (String) -> String = { rem -> "Imesitishwa • zimebaki $rem" }
    override val studyFocusStartNow = "Anza Umakini"
    override val studyFocusResumeNow = "Endelea"
    override val studyFocusOpenMode = "Fungua"
    override val appUpdatesBannerNew: (String) -> String = { v -> "Toleo jipya v$v linapatikana!" }
    override val appUpdatesBannerTap = "Gusa kuona maboresho na kupakua"
    override val appUpdatesTileTitle = "Matoleo Mapya"
    override val appUpdatesTileCurrent: (String) -> String = { v -> "v$v • Ya hivi punde" }
    override val appUpdatesTileAvailable: (String) -> String = { v -> "v$v lipo tayari" }

    override val alertReliabilityTitle = "Weka Arifa Ziwe za Kuaminika"
    override val alertReliabilitySubtitle = "Ruhusu ruhusa hizi ili kengele za masomo zisichelewe."
    override val alertReliabilityAllSet = "Ruhusa zote za arifa zimewashwa"
    override val fixNotifications = "Arifa"
    override val fixExactAlarms = "Kengele Halisi"
    override val fixBattery = "Betri"

    override val statusUpdatesSheetTitle = "Taarifa Fupi"
    override val statusUpdatesSheetSubtitle = "Gusa duara lolote kutazama taarifa kamili"
    override val statusCategoryUrgent = "Muhimu Sana"
    override val statusCategoryAppUpdates = "Matoleo Mapya"
    override val statusCategoryCampusNews: (String) -> String = { uni -> "Habari za $uni" }
    override val statusCategoryToday = "Leo"
    override val statusStoriesCount: (Int) -> String = { n -> if (n == 1) "Taarifa 1" else "Taarifa $n" }
    override val statusNoActiveStories = "Hakuna taarifa kwa sasa"
    override val statusTapBubbleHint = "Gusa kundi lolote hapo juu kufungua taarifa kamili"
    override val statusMarkAllRead = "Weka Zote Zimesomwa"
    override val statusSwipeDownToClose = "Telezesha chini kufunga"
    override val statusNextStoryHint = "Gusa kulia kwenda mbele • Kushoto kurudi nyuma"
    override val statusNoUrgentTitle = "Hakuna Taarifa za Dharura"
    override val statusNoUrgentBody = "Ratiba yako na taarifa za chuo zinaendelea vyema bila changamoto."
    override val statusAppUpToDateTitle: (String) -> String = { v -> "Unatumia toleo v$v" }
    override val statusAppUpToDateBody = "Programu yako ina toleo la hivi punde likiwa na hifadhi ya nje ya mtandao na kengele kamili."
    override val statusNewVersionTitle: (String, String) -> String = { v, title -> "Toleo jipya v$v: $title" }
    override val statusNoCampusNewsTitle = "Hakuna Matangazo ya Chuo"
    override val statusNoCampusNewsBody = "Matangazo yaliyochapishwa kwa mkondo wako yataonekana hapa punde."
    override val statusNoClassesTodayTitle = "Siku Huru Leo"
    override val statusNoClassesTodayBody = "Huna mhadhara wala semina iliyopangwa leo. Jaribu kipindi cha Umakini wa Kusoma!"
    override val statusTodayClassTitle: (String, String) -> String = { code, name ->
        if (code.isNotBlank()) "$code — $name" else name
    }
    override val statusTodayClassBody: (String, String, String, String) -> String = { type, start, end, room ->
        "$type • $start – $end\nUkumbi: $room"
    }

    override val campusNewsTitle = "Habari na Matangazo ya Chuo"
    override val urgentBadge = "DHARURA"
    override val noticeBadge = "TAARIFA"
    override val tickerTapToRead = "Gusa kusoma matangazo yote"
    override val markAsRead = "Imesomwa"
    override val alreadyRead = "Imesomwa"
    override val noAnnouncementsEmpty = "Hakuna matangazo yanayotumika kwa sasa."

    override val focusModeTitle = "Modi ya Umakini wa Kusoma"
    override val focusModeSubtitle = "Jisomee bila usumbufu ukiwa na sauti tulivu, kengele ya kumaliza na takwimu"
    override val focusPresetSprint = "Mbio Fupi (Dakika 15)"
    override val focusPresetPomodoro = "Umadhubuti (Dakika 25)"
    override val focusPresetDeep = "Kusoma kwa Kina (Dakika 50)"
    override val focusPresetCustom = "Muda Maalum"
    override val focusCustomMinutesLabel: (Int) -> String = { m -> "Muda maalum: dakika $m" }
    override val focusLinkCourseLabel = "Unganisha na Somo (Hiari)"
    override val focusGeneralStudy = "Masomo ya Jumla"
    override val focusSoundModeLabel = "Chaguo la Sauti ya Umakini"
    override val focusSoundChimeOnly = "Kengele Wakati wa Kumaliza"
    override val focusSoundAmbientAndChime = "Sauti Tulivu na Kengele"
    override val focusSoundVibrateOnly = "Mtetemo Tu"
    override val focusAmbientTrackLabel = "Chagua Sauti Tulivu"
    override val focusStartButton = "Anza Kipindi cha Umakini"
    override val focusPauseButton = "Sitisha"
    override val focusResumeButton = "Endelea"
    override val focusStopButton = "Simamisha"
    override val focusRunningStatus = "Endelea kuzingatia masomo — unaweza!"
    override val focusPausedStatus = "Kipindi kimesitishwa"
    override val focusReadyStatus = "Tayari kuanza unapotaka"
    override val focusCompletedBanner: (Int) -> String = { m ->
        "Hongera sana! Umekamilisha kipindi cha umakini cha dakika $m."
    }
    override val focusRecentSessionsTitle = "Vipindi vya Hivi Karibuni"
    override val focusNoSessionsYet = "Kamilisha kipindi chako cha kwanza ili kuanza kufuatilia muda wa kusoma kwa kina."
    override val focusStatsSummary: (Int, Int) -> String = { count, mins ->
        "Vipindi $count • jumla ya dakika $mins"
    }
    override val focusMinutesUnit = "dak"

    override val assignmentsScreenTitle = "Kazi za Masomo"
    override val assignmentsScreenSubtitle = "Fuatilia kazi kwa kila somo ukiwa na vikumbusho vya mapema"
    override val assignmentsPendingSection = "Kazi Zinazosubiri"
    override val assignmentsCompletedSection = "Zilizowasilishwa / Tayari"
    override val assignmentsEmptyTitle = "Hakuna kazi za masomo bado"
    override val assignmentsEmptyBody = "Gusa + au ongeza moja kwa moja kwenye kipindi kilichoisha ili ukumbushwe siku 3, siku 1 na saa 1 kabla ya mwisho."
    override val assignmentsAddButton = "Kazi Mpya"
    override val assignmentsDialogAddTitle = "Ongeza Kazi ya Somo"
    override val assignmentsDialogEditTitle = "Hariri Kazi ya Somo"
    override val assignmentsTitleLabel = "Jina la Kazi"
    override val assignmentsModuleLabel = "Somo / Moduli"
    override val assignmentsLecturerLabel = "Mhadhiri"
    override val assignmentsDueDateLabel = "Tarehe na Saa ya Mwisho"
    override val assignmentsReminderStagesLabel = "Hatua za Vikumbusho vya Otomatiki"
    override val assignmentsStage3d = "Siku 3 kabla"
    override val assignmentsStage1d = "Siku 1 kabla"
    override val assignmentsStage6h = "Saa 6 kabla"
    override val assignmentsStage1h = "Saa 1 kabla"
    override val assignmentsStageDue = "Muda ukifika"
    override val assignmentsDueAt: (String) -> String = { formatted -> "Mwisho: $formatted" }
    override val assignmentsOverdueBadge = "Imepita Muda"

    override val remindersTitle = "Vikumbusho Maalum"
    override val remindersSubtitle = "Chagua tarehe na saa kamili yenye kengele ya skrini nzima"
    override val remindersPendingSection = "Vikumbusho Vinavyokuja"
    override val remindersCompletedSection = "Vilivyokamilika"
    override val remindersEmptyTitle = "Hakuna vikumbusho bado"
    override val remindersEmptyBody = "Gusa + kuweka tarehe ya mwisho wa kazi, mtihani au kengele maalum kwa tarehe na saa halisi."
    override val remindersAddButton = "Kikumbusho Kipya"
    override val remindersDialogAddTitle = "Kikumbusho Kipya Maalum"
    override val remindersDialogEditTitle = "Hariri Kikumbusho Maalum"
    override val remindersTitleField = "Kichwa cha Kikumbusho"
    override val remindersNotesField = "Maelezo ya Ziada (Hiari)"
    override val remindersCategoryLabel = "Kundi"
    override val remindersPriorityLabel = "Kipaumbele"
    override val remindersDateTimeLabel = "Tarehe na Saa Kamili"
    override val remindersPickDate = "Chagua Tarehe"
    override val remindersPickTime = "Chagua Saa"
    override val remindersQuick30m = "+Dakika 30"
    override val remindersQuick1h = "+Saa 1"
    override val remindersQuickTomorrow8 = "Kesho 08:00"
    override val remindersQuickNextWeek = "Wiki Ijayo"
    override val remindersRepeatLabel = "Marudio"
    override val repeatNone = "Mara Moja"
    override val repeatDaily = "Kila Siku"
    override val repeatWeekly = "Kila Wiki"
    override val remindersSoundLabel = "Mlilo wa Kengele"
    override val remindersDueAt: (String) -> String = { formatted -> "Muda: $formatted" }
    override val remindersFullAlarmBadge = "Kengele ya Skrini Nzima"
    override val remindersPopUpBadge = "Arifa ya Ibukizi"
    override val remindersAlertModeLabel = "Aina ya arifa"
    override val remindersAlertFullScreen = "Kengele ya skrini nzima"
    override val remindersAlertPopUp = "Arifa ya ibukizi"
    override val remindersFullScreenPermissionNote = "Ruhusu arifa za skrini nzima kwenye mipangilio ya Android ili kengele ifunguke juu ya skrini iliyofungwa. Vinginevyo itatokea kama arifa ya juu."
    override val remindersEnableFullScreen = "Ruhusu skrini nzima"
    override val remindersChooseDeviceAudio = "Chagua sauti kutoka simuni"
    override val remindersAudioImportFailed = "Imeshindikana kutumia faili hii ya sauti. Jaribu MP3, WAV, M4A au OGG chini ya MB 20."
    override val remindersStopPreview = "Simamisha sauti"
    override val remindersAlarmPhotoLabel = "Picha ya mandharinyuma ya kengele (hiari)"
    override val remindersChooseAlarmPhoto = "Chagua picha"
    override val remindersRemovePhoto = "Ondoa picha"
    override val remindersPhotoFailed = "Imeshindikana kupakia picha hii. Tafadhali chagua nyingine."
    override val calendarTapToOpenHint = "Gusa kipengele chochote kufungua"

    // Phase 2: Personal Library & Academic Notes
    override val navLibrary = "Maktaba"
    override val quickActionLibrarySub = "PDF zako na za msimamizi"
    override val navNotes = "Daftari"
    override val quickActionNotesSub = "Maelezo na orodha hakiki"
    override val libraryTitle = "Maktaba Binafsi"
    override val librarySubtitle = "PDF zako na nyenzo za masomo"
    override val libraryTabMyPdfs = "PDF Zangu"
    override val libraryTabAdminUploads = "Za Msimamizi"
    override val libraryTabModules = "Masomo"
    override val libraryTabPersonal = "Binafsi"
    override val libraryAllModules = "Masomo Yote"
    override val libraryEditMoveTitle = "Hariri au Hamisha PDF"
    override val libraryEditMoveAction = "Hariri / Hamisha"
    override val libraryCourseModuleHint = "Acha wazi kuweka kwenye Maktaba Binafsi"
    override val libraryMoveToPersonal = "Hamisha kwenda Binafsi"
    override val librarySharedCatalogLabel = "Katalogi ya Msimamizi"
    override val libraryEmptyModuleTitle = "Hakuna PDF za somo hili bado"
    override val libraryEmptyModuleBody = "Ingiza maelezo au mitihani na uweke msimbo wa somo ili kupanga vizuri."
    override val libraryImportPdf = "Ingiza PDF"
    override val librarySearchHint = "Tafuta kichwa au msimbo wa somo..."
    override val libraryEmptyLocalTitle = "Maktaba yako haina faili"
    override val libraryEmptyLocalBody = "Ingiza slaidi za mihadhara, mitihani ya zamani, au kazi kutoka kwenye simu yako ili kusoma nje ya mtandao."
    override val libraryEmptyAdminTitle = "Hakuna PDF zilizoshirikiwa bado"
    override val libraryEmptyAdminBody = "Mitihani, miongozo, na maelezo yaliyopakiwa na msimamizi wako yataonekana hapa."
    override val libraryCatAll = "Zote"
    override val libraryCatExam = "Mitihani"
    override val libraryCatAssignment = "Kazi"
    override val libraryCatNotes = "Maelezo"
    override val libraryCatGuide = "Miongozo"
    override val libraryCatBook = "Vitabu"
    override val libraryDownload = "Hifadhi nje ya mtandao"
    override val librarySavedOffline = "Imehifadhiwa"
    override val libraryOpenExternal = "Fungua nje"
    override val libraryPageLabel = { current: Int, total: Int -> "Ukurasa $current kati ya $total" }
    override val libraryJumpToPage = "Ruka kwenda ukurasa"
    override val libraryPdfErrorTitle = "Imeshindikana kufungua PDF hii"
    override val libraryPdfErrorBody = "Faili hii inaweza kuwa na nenosiri au imeharibika. Unaweza kujaribu kuifungua kwenye programu nyingine ya PDF."
    override val libraryNoExternalApp = "Hakuna programu ya kusoma PDF iliyopatikana kwenye simu hii."
    override val libraryDeleteTitle = "Ondoa PDF?"
    override val libraryDeleteBody = "Hii itaondoa nakala iliyohifadhiwa kwenye maktaba ya simu yako."
    override val libraryImportDetailsTitle = "Hifadhi PDF Maktabani"
    override val libraryDocTitleLabel = "Kichwa cha faili"
    override val libraryCourseCodeLabel = "Msimbo wa somo (hiari)"
    override val libraryCategoryLabel = "Kundi"
    override val libraryOfflineCatalogNote = "Imeshindikana kusasisha faili za msimamizi sasa. Unaona maktaba yako ya nje ya mtandao."
    override val libraryResumePage = { page: Int -> "Endelea uk.$page" }
    override val notesTitle = "Daftari la Masomo"
    override val notesSubtitle = "Orodha hakiki, masomo na viungo vya PDF"
    override val notesNewNote = "Andika mapya"
    override val notesEditNote = "Hariri maelezo"
    override val notesSearchHint = "Tafuta maelezo au msimbo wa somo..."
    override val notesEmptyTitle = "Hakuna maelezo bado"
    override val notesEmptyBody = "Hifadhi muhtasari wa mihadhara, orodha hakiki, na uziunganishe na masomo au PDF zako."
    override val notesPinnedSection = "Yaliyobandikwa"
    override val notesOthersSection = "Maelezo yote"
    override val notesTitleHint = "Kichwa cha maelezo"
    override val notesBodyHint = "Andika hoja kuu, kanuni, au vikumbusho..."
    override val notesChecklistLabel = "Orodha hakiki"
    override val notesAddChecklistItem = "Ongeza kipengele"
    override val notesCourseCodeLabel = "Msimbo wa somo (hiari)"
    override val notesLinkedDocLabel = "Unganisha PDF ya maktaba (hiari)"
    override val notesNoLinkedDoc = "Hakuna"
    override val notesColorLabel = "Lebo ya rangi"
    override val notesSyncLabel = "Sawazisha maelezo"
    override val notesSyncDone = "Maelezo yamesawazishwa"
    override val notesPendingSyncBadge = "Nje ya mtandao"
    override val notesDeleteTitle = "Futa maelezo?"
    override val notesDeleteBody = "Maelezo haya yataondolewa kwenye akaunti yako."
    override val notesPin = "Bandika maelezo"
    override val notesUnpin = "Ondoa mbandiko"

    // Phase 3: Personal Goals, Private Diary & Habit Tracker
    override val navGoals = "Malengo"
    override val quickActionGoalsSub = "Hatua na maendeleo"
    override val navDiary = "Shajara"
    override val quickActionDiarySub = "Binafsi · Kwenye simu hii tu"
    override val navHabits = "Tabia"
    override val quickActionHabitsSub = "Mfululizo na ujifunzaji"
    override val goalsTitle = "Malengo Binafsi"
    override val goalsSubtitle = "Fuatilia shabaha, hatua na ukuaji"
    override val goalsNew = "Lengo jipya"
    override val goalsEdit = "Hariri lengo"
    override val goalsEmptyTitle = "Hakuna malengo bado"
    override val goalsEmptyBody = "Weka malengo ya masomo, afya, au binafsi pamoja na hatua zake."
    override val goalsTitleHint = "Kichwa cha lengo"
    override val goalsDescHint = "Kwa nini ni muhimu? (hiari)"
    override val goalsCategoryLabel = "Kundi"
    override val goalsTargetLabel = "Shabaha"
    override val goalsCurrentLabel = "Sasa"
    override val goalsUnitLabel = "Kipimo"
    override val goalsMilestonesLabel = "Hatua"
    override val goalsAddMilestone = "Ongeza hatua"
    override val goalsMarkDone = "Weka kuwa imekamilika"
    override val goalsCompletedSection = "Yaliyokamilika"
    override val goalsActiveSection = "Malengo yanayoendelea"
    override val goalsSyncDone = "Malengo yamesawazishwa"
    override val goalsOfflineNote = "Nje ya mtandao"
    override val goalsDeleteTitle = "Futa lengo?"
    override val goalsDeleteBody = "Lengo hili litaondolewa kwenye akaunti yako."
    override val diaryTitle = "Shajara Binafsi"
    override val diarySubtitle = "Maandishi ya siri yaliyohifadhiwa kwenye simu hii tu"
    override val diaryDeviceOnlyBadge = "Kwenye simu hii tu · Haipakiwi"
    override val diaryNewEntry = "Andiko jipya"
    override val diaryEditEntry = "Hariri andiko"
    override val diaryEmptyTitle = "Shajara yako iko tupu"
    override val diaryEmptyBody = "Andika kwa uhuru — maandishi na picha hazitoki kwenye simu yako."
    override val diaryTitleHint = "Kichwa (hiari)"
    override val diaryBodyHint = "Siku yako ilikuwaje? Unafikiria nini?"
    override val diaryMoodLabel = "Hisia"
    override val diaryAddPhoto = "Ongeza picha"
    override val diaryRemovePhoto = "Ondoa picha"
    override val diaryLockSettings = "Kufuli ya shajara"
    override val diaryUnlockTitle = "Shajara imefungwa"
    override val diaryUnlockBody = "Weka PIN yako au tumia kufuli ya simu kufungua maandishi yako ya siri."
    override val diaryEnterPinHint = "PIN ya tarakimu 4–6"
    override val diaryPinInvalid = "PIN lazima iwe tarakimu 4 hadi 6."
    override val diaryPinWrong = "PIN si sahihi. Jaribu tena."
    override val diarySetPin = "Weka PIN"
    override val diaryRemovePin = "Ondoa PIN"
    override val diaryUseDeviceLock = "Tumia kufuli ya simu / alama ya kidole"
    override val diaryUseDeviceLockButton = "Fungua kwa kufuli ya simu"
    override val diaryNoDeviceLockNote = "Simu hii haina kufuli ya skrini. Unaweza bado kulinda shajara kwa PIN hapo juu."
    override val diaryUnlockButton = "Fungua"
    override val diaryDeleteTitle = "Futa andiko?"
    override val diaryDeleteBody = "Andiko hili litafutwa kabisa kwenye simu hii."
    override val habitsTitle = "Kifuatilia Tabia"
    override val habitsSubtitle = "Jenga uthabiti na ujifunze muda wako bora"
    override val habitsNew = "Tabia mpya"
    override val habitsEdit = "Hariri tabia"
    override val habitsEmptyTitle = "Hakuna tabia bado"
    override val habitsEmptyBody = "Tengeneza tabia za kila siku — programu hujifunza muda wako bora kukusaidia."
    override val habitsTitleHint = "Jina la tabia"
    override val habitsCategoryLabel = "Kundi"
    override val habitsPreferredTimeLabel = "Muda unaopendelewa (HH:mm)"
    override val habitsDaysLabel = "Siku za kurudia"
    override val habitsStreakLabel = { days: Int -> "Mfululizo wa siku $days" }
    override val habitsBestLabel = { days: Int -> "Bora siku $days" }
    override val habitsLast7Label = { done: Int -> "$done/7 siku" }
    override val habitsBestHourLearned = { hour: String -> "Bora karibu na $hour" }
    override val habitsSyncDone = "Tabia zimesawazishwa"
    override val habitsDeleteTitle = "Futa tabia?"
    override val habitsDeleteBody = "Tabia hii itaondolewa kwenye akaunti yako."
    // Phase 4: Smart Companion & Achievements
    override val navSmartPlan = "Mpango Mahiri"
    override val quickActionSmartPlanSub = "Ratiba ya leo, muda wazi na vidokezo"
    override val navAchievements = "Mafanikio"
    override val quickActionAchievementsSub = "XP, vyeo, medali na ngao ya mfululizo"
    override val smartPlanTitle = "Mpango Mahiri"
    override val smartPlanSubtitle = "Uchambuzi wa kifaa chako na madirisha ya kujisomea"
    override val smartNextActivityLabel = "Shughuli Inayofuata"
    override val smartPeakHourLabel = "Saa yako yenye ufanisi zaidi"
    override val smartPeakHourLearning = "Bado inajifunza mwenendo wako (kumbukumbu 3+)"
    override val smartStudyWindowsTitle = "Madirisha ya Kujisomea"
    override val smartNoWindows = "Hakuna nafasi wazi ya dakika 45+ iliyobaki leo."
    override val smartSuggestionsTitle = "Mapendekezo Mahiri"
    override val smartNoSuggestions = "Umemaliza mapendekezo yote kwa sasa."
    override val smartMorningSummaryTitle = "Muhtasari wa Asubuhi"
    override val smartEveningSummaryTitle = "Muhtasari wa Jioni"
    override val smartNotificationsToggle = "Arifa mahiri za kila siku"
    override val smartNotificationsSub = "Upeo arifa 1 asubuhi na 1 jioni (kimya 22:00–06:00)"
    override val smartDismiss = "Puuza"
    override val smartOpen = "Fungua"
    override val achievementsTitle = "Mafanikio"
    override val achievementsSubtitle = "XP, vyeo vya wanafunzi na tuzo za mfululizo"
    override val achievementsTotalXp = "Jumla ya XP"
    override val achievementsRankLabel = "Cheo cha sasa"
    override val achievementsBadgesTitle = "Medali za Hatua"
    override val achievementsUnlockedCount = { unlocked: Int, total: Int -> "$unlocked/$total zimefunguliwa" }
    override val achievementsStreakCardTitle = "Mfululizo na Ngao ya Freeze"
    override val achievementsFreezesLabel = { count: Int, max: Int -> "Ngao $count/$max tayari" }
    override val achievementsFreezeRewardNote = "Kufungua medali za siku 7 na 14 hutoa Ngao ya ziada ya Freeze."
    override val achievementsSyncDone = "Maendeleo yamesawazishwa"
    override val catAssignment = "Kazi ya Somo"
    override val catExam = "Mtihani"
    override val catMeeting = "Mkutano"
    override val catPersonal = "Binafsi"
    override val priorityHigh = "Juu"
    override val priorityMedium = "Kati"
    override val priorityLow = "Chini"
    override val alarmScreenBadge = "KENGELE YA KIKUMBUSHO MAALUM"
    override val alarmSnooze5 = "Ahirisha Dakika 5"
    override val alarmSnooze10 = "Ahirisha Dakika 10"
    override val alarmSnooze15 = "Ahirisha Dakika 15"
    override val alarmSnoozeMinutesLabel: (Int) -> String = { m -> "Ahirisha kwa dakika $m" }
    override val alarmStop = "Zima Kengele"
    override val alarmDismissDone = "Funga na Weka Imekamilika"
    override val alarmSnoozedToast: (Int) -> String = { m -> "Imeahirishwa kwa dakika $m" }

    override val routineTitle = "Ratiba Yangu ya Siku"
    override val routineSubtitle = "Jenga mazoea thabiti ya kila siku yenye kumbukumbu za historia"
    override val routineFilterToday = "Leo"
    override val routineFilterAll = "Ratiba Zote"
    override val routineCompletedTodayBanner: (Int, Int) -> String = { done, total ->
        "Mazoea $done kati ya $total yamekamilika leo"
    }
    override val routineEmptyTitle = "Hakuna ratiba ya siku bado"
    override val routineEmptyBody = "Ongeza muda wa kuamka, ibada, kusoma, mazoezi au kupumzika."
    override val routineAddButton = "Ongeza Ratiba"
    override val routineDialogAddTitle = "Ratiba Mpya ya Siku"
    override val routineDialogEditTitle = "Hariri Ratiba ya Siku"
    override val routineNameLabel = "Jina la Ratiba"
    override val routineStartTimeLabel = "Muda wa Kuanza"
    override val routineEndTimeLabel = "Muda wa Kumaliza"
    override val routineActiveDaysLabel = "Siku za Utekelezaji"
    override val routineSoundLabel = "Sauti ya Arifa"
    override val routineResetToday = "Weka Upya Leo"
    override val catDevotion = "Ibada"
    override val catStudy = "Kusoma"
    override val catHealth = "Afya"
    override val catRest = "Mapumziko"

    override val progressTitle = "Maendeleo ya Masomo"
    override val progressSubtitle = "Takwimu halisi za vipindi vya umakini, ratiba, kazi na tathmini"
    override val progressNoItemsYet = "Bado hakuna kitu"
    override val progressAssignmentsCompleted = "Kazi Zilizokamilika"
    override val progressRoutineConsistency = "Uthabiti wa Ratiba ya Siku"
    override val progressFocusStudyTime = "Muda wa Umakini wa Kusoma"
    override val progressRemindersCompleted = "Vikumbusho Vilivyokamilika"
    override val progressRoutineStreakLabel: (Int) -> String = { d ->
        if (d == 1) "Mfululizo wa sasa: siku 1"
        else "Mfululizo wa sasa: siku $d"
    }
    override val progressSevenDayRateLabel: (Int) -> String = { pct -> "Ufanisi wa siku 7: $pct%" }
    override val progressFocusTotalsLabel: (Int, Int) -> String = { count, mins ->
        "Vipindi $count vilivyokamilika • dakika $mins"
    }
    override val progressCheckInsTitle = "Tathmini za Vipindi vya Hivi Karibuni"
    override val progressNoCheckInsYet = "Tathmini zako za baada ya mhadhara zitaonekana hapa vipindi vikimalizika."
    override val progressCoursesSummary: (Int, Int) -> String = { courses, sessions ->
        "Masomo $courses • vipindi $sessions kwa wiki"
    }

    override val timetableTitle = "Ratiba ya Wiki"
    override val timetableSubtitle = "Chagua siku au rejesha ratiba iliyochapishwa ya mkondo wako"
    override val timetableRestoreOfficial = "Rejesha Ratiba"
    override val timetableRestoring = "Inarejesha..."
    override val timetableAddClass = "Ongeza Kipindi"
    override val timetableDeleteConfirmTitle = "Futa Kipindi Kwenye Ratiba?"
    override val timetableDeleteConfirmBody: (String) -> String = { name ->
        "Je, ufute \"$name\" kwenye ratiba yako? Unaweza kurejesha vipindi vilivyochapishwa muda wowote kupitia kitufe cha Rejesha Ratiba."
    }
    override val reminderDeleteTitle = "Futa Kikumbusho?"
    override val reminderDeleteBody: (String) -> String = { name ->
        "Una uhakika unataka kufuta \"$name\"? Kengele yake itasitishwa."
    }
    override val assignmentDeleteTitle = "Futa Kazi / Mtihani?"
    override val assignmentDeleteBody: (String) -> String = { name ->
        "Una uhakika unataka kufuta \"$name\"? Tahadhari zake zitaondolewa."
    }
    override val routineDeleteTitle = "Futa Ratiba ya Kawaida?"
    override val routineDeleteBody: (String) -> String = { name ->
        "Una uhakika unataka kufuta \"$name\"? Kengele zake za kujirudia zitazimwa."
    }
    override val photoRemoveConfirmTitle = "Ondoa Picha?"
    override val photoRemoveConfirmBody = "Una uhakika unataka kuondoa picha hii iliyoambatanishwa?"
    override val pinRemoveConfirmTitle = "Ondoa PIN ya Shajara?"
    override val pinRemoveConfirmBody = "Mtu yeyote mwenye simu hii ataweza kufungua shajara yako ikiwa Kufuli ya Simu haijawashwa."
    override val timetableNoClassesDay = "Hakuna vipindi vilivyopangwa siku hii."
    override val timetableCourseCodeLabel = "Msimbo wa Somo"
    override val timetableCourseNameLabel = "Jina la Somo"
    override val timetableVenueLabel = "Ukumbi / Chumba"
    override val timetableLecturerLabel = "Mhadhiri"
    override val timetableSessionTypeLabel = "Aina ya Kipindi"
    override val typeLecture = "Mhadhara"
    override val typeTutorial = "Semina"
    override val typePractical = "Mazoezi ya Maabara"
    override val typeSelfStudy = "Kujisomea Binafsi"

    override val calendarTitle = "Kalenda ya Masomo"
    override val calendarSubtitle = "Gusa tarehe yoyote kuona vipindi, kazi na vikumbusho vya siku hiyo"
    override val calendarClassesSection = "Vipindi vya Siku Hii"
    override val calendarRemindersSection = "Vikumbusho vya Siku Hii"
    override val calendarAssignmentsSection = "Kazi za Masomo Siku Hii"
    override val calendarNothingScheduled = "Hakuna vipindi, kazi, wala vikumbusho katika tarehe hii."

    override val personaliseTitle = "Muonekano wa Programu"
    override val personaliseSubtitle = "Badilisha rangi, picha ya nyuma na mpangilio wa mwanga"
    override val personaliseThemeModeTitle = "Hali ya Mwanga"
    override val themeStyleTitle = "Mtindo wa Rangi na Picha"
    override val themeStyleSubtitle = "Rangi thabiti zinazodumu siku nzima"
    override val themeStyleGents = "Wavulana"
    override val themeStyleLadies = "Wasichana"
    override val themeStyleClassic = "Kiotomatiki"
    override val themeAutoTime = "Otomatiki (Kulingana na Muda)"
    override val themeLight = "Mwangaza"
    override val themeDark = "Giza"
    override val personaliseWallpaperTitle = "Picha ya Nyuma"
    override val personaliseChooseGallery = "Chagua Kutoka Galari"
    override val personaliseResetWallpaper = "Rejesha ya Awali"
    override val personaliseBlurLabel = "Ukungu wa Picha ya Nyuma"
    override val personaliseBrightnessLabel = "Mwangaza wa Picha ya Nyuma"
    override val personaliseReducedMotion = "Punguza Mijongeo ya Skrini"
    override val personaliseDefaultSound = "Sauti Kuu ya Arifa"

    override val settingsTitle = "Mipangilio na Usawazishaji"
    override val settingsSubtitle = "Lugha, arifa za masomo, kozi na usawazishaji wa wingu"
    override val settingsLanguageTitle = "Lugha ya Programu"
    override val settingsLanguageSubtitle = "Badilisha papo hapo kati ya Kiingereza na Kiswahili"
    override val settingsFullScreenAlarmTitle = "Kengele ya Skrini Nzima"
    override val settingsFullScreenAlarmGranted = "Imeruhusiwa — vikumbusho maalum vitalia hata skrini ikiwa imefungwa."
    override val settingsFullScreenAlarmMissing = "Ruhusa inahitajika ili vikumbusho maalum vionyeshe skrini ya kengele wakati simu imefungwa."
    override val settingsFullScreenAlarmAction = "Ruhusu Kengele za Skrini Nzima"
    override val settingsAcademicNotifTitle = "Arifa za Masomo"
    override val settingsAutoAlertsToggle = "Arifa za Otomatiki za Vipindi"
    override val settingsPrevEvening = "Muhtasari wa Jioni Iliyotangulia"
    override val settingsDayMorning = "Muhtasari wa Asubuhi"
    override val settingsOneHourBefore = "Saa 1 Kabla ya Kipindi"
    override val settingsThirtyMinBefore = "Dakika 30 Kabla ya Kipindi"
    override val settingsAtStartTime = "Muda Kamili wa Kuanza"
    override val settingsAfterLectureEnd = "Tathmini Baada ya Kipindi"
    override val settingsAccountProgrammeTitle = "Akaunti na Programu ya Masomo"
    override val settingsChangeProgramme = "Badilisha Chuo / Mkondo"
    override val settingsSyncNow = "Sawazisha Ratiba Sasa"
    override val settingsTestNotification = "Tuma Arifa ya Majaribio Sasa"
    override val settingsExportBackup = "Hifadhi Nakala ya Ratiba (JSON)"
    override val settingsSignOut = "Ondoka Kwenye Akaunti"
    override val settingsDeleteAccount = "Futa Akaunti na Taarifa"
    override val settingsDeleteAccountConfirmTitle = "Ufute Akaunti Kabisa?"
    override val settingsDeleteAccountConfirmBody = "Hatua hii itafuta kabisa akaunti yako, wasifu, mazoea ya siku, tathmini za vipindi, na vikumbusho vyako kutoka kwenye seva zetu na kifaa hiki. Haiwezi kurudishwa nyuma."
    override val settingsDeleteAccountAction = "Futa Kabisa"
    override val settingsDeletingAccount = "Inafuta Akaunti..."

    override val updatesDialogTitle = "Matoleo Mapya na Historia"
    override val updatesInstalledBadge = "Iliyosakinishwa"
    override val updatesDownloadLatest = "Fungua Google Play"
    override val updatesRequiredTitle: (String) -> String = { v -> "Sasisho Linahitajika (v$v)" }
    override val updatesRecommendedTitle: (String) -> String = { v -> "Toleo Jipya Linapatikana (v$v)" }
    override val updatesUpdateNow = "Sasisha Sasa"
    override val updatesLater = "Baadaye"

    override val authWelcomeTitle = "Kumbusho la Ratiba"
    override val authSignInTab = "Ingia"
    override val authSignUpTab = "Fungua Akaunti"
    override val authFullNameLabel = "Jina Kamili"
    override val authPhoneLabel = "Namba ya Simu"
    override val authPhoneOrEmailLabel = "Namba ya Simu au Barua Pepe"
    override val authPasswordLabel = "Neno la Siri"
    override val authSignInButton = "Ingia"
    override val authCreateAccountButton = "Fungua Akaunti na Pakia Ratiba"
    override val authTermsAgreePrefix = "Nakubali "
    override val authTermsAgreeLink = "Masharti na Sera ya Faragha"
    override val selectorUniversity = "Chuo Kikuu"
    override val selectorCampus = "Kampasi"
    override val selectorCourse = "Programu / Kozi"
    override val selectorYear = "Mwaka wa Masomo"
    override val selectorStream = "Mkondo"
    override val selectorGroup = "Kundi"
    override val reportErrorTitle = "Umeona Kosa Kwenye Ratiba?"
    override val reportErrorAction = "Ripoti Kupitia WhatsApp"
    override val developerContactTitle = "Wasiliana na Mtengenezaji"
    override val timetableRequestTitle = "Programu Yako Haipo?"
    override val checkInHowWasClass: (String) -> String = { name -> "Kipindi cha $name kilikuwaje?" }
    override val checkInRateGreat = "Kizuri Sana"
    override val checkInRateOkay = "Kawaida"
    override val checkInRateTough = "Kigumu"
    override val checkInNotePlaceholder = "Andika dokezo fupi la maandalizi ya wiki ijayo (hiari)..."
    override val checkInSubmit = "Hifadhi Tathmini"

    override val notifScheduleUpdatedTitle = "Ratiba Imesasishwa"
    override val notifScheduleUpdatedBody: (String, String) -> String = { stream, group ->
        "Ratiba yako ya $stream ($group) imesasishwa kikamilifu."
    }
    override val notifTomorrowSingleTitle: (String, String) -> String = { day, course ->
        "Kesho ($day): $course"
    }
    override val notifTomorrowMultiTitle: (String, Int) -> String = { day, count ->
        "Kesho ($day): Vipindi $count"
    }
    override val notifTomorrowSingleBody: (String, String) -> String = { time, room ->
        "Kinaanza kesho saa $time katika ukumbi $room. Kagua kazi zako na kumbukumbu."
    }
    override val notifTomorrowMultiBody: (String, String, String) -> String = { course, time, room ->
        "Cha kwanza: $course saa $time katika ukumbi $room."
    }
    override val notifMorningTitle: (Int) -> String = { count ->
        if (count == 1) "Ratiba ya Leo: Kipindi 1"
        else "Ratiba ya Leo: Vipindi $count"
    }
    override val notifMorningBody: (String, String, String, Int) -> String = { course, time, room, total ->
        val extra = if (total > 1) " (pamoja na vingine ${total - 1} leo)" else ""
        "Cha kwanza: $course saa $time katika ukumbi $room$extra."
    }
    override val notifOneHourTitle: (String) -> String = { course -> "$course baada ya Saa 1" }
    override val notifOneHourBody: (String, String, String) -> String = { type, time, roomClause ->
        "$type kinaanza saa $time$roomClause."
    }
    override val notifThirtyMinTitle: (String) -> String = { course -> "$course baada ya Dakika 30" }
    override val notifThirtyMinBodyWithRoom: (String) -> String = { room ->
        "Kinaanza hivi karibuni katika ukumbi $room. Weka vifaa vyako tayari."
    }
    override val notifThirtyMinBodyNoRoom: (String) -> String = { course ->
        "Jiandae kwa $course. Weka vifaa vyako tayari."
    }
    override val notifStartNowTitle: (String) -> String = { course -> "$course Kinaanza Sasa" }
    override val notifFocusCompleteTitle = "Kipindi cha Umakini Kimekamilika"
    override val notifFocusCompleteBody: (Int, String) -> String = { mins, label ->
        "Umekamilisha dakika $mins za kusoma kwa umakini ($label)."
    }
    override val notifReminderTitle: (String) -> String = { title -> "Kikumbusho: $title" }
    override val notifReminderDueBody: (String) -> String = { cat -> "Muda umefika ($cat)" }
    override val notifPostLectureTitle: (String) -> String = { course -> "Tathmini: $course" }
    override val notifPostLectureBody: (String, String) -> String = { type, endTime ->
        "Kipindi chako ($type) kimeisha saa $endTime. Gusa kufanya tathmini fupi."
    }
    override val notifTestTitle = "Arifa za Kumbusho la Ratiba Zinafanya Kazi"
    override val notifTestBody = "Vikumbusho vya masomo, tathmini za baada ya kipindi na kengele za siku zote zimesawazishwa."
    override val notifActionRateClass = "Tathmini Kipindi"
    override val notifActionDismiss = "Ondoa"
    override val notifActionStopAlarm = "Zima"
    override val notifActionSnooze5m = "Ahirisha Dak 5"
    override val notifMutedSubText = "Imenyamazishwa wakati kipindi kinaendelea"
    override val notifUrgentPrefix = "DHARURA: "
    override val notifCampusNewsSub = "Habari za Chuo"
    override val errorGenericOffline = "Hali ya nje ya mtandao inatumika. Ratiba iliyohifadhiwa inatumika."

    override val helloUser: (String, String) -> String = { name, _ -> "Habari, $name" }
    override val yearLabel: (Int) -> String = { yr -> "Mwaka wa $yr" }
    override val groupLabel: (String) -> String = { grp -> "Kundi $grp" }
    override val changeStreamBtn = "Badili Mkondo"
    override val syncingText = "Inasawazisha..."
    override val viewTimetableBtn = "Tazama Ratiba"
    override val todaysOverviewTitle = "Muhtasari wa Leo"
    override val statLectures = "Mihadhara"
    override val statTutLab = "Semina / Maabara"
    override val statTasks = "Kazi"
    override val statDone = "Tayari"
    override val lecturerPrefix: (String) -> String = { name -> "Mhadhiri: $name" }
    override val wellDoneToday: (String) -> String = { name -> "Vipindi vimekamilika leo, $name" }
    override val allDoneBody: (Int) -> String = { n ->
        if (n == 1) "Umekamilisha kipindi 1 kilichopangwa leo."
        else "Umekamilisha vipindi vyote $n vilivyopangwa leo."
    }
    override val nextScheduledLine: (String, String, String) -> String = { day, time, name ->
        "Kipindi kijacho: $day saa $time • $name"
    }
    override val freeDayBadge = "SIKU HURU"
    override val freeDayHeadline = "Hakuna Vipindi Vilivyopangwa Leo"
    override val freeDaySubBody = "Muda wazi kwa kujisomea binafsi au kukamilisha kazi."
    override val upNextLine: (String, String, String) -> String = { day, time, name ->
        "Kinachofuata: $day saa $time • $name"
    }
    override val todaysTimelineTitle = "Ratiba ya Leo"
    override val viewFullWeek = "Wiki Nzima"
    override val emptyTimelineBody = "Hakuna vipindi vya chuo vilivyopangwa leo."
    override val switchProgrammeTitle = "Badilisha Programu ya Masomo"
    override val switchAndView = "Badili na Tazama"
    override val applyLabel = "Tumia"
    override val signOutTitle = "Ondoka Kwenye Akaunti"
    override val signOutConfirmBody: (String) -> String = { acct ->
        "Je, una uhakika unataka kuondoka kwenye akaunti ya $acct?"
    }
    override val roomPrefix: (String) -> String = { r -> "Ukumbi $r" }
    override val freeVenuesTitle = "Kumbi Wazi za IFM"
    override val comingSoonBadge = "IFM TU"
    override val freeVenuesDialogTitle = "Kumbi Wazi za IFM"
    override val freeVenuesDialogBody = "Vyumba, kumbi za Maktaba na kumbi kuu za IFM Main Campus kutoka ratiba mpya zaidi."
    override val gotItLabel = "Nimeelewa"
    override val reportErrorBadge = "MOJA KWA MOJA"
    override val reportErrorCardLabel = "Ripoti Kosa"
    override val appUpdatesBadgeUpdate = "SASISHO"
    override val openAppUpdatesBtn = "Fungua Matoleo Mapya"
    override val viewFullTimetableBtn = "Tazama Ratiba Kamili"
    override val viewAllNewsBtn = "Tazama Habari Zote na Maelezo"
    override val tapHoldSwipeHint = "Gusa pembeni kusonga • Shikilia kusitisha • Telezesha chini kufunga"
    override val tickerFreeDayLine = "Hakuna mhadhara wala semina leo • Ratiba ya nje ya mtandao iko tayari"
    override val adminAnnouncementsHeader = "Matangazo ya Msimamizi"
    override val todaysLecturesHeader = "Vipindi vya Leo (Viko Tayari Nje ya Mtandao)"
    override val statusInProgress = "Inaendelea"
    override val statusUpcoming = "Inayokuja"
    override val statusCompleted = "Imekamilika"
    override val audienceAllStudents = "Walengwa: Wanafunzi Wote"
    override val audienceStream: (String) -> String = { s -> "Walengwa: $s" }
    override val updatesLatestBadge = "YA KARIBUNI"
    override val updatesCurrentBadge = "YA SASA"
    override val updatesNewBadge = "MPYA"
    override val updatesChecking = "Inakagua..."
    override val updatesCheckNow = "Kagua Matoleo"
    override val updatesUpToDateTitle = "Unatumia Toleo la Hivi Punde"
    override val updatesHistoryCount: (Int) -> String = { n -> "Historia ya Matoleo (matoleo $n)" }
    override val updatesInstalledLine: (String, Int) -> String = { ver, code ->
        "Iliyosakinishwa: v$ver (Toleo $code)"
    }
    override val devCardTitle = "Imetengenezwa na CEO Junior Massawe"
    override val devCardSubtitle: (String) -> String = { p -> "WhatsApp: $p • Gusa kuzungumza" }
    override val reportDialogTitle = "Ripoti Kosa au Marekebisho"
    override val reportDialogSubtitle = "Inatumwa moja kwa moja kwa CEO Junior Massawe kupitia WhatsApp"
    override val reportSelectCategory = "Chagua Aina ya Tatizo"
    override val reportDetailsLabel = "Elezea kosa au marekebisho unayohitaji..."
    override val reportCopyBtn = "Nakili"
    override val reportCopiedToast = "Ujumbe umenakiliwa!"
    override val reportEmptyError = "Tafadhali andika maelezo mafupi ya kosa au marekebisho."
    override val authTagline = "Mpangilio wa Ratiba na Mitihani"
    override val authMotto = "Ratiba • Kazi • Umakini"
    override val authPhoneSupport = "Namba za simu za Tanzania pekee: 06/07XXXXXXXX au +255 6/7XXXXXXXX (hakuna msimbo wa SMS)."
    override val authIdentifierSupport = "Tumia namba yako ya simu, au barua pepe ikiwa ulijisajili awali."
    override val authViewTerms = "Tazama Masharti na Sera ya Faragha"
    override val authAcademicProgTitle = "Programu ya Masomo"
    override val selectorChooseUniversity = "Chagua Chuo Chako"
    override val selectorSelectedUni: (String) -> String = { abbr -> "Chuo Kilichochaguliwa • $abbr" }
    override val selectorTapToBrowse = "Gusa kuona vifupisho na majina kamili"
    override val selectorSearchUniHint = "Tafuta kifupisho au jina la chuo..."
    override val selectorSearchCourseHint = "Tafuta msimbo au jina la kozi..."
    override val selectorAllIncluded: (String) -> String = { s -> "Mihadhara na Vipindi Vyote Vimo ($s)" }
    override val termsTitle = "Masharti na Sera ya Faragha"
    override val termsAcceptClose = "Kubali na Funga"
    override val timetableImportBtn = "Ingiza"
    override val timetableClassCount: (Int) -> String = { n -> if (n == 1) "kipindi 1" else "vipindi $n" }
    override val timetableAddDialogTitle = "Ongeza Kipindi cha Masomo"
    override val timetableEditDialogTitle = "Hariri Kipindi cha Masomo"
    override val timetableEmptyTip = "Tumia kitufe cha '+' chini au gusa Rejesha Ratiba kupakia ratiba ya mkondo wako."
    override val personaliseTabProfile = "Wasifu"
    override val personaliseTabBackground = "Mandhari ya Nyuma"
    override val personaliseChangePhoto = "Badili Picha"
    override val personaliseDisplayName = "Jina Linaloonekana"
    override val personaliseDisplayNameSub = "Linatumika kwenye salamu na ratiba zako za kila siku."
    override val personaliseBuiltinWallpapers = "Au chagua picha zilizopo za mandhari:"
    override val settingsAudioTitle = "Sauti za Arifa na Umakini"
    override val settingsAudioSub = "Gusa sauti yoyote hapo chini kuisikiliza."
    override val settingsUploadMp3 = "Pakia Sauti"
    override val settingsSoundAssignTitle = "Mpangilio wa Sauti"
    override val settingsSoundAssignSub = "Chagua milio maalum kwa kila kundi la arifa."
    override val settingsLecturesSound = "Sauti ya Mihadhara"
    override val settingsTutorialsSound = "Sauti ya Semina"
    override val settingsAssignmentsSound = "Sauti ya Kazi za Somo"
    override val settingsPersonalSound = "Sauti ya Vikumbusho Binafsi"
    override val settingsAppearanceTitle = "Muonekano na Mijongeo"
    override val settingsBackupTitle = "Hifadhi ya Nje ya Mtandao"
    override val settingsBackupSub = "Hifadhi kamili ya simu. Hamisha ratiba, kazi za masomo na mazoea kwenda JSON."
    override val settingsActiveLabel = "Inatumika"
    override val settingsEnableLabel = "Washa"
    override val settingsAllowLabel = "Ruhusu"
    override val settingsUnrestrictLabel = "Ondoa Kizuizi"
    override val settingsEngineTitle = "Mfumo wa Arifa za Papo Hapo"
    override val settingsSysNotifTitle = "Arifa za Mfumo"
    override val settingsSysNotifSub = "Inaruhusu arifa za mihadhara na habari za chuo papo hapo"
    override val settingsExactAlarmTitle = "Usahihi wa Kengele Halisi"
    override val settingsExactAlarmSub = "Huliza kengele kwa dakika halisi bila kuchelewa"
    override val settingsBatteryTitle = "Matumizi Huru ya Betri"
    override val settingsBatterySub = "Huzuia mfumo wa kuokoa betri kusimamisha kengele zako"
    override val progressSemesterReadiness = "Utayari wa Masomo"
    override val progressReadinessDesc = "Alama halisi kutoka kwenye kazi za masomo, mazoea ya siku, vikumbusho na muda wa umakini."
    override val progressBreakdownTitle = "Mchanganuo wa Kina"
    override val progressWisdomTitle = "Busara ya Masomo ya Leo"
    override val progressWisdomQuote = "“Mafanikio ni jumla ya juhudi ndogo zinazorudiwa kila siku. Maandalizi thabiti hubadilisha hofu kuwa kujiamini.”"
    override val routineOverlapWarning = "Muingiliano wa muda umegunduliwa na kipindi cha chuo"
    override val checkInSubtitle = "Tathmini fupi husaidia kutambua masomo yanayohitaji marudio ya ziada kabla ya mitihani."
    override val checkInSkip = "Ruka"
    override val timetableRequestSubtitle = "Tuma ombi kupitia WhatsApp ili ratiba yako iongezwe"
    override val timetableRequestSendBtn = "Tuma Ombi Kupitia WhatsApp"
    override val notifActionMarkDone = "Weka Imekamilika"
    override val notifAssignmentStage3d = "Mwisho ni siku 3 zijazo"
    override val notifAssignmentStage1d = "Mwisho ni kesho"
    override val notifAssignmentStage6h = "Mwisho ni saa 6 zijazo"
    override val notifAssignmentStage1h = "Mwisho ni saa 1 ijayo"
    override val notifAssignmentStageDue = "Mwisho ni sasa"
    override val notifAssignmentTitle: (String, String) -> String = { course, title ->
        "$course: $title"
    }
    override val playMigrationTitle = "Tumehamia Google Play Store"
    override val playMigrationBody = "Toleo hili la majaribio limesitishwa. Tafadhali pakua toleo jipya kupitia Google Play Store ili kuendelea kupata maboresho ya ratiba. Wasifu wako, mfululizo wa siku, na taarifa zako zote zimehifadhiwa salama kwenye akaunti yako. Ukiona tatizo la kusakinisha, futa kwanza toleo hili la majaribio kisha ingia tena."
    override val playMigrationCta = "Pakua Kwenye Google Play"

    // Daily App Visit Streak
    override val appStreakTitle = "Mfululizo wa Kila Siku"
    override val appStreakDayCount: (Int) -> String = { days ->
        if (days == 1) "Siku 1 Mfululizo" else "Siku $days Mfululizo"
    }
    override val appStreakBestLabel: (Int) -> String = { best -> "Rekodi: siku $best" }
    override val appStreakTotalDaysLabel: (Int) -> String = { total -> "Siku $total hai" }
    override val appStreakFreezesPill: (Int, Int) -> String = { count, max -> "Kinga $count/$max" }
    override val appStreakSavedByFreeze: (Int) -> String = { used ->
        if (used == 1) "Kinga ya siku 1 imeokoa mfululizo wako." else "Kinga ya siku $used imeokoa mfululizo wako."
    }
    override val appStreakEarnedFreeze: (Int, Int) -> String = { count, max ->
        "Umepata Kinga +1 ($count/$max)"
    }
    override val appStreakFreshStartTitle = "Mfululizo wa Siku ya 1"
    override val appStreakFreshStartSub: (Int) -> String = { prev ->
        if (prev > 1) "Mfululizo uliopita ulikuwa siku $prev. Anza mpya leo." else "Fungua kila siku kuendeleza mfululizo wako."
    }
    override val appStreakDayOneWelcome = "Siku ya 1 imerekodiwa. Fungua kila siku kujenga mfululizo."
    override val appStreakKeepGoingSub: (Int) -> String = { daysLeft ->
        if (daysLeft == 1) "Imebaki siku 1 kupata Kinga ya Mfululizo" else "Zimebaki siku $daysLeft kupata Kinga ijayo"
    }
    override val appStreakMaxFreezeSub = "Kinga za juu (siku 2) zimewashwa"
    override val appStreakNextFreezeHint: (Int) -> String = { daysLeft ->
        "Siku $daysLeft zaidi mfululizo kupata Kinga +1"
    }
    override val appStreakCelebrationBtn = "Endelea"
    override val appStreakDetailsTitle = "Mfululizo wa Kutembelea App"
    override val appStreakFreezeRuleTitle = "Kinga ya Mfululizo (Upeo Siku 2)"
    override val appStreakFreezeRuleDesc = "Unapata Kinga +1 kila baada ya siku 7 mfululizo (upeo ni 2). Ukikosa siku 1 au 2, Kinga inalinda mfululizo wako moja kwa moja."
    override val appStreakStageSpark = "Mwanzo"
    override val appStreakStageFlame = "Thabiti"
    override val appStreakStageScholar = "Msomi"
    override val appStreakStageChampion = "Bingwa"
    override val appStreakStatCurrent = "Sasa"
    override val appStreakStatBest = "Rekodi"
    override val appStreakStatTotal = "Jumla Siku"
    override val appStreakCardCta = "Gusa kuona hatua na kinga zako"

    override val notifCatTitle: (String, String) -> String = { course, title ->
        "Jaribio/CAT ($course): $title"
    }
    override val notifExamTitle: (String, String) -> String = { course, title ->
        "Mtihani ($course): $title"
    }
    override val notifAssignmentStage7d = "Zimebaki siku 7"
    override val notifAssignmentStage2h = "Unaanza baada ya saa 2"
    override val assignmentsStage7d = "Siku 7 kabla"
    override val assignmentsStage2h = "Saa 2 kabla"
    override val assignmentsFilterAll = "Zote"
    override val assignmentsFilterTasks = "Kazi"
    override val assignmentsFilterExams = "CAT & Mitihani"
    override val assignmentTypeLabel = "Aina"
    override val assignmentTypeTask = "Kazi ya Somo"
    override val assignmentTypeCat = "CAT / Jaribio"
    override val assignmentTypeExam = "Mtihani Mkuu"
    override val assignmentVenueLabel = "Ukumbi / Chumba (Hiari)"
    override val countdownToday = "Leo"
    override val countdownTomorrow = "Kesho"
    override val countdownOverdue = "Imepita muda"
    override val countdownDaysHours: (Int, Int) -> String = { d, h -> "Siku $d Saa $h" }
    override val countdownHoursLeft: (Int) -> String = { h -> "Zimebaki saa $h" }
    override val countdownUnderHour = "< Saa 1"

    override val freeVenuesDayLabel = "Siku"
    override val freeVenuesTimeSlotLabel = "Muda"
    override val freeVenuesSearchHint = "Tafuta ukumbi au jengo..."
    override val freeVenuesNowChip = "Sasa"
    override val freeVenuesFreeCount: (Int) -> String = { n -> "Kumbi Wazi ($n)" }
    override val freeVenuesOccupiedCount: (Int) -> String = { n -> "Zenye Vipindi ($n)" }
    override val freeVenuesShowOccupied: (Int) -> String = { n -> "Onyesha zenye vipindi ($n)" }
    override val freeVenuesHideOccupied = "Ficha zenye vipindi"
    override val freeVenuesFreeAllDay = "Wazi siku nzima"
    override val freeVenuesFreeUntil: (String) -> String = { t -> "Wazi hadi $t" }
    override val freeVenuesBusyUntil: (String) -> String = { t -> "Kuna kipindi hadi $t" }
    override val freeVenuesNoData = "Hakuna taarifa za kumbi kwa IFM bado."
    override val freeVenuesCatAll = "Zote"
    override val freeVenuesCatRooms = "Vyumba"
    override val freeVenuesCatHalls = "Kumbi"
    override val freeVenuesCatTheatres = "Ukumbi Mkuu"
    override val freeVenuesCatLabs = "Maabara"
    override val freeVenuesFreeForDuration: (String, String?) -> String = { dur, until ->
        if (until != null) "Wazi kwa $dur (hadi $until)" else "Wazi kwa $dur"
    }
    override val freeVenuesTightWindow: (String) -> String = { dur -> "Kipindi baada ya $dur" }
    override val freeVenuesLiveSynced = "Toleo jipya la IFM"
    override val freeVenuesOfflineFallback = "Nakala iliyohifadhiwa"
    override val freeVenuesSyncing = "Inasawazisha..."
    override val freeVenuesOfflineNeedSyncTitle = "Mtandao unahitajika mara ya kwanza"
    override val freeVenuesOfflineNeedSync = "Unganisha mtandao mara moja kupakua ratiba mpya ya IFM Main Campus."
    override val freeVenuesSyncFailedUsingCache = "Nje ya mtandao — inaonyesha nakala ya mwisho ya IFM."
    override val freeVenuesRetry = "Jaribu tena"
    override val freeVenuesTodayLabel = "Leo"
    override val freeVenuesSyncedStreams: (String, Int) -> String = { ago, count ->
        "Imesawazishwa $ago • mikondo $count"
    }
    override val freeVenuesJustNow = "sasa hivi"
    override val freeVenuesMinutesAgo: (Long) -> String = { m -> "dk $m zilizopita" }
    override val freeVenuesHoursAgo: (Long) -> String = { h -> "saa $h zilizopita" }
    override val freeVenuesDaysAgo: (Long) -> String = { d -> "siku $d zilizopita" }
    override val freeVenuesSlotFree: (String, String) -> String = { start, end -> "Wazi $start–$end" }
    override val freeVenuesNextAt: (String) -> String = { t -> "Kijacho saa $t" }
    override val freeVenuesExpiredTitle = "Inasubiri ratiba mpya"
    override val freeVenuesExpiredBody = "Ratiba ya mitihani imekamilika na vipindi vya kawaida bado havijarejeshwa. Gusa onyesha upya punde ratiba mpya itakapochapishwa."
    override val freeVenuesExamScheduleActive = "Ratiba ya mitihani kwa tarehe"
    override val freeVenuesFooterNote = "Inategemea vipindi vilivyopangwa kwenye mikondo hai ya IFM Main Campus. Mikutano isiyopangwa au mabadiliko ya ghafla yanaweza yasionekane."

    override val feedbackButtonLabel = "Tuma Maoni Bila Jina"
    override val feedbackButtonSub = "Tuma wazo au maoni kwa faragha — jina wala namba haitumwi"
    override val feedbackDialogTitle = "Kisanduku cha Maoni Siri"
    override val feedbackDialogSubtitle = "Ujumbe wako unatumwa bila jina, namba ya simu, au barua pepe. Msimamizi pekee husoma."
    override val feedbackCategoryLabel = "Mada"
    override val feedbackCatSuggestion = "Pendekezo"
    override val feedbackCatTimetable = "Ratiba"
    override val feedbackCatIdea = "Wazo Jipya"
    override val feedbackCatOther = "Mengineyo"
    override val feedbackInputHint = "Andika maoni yako, pendekezo, au changamoto..."
    override val feedbackSendBtn = "Tuma Bila Jina"
    override val feedbackSendingBtn = "Inatuma..."
    override val feedbackSentSuccess = "Asante! Ujumbe wako wa siri umetumwa."
    override val feedbackEmptyError = "Tafadhali andika maneno machache kabla ya kutuma."
    override val inviteClassmatesTitle = "Alika Wanafunzi Wenzako"
    override val inviteClassmatesSub = "Shiriki kiungo cha Google Play Store"

    override val officialBadge = "ILIYOCHAPISHWA"
    override val nextOfficialTestTitle = "Mtihani Uliopangwa"
    override val tapForTestsAndVenues = "Gusa kuona mitihani yote na kumbi"
    override val officialVenuesMore: (String, Int) -> String = { first, extra -> "$first (+$extra zaidi)" }
    override val freeVenuesTestWeekActive = "Ratiba ya mitihani Des 12–21"

    override val timetableSuspendedTitle = "Ratiba Iliyochapishwa Imesitishwa"
    override val timetableSuspendedDefaultBody = "Ratiba zilizochapishwa zimesitishwa kwa muda kutokana na hitilafu ya kiufundi. Vipindi ulivyoongeza mwenyewe na vikumbusho vyako viko salama."
    override val timetableSuspendedHint = "Ratiba yako itarejea moja kwa moja punde tu marekebisho yatakapokamilika."
    override val timetableSuspendedVenueNotice = "Kumbi wazi za chuo zimesimamishwa kwa muda wakati ratiba zilizochapishwa zikiwa zimesitishwa."
    override val timetableSuspendedTestsNotice = "Ratiba ya majaribio iliyochapishwa imesitishwa kwa muda wakati ratiba zikifanyiwa marekebisho. Kazi zako binafsi ziko salama."
    override val timetableLiveUpdatedToast: (String) -> String = { stream ->
        "Ratiba ya $stream imesasishwa mubashara na kuhifadhiwa!"
    }
    override val timetableRestoreOfficialSuccess = "Ratiba ya mkondo wako imerejeshwa kikamilifu!"
}

fun stringsFor(languageCode: String): AppStrings =
    if (languageCode.equals("sw", ignoreCase = true)) SwahiliStrings else EnglishStrings

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { EnglishStrings }
