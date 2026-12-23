package com.example.data

import android.content.Context
import com.example.data.model.ProgramEntity
import com.example.data.model.TimetableItem
import org.json.JSONObject

data class CatalogTimetableEntry(
    val stream: String,
    val groupName: String, // "ALL", "G1", "G2", "G3", "G4"
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val type: String,
    val courseCode: String,
    val courseName: String,
    val room: String,
    val lecturer: String,
    val colorHex: String
) {
    fun toTimetableItem(): TimetableItem = TimetableItem(
        stream = stream,
        groupName = groupName,
        dayOfWeek = dayOfWeek,
        startTime = startTime,
        endTime = endTime,
        type = type,
        courseCode = courseCode,
        courseName = courseName,
        room = room,
        lecturer = lecturer,
        colorHex = colorHex,
        isEnabled = true,
        isOfficialSynced = true
    )
}

/**
 * Bundled multi-university catalog covering IFM, DIT, DMI, SFUCHAS, NIT, UDOM, UDSM, Ardhi University, Water Institute, MUST, CBE, MoCU, TIA, and KIUT programmes.
 * Loaded lazily from assets/ifm_timetables_catalog.json and used as an offline fallback whenever cloud
 * data has not yet been fetched.
 */
object UniversityTimetablesCatalog {

    val STREAMS = listOf("BEF 2A", "BEF 2B", "BEF 2C", "BEF 2D")
    val GROUPS = listOf("G1", "G2", "G3", "G4")

    fun getUniversityAbbreviation(code: String): String = when (code.trim().uppercase()) {
        "IFM", "INSTITUTE OF FINANCE MANAGEMENT" -> "IFM"
        "DIT", "DAR ES SALAAM INSTITUTE OF TECHNOLOGY" -> "DIT"
        "DMI", "DAR ES SALAAM MARITIME INSTITUTE" -> "DMI"
        "SFUCHAS", "ST. FRANCIS UNIVERSITY COLLEGE OF HEALTH AND ALLIED SCIENCES" -> "SFUCHAS"
        "NIT", "NATIONAL INSTITUTE OF TRANSPORT" -> "NIT"
        "UDOM", "THE UNIVERSITY OF DODOMA" -> "UDOM"
        "UDSM", "UNIVERSITY OF DAR ES SALAAM" -> "UDSM"
        "ARU", "ARDHI", "ARDHI UNIVERSITY" -> "ARU"
        "MUST", "MBEYA UNIVERSITY OF SCIENCE AND TECHNOLOGY" -> "MUST"
        "WI", "WATER INSTITUTE" -> "WI"
        "CBE", "COLLEGE OF BUSINESS EDUCATION" -> "CBE"
        "MOCU", "MOSHI CO-OPERATIVE UNIVERSITY" -> "MoCU"
        "TIA", "TANZANIA INSTITUTE OF ACCOUNTANCY" -> "TIA"
        "KIUT", "KAMPALA INTERNATIONAL UNIVERSITY IN TANZANIA" -> "KIUT"
        else -> code.trim().uppercase()
    }

    fun getUniversityFullName(code: String): String = when (code.trim().uppercase()) {
        "IFM", "INSTITUTE OF FINANCE MANAGEMENT" -> "Institute of Finance Management"
        "DIT", "DAR ES SALAAM INSTITUTE OF TECHNOLOGY" -> "Dar es Salaam Institute of Technology"
        "DMI", "DAR ES SALAAM MARITIME INSTITUTE" -> "Dar es Salaam Maritime Institute"
        "SFUCHAS", "ST. FRANCIS UNIVERSITY COLLEGE OF HEALTH AND ALLIED SCIENCES" -> "St. Francis University College of Health and Allied Sciences"
        "NIT", "NATIONAL INSTITUTE OF TRANSPORT" -> "National Institute of Transport"
        "UDOM", "THE UNIVERSITY OF DODOMA" -> "The University of Dodoma"
        "UDSM", "UNIVERSITY OF DAR ES SALAAM" -> "University of Dar es Salaam"
        "ARU", "ARDHI", "ARDHI UNIVERSITY" -> "Ardhi University"
        "MUST", "MBEYA UNIVERSITY OF SCIENCE AND TECHNOLOGY" -> "Mbeya University of Science and Technology"
        "WI", "WATER INSTITUTE" -> "Water Institute"
        "CBE", "COLLEGE OF BUSINESS EDUCATION" -> "College of Business Education"
        "MOCU", "MOSHI CO-OPERATIVE UNIVERSITY" -> "Moshi Co-operative University"
        "TIA", "TANZANIA INSTITUTE OF ACCOUNTANCY" -> "Tanzania Institute of Accountancy"
        "KIUT", "KAMPALA INTERNATIONAL UNIVERSITY IN TANZANIA" -> "Kampala International University in Tanzania"
        else -> code.trim()
    }

    @Volatile
    private var cachedPrograms: List<ProgramEntity>? = null

    @Volatile
    private var cachedEntries: List<CatalogTimetableEntry>? = null

    fun ensureLoaded(context: Context) {
        if (cachedPrograms != null && cachedEntries != null) return
        synchronized(this) {
            if (cachedPrograms != null && cachedEntries != null) return
            val jsonText = context.assets.open("ifm_timetables_catalog.json")
                .bufferedReader()
                .use { it.readText() }
            parseJson(jsonText)
        }
    }

    private fun parseJson(jsonText: String) {
        val root = JSONObject(jsonText)

        val progArr = root.getJSONArray("programs")
        val progs = ArrayList<ProgramEntity>(progArr.length())
        for (i in 0 until progArr.length()) {
            val obj = progArr.getJSONObject(i)
            val groupsJson = obj.getJSONArray("groups")
            val groupList = ArrayList<String>(groupsJson.length())
            for (g in 0 until groupsJson.length()) {
                groupList.add(groupsJson.getString(g))
            }
            progs.add(
                ProgramEntity(
                    stream = obj.getString("stream"),
                    university = obj.optString("university", "IFM"),
                    campus = obj.optString("campus", "Main Campus"),
                    course = obj.getString("course"),
                    courseName = obj.getString("courseName"),
                    yearLevel = obj.getInt("yearLevel"),
                    streamLabel = obj.optString("streamLabel", "All Students"),
                    groupsCsv = groupList.joinToString(","),
                    isActive = true
                )
            )
        }

        val entryArr = root.getJSONArray("entries")
        val ents = ArrayList<CatalogTimetableEntry>(entryArr.length())
        for (i in 0 until entryArr.length()) {
            val obj = entryArr.getJSONObject(i)
            ents.add(
                CatalogTimetableEntry(
                    stream = obj.getString("stream"),
                    groupName = obj.getString("groupName"),
                    dayOfWeek = obj.getInt("dayOfWeek"),
                    startTime = obj.getString("startTime"),
                    endTime = obj.getString("endTime"),
                    type = obj.getString("type"),
                    courseCode = obj.getString("courseCode"),
                    courseName = obj.getString("courseName"),
                    room = obj.getString("room"),
                    lecturer = obj.getString("lecturer"),
                    colorHex = obj.optString("colorHex", "#6C5CE7")
                )
            )
        }

        cachedPrograms = progs
        cachedEntries = ents
    }

    fun getPrograms(context: Context): List<ProgramEntity> {
        ensureLoaded(context)
        return cachedPrograms.orEmpty()
    }

    fun getAllEntries(context: Context): List<CatalogTimetableEntry> {
        ensureLoaded(context)
        return cachedEntries.orEmpty()
    }

    fun getTimetableFor(context: Context, stream: String, groupName: String): List<TimetableItem> {
        ensureLoaded(context)
        return getTimetableFor(stream, groupName)
    }

    fun isIfmStream(context: Context, stream: String): Boolean {
        val normalized = normalizeLegacyStream(stream)
        if (normalized.isEmpty()) return false
        ensureLoaded(context)
        return cachedPrograms.orEmpty().any { prog ->
            prog.stream.equals(normalized, ignoreCase = true) &&
                getUniversityAbbreviation(prog.university).equals("IFM", ignoreCase = true)
        }
    }

    fun normalizeLegacyStream(stream: String): String =
        if (stream.trim().equals("CE 2", ignoreCase = true)) "CE 2B" else stream.trim()

    fun normalizeLegacyGroup(stream: String, groupName: String): String {
        val resolvedStream = normalizeLegacyStream(stream)
        val trimmedGroup = groupName.trim()
        return if (resolvedStream.equals("BCom Accounting 2", ignoreCase = true)) {
            "ALL"
        } else {
            trimmedGroup.ifEmpty { "ALL" }
        }
    }

    fun getTimetableFor(stream: String, groupName: String): List<TimetableItem> {
        val resolvedStream = normalizeLegacyStream(stream)
        val resolvedGroup = normalizeLegacyGroup(resolvedStream, groupName)
        val entries = cachedEntries.orEmpty()
        return entries
            .filter {
                it.stream == resolvedStream &&
                    (it.groupName == "ALL" || resolvedGroup == "ALL" || it.groupName == resolvedGroup)
            }
            .sortedWith(compareBy({ it.dayOfWeek }, { it.startTime }))
            .map { it.toTimetableItem() }
    }

    fun getSessionCountFor(context: Context, stream: String, groupName: String): Int {
        return getTimetableFor(context, stream, groupName).size
    }
}
