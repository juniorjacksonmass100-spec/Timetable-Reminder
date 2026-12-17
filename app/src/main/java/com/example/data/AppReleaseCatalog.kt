package com.example.data

import com.example.BuildConfig

data class AppReleaseNote(
    val versionCode: Int,
    val versionName: String,
    val title: String,
    val changesSummary: String,
    val releasedAt: String,
    val downloadUrl: String = ""
)

/**
 * Built-in baseline changelog covering every Timetable Reminder release so students can inspect
 * version history offline, merged dynamically with any newer entries published in `app_releases`.
 */
object AppReleaseCatalog {

    const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"
    const val PLAY_MARKET_URI = "market://details?id=${BuildConfig.APPLICATION_ID}"
    const val PRIVACY_POLICY_URL = "https://juniorjacksonmass100-spec.github.io/timetable-reminder-privacy/"
    const val ACCOUNT_DELETION_URL = "https://juniorjacksonmass100-spec.github.io/timetable-reminder-privacy/#delete-account"

    fun buildInviteShareText(@Suppress("UNUSED_PARAMETER") stream: String = "", isSw: Boolean): String {
        return if (isSw) {
            "Panga ratiba yako ya chuo kwa urahisi na Kumbusho la Ratiba — ratiba ya vipindi, kengele za mihadhara, na ratiba za mitihani.\n\nPakua kwenye Google Play: $PLAY_STORE_URL"
        } else {
            "Stay on top of your university timetable with Timetable Reminder — class schedules, lecture alerts, and assignment/exam reminders.\n\nDownload on Google Play: $PLAY_STORE_URL"
        }
    }

    /**
     * Google Play policy strictly prohibits downloading/installing APKs outside Google Play.
     * Any non-Play URL or .apk link safely resolves back to the official Google Play listing.
     */
    fun resolvePlayStoreUpdateUrl(rawUrl: String?): String {
        val candidate = rawUrl?.trim().orEmpty()
        if (candidate.isBlank() || candidate.contains(".apk", ignoreCase = true)) {
            return PLAY_STORE_URL
        }
        val lower = candidate.lowercase()
        return if (
            lower.startsWith("https://play.google.com/store/apps/") ||
            lower.startsWith("market://details?id=")
        ) {
            candidate
        } else {
            PLAY_STORE_URL
        }
    }

    fun bundledHistory(): List<AppReleaseNote> = listOf(
        AppReleaseNote(
            versionCode = 24,
            versionName = "1.23",
            title = "KIUT BCS 2.1, Play Store Release & Visual Upgrade",
            changesSummary = "Added KIUT Bachelor of Computer Science Year 2 (BCS 2.1) Semester I timetable, updated invite links for Google Play, fixed the profile name save button overlap, removed the unused timetable import button, labeled IFM Free Venues clearly, added a 60-day early-access grace period tracker, and refined typography and theme-aware visuals.",
            releasedAt = "15 Dec 2026"
        ),
        AppReleaseNote(
            versionCode = 23,
            versionName = "1.22",
            title = "Google Play Compliance, Account Deletion & Android Photo Picker",
            changesSummary = "Added in-app Account & Data Deletion in Settings, switched image selection to the zero-permission Android Photo Picker, routed app updates strictly through Google Play, added independent student companion disclaimers, and removed placeholder tiles.",
            releasedAt = "04 Dec 2026"
        ),
        AppReleaseNote(
            versionCode = 22,
            versionName = "1.21",
            title = "Persistent Focus Sessions & Balanced Quick Actions",
            changesSummary = "Focus Mode sessions now persist across app restarts and exits without countdown flickering, alongside streamlined Quick Actions and automatic DND support.",
            releasedAt = "02 Dec 2026"
        ),
        AppReleaseNote(
            versionCode = 20,
            versionName = "1.19",
            title = "Do Not Disturb System Permission Integration",
            changesSummary = "Registered system notification policy access in app manifest for automatic Do Not Disturb mode during Study Focus Sessions.",
            releasedAt = "02 Dec 2026"
        ),
        AppReleaseNote(
            versionCode = 18,
            versionName = "1.17",
            title = "Study Focus Mode, Pure Swahili & Custom Ringing Alarms",
            changesSummary = "Added dedicated Study Focus Mode (15m/25m/50m/Custom + ambient audio & vibrate), pure Kiswahili language switcher, full-screen ringing screen for custom reminders with exact Date & Time picker, weekly auto-resetting Preparation checklists, weekday & streak-tracked Daily Routines, 3-dot Quick Actions menu, Status Updates hub, live Ardhi LMV 2 timetable update, and fixed stale version detection.",
            releasedAt = "02 Dec 2026"
        ),
        AppReleaseNote(
            versionCode = 17,
            versionName = "1.16",
            title = "WhatsApp-Style Notification Statuses & Smooth Animations",
            changesSummary = "Added interactive WhatsApp-style Notification Status Stories grouped by category above the News Ticker with live online sync, full Room offline caching, segmented progress rings, and spring opening/closing & swipe-to-dismiss animations. Also includes UDSM BCom Accounting 2, IFM BEF 2A, and KIUT BIT 1.1 timetables.",
            releasedAt = "29 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 16,
            versionName = "1.15",
            title = "IFM DraftTHREE Verification & BCS Year 2 Module Names",
            changesSummary = "Verified all 7 IFM DraftTHREE department timetables, added full module titles (including Optional tags) for BCS Year 2, and aligned BSc SP 1B with the published DraftTHREE schedule.",
            releasedAt = "27 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 15,
            versionName = "1.14",
            title = "Multi-University Timetable Batch & Ongoing Lecture Mute",
            changesSummary = "Added new UDSM streams (BCom Accounting 1, 2, 3, BCom Finance 2, BES 2), MoCU BMM II, updated CBE BAT 2A, updated IFM DraftTHREE streams, and added smart ongoing-lecture notification muting.",
            releasedAt = "26 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 14,
            versionName = "1.13",
            title = "UDSM BCom Accounting & MoCU LL.B II Timetables",
            changesSummary = "Added University of Dar es Salaam (UDSM — UDBS / Mlimani Campus Bachelor of Commerce in Accounting Year 2) and added LL.B II (Bachelor of Laws Year 2) under Moshi Co-operative University (MoCU — Main Campus).",
            releasedAt = "26 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 13,
            versionName = "1.12",
            title = "CBE Year 1, MoCU BPSCM I & TIA Timetables",
            changesSummary = "Added CBE Dar Campus BAT Year 1 (BAT 1A (TFC-A) & BAT 1B (TFC-B)), added Moshi Co-operative University (MoCU — Main Campus BPSCM Year 1), and added Tanzania Institute of Accountancy (TIA — Dar es Salaam Main Campus BPSAF2-FTime Year 2).",
            releasedAt = "25 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 12,
            versionName = "1.11",
            title = "CBE Dar Campus & University Finder Cards",
            changesSummary = "Added CBE (College of Business Education — Dar es Salaam Campus) Bachelor in Accounting and Taxation Year 2 (BAT 2A (TFC-A) & BAT 2B (TFC-B)) with clean code-less checklists, and updated all university view finder cards to display both abbreviations and full names.",
            releasedAt = "25 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 11,
            versionName = "1.10",
            title = "Water Institute, MUST Year 2 & NIT HDBA II Update",
            changesSummary = "Added Water Institute (WQLT Year 2 — NTA7_2B WQLT), added MUST (Mbeya University of Science and Technology — Bachelor of Civil Engineering Year 2 with SML practical groups G1–G4), and separated NIT HDBA II STREAM A (227) as a standalone Year 2 course.",
            releasedAt = "25 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 10,
            versionName = "1.9",
            title = "Admin Live Directory, Dec 20 Goal & App Updates Center",
            changesSummary = "Added live Admin Users directory with 200-student December 20 goal tracker, alphabetical university sorting, symmetric Quick Actions layout, and the App Updates history card.",
            releasedAt = "24 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 9,
            versionName = "1.8",
            title = "Ardhi University, BAIT 2 Modules & Notification Fix",
            changesSummary = "Added Ardhi University (LMV Year 2), updated IFM BAIT 2 module names, fixed NIT HDBA Monday time slot, and eliminated duplicate lecture alarms.",
            releasedAt = "22 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 8,
            versionName = "1.7",
            title = "UDOM & Multi-University Expansion",
            changesSummary = "Added The University of Dodoma (ME2, MPE2, PE2), SFUCHAS MD 2, updated IFM DraftTHREE Bachelor streams, and refined DIT Stream A/B civil engineering tracks.",
            releasedAt = "20 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 7,
            versionName = "1.6",
            title = "NIT Catalog & Phone Number Sign-In",
            changesSummary = "Added 189 NIT programmes (2,631 sessions), instant phone-number registration without SMS OTP, WhatsApp timetable request card, and one-tap Report Error tool.",
            releasedAt = "14 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 6,
            versionName = "1.5",
            title = "DIT, DMI & Cascading University Picker",
            changesSummary = "Added DIT Civil Engineering and DMI BMME 2 timetables alongside the searchable University → Campus → Course → Year → Stream selector.",
            releasedAt = "10 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 5,
            versionName = "1.4",
            title = "Live Campus News & Real-Time Cloud Sync",
            changesSummary = "Introduced the live Campus News ticker banner, instant WebSocket timetable updates, and Admin Console live broadcasts.",
            releasedAt = "07 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 4,
            versionName = "1.3",
            title = "Full IFM 84-Stream Offline Catalog",
            changesSummary = "Expanded IFM coverage to 84 degree streams with dynamic cloud programme refreshing and post-lecture check-in reflections.",
            releasedAt = "06 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 3,
            versionName = "1.2",
            title = "Smart Preparation Checklists & Custom Audio",
            changesSummary = "Added automatic per-course preparation checklists, custom alarm ringtone picker, and time-of-day adaptive colour palettes.",
            releasedAt = "03 Nov 2026"
        ),
        AppReleaseNote(
            versionCode = 1,
            versionName = "1.0",
            title = "Initial Timetable Reminder Launch",
            changesSummary = "Launched offline university timetable organizer, personal daily routine planner, assignment reminders, and exact-time lecture alerts.",
            releasedAt = "01 Nov 2026"
        )
    )

    fun mergeReleases(remote: List<AppReleaseNote>?): List<AppReleaseNote> {
        val merged = LinkedHashMap<Int, AppReleaseNote>()
        bundledHistory().forEach { merged[it.versionCode] = it }
        remote.orEmpty().forEach { r ->
            if (r.versionCode > 0 && r.versionName.isNotBlank()) {
                merged[r.versionCode] = r
            }
        }
        return merged.values.sortedByDescending { it.versionCode }
    }

    fun isCurrentVersion(release: AppReleaseNote): Boolean =
        release.versionCode == BuildConfig.VERSION_CODE
}
