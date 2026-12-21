package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class VenueCategory {
    ALL,
    ROOM,
    HALL,
    THEATRE,
    LAB;

    companion object {
        fun fromWire(raw: String?): VenueCategory = when (raw?.trim()?.uppercase(Locale.US)) {
            "ROOM" -> ROOM
            "HALL" -> HALL
            "THEATRE" -> THEATRE
            "LAB" -> LAB
            else -> ROOM
        }
    }
}

data class AllowedVenue(
    val code: String,
    val category: VenueCategory
)

data class FreeVenueSession(
    val stream: String,
    val groupName: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val type: String,
    val courseCode: String,
    val courseName: String,
    val room: String,
    val sessionDate: String = ""
)

data class IfmVenuesSnapshot(
    val schemaVersion: Int = FreeVenuesFinder.CACHE_SCHEMA_VERSION,
    val syncedAtMillis: Long,
    val releaseFingerprint: String,
    val activeStreamCount: Int,
    val venues: List<AllowedVenue>,
    val sessions: List<FreeVenueSession>
)

data class IfmVenuesSyncState(
    val snapshot: IfmVenuesSnapshot? = null,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
    val isFromOfflineCache: Boolean = false,
    val allStreamsSuspended: Boolean = false
)

data class VenueDayOption(
    val dateIso: String,
    val isoDayOfWeek: Int,
    val dayOfMonth: Int,
    val isToday: Boolean
)

data class FreeVenueInfo(
    val roomName: String,
    val category: VenueCategory,
    val freeUntil: String?,
    val freeForMinutes: Int?,
    val isTightWindow: Boolean,
    val nextSessionSummary: String?
)

data class OccupiedVenueInfo(
    val roomName: String,
    val category: VenueCategory,
    val busyUntil: String,
    val busyUntilMinutes: Int,
    val summaryLabel: String
)

data class FreeVenuesResult(
    val university: String,
    val targetDateIso: String,
    val dayOfWeek: Int,
    val slotStartHHmm: String,
    val slotEndHHmm: String,
    val isLiveNow: Boolean,
    val nowHHmm: String,
    val hasSnapshot: Boolean,
    val isScheduleExpired: Boolean = false,
    val hasDatedSessionsApplied: Boolean = false,
    val hasActiveLabs: Boolean = false,
    val activeStreamCount: Int = 0,
    val totalKnownRooms: Int = 0,
    val freeVenues: List<FreeVenueInfo> = emptyList(),
    val occupiedVenues: List<OccupiedVenueInfo> = emptyList()
)

private data class MergedBusyBlock(
    val startMin: Int,
    var endMin: Int,
    val courses: LinkedHashSet<String>,
    val streams: LinkedHashSet<String>
) {
    fun formatSummary(): String {
        val courseList = courses.toList()
        val streamList = streams.toList()
        val primaryCourse = courseList.firstOrNull().orEmpty()
        val coursePart = when {
            primaryCourse.isEmpty() -> ""
            courseList.size == 1 -> primaryCourse
            else -> "$primaryCourse +${courseList.size - 1}"
        }
        val primaryStream = streamList.firstOrNull().orEmpty()
        val streamPart = when {
            primaryStream.isEmpty() -> ""
            streamList.size == 1 -> primaryStream
            else -> "$primaryStream +${streamList.size - 1}"
        }
        return when {
            coursePart.isNotEmpty() && streamPart.isNotEmpty() -> "$coursePart ($streamPart)"
            coursePart.isNotEmpty() -> coursePart
            else -> streamPart
        }
    }
}

/**
 * IFM Main Campus empty-venue engine backed solely by a version-stamped Supabase snapshot.
 * Normalizes multi-room strings (stripping both `[capacity]` and `(capacity)` plus `*`),
 * restricts output strictly to the active IFM venue allowlist (48 active by default; labs off),
 * separates one-off dated test/exam sessions from recurring weekly lectures, merges contiguous
 * busy blocks, and detects expired exam-only snapshots.
 */
object FreeVenuesFinder {

    const val CACHE_SCHEMA_VERSION = 2
    private const val CACHE_FILE_NAME = "ifm_campus_venues_cache.json"

    /**
     * Built-in fallback matching the initial 48 active IFM Main Campus study spaces seeded in
     * `public.ifm_venues` (27 classrooms + 9 Maktaba halls + 12 theatres/Function Hall; labs
     * excluded by default). Used only until the Supabase `ifm_venues` table is available.
     */
    val DEFAULT_IFM_VENUES: List<AllowedVenue> = buildList {
        listOf(
            "110", "111", "112", "113", "115", "116", "117", "119", "120",
            "210", "211", "212", "213", "214", "215", "216", "217", "219", "220",
            "336", "337", "338", "341", "342", "343", "345", "346"
        ).forEach { add(AllowedVenue(it, VenueCategory.ROOM)) }

        (1..9).forEach { n -> add(AllowedVenue("IFM_MK$n", VenueCategory.HALL)) }

        listOf(
            "F/H", "TH_A", "TH_B", "TH_C", "TH_D", "TH_E",
            "TH_F", "TH_G", "TH_H", "TH_J", "TH_K", "TH_L"
        ).forEach { add(AllowedVenue(it, VenueCategory.THEATRE)) }

        (1..6).forEach { n -> add(AllowedVenue("LAB_$n", VenueCategory.LAB)) }
    }

    private val IGNORED_ROOM_TOKENS = setOf(
        "", "TBA", "TO BE ANNOUNCED", "ONLINE", "VIRTUAL", "REMOTE",
        "NONE", "N/A", "-", "--", "OFF-CAMPUS", "NOT STATED", "UNASSIGNED"
    )

    private val REGEX_TRAILING_CAPACITY = Regex("(?:\\s*(?:\\([^)]*\\)|\\[[^\\]]*\\]))+\\s*$")
    private val REGEX_MULTI_SPACE = Regex("\\s+")
    private val REGEX_THEATRE = Regex("^TH[\\s_-]+([A-Z])$")
    private val REGEX_MK = Regex("^(?:IFM[\\s_-]+)?MK[\\s_-]*(\\d+)$")
    private val REGEX_LAB = Regex("^LAB[\\s_-]*(\\d+)$")
    private val REGEX_ROOM_NUM = Regex("^ROOM\\s+(\\d{2,4}[A-Z]?)$")
    private val REGEX_ISO_DATE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val REGEX_LEGACY_BRACKET_DATE = Regex(
        "^\\[[A-Za-z]{3}\\s+([0-9]{1,2})(?:st|nd|rd|th)?\\s+(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\\]",
        RegexOption.IGNORE_CASE
    )
    private val MONTH_MAP = mapOf(
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
        "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12
    )

    fun isSupportedForUniversity(university: String?): Boolean {
        val raw = university?.trim().orEmpty()
        if (raw.isEmpty()) return false
        return UniversityTimetablesCatalog.getUniversityAbbreviation(raw)
            .equals("IFM", ignoreCase = true)
    }

    fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatMinutes(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }

    fun formatDuration(minutes: Int, isSw: Boolean): String {
        val m = minutes.coerceAtLeast(0)
        val hrs = m / 60
        val rem = m % 60
        return if (isSw) {
            when {
                hrs > 0 && rem > 0 -> "saa $hrs dk $rem"
                hrs > 0 -> "saa $hrs"
                else -> "dk $rem"
            }
        } else {
            when {
                hrs > 0 && rem > 0 -> "${hrs}h ${rem}m"
                hrs > 0 -> "${hrs}h"
                else -> "${rem}m"
            }
        }
    }

    fun classifyVenue(canonicalName: String): VenueCategory {
        val upper = canonicalName.trim().uppercase(Locale.US)
        return when {
            upper == "F/H" || upper.startsWith("TH_") -> VenueCategory.THEATRE
            upper.startsWith("IFM_MK") -> VenueCategory.HALL
            upper.startsWith("LAB_") -> VenueCategory.LAB
            else -> VenueCategory.ROOM
        }
    }

    private fun canonicalizeSingleRoom(rawToken: String): String {
        val cleaned = rawToken
            .replace("*", "")
            .replace(REGEX_TRAILING_CAPACITY, "")
            .replace(REGEX_MULTI_SPACE, " ")
            .trim()
        if (cleaned.isBlank()) return ""

        val upper = cleaned.uppercase(Locale.US)
        if (upper in IGNORED_ROOM_TOKENS) return ""
        if (upper == "F/H" || upper == "FH" || upper == "F / H" || upper == "FUNCTION HALL") {
            return "F/H"
        }
        REGEX_THEATRE.matchEntire(upper)?.let { m ->
            return "TH_${m.groupValues[1]}"
        }
        REGEX_MK.matchEntire(upper)?.let { m ->
            return "IFM_MK${m.groupValues[1]}"
        }
        REGEX_LAB.matchEntire(upper)?.let { m ->
            return "LAB_${m.groupValues[1]}"
        }
        REGEX_ROOM_NUM.matchEntire(upper)?.let { m ->
            return m.groupValues[1]
        }
        return cleaned
    }

    fun normalizeRooms(rawRoom: String): List<String> {
        val cleaned = rawRoom.trim()
        if (cleaned.isBlank()) return emptyList()

        // Protect IFM Function Hall ("F/H" or "F / H") before splitting multi-room lists on '/'
        val shielded = cleaned.replace(Regex("(?i)\\bF\\s*/\\s*H\\b"), "__IFM_FH__")
        return shielded
            .split("/", ",", ";", "&")
            .map { part ->
                val restored = part.replace("__IFM_FH__", "F/H")
                canonicalizeSingleRoom(restored)
            }
            .filter { it.isNotBlank() && it.uppercase(Locale.US) !in IGNORED_ROOM_TOKENS }
            .distinctBy { it.uppercase(Locale.US) }
    }

    /**
     * Parses a legacy exam date prefix like `[Sat 19th Dec]` into `yyyy-MM-dd`.
     * Used only when `session_date` is blank on a `Test` row (before the SQL backfill runs).
     */
    fun parseLegacyBracketDate(courseName: String, referenceYear: Int): String? {
        val match = REGEX_LEGACY_BRACKET_DATE.find(courseName.trim()) ?: return null
        val day = match.groupValues[1].toIntOrNull() ?: return null
        val month = MONTH_MAP[match.groupValues[2].lowercase(Locale.US)] ?: return null
        if (day !in 1..31) return null
        if (month == 2 && day > 29) return null
        if (month in setOf(4, 6, 9, 11) && day > 30) return null
        return String.format(Locale.US, "%04d-%02d-%02d", referenceYear, month, day)
    }

    fun resolveSessionDate(session: FreeVenueSession, referenceYear: Int): String? {
        val explicit = session.sessionDate.trim().take(10)
        if (REGEX_ISO_DATE.matches(explicit)) return explicit
        if (session.type.equals("Test", ignoreCase = true) ||
            session.type.equals("Exam", ignoreCase = true)
        ) {
            return parseLegacyBracketDate(session.courseName, referenceYear)
        }
        return null
    }

    fun currentMinutesOfDay(calendar: Calendar = Calendar.getInstance()): Int {
        return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    }

    fun currentHHmm(calendar: Calendar = Calendar.getInstance()): String {
        return formatMinutes(currentMinutesOfDay(calendar))
    }

    fun upcomingDays(count: Int = 7, calendar: Calendar = Calendar.getInstance()): List<VenueDayOption> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = (calendar.clone() as Calendar)
        val list = ArrayList<VenueDayOption>(count)
        for (offset in 0 until count) {
            val isoDay = ScheduleStateHelper.calendarDayToIsoDay(cal.get(Calendar.DAY_OF_WEEK))
            list.add(
                VenueDayOption(
                    dateIso = fmt.format(cal.time),
                    isoDayOfWeek = isoDay,
                    dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                    isToday = offset == 0
                )
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return list
    }

    fun defaultPlanningSlot(
        isToday: Boolean,
        nowMinutes: Int = currentMinutesOfDay()
    ): Pair<String, String> {
        if (!isToday) return "08:00" to "10:00"
        val hour = nowMinutes / 60
        return when {
            hour < 10 -> "08:00" to "10:00"
            hour < 12 -> "10:00" to "12:00"
            hour < 14 -> "12:00" to "14:00"
            hour < 16 -> "14:00" to "16:00"
            hour < 18 -> "16:00" to "18:00"
            hour < 20 -> "18:00" to "20:00"
            else -> "08:00" to "10:00"
        }
    }

    fun loadCachedSnapshot(context: Context): IfmVenuesSnapshot? {
        val file = File(context.applicationContext.filesDir, CACHE_FILE_NAME)
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText())
            if (root.optInt("schemaVersion", 0) != CACHE_SCHEMA_VERSION) {
                file.delete()
                return null
            }
            val syncedAt = root.optLong("syncedAtMillis", 0L)
            val fingerprint = root.optString("releaseFingerprint", "")
            val streamCount = root.optInt("activeStreamCount", 0)
            val venuesArr = root.optJSONArray("venues") ?: JSONArray()
            val venues = ArrayList<AllowedVenue>(venuesArr.length())
            for (i in 0 until venuesArr.length()) {
                val vo = venuesArr.getJSONObject(i)
                val code = vo.optString("c", "").trim()
                if (code.isNotEmpty()) {
                    venues.add(AllowedVenue(code, VenueCategory.fromWire(vo.optString("k", "ROOM"))))
                }
            }
            val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
            val sessions = ArrayList<FreeVenueSession>(sessionsArr.length())
            for (i in 0 until sessionsArr.length()) {
                val o = sessionsArr.getJSONObject(i)
                sessions.add(
                    FreeVenueSession(
                        stream = o.optString("s", ""),
                        groupName = o.optString("g", "ALL"),
                        dayOfWeek = o.optInt("d", 1),
                        startTime = o.optString("st", ""),
                        endTime = o.optString("et", ""),
                        type = o.optString("tp", "Lecture"),
                        courseCode = o.optString("cc", ""),
                        courseName = o.optString("cn", ""),
                        room = o.optString("rm", ""),
                        sessionDate = o.optString("sd", "")
                    )
                )
            }
            IfmVenuesSnapshot(
                schemaVersion = CACHE_SCHEMA_VERSION,
                syncedAtMillis = syncedAt,
                releaseFingerprint = fingerprint,
                activeStreamCount = streamCount,
                venues = venues.ifEmpty { DEFAULT_IFM_VENUES },
                sessions = sessions
            )
        }.onFailure {
            runCatching { file.delete() }
        }.getOrNull()
    }

    fun saveCachedSnapshot(context: Context, snapshot: IfmVenuesSnapshot) {
        runCatching {
            val venuesArr = JSONArray()
            snapshot.venues.forEach { v ->
                venuesArr.put(JSONObject().apply {
                    put("c", v.code)
                    put("k", v.category.name)
                })
            }
            val sessionsArr = JSONArray()
            snapshot.sessions.forEach { item ->
                sessionsArr.put(JSONObject().apply {
                    put("s", item.stream)
                    put("g", item.groupName)
                    put("d", item.dayOfWeek)
                    put("st", item.startTime)
                    put("et", item.endTime)
                    put("tp", item.type)
                    put("cc", item.courseCode)
                    put("cn", item.courseName)
                    put("rm", item.room)
                    if (item.sessionDate.isNotBlank()) put("sd", item.sessionDate)
                })
            }
            val root = JSONObject().apply {
                put("schemaVersion", CACHE_SCHEMA_VERSION)
                put("syncedAtMillis", snapshot.syncedAtMillis)
                put("releaseFingerprint", snapshot.releaseFingerprint)
                put("activeStreamCount", snapshot.activeStreamCount)
                put("venues", venuesArr)
                put("sessions", sessionsArr)
            }
            val target = File(context.applicationContext.filesDir, CACHE_FILE_NAME)
            val tmp = File(context.applicationContext.filesDir, "$CACHE_FILE_NAME.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(target)) {
                target.writeText(root.toString())
                tmp.delete()
            }
        }
    }

    fun clearCachedIfmTimetables(context: Context) {
        runCatching {
            File(context.applicationContext.filesDir, CACHE_FILE_NAME).delete()
            File(context.applicationContext.filesDir, "$CACHE_FILE_NAME.tmp").delete()
        }
    }

    fun computeFreeVenues(
        university: String,
        snapshot: IfmVenuesSnapshot?,
        targetDateIso: String,
        dayOfWeek: Int,
        slotStartHHmm: String,
        slotEndHHmm: String,
        isLiveNow: Boolean = false,
        nowMinutesOverride: Int? = null
    ): FreeVenuesResult {
        val uniNormalized = UniversityTimetablesCatalog.getUniversityAbbreviation(university)
        val nowMins = (nowMinutesOverride ?: currentMinutesOfDay()).coerceIn(0, 23 * 60 + 59)
        val slotStart = parseMinutes(slotStartHHmm) ?: (8 * 60)
        val slotEnd = (parseMinutes(slotEndHHmm) ?: (slotStart + 120)).coerceAtLeast(slotStart + 30)

        if (!isSupportedForUniversity(uniNormalized) || snapshot == null) {
            return FreeVenuesResult(
                university = uniNormalized,
                targetDateIso = targetDateIso,
                dayOfWeek = dayOfWeek,
                slotStartHHmm = formatMinutes(slotStart),
                slotEndHHmm = formatMinutes(slotEnd),
                isLiveNow = isLiveNow,
                nowHHmm = formatMinutes(nowMins),
                hasSnapshot = false
            )
        }

        val baseVenues = snapshot.venues
            .distinctBy { it.code.trim().uppercase(Locale.US) }
            .ifEmpty { DEFAULT_IFM_VENUES }
        val allowedByKey = LinkedHashMap<String, AllowedVenue>()
        for (venue in baseVenues) {
            allowedByKey[venue.code.trim().uppercase(Locale.US)] = venue
        }
        // Always restore Lab 1..Lab 6 plus any synced or timetabled LAB_* venues
        for (n in 1..6) {
            val labKey = "LAB_$n"
            allowedByKey.putIfAbsent(labKey, AllowedVenue(labKey, VenueCategory.LAB))
        }
        for (session in snapshot.sessions) {
            for (room in normalizeRooms(session.room)) {
                val upper = room.uppercase(Locale.US)
                if (upper.startsWith("LAB_")) {
                    allowedByKey.putIfAbsent(upper, AllowedVenue(upper, VenueCategory.LAB))
                }
            }
        }
        val activeVenues = allowedByKey.values.toList()
        val hasActiveLabs = activeVenues.any { it.category == VenueCategory.LAB }

        val referenceYear = targetDateIso.take(4).toIntOrNull()
            ?: Calendar.getInstance().get(Calendar.YEAR)

        var hasAnyRecurring = false
        var latestDatedSession: String? = null
        var hasDatedSessionsApplied = false
        val sessionsByRoom = LinkedHashMap<String, MutableList<FreeVenueSession>>()

        for (session in snapshot.sessions) {
            val resolvedDate = resolveSessionDate(session, referenceYear)
            if (resolvedDate != null) {
                if (latestDatedSession == null || resolvedDate > latestDatedSession) {
                    latestDatedSession = resolvedDate
                }
                if (resolvedDate != targetDateIso) continue
                hasDatedSessionsApplied = true
            } else {
                hasAnyRecurring = true
                if (session.dayOfWeek != dayOfWeek) continue
            }

            val rooms = normalizeRooms(session.room)
            for (room in rooms) {
                val key = room.uppercase(Locale.US)
                if (key !in allowedByKey) continue
                sessionsByRoom.getOrPut(key) { mutableListOf() }.add(session)
            }
        }

        val isScheduleExpired = snapshot.sessions.isNotEmpty() &&
            !hasAnyRecurring &&
            latestDatedSession != null &&
            latestDatedSession < targetDateIso

        if (isScheduleExpired) {
            return FreeVenuesResult(
                university = uniNormalized,
                targetDateIso = targetDateIso,
                dayOfWeek = dayOfWeek,
                slotStartHHmm = formatMinutes(slotStart),
                slotEndHHmm = formatMinutes(slotEnd),
                isLiveNow = isLiveNow,
                nowHHmm = formatMinutes(nowMins),
                hasSnapshot = true,
                isScheduleExpired = true,
                hasDatedSessionsApplied = false,
                hasActiveLabs = hasActiveLabs,
                activeStreamCount = snapshot.activeStreamCount,
                totalKnownRooms = allowedByKey.size
            )
        }

        val freeList = mutableListOf<FreeVenueInfo>()
        val occupiedList = mutableListOf<OccupiedVenueInfo>()

        for ((key, venue) in allowedByKey) {
            val mergedBlocks = mergeBusyBlocks(sessionsByRoom[key].orEmpty())
            val overlapping = mergedBlocks.firstOrNull { block ->
                if (isLiveNow) {
                    block.startMin <= nowMins && block.endMin > nowMins
                } else {
                    block.startMin < slotEnd && block.endMin > slotStart
                }
            }

            if (overlapping != null) {
                occupiedList.add(
                    OccupiedVenueInfo(
                        roomName = venue.code,
                        category = venue.category,
                        busyUntil = formatMinutes(overlapping.endMin),
                        busyUntilMinutes = overlapping.endMin,
                        summaryLabel = overlapping.formatSummary()
                    )
                )
            } else {
                val nextBlock = mergedBlocks.firstOrNull { block ->
                    if (isLiveNow) block.startMin > nowMins else block.startMin >= slotEnd
                }
                val freeUntil = nextBlock?.let { formatMinutes(it.startMin) }
                val freeMinutes = if (isLiveNow) {
                    nextBlock?.let { (it.startMin - nowMins).coerceAtLeast(1) }
                } else {
                    nextBlock?.let { (it.startMin - slotStart).coerceAtLeast(slotEnd - slotStart) }
                }
                val tight = isLiveNow && freeMinutes != null && freeMinutes < 30
                freeList.add(
                    FreeVenueInfo(
                        roomName = venue.code,
                        category = venue.category,
                        freeUntil = freeUntil,
                        freeForMinutes = freeMinutes,
                        isTightWindow = tight,
                        nextSessionSummary = nextBlock?.formatSummary()
                    )
                )
            }
        }

        return FreeVenuesResult(
            university = uniNormalized,
            targetDateIso = targetDateIso,
            dayOfWeek = dayOfWeek,
            slotStartHHmm = formatMinutes(slotStart),
            slotEndHHmm = formatMinutes(slotEnd),
            isLiveNow = isLiveNow,
            nowHHmm = formatMinutes(nowMins),
            hasSnapshot = true,
            isScheduleExpired = false,
            hasDatedSessionsApplied = hasDatedSessionsApplied,
            hasActiveLabs = hasActiveLabs,
            activeStreamCount = snapshot.activeStreamCount,
            totalKnownRooms = allowedByKey.size,
            freeVenues = freeList.sortedWith(
                compareBy<FreeVenueInfo> { it.isTightWindow }
                    .thenByDescending { it.freeUntil == null }
                    .thenByDescending { it.freeForMinutes ?: Int.MAX_VALUE }
                    .thenBy { it.roomName }
            ),
            occupiedVenues = occupiedList.sortedWith(
                compareBy<OccupiedVenueInfo> { it.busyUntilMinutes }
                    .thenBy { it.roomName }
            )
        )
    }

    private fun mergeBusyBlocks(sessions: List<FreeVenueSession>): List<MergedBusyBlock> {
        if (sessions.isEmpty()) return emptyList()
        data class Timed(val start: Int, val end: Int, val session: FreeVenueSession)
        val timed = sessions.mapNotNull { s ->
            val st = parseMinutes(s.startTime) ?: return@mapNotNull null
            val en = parseMinutes(s.endTime) ?: return@mapNotNull null
            if (en <= st) return@mapNotNull null
            Timed(st, en, s)
        }.sortedWith(compareBy<Timed> { it.start }.thenBy { it.end })
        if (timed.isEmpty()) return emptyList()

        val merged = mutableListOf<MergedBusyBlock>()
        for (item in timed) {
            val course = item.session.courseCode.ifBlank { item.session.courseName }.trim()
            val stream = item.session.stream.trim()
            val last = merged.lastOrNull()
            if (last != null && item.start <= last.endMin) {
                if (item.end > last.endMin) last.endMin = item.end
                if (course.isNotEmpty()) last.courses.add(course)
                if (stream.isNotEmpty()) last.streams.add(stream)
            } else {
                merged.add(
                    MergedBusyBlock(
                        startMin = item.start,
                        endMin = item.end,
                        courses = LinkedHashSet<String>().apply { if (course.isNotEmpty()) add(course) },
                        streams = LinkedHashSet<String>().apply { if (stream.isNotEmpty()) add(stream) }
                    )
                )
            }
        }
        return merged
    }
}
