package com.example.cloud

import android.net.Uri
import com.example.data.AppReleaseCatalog
import com.example.data.UniversityTimetablesCatalog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.max

enum class OutreachChannel(val key: String, val label: String) {
    WHATSAPP("WhatsApp", "WhatsApp"),
    SMS("SMS", "SMS");

    companion object {
        fun fromKey(raw: String): OutreachChannel =
            entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) } ?: WHATSAPP
    }
}

enum class ReviewSentiment(val key: String, val label: String, val shortBadge: String) {
    PENDING_REPLY("PENDING_REPLY", "Pending Reply", "Pending"),
    POSITIVE("POSITIVE", "Positive / Happy", "Positive"),
    ISSUE_REPORTED("ISSUE_REPORTED", "Issue Reported", "Issue"),
    NO_REPLY("NO_REPLY", "No Reply Yet", "No Reply"),
    OPTED_OUT("OPTED_OUT", "Opted Out (DNC)", "Opted Out");

    companion object {
        fun fromKey(raw: String): ReviewSentiment =
            entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) } ?: PENDING_REPLY
    }
}

enum class ReviewGroupFilter(val label: String) {
    TO_TEXT("To Text"),
    TEXTED("Texted"),
    FOLLOW_UP("Follow-Up"),
    OPTED_OUT("Opted Out")
}

enum class ReviewActivityTier(val label: String) {
    ALL("All Usage"),
    NEW_USER("New (<7d)"),
    ACTIVE("Active"),
    QUIET("Quiet (14d+)")
}

enum class ReviewTemplateKind(val id: String, val label: String, val subtitle: String) {
    MONTHLY_CHECKIN("monthly", "Monthly Check-In", "Ask how the app has helped this month"),
    NEW_USER_WELCOME("new_user", "New User (<7d)", "Check timetable accuracy & onboarding"),
    REENGAGEMENT("reengagement", "Quiet User (14d+)", "Ask if anything stopped working for them"),
    EXAM_SEASON("exam_season", "Exam / Test Check", "Check test venues, alerts & stress"),
    QUICK_FOLLOWUP("followup", "Quick Follow-Up", "Short nudge after an issue or no reply"),
    PLAY_STORE_MIGRATION_EN("play_store_en", "Switch to Play Store", "Uninstall old APK & install Google Play version"),
    PLAY_STORE_MIGRATION_SW("play_store_sw", "Play Store (SW)", "Swahili instructions to switch to Google Play")
}

/**
 * Pure helper functions for monthly review cycle math, activity classification,
 * personalized message templates, and Play-Store-safe WhatsApp / SMS launch URIs.
 */
object ReviewOutreachHelper {

    private val eatTimeZone: TimeZone = TimeZone.getTimeZone("Africa/Dar_es_Salaam")

    fun currentEastAfricaMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(eatTimeZone).apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun formatMonthDisplay(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val monthName = when (parts[1]) {
            "01" -> "January"; "02" -> "February"; "03" -> "March"; "04" -> "April"
            "05" -> "May"; "06" -> "June"; "07" -> "July"; "08" -> "August"
            "09" -> "September"; "10" -> "October"; "11" -> "November"; "12" -> "December"
            else -> parts[1]
        }
        return "$monthName ${parts[0]}"
    }

    fun formatShortMonth(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val monthName = when (parts[1]) {
            "01" -> "Jan"; "02" -> "Feb"; "03" -> "Mar"; "04" -> "Apr"
            "05" -> "May"; "06" -> "Jun"; "07" -> "Jul"; "08" -> "Aug"
            "09" -> "Sep"; "10" -> "Oct"; "11" -> "Nov"; "12" -> "Dec"
            else -> parts[1]
        }
        return "$monthName ${parts[0]}"
    }

    fun daysUntilMonthRefresh(nowMillis: Long = System.currentTimeMillis()): Int {
        val nowCal = Calendar.getInstance(eatTimeZone).apply { timeInMillis = nowMillis }
        val nextMonthStart = Calendar.getInstance(eatTimeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, 1)
        }
        val diffMs = (nextMonthStart.timeInMillis - nowCal.timeInMillis).coerceAtLeast(0L)
        val days = TimeUnit.MILLISECONDS.toDays(diffMs).toInt()
        return max(1, days + if (diffMs % TimeUnit.DAYS.toMillis(1) > 0L) 1 else 0)
    }

    fun nextMonthResetLabel(nowMillis: Long = System.currentTimeMillis()): String {
        val nextMonthStart = Calendar.getInstance(eatTimeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
        }
        val monthShort = when (nextMonthStart.get(Calendar.MONTH)) {
            Calendar.JANUARY -> "Jan"; Calendar.FEBRUARY -> "Feb"; Calendar.MARCH -> "Mar"
            Calendar.APRIL -> "Apr"; Calendar.MAY -> "May"; Calendar.JUNE -> "Jun"
            Calendar.JULY -> "Jul"; Calendar.AUGUST -> "Aug"; Calendar.SEPTEMBER -> "Sep"
            Calendar.OCTOBER -> "Oct"; Calendar.NOVEMBER -> "Nov"; else -> "Dec"
        }
        return "$monthShort 1"
    }

    fun firstNameOf(fullName: String): String {
        val cleaned = fullName.trim()
        if (cleaned.isEmpty() || cleaned.equals("Student", ignoreCase = true)) {
            return "there"
        }
        val firstToken = cleaned.split(Regex("\\s+")).firstOrNull()?.trim().orEmpty()
        if (firstToken.isEmpty() || firstToken.equals("Student", ignoreCase = true)) {
            return "there"
        }
        return firstToken.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }
    }

    fun parseIsoToEpochMillis(isoString: String): Long? {
        val trimmed = isoString.trim()
        if (trimmed.isEmpty()) return null
        val normalized = trimmed
            .replace(" ", "T")
            .replace(Regex("\\.\\d+"), "")
            .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
            .let { if (it.endsWith("Z")) it.dropLast(1) + "+0000" else it }

        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(normalized) ?: continue
                return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    fun daysSinceIso(isoString: String, nowMillis: Long = System.currentTimeMillis()): Int? {
        val parsedMillis = parseIsoToEpochMillis(isoString) ?: return null
        val diff = (nowMillis - parsedMillis).coerceAtLeast(0L)
        return TimeUnit.MILLISECONDS.toDays(diff).toInt()
    }

    fun classifyActivityTier(
        createdAt: String,
        lastSignInAt: String,
        nowMillis: Long = System.currentTimeMillis()
    ): ReviewActivityTier {
        val joinedDays = daysSinceIso(createdAt, nowMillis)
        val lastActiveDays = daysSinceIso(lastSignInAt, nowMillis) ?: joinedDays
        if (lastActiveDays != null && lastActiveDays >= 14) {
            return ReviewActivityTier.QUIET
        }
        if (joinedDays != null && joinedDays <= 7) {
            return ReviewActivityTier.NEW_USER
        }
        return ReviewActivityTier.ACTIVE
    }

    fun recommendedTemplateKind(
        createdAt: String,
        lastSignInAt: String,
        isContactedThisMonth: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): ReviewTemplateKind {
        if (isContactedThisMonth) return ReviewTemplateKind.QUICK_FOLLOWUP
        return when (classifyActivityTier(createdAt, lastSignInAt, nowMillis)) {
            ReviewActivityTier.NEW_USER -> ReviewTemplateKind.NEW_USER_WELCOME
            ReviewActivityTier.QUIET -> ReviewTemplateKind.REENGAGEMENT
            ReviewActivityTier.ACTIVE, ReviewActivityTier.ALL -> ReviewTemplateKind.MONTHLY_CHECKIN
        }
    }

    fun buildTailoredMessage(
        template: ReviewTemplateKind,
        fullName: String,
        university: String,
        stream: String,
        monthDisplay: String
    ): String {
        val name = firstNameOf(fullName)
        val uniLabel = UniversityTimetablesCatalog.getUniversityAbbreviation(university.ifBlank { "campus" })
        val streamLabel = stream.ifBlank { "your programme" }
        val monthWord = monthDisplay.substringBefore(" ").ifBlank { "this month" }

        return when (template) {
            ReviewTemplateKind.MONTHLY_CHECKIN ->
                "Hi $name! Hope Timetable Reminder is keeping your $streamLabel ($uniLabel) schedule smooth this $monthWord. How has the app been treating you—any missing classes, alarm bugs, or features you'd love added?"

            ReviewTemplateKind.NEW_USER_WELCOME ->
                "Hi $name, welcome to Timetable Reminder! Just checking in on your first week with $streamLabel ($uniLabel)—are all your classes, rooms, and lecture alerts showing up accurately?"

            ReviewTemplateKind.REENGAGEMENT ->
                "Hi $name! We noticed you signed up on Timetable Reminder for $streamLabel ($uniLabel) earlier. Did everything work smoothly for you, or was there anything missing that made you stop using it? Your honest feedback really helps!"

            ReviewTemplateKind.EXAM_SEASON ->
                "Hi $name! Quick check-in ahead of tests/exams for $streamLabel ($uniLabel)—are your exam dates, venues, and reminder alarms working reliably on Timetable Reminder? Let me know if anything needs fixing!"

            ReviewTemplateKind.QUICK_FOLLOWUP ->
                "Hi $name, following up on my earlier Timetable Reminder check-in for $streamLabel ($uniLabel)—just wanted to make sure everything is running smoothly for you now. Let me know anytime if you spot an issue!"

            ReviewTemplateKind.PLAY_STORE_MIGRATION_EN ->
                "Hi $name, Timetable Reminder is now officially on Google Play Store! To keep receiving reliable timetable updates for $streamLabel ($uniLabel), please:\n" +
                    "1. Uninstall the older test version currently on your phone.\n" +
                    "2. Install the clean official version from Google Play: ${AppReleaseCatalog.PLAY_STORE_URL}\n" +
                    "3. Sign back in with your same phone number or email to keep your synced timetable and routines."

            ReviewTemplateKind.PLAY_STORE_MIGRATION_SW ->
                "Habari $name, app ya Timetable Reminder sasa inapatikana rasmi Google Play Store! Ili uendelee kupata masasisho ya ratiba ya $streamLabel ($uniLabel), tafadhali:\n" +
                    "1. Futa (uninstall) toleo la zamani la majaribio lililo kwenye simu yako.\n" +
                    "2. Pakua toleo jipya rasmi kutoka Google Play: ${AppReleaseCatalog.PLAY_STORE_URL}\n" +
                    "3. Ingia tena kwa namba yako ya simu au barua pepe ileile ili kubaki na ratiba na mipangilio yako."
        }
    }

    fun buildWhatsAppUri(phoneNumber: String, message: String): Uri? {
        val normalized = PhoneAuthHelper.normalizePhoneNumber(phoneNumber) ?: return null
        val digits = normalized.filter { it.isDigit() }
        if (digits.length < 9) return null
        val encoded = Uri.encode(message.trim())
        return Uri.parse("https://wa.me/$digits?text=$encoded")
    }

    fun buildSmsUri(phoneNumber: String): Uri? {
        val normalized = PhoneAuthHelper.normalizePhoneNumber(phoneNumber) ?: return null
        return Uri.parse("smsto:$normalized")
    }
}
