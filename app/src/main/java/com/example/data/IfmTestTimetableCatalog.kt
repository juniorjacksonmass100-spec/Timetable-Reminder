package com.example.data

import android.content.Context
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class OfficialTestEntry(
    val officialKey: String,
    val programGroup: String,
    val streams: List<String>,
    val date: String,       // yyyy-MM-dd
    val startTime: String,  // HH:mm
    val endTime: String,    // HH:mm
    val courseCode: String,
    val courseName: String,
    val venues: List<String>,
    val externalVenueNotes: String
) {
    val compactVenueLabel: String
        get() = venues.joinToString(", ")
}

/**
 * Bundled IFM 2026/2027 Semester I Final Test Timetable (Dec 12 – Dec 21, 2026)
 * covering all 84 existing IFM Bachelor streams.
 */
object IfmTestTimetableCatalog {

    private val EXTERNAL_VENUE_PREFIXES = setOf(
        "ECLB", "LH3", "LH4", "BSM1", "BSM2", "ENP", "KW",
        "UTL_H", "UTL_LR1", "UTL_LR2", "UTL_LR5"
    )

    @Volatile
    private var cachedTests: List<OfficialTestEntry>? = null

    @Volatile
    private var cachedLegend: Map<String, String> = emptyMap()

    @Volatile
    private var cachedDateStart: String = "2026-12-12"

    @Volatile
    private var cachedDateEnd: String = "2026-12-21"

    fun ensureLoaded(context: Context) {
        if (cachedTests != null) return
        synchronized(this) {
            if (cachedTests != null) return
            runCatching {
                val jsonText = context.assets.open("ifm_test_timetables.json")
                    .bufferedReader()
                    .use { it.readText() }
                parseJson(jsonText)
            }.onFailure {
                cachedTests = emptyList()
            }
        }
    }

    internal fun parseJson(jsonText: String) {
        val root = JSONObject(jsonText)
        cachedDateStart = root.optString("dateRangeStart", "2026-12-12")
        cachedDateEnd = root.optString("dateRangeEnd", "2026-12-21")

        val legendObj = root.optJSONObject("venueLegend")
        val legend = LinkedHashMap<String, String>()
        if (legendObj != null) {
            val keys = legendObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                legend[k] = legendObj.optString(k, "")
            }
        }
        cachedLegend = legend

        val arr = root.optJSONArray("tests") ?: return
        val list = ArrayList<OfficialTestEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val streamsArr = obj.getJSONArray("streams")
            val streams = ArrayList<String>(streamsArr.length())
            for (s in 0 until streamsArr.length()) {
                streams.add(streamsArr.getString(s))
            }
            val venuesArr = obj.getJSONArray("venues")
            val venues = ArrayList<String>(venuesArr.length())
            for (v in 0 until venuesArr.length()) {
                venues.add(venuesArr.getString(v))
            }
            val date = obj.getString("date")
            val start = obj.getString("startTime")
            val end = obj.getString("endTime")
            val code = obj.getString("courseCode")
            val name = obj.getString("courseName")
            val pg = obj.getString("programGroup")
            val extNotes = buildExternalLegendText(venues, legend)
            list.add(
                OfficialTestEntry(
                    officialKey = "IFM_TEST|$date|$start|$code|$pg",
                    programGroup = pg,
                    streams = streams,
                    date = date,
                    startTime = start,
                    endTime = end,
                    courseCode = code,
                    courseName = name,
                    venues = venues,
                    externalVenueNotes = extNotes
                )
            )
        }
        cachedTests = list
    }

    private fun buildExternalLegendText(
        venues: List<String>,
        legend: Map<String, String>
    ): String {
        val matched = LinkedHashSet<String>()
        for (raw in venues) {
            val base = raw.substringBefore("[").trim()
            val decoded = legend.entries.firstOrNull { it.key.equals(base, ignoreCase = true) }
            if (decoded != null && decoded.value.isNotBlank()) {
                matched.add("${decoded.key} = ${decoded.value}")
            }
        }
        return matched.joinToString(" • ")
    }

    fun getTestsForStream(context: Context, stream: String): List<OfficialTestEntry> {
        ensureLoaded(context)
        val normalized = UniversityTimetablesCatalog.normalizeLegacyStream(stream).trim()
        return (cachedTests ?: emptyList())
            .filter { entry -> entry.streams.any { it.equals(normalized, ignoreCase = true) } }
            .sortedWith(compareBy({ it.date }, { it.startTime }, { it.courseCode }))
    }

    fun isDateWithinTestPeriod(context: Context, dateKey: String): Boolean {
        ensureLoaded(context)
        return dateKey >= cachedDateStart && dateKey <= cachedDateEnd
    }

    /**
     * Returns IFM campus test occupancy sessions (on-campus Main/Maktaba rooms only,
     * excluding external IAE/Utalii halls) for a given calendar date (`yyyy-MM-dd`)
     * so FreeVenuesFinder stays accurate throughout test week including weekends.
     */
    fun getCampusTestSessionsForDate(
        context: Context,
        dateKey: String
    ): List<TestRoomOccupancy> {
        ensureLoaded(context)
        if (dateKey < cachedDateStart || dateKey > cachedDateEnd) return emptyList()
        val entries = (cachedTests ?: emptyList()).filter { it.date == dateKey }
        if (entries.isEmpty()) return emptyList()

        val result = ArrayList<TestRoomOccupancy>()
        for (entry in entries) {
            val startMin = FreeVenuesFinder.parseMinutes(entry.startTime) ?: continue
            val endMin = FreeVenuesFinder.parseMinutes(entry.endTime) ?: continue
            for (rawVenue in entry.venues) {
                val base = rawVenue.substringBefore("[").trim()
                if (base.uppercase(Locale.US) in EXTERNAL_VENUE_PREFIXES) continue
                val canonicalRooms = FreeVenuesFinder.normalizeRooms(base)
                for (room in canonicalRooms) {
                    result.add(
                        TestRoomOccupancy(
                            roomName = room,
                            startMinutes = startMin,
                            endMinutes = endMin,
                            startTime = entry.startTime,
                            endTime = entry.endTime,
                            courseLabel = "${entry.courseCode} (Test)",
                            stream = entry.programGroup
                        )
                    )
                }
            }
        }
        return result
    }

    fun parseLocalDueMillis(date: String, startTime: String): Long {
        val parts = date.split("-")
        val timeParts = startTime.split(":")
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, parts.getOrNull(0)?.toIntOrNull() ?: 2026)
            set(Calendar.MONTH, (parts.getOrNull(1)?.toIntOrNull() ?: 12) - 1)
            set(Calendar.DAY_OF_MONTH, parts.getOrNull(2)?.toIntOrNull() ?: 12)
            set(Calendar.HOUR_OF_DAY, timeParts.getOrNull(0)?.toIntOrNull() ?: 9)
            set(Calendar.MINUTE, timeParts.getOrNull(1)?.toIntOrNull() ?: 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun isoDateForUpcomingDayOfWeek(
        targetIsoDay: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayIso = ScheduleStateHelper.calendarDayToIsoDay(cal.get(Calendar.DAY_OF_WEEK))
        val delta = (targetIsoDay - todayIso + 7) % 7
        cal.add(Calendar.DAY_OF_YEAR, delta)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    data class TestRoomOccupancy(
        val roomName: String,
        val startMinutes: Int,
        val endMinutes: Int,
        val startTime: String,
        val endTime: String,
        val courseLabel: String,
        val stream: String
    )
}
