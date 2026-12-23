package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.PhoneAuthHelper
import com.example.data.AppDatabase
import com.example.data.HeroScheduleState
import com.example.data.Repository
import com.example.data.ScheduleStateHelper
import com.example.data.UniversityTimetablesCatalog
import com.example.data.model.AnnouncementEntity
import com.example.data.model.LectureCheckInEntity
import com.example.data.model.RoutineItem
import com.example.data.model.TimetableItem
import com.example.notification.AlarmScheduler
import com.example.parser.OfflineTimetableParser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Timetable Reminder", appName)
    }

    @Test
    fun `offline timetable parser extracts university classes correctly`() {
        val rawText = OfflineTimetableParser.getUniversityDraftText()
        val parsed = OfflineTimetableParser.parseText(rawText)
        assertTrue("Parsed timetable must contain classes", parsed.isNotEmpty())
        assertEquals(12, parsed.size)
    }

    @Test
    fun `all 310 bundled multi-university programmes resolve valid timetables across all groups`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val programs = UniversityTimetablesCatalog.getPrograms(context)
        assertEquals("Expected all 310 programmes in bundled catalog", 310, programs.size)

        val universities = programs.map { it.university }.distinct().sorted()
        assertEquals(
            listOf("Ardhi University", "CBE", "DIT", "DMI", "IFM", "KIUT", "MUST", "MoCU", "NIT", "SFUCHAS", "TIA", "UDOM", "UDSM", "Water Institute"),
            universities
        )
        assertEquals("National Institute of Transport", UniversityTimetablesCatalog.getUniversityFullName("NIT"))
        assertEquals("The University of Dodoma", UniversityTimetablesCatalog.getUniversityFullName("UDOM"))
        assertEquals("University of Dar es Salaam", UniversityTimetablesCatalog.getUniversityFullName("UDSM"))
        assertEquals("Ardhi University", UniversityTimetablesCatalog.getUniversityFullName("ARU"))
        assertEquals("Ardhi University", UniversityTimetablesCatalog.getUniversityFullName("Ardhi University"))
        assertEquals("Mbeya University of Science and Technology", UniversityTimetablesCatalog.getUniversityFullName("MUST"))
        assertEquals("Water Institute", UniversityTimetablesCatalog.getUniversityFullName("Water Institute"))
        assertEquals("College of Business Education", UniversityTimetablesCatalog.getUniversityFullName("CBE"))
        assertEquals("Moshi Co-operative University", UniversityTimetablesCatalog.getUniversityFullName("MoCU"))
        assertEquals("Tanzania Institute of Accountancy", UniversityTimetablesCatalog.getUniversityFullName("TIA"))
        assertEquals("ARU", UniversityTimetablesCatalog.getUniversityAbbreviation("Ardhi University"))
        assertEquals("WI", UniversityTimetablesCatalog.getUniversityAbbreviation("Water Institute"))
        assertEquals("CBE", UniversityTimetablesCatalog.getUniversityAbbreviation("CBE"))
        assertEquals("MoCU", UniversityTimetablesCatalog.getUniversityAbbreviation("MoCU"))
        assertEquals("MoCU", UniversityTimetablesCatalog.getUniversityAbbreviation("Moshi Co-operative University"))
        assertEquals("TIA", UniversityTimetablesCatalog.getUniversityAbbreviation("TIA"))
        assertEquals("TIA", UniversityTimetablesCatalog.getUniversityAbbreviation("Tanzania Institute of Accountancy"))
        assertEquals("UDSM", UniversityTimetablesCatalog.getUniversityAbbreviation("UDSM"))
        assertEquals("UDSM", UniversityTimetablesCatalog.getUniversityAbbreviation("University of Dar es Salaam"))

        val courses = programs.map { it.university to it.course }.distinct()
        assertEquals("Expected 156 university-course offerings across all 14 institutions", 156, courses.size)

        val ditCe2a = programs.find { it.stream == "CE 2A" }
        assertTrue("DIT CE 2A (Stream A) should exist under Year 2", ditCe2a != null && ditCe2a.university == "DIT" && ditCe2a.yearLevel == 2 && ditCe2a.streamLabel == "Stream A (BENG25CE-1)")
        val ditScheduleA = UniversityTimetablesCatalog.getTimetableFor(context, "CE 2A", "ALL")
        assertEquals(12, ditScheduleA.size)
        assertTrue("CE 2A Tuesday COU 07313 should have corrected Smart classroom spelling", ditScheduleA.any { it.dayOfWeek == 2 && it.courseCode == "COU 07313" && it.room == "Rafic- F3-19 (Smart classroom)" })

        val ditCe2b = programs.find { it.stream == "CE 2B" }
        assertTrue("DIT CE 2B (Stream B) should exist under Year 2", ditCe2b != null && ditCe2b.university == "DIT" && ditCe2b.yearLevel == 2 && ditCe2b.streamLabel == "Stream B")
        val ditScheduleB = UniversityTimetablesCatalog.getTimetableFor(context, "CE 2B", "ALL")
        assertEquals(11, ditScheduleB.size)
        assertEquals("Legacy CE 2 stream must resolve seamlessly to Stream B (11 sessions)", 11, UniversityTimetablesCatalog.getTimetableFor(context, "CE 2", "ALL").size)

        val dmiBmme2 = programs.find { it.stream == "BMME 2" }
        assertTrue("DMI BMME 2 should exist under Year 2", dmiBmme2 != null && dmiBmme2.university == "DMI" && dmiBmme2.yearLevel == 2)
        val dmiSchedule = UniversityTimetablesCatalog.getTimetableFor(context, "BMME 2", "ALL")
        assertEquals(15, dmiSchedule.size)
        assertTrue("DMI BMME 2 should include Saturday session", dmiSchedule.any { it.dayOfWeek == 6 && it.courseCode == "MMU 07318" })
        assertTrue("DMI BMME 2 should include updated Development Studies lecture", dmiSchedule.any { it.dayOfWeek == 2 && it.courseCode == "MMU 07321" && it.courseName == "Development Studies" })

        val sfuchasMd2 = programs.find { it.stream == "MD 2" }
        assertTrue("SFUCHAS MD 2 should exist under Year 2", sfuchasMd2 != null && sfuchasMd2.university == "SFUCHAS" && sfuchasMd2.yearLevel == 2)
        val md2Schedule = UniversityTimetablesCatalog.getTimetableFor(context, "MD 2", "ALL")
        assertEquals(21, md2Schedule.size)
        assertTrue("MD 2 should include Faculty Symposium", md2Schedule.any { it.courseName == "Faculty Symposium" && it.startTime == "08:00" && it.endTime == "09:00" })
        assertTrue("MD 2 Friday MI200 Practical should run 16:00-18:00", md2Schedule.any { it.dayOfWeek == 5 && it.courseCode == "MI200" && it.startTime == "16:00" && it.endTime == "18:00" })

        val nitBae = programs.find { it.stream == "BAE (60)" }
        assertTrue("NIT BAE (60) should exist", nitBae != null && nitBae.university == "NIT")
        assertEquals(12, UniversityTimetablesCatalog.getTimetableFor(context, "BAE (60)", "ALL").size)

        val nitBcaeG1 = UniversityTimetablesCatalog.getTimetableFor(context, "BCAE (72)", "G1")
        assertEquals(15, nitBcaeG1.size)

        val nitHdme2G1 = UniversityTimetablesCatalog.getTimetableFor(context, "HDME II (145)", "G1")
        assertEquals(19, nitHdme2G1.size)

        val nitMmetm = UniversityTimetablesCatalog.getTimetableFor(context, "MMETM", "ALL")
        assertEquals(8, nitMmetm.size)

        // UDOM (College of Earth Sciences and Engineering, Year 2 — Draft Three / Four)
        val udomMe2 = programs.find { it.stream == "ME2" }
        assertTrue("UDOM ME2 should exist under Year 2", udomMe2 != null && udomMe2.university == "UDOM" && udomMe2.yearLevel == 2 && udomMe2.courseName == "Mining Engineering")
        val me2Schedule = UniversityTimetablesCatalog.getTimetableFor(context, "ME2", "ALL")
        assertEquals(14, me2Schedule.size)
        assertTrue("ME2 Monday AG 3104 Tutorial should be in LRA 104", me2Schedule.any { it.dayOfWeek == 1 && it.startTime == "07:30" && it.courseCode == "AG 3104" && it.room == "LRA 104" && it.type == "Tutorial" })
        assertTrue("ME2 Monday Math III (Group A) Lecture should be with Dr. Alberto Mathias in COESE_LR6", me2Schedule.any { it.dayOfWeek == 1 && it.courseCode == "MT 2112/ MN 213" && it.room == "COESE_LR6" && it.lecturer == "Dr. Alberto Mathias" && it.type == "Lecture" })

        val udomMpe2 = programs.find { it.stream == "MPE2" }
        assertTrue("UDOM MPE2 should exist under Year 2", udomMpe2 != null && udomMpe2.university == "UDOM" && udomMpe2.yearLevel == 2 && udomMpe2.courseName == "Mineral Processing Engineering")
        val mpe2Schedule = UniversityTimetablesCatalog.getTimetableFor(context, "MPE2", "ALL")
        assertEquals(15, mpe2Schedule.size)
        assertTrue("MPE2 Tuesday MP 226 Tutorial should list Dr. Sospeter Maganga", mpe2Schedule.any { it.dayOfWeek == 2 && it.courseCode == "MP 226" && it.lecturer == "Dr. Sospeter Maganga" && it.type == "Tutorial" })
        assertTrue("MPE2 Thursday AG 3101 Lecture should be in COESE_LR4", mpe2Schedule.any { it.dayOfWeek == 4 && it.courseCode == "AG 3101" && it.room == "COESE_LR4" && it.type == "Lecture" })

        val udomPe2 = programs.find { it.stream == "PE2" }
        assertTrue("UDOM PE2 should exist under Year 2", udomPe2 != null && udomPe2.university == "UDOM" && udomPe2.yearLevel == 2 && udomPe2.courseName == "Petroleum Engineering")
        val pe2Schedule = UniversityTimetablesCatalog.getTimetableFor(context, "PE2", "ALL")
        assertEquals(14, pe2Schedule.size)
        assertTrue("PE2 Monday Fluid Mechanics (Group B) should be in FL2 (CIVE)", pe2Schedule.any { it.dayOfWeek == 1 && it.courseCode == "MP 215/ MP 211" && it.room == "FL2 (CIVE)" })
        assertTrue("PE2 Wednesday Math III (Group B) should be in LRA 008", pe2Schedule.any { it.dayOfWeek == 3 && it.courseCode == "MT 2112/ MN 213" && it.room == "LRA 008" })

        // IFM DraftTHREE updates + data quirk verifications (Certs/Diplomas/PGD/Exchange excluded)
        assertTrue("Excluded IFM Cert/Diploma/PGD/Exchange must not be added", programs.none {
            it.university == "IFM" && (it.course.startsWith("BC") && it.course !in listOf("BCNS", "BCS", "BCsec") || it.course.startsWith("OD") || it.course.startsWith("PGD") || it.stream.contains("SOFIE", ignoreCase = true))
        })
        val sp1bG2 = UniversityTimetablesCatalog.getTimetableFor(context, "BSc SP 1B", "G2")
        assertTrue("BSc SP 1B Friday 08:00-09:00 EFU_07102 typo must be corrected to SPU 07102", sp1bG2.any { it.dayOfWeek == 5 && it.startTime == "08:00" && it.courseCode == "SPU 07102" && it.room == "210" })
        assertTrue("BSc SP 1B must not contain EFU 07102", sp1bG2.none { it.courseCode.contains("EFU 07102") })

        val bit1cG3 = UniversityTimetablesCatalog.getTimetableFor(context, "BIT 1C", "G3")
        assertTrue("BIT 1C Friday G3 ITU 07104 in TH_G must leave lecturer blank", bit1cG3.any { it.dayOfWeek == 5 && it.courseCode == "ITU 07104" && it.room == "TH_G" && it.lecturer.isEmpty() })

        val as2G1 = UniversityTimetablesCatalog.getTimetableFor(context, "BSc AS 2", "G1")
        val as2G2 = UniversityTimetablesCatalog.getTimetableFor(context, "BSc AS 2", "G2")
        assertTrue("BSc AS 2 Mon 10:00 multi-group cell splits cleanly for G1", as2G1.any { it.dayOfWeek == 1 && it.startTime == "10:00" && it.courseCode == "ASU 07313" && it.room == "110" && it.lecturer == "Thomas, Y" })
        assertTrue("BSc AS 2 Mon 10:00 multi-group cell splits cleanly for G2", as2G2.any { it.dayOfWeek == 1 && it.startTime == "10:00" && it.courseCode == "ASU 07315" && it.room == "TH_J" && it.lecturer == "Namwenje, A" })

        // Ardhi University (LMV Year 2)
        val ardhiLmv2 = programs.find { it.stream == "LMV 2" }
        assertTrue("Ardhi LMV 2 should exist under Year 2", ardhiLmv2 != null && ardhiLmv2.university == "Ardhi University" && ardhiLmv2.course == "LMV" && ardhiLmv2.yearLevel == 2)
        val lmv2Schedule = UniversityTimetablesCatalog.getTimetableFor(context, "LMV 2", "ALL")
        assertEquals(15, lmv2Schedule.size)
        assertTrue("LMV 2 Mon 07:00 LM 262 should be in 8B (#187)", lmv2Schedule.any { it.dayOfWeek == 1 && it.startTime == "07:00" && it.endTime == "09:00" && it.courseCode == "LM 262" && it.room == "8B (#187)" })
        assertTrue("LMV 2 Mon 15:40 RE 233 Business Accounts must be preserved", lmv2Schedule.any { it.dayOfWeek == 1 && it.startTime == "15:40" && it.courseCode == "RE 233" && it.courseName == "Business Accounts" })

        // IFM BAIT 2 module names (scoped strictly to IFM so NIT HDIT II keeps its own names)
        val bait2aG1 = UniversityTimetablesCatalog.getTimetableFor(context, "BAIT 2A", "G1")
        assertTrue(bait2aG1.any { it.courseCode == "AFU 07304" && it.courseName == "Intermediate Financial Accounting" })
        assertTrue(bait2aG1.any { it.courseCode == "AFU 07305" && it.courseName == "Principles Of Auditing" })
        assertTrue(bait2aG1.any { it.courseCode == "AFU 07316" && it.courseName == "Accounting Information Systems" })
        assertTrue(bait2aG1.any { it.courseCode == "ITU 07305" && it.courseName == "Database Principles" })
        assertTrue(bait2aG1.any { it.courseCode == "GSU 07305" && it.courseName == "Global Business Environment" })
        assertTrue(bait2aG1.any { it.courseCode == "ITU 07308" && it.courseName == "Communication And Networking" })
        val nitHdit2 = UniversityTimetablesCatalog.getTimetableFor(context, "HDIT II STREAM A (235)", "ALL")
        assertTrue("NIT HDIT II ITU 07305 must remain Data Structure and Alogarithms", nitHdit2.any { it.courseCode == "ITU 07305" && it.courseName == "Data Structure and Alogarithms" })

        // NIT HDBA II STREAM A (227) standalone Year 2 course & exact Londaga Tuesday lecturer
        val nitHdba2aProg = programs.find { it.stream == "HDBA II STREAM A (227)" }
        assertTrue("HDBA II STREAM A (227) should be a standalone HDBA II Year 2 course", nitHdba2aProg != null && nitHdba2aProg.course == "HDBA II" && nitHdba2aProg.yearLevel == 2)
        val nitHdba2a = UniversityTimetablesCatalog.getTimetableFor(context, "HDBA II STREAM A (227)", "ALL")
        assertEquals(10, nitHdba2a.size)
        assertTrue("HDBA II STREAM A Monday BAU 07318 should end at 15:00", nitHdba2a.any { it.dayOfWeek == 1 && it.courseCode == "BAU 07318" && it.startTime == "14:00" && it.endTime == "15:00" })
        assertTrue("HDBA II STREAM A Tuesday BAU 07316 should list Londaga", nitHdba2a.any { it.dayOfWeek == 2 && it.courseCode == "BAU 07316" && it.lecturer == "Londaga" })

        // Water Institute (NTA7_2B WQLT — Year 2)
        val wiProg = programs.find { it.stream == "NTA7_2B WQLT" }
        assertTrue("Water Institute NTA7_2B WQLT should exist under Year 2", wiProg != null && wiProg.university == "Water Institute" && wiProg.courseName == "Water Quality and Laboratory Technology" && wiProg.yearLevel == 2)
        val wiSchedule = UniversityTimetablesCatalog.getTimetableFor(context, "NTA7_2B WQLT", "ALL")
        assertEquals(8, wiSchedule.size)
        assertTrue("Water Institute GSU07307 should have fixed spelling Probability and Statistics", wiSchedule.any { it.dayOfWeek == 3 && it.startTime == "11:00" && it.endTime == "13:00" && it.courseCode == "GSU07307" && it.courseName == "Probability and Statistics" && it.type == "Lecture" })

        // MUST (Bachelor of Civil Engineering — UQF8 Second Year)
        val mustProg = programs.find { it.stream == "BCE 2" }
        assertTrue("MUST BCE 2 should exist under Year 2 with groups G1..G4", mustProg != null && mustProg.university == "MUST" && mustProg.courseName == "Bachelor of Civil Engineering" && mustProg.yearLevel == 2 && mustProg.availableGroups() == listOf("G1", "G2", "G3", "G4"))
        val mustG1 = UniversityTimetablesCatalog.getTimetableFor(context, "BCE 2", "G1")
        val mustG2 = UniversityTimetablesCatalog.getTimetableFor(context, "BCE 2", "G2")
        assertEquals(29, mustG1.size)
        assertEquals(30, mustG2.size)
        assertTrue("MUST G1 Thursday 07:30-08:15 should be CE 8102 Practical in SML", mustG1.any { it.dayOfWeek == 4 && it.startTime == "07:30" && it.endTime == "08:15" && it.courseCode == "CE 8102" && it.type == "Practical" && it.room == "SML" })
        assertTrue("MUST Monday 09:55-10:40 CE 8102 Lecture should be in C.BSMT", mustG1.any { it.dayOfWeek == 1 && it.startTime == "09:55" && it.endTime == "10:40" && it.courseCode == "CE 8102" && it.type == "Lecture" && it.room == "C.BSMT" })

        // CBE (College of Business Education — Dar es Salaam Campus, BAT Year 2)
        val cbe2aProg = programs.find { it.stream == "BAT 2A (TFC-A)" }
        val cbe2bProg = programs.find { it.stream == "BAT 2B (TFC-B)" }
        assertTrue(
            "CBE BAT 2A (TFC-A) should exist under Dar es Salaam Campus Year 2",
            cbe2aProg != null && cbe2aProg.university == "CBE" && cbe2aProg.campus == "Dar es Salaam Campus" &&
                cbe2aProg.course == "BAT" && cbe2aProg.courseName == "Bachelor in Accounting and Taxation" && cbe2aProg.yearLevel == 2
        )
        assertTrue(
            "CBE BAT 2B (TFC-B) should exist under Dar es Salaam Campus Year 2",
            cbe2bProg != null && cbe2bProg.university == "CBE" && cbe2bProg.campus == "Dar es Salaam Campus" &&
                cbe2bProg.course == "BAT" && cbe2bProg.courseName == "Bachelor in Accounting and Taxation" && cbe2bProg.yearLevel == 2
        )
        val cbe2aSchedule = UniversityTimetablesCatalog.getTimetableFor(context, "BAT 2A (TFC-A)", "ALL")
        val cbe2bSchedule = UniversityTimetablesCatalog.getTimetableFor(context, "BAT 2B (TFC-B)", "ALL")
        assertEquals(12, cbe2aSchedule.size)
        assertEquals(12, cbe2bSchedule.size)
        assertTrue("All CBE BAT 2A slots must omit module codes and use Lecture type", cbe2aSchedule.all { it.courseCode.isEmpty() && it.type == "Lecture" })
        assertTrue("All CBE BAT 2B slots must omit module codes and use Lecture type", cbe2bSchedule.all { it.courseCode.isEmpty() && it.type == "Lecture" })
        assertTrue("BAT 2A Mon 07:00-09:00 Business Law and Ethics in NB3/2", cbe2aSchedule.any { it.dayOfWeek == 1 && it.startTime == "07:00" && it.endTime == "09:00" && it.courseName == "Business Law and Ethics" && it.room == "NB3/2" && it.lecturer == "MBATA USANTE" })
        assertTrue("BAT 2A Mon 09:00-11:00 Indirect Tax Management in NB3/1 by DEOGRATIAS DAFI", cbe2aSchedule.any { it.dayOfWeek == 1 && it.startTime == "09:00" && it.endTime == "11:00" && it.courseName == "Indirect Tax Management" && it.room == "NB3/1" && it.lecturer == "DEOGRATIAS DAFI" })
        assertTrue("BAT 2A Mon 11:00-13:00 keeps full Advanced Information and Communication Technology title", cbe2aSchedule.any { it.dayOfWeek == 1 && it.startTime == "11:00" && it.courseName == "Advanced Information and Communication Technology" && it.room == "NB2/3" })
        assertTrue("BAT 2A Tue 11:00-13:00 keeps full Business Financial Reporting title", cbe2aSchedule.any { it.dayOfWeek == 2 && it.startTime == "11:00" && it.courseName == "Business Financial Reporting" && it.room == "TENT 2" && it.lecturer == "AMOSI FRANCIS" })
        assertTrue("BAT 2A Wed 17:00-19:00 Business And Corporate Accounting in NB2/1 by MARY MAKENE", cbe2aSchedule.any { it.dayOfWeek == 3 && it.startTime == "17:00" && it.endTime == "19:00" && it.courseName == "Business And Corporate Accounting" && it.room == "NB2/1" && it.lecturer == "MARY MAKENE" })
        assertTrue("BAT 2A Sat 07:00-09:00 Business Financial Reporting in NB2/2", cbe2aSchedule.any { it.dayOfWeek == 6 && it.startTime == "07:00" && it.endTime == "09:00" && it.courseName == "Business Financial Reporting" && it.room == "NB2/2" && it.lecturer == "AMOSI FRANCIS" })
        assertTrue("BAT 2A Sat 15:00-17:00 Indirect Tax Management in TENT 3", cbe2aSchedule.any { it.dayOfWeek == 6 && it.startTime == "15:00" && it.endTime == "17:00" && it.courseName == "Indirect Tax Management" && it.room == "TENT 3" && it.lecturer == "DEOGRATIAS DAFI" })
        assertTrue("BAT 2A must no longer list ELIAKIM MWANGOBOLA", cbe2aSchedule.none { it.lecturer.contains("ELIAKIM", ignoreCase = true) })
        assertTrue("BAT 2B Mon 15:00-17:00 Business Finance in LMA", cbe2bSchedule.any { it.dayOfWeek == 1 && it.startTime == "15:00" && it.endTime == "17:00" && it.courseName == "Business Finance" && it.room == "LMA" && it.lecturer == "HAFIDHI SAID" })
        assertTrue("BAT 2B Tue 07:00-09:00 Indirect Tax Management in B3-5 by DEOGRATIAS DAFI", cbe2bSchedule.any { it.dayOfWeek == 2 && it.startTime == "07:00" && it.endTime == "09:00" && it.courseName == "Indirect Tax Management" && it.room == "B3-5" && it.lecturer == "DEOGRATIAS DAFI" })
        assertTrue("BAT 2B Thu 09:00-11:00 Indirect Tax Management in TENT 1 by DEOGRATIAS DAFI", cbe2bSchedule.any { it.dayOfWeek == 4 && it.startTime == "09:00" && it.endTime == "11:00" && it.courseName == "Indirect Tax Management" && it.room == "TENT 1" && it.lecturer == "DEOGRATIAS DAFI" })
        assertTrue("BAT 2B Sat 13:00-15:00 Business Law and Ethics in NB2/3", cbe2bSchedule.any { it.dayOfWeek == 6 && it.startTime == "13:00" && it.endTime == "15:00" && it.courseName == "Business Law and Ethics" && it.room == "NB2/3" && it.lecturer == "MBATA USANTE" })
        assertTrue("BAT 2B must no longer list AMIR SHIMBO", cbe2bSchedule.none { it.lecturer.contains("AMIR", ignoreCase = true) })

        // CBE (College of Business Education — Dar es Salaam Campus, BAT Year 1)
        val cbe1aProg = programs.find { it.stream == "BAT 1A (TFC-A)" }
        val cbe1bProg = programs.find { it.stream == "BAT 1B (TFC-B)" }
        assertTrue(
            "CBE BAT 1A (TFC-A) should exist under Dar es Salaam Campus Year 1",
            cbe1aProg != null && cbe1aProg.university == "CBE" && cbe1aProg.campus == "Dar es Salaam Campus" &&
                cbe1aProg.course == "BAT" && cbe1aProg.courseName == "Bachelor in Accounting and Taxation" && cbe1aProg.yearLevel == 1
        )
        assertTrue(
            "CBE BAT 1B (TFC-B) should exist under Dar es Salaam Campus Year 1",
            cbe1bProg != null && cbe1bProg.university == "CBE" && cbe1bProg.campus == "Dar es Salaam Campus" &&
                cbe1bProg.course == "BAT" && cbe1bProg.courseName == "Bachelor in Accounting and Taxation" && cbe1bProg.yearLevel == 1
        )
        val cbe1aSchedule = UniversityTimetablesCatalog.getTimetableFor(context, "BAT 1A (TFC-A)", "ALL")
        val cbe1bSchedule = UniversityTimetablesCatalog.getTimetableFor(context, "BAT 1B (TFC-B)", "ALL")
        assertEquals(12, cbe1aSchedule.size)
        assertEquals(10, cbe1bSchedule.size)
        assertTrue("All CBE BAT 1A slots must omit module codes and use Lecture type", cbe1aSchedule.all { it.courseCode.isEmpty() && it.type == "Lecture" })
        assertTrue("All CBE BAT 1B slots must omit module codes and use Lecture type", cbe1bSchedule.all { it.courseCode.isEmpty() && it.type == "Lecture" })
        assertTrue("BAT 1A Tue 11:00-13:00 Cost Accounting in B3-6 by UPENDO ACKIM", cbe1aSchedule.any { it.dayOfWeek == 2 && it.startTime == "11:00" && it.endTime == "13:00" && it.courseName == "Cost Accounting" && it.room == "B3-6" && it.lecturer == "UPENDO ACKIM" })
        assertTrue("BAT 1A Thu 13:00-15:00 Cost Accounting in BLOCK A by UPENDO ACKIM", cbe1aSchedule.any { it.dayOfWeek == 4 && it.startTime == "13:00" && it.endTime == "15:00" && it.courseName == "Cost Accounting" && it.room == "BLOCK A" && it.lecturer == "UPENDO ACKIM" })
        assertTrue("BAT 1A Sat 17:00-19:00 Corporate Business Communication in TENT 2", cbe1aSchedule.any { it.dayOfWeek == 6 && it.startTime == "17:00" && it.endTime == "19:00" && it.courseName == "Corporate Business Communication" && it.room == "TENT 2" && it.lecturer == "PRISCA MAKULILO" })
        assertTrue("BAT 1A must no longer list Direct Tax Management", cbe1aSchedule.none { it.courseName == "Direct Tax Management" || it.lecturer.contains("DEOGRATIAS", ignoreCase = true) })
        assertTrue("BAT 1B Sat 13:00-15:00 Corporate Business Communication in TENT 1", cbe1bSchedule.any { it.dayOfWeek == 6 && it.startTime == "13:00" && it.endTime == "15:00" && it.courseName == "Corporate Business Communication" && it.room == "TENT 1" && it.lecturer == "ENOCK OJWANG" })
        assertTrue("BAT 1B must no longer list Direct Tax Management", cbe1bSchedule.none { it.courseName == "Direct Tax Management" || it.lecturer.contains("DEOGRATIAS", ignoreCase = true) })

        // MoCU (Moshi Co-operative University — Main Campus, BPSCM Year 1)
        val mocuProg = programs.find { it.stream == "BPSCM I" }
        assertTrue(
            "MoCU BPSCM I should exist under Main Campus Year 1",
            mocuProg != null && mocuProg.university == "MoCU" && mocuProg.campus == "Main Campus" &&
                mocuProg.course == "BPSCM" && mocuProg.courseName == "Bachelor of Procurement and Supply Chain Management" && mocuProg.yearLevel == 1
        )
        val mocuSchedule = UniversityTimetablesCatalog.getTimetableFor(context, "BPSCM I", "ALL")
        assertEquals(20, mocuSchedule.size)
        assertTrue("MoCU PSM 102 should have fixed spelling Warehouse Management", mocuSchedule.any { it.courseCode == "PSM 102" && it.courseName == "Warehouse Management" && it.type == "Lecture" })
        assertEquals("MoCU must have 4 Practical slots with blank rooms", 4, mocuSchedule.count { it.type == "Practical" && it.room.isEmpty() })

        // TIA (Tanzania Institute of Accountancy — Dar es Salaam Main Campus, BPSAF2-FTime Year 2)
        val tiaProg = programs.find { it.stream == "BPSAF2-FTime" }
        assertTrue(
            "TIA BPSAF2-FTime should exist under Dar es Salaam Main Campus Year 2",
            tiaProg != null && tiaProg.university == "TIA" && tiaProg.campus == "Dar es Salaam Main Campus" &&
                tiaProg.course == "BPSAF" && tiaProg.courseName == "Bachelor of Public Sector Accounting and Finance" && tiaProg.yearLevel == 2
        )
        val tiaSchedule = UniversityTimetablesCatalog.getTimetableFor(context, "BPSAF2-FTime", "ALL")
        assertEquals(21, tiaSchedule.size)
        assertTrue("TIA GSU07303 should use fixed spelling Entrepreneurship", tiaSchedule.any { it.courseCode == "GSU07303" && it.courseName == "Entrepreneurship" })
        assertTrue("TIA Fri 12:00-14:00 should include Religion Lecture", tiaSchedule.any { it.dayOfWeek == 5 && it.startTime == "12:00" && it.endTime == "14:00" && it.courseName == "Religion" && it.type == "Lecture" && it.room.isEmpty() && it.lecturer.isEmpty() })
        assertTrue("TIA Tue 17:00-19:00 Evening class PSU07312 in TRD - 77A", tiaSchedule.any { it.dayOfWeek == 2 && it.startTime == "17:00" && it.endTime == "19:00" && it.courseCode == "PSU07312" && it.room == "TRD - 77A" && it.type == "Lecture" })

        // UDSM (University of Dar es Salaam — UDBS / Mlimani Campus, BCom Accounting Years 1–3, BCom Finance 2, BES 2)
        val udsmAcc1 = programs.find { it.stream == "BCom Accounting 1" }
        assertTrue("UDSM BCom Accounting 1 should exist under Year 1", udsmAcc1 != null && udsmAcc1.university == "UDSM" && udsmAcc1.yearLevel == 1)
        val udsmAcc1Sched = UniversityTimetablesCatalog.getTimetableFor(context, "BCom Accounting 1", "ALL")
        assertEquals(13, udsmAcc1Sched.size)
        assertTrue("BCom Accounting 1 keeps FN 100 Principles of Microeconomics", udsmAcc1Sched.any { it.courseCode == "FN 100" && it.courseName == "Principles of Microeconomics" })

        val udsmProg = programs.find { it.stream == "BCom Accounting 2" }
        assertTrue(
            "UDSM BCom Accounting 2 should exist under UDBS / Mlimani Campus Year 2 with ALL group",
            udsmProg != null && udsmProg.university == "UDSM" && udsmProg.campus == "UDBS / Mlimani Campus" &&
                udsmProg.course == "BCom Accounting" && udsmProg.courseName == "Bachelor of Commerce in Accounting" && udsmProg.yearLevel == 2 &&
                udsmProg.availableGroups() == listOf("ALL")
        )
        assertEquals("ALL", UniversityTimetablesCatalog.normalizeLegacyGroup("BCom Accounting 2", "Tutorial 2"))
        assertEquals("ALL", UniversityTimetablesCatalog.normalizeLegacyGroup("BCom Accounting 2", ""))
        val udsmAcc2 = UniversityTimetablesCatalog.getTimetableFor(context, "BCom Accounting 2", "ALL")
        assertEquals(12, udsmAcc2.size)
        assertEquals(12, UniversityTimetablesCatalog.getTimetableFor(context, "BCom Accounting 2", "Tutorial 3").size)
        assertTrue("Mon 17:00-17:55 AC 200 Seminar in ALRB", udsmAcc2.any { it.dayOfWeek == 1 && it.startTime == "17:00" && it.endTime == "17:55" && it.type == "Seminar" && it.courseCode == "AC 200" && it.room == "ALRB" })
        assertTrue("Tue 11:00-12:55 EC 219 Lecture in YOMBO 5", udsmAcc2.any { it.dayOfWeek == 2 && it.startTime == "11:00" && it.endTime == "12:55" && it.type == "Lecture" && it.courseCode == "EC 219" && it.room == "YOMBO 5" })
        assertTrue("Wed 11:00-11:55 EC 219 Seminar in SR5", udsmAcc2.any { it.dayOfWeek == 3 && it.startTime == "11:00" && it.endTime == "11:55" && it.type == "Seminar" && it.courseCode == "EC 219" && it.room == "SR5" })
        assertTrue("Wed 18:00-19:55 HR 200 Lecture in THEATRE 2", udsmAcc2.any { it.dayOfWeek == 3 && it.startTime == "18:00" && it.endTime == "19:55" && it.type == "Lecture" && it.courseCode == "HR 200" && it.room == "THEATRE 2" })
        assertTrue("Thu 18:00-18:55 HR 200 Seminar in HEALTH LR1", udsmAcc2.any { it.dayOfWeek == 4 && it.startTime == "18:00" && it.endTime == "18:55" && it.type == "Seminar" && it.courseCode == "HR 200" && it.room == "HEALTH LR1" })
        assertTrue("Fri 07:00-08:55 AC 204 Lecture in NKRUMAH HALL", udsmAcc2.any { it.dayOfWeek == 5 && it.startTime == "07:00" && it.endTime == "08:55" && it.type == "Lecture" && it.courseCode == "AC 204" && it.room == "NKRUMAH HALL" })
        assertTrue("Fri 09:00-10:55 AC 202 Lecture in THEATRE 2", udsmAcc2.any { it.dayOfWeek == 5 && it.startTime == "09:00" && it.endTime == "10:55" && it.type == "Lecture" && it.courseCode == "AC 202" && it.courseName == "AC 202" && it.room == "THEATRE 2" })
        assertTrue("Fri 16:00-16:55 AC 202 Seminar in ALRD", udsmAcc2.any { it.dayOfWeek == 5 && it.startTime == "16:00" && it.endTime == "16:55" && it.type == "Seminar" && it.courseCode == "AC 202" && it.courseName == "AC 202" && it.room == "ALRD" })

        val udsmAcc3 = programs.find { it.stream == "BCom Accounting 3" }
        assertTrue("UDSM BCom Accounting 3 should exist under Year 3", udsmAcc3 != null && udsmAcc3.university == "UDSM" && udsmAcc3.yearLevel == 3)
        assertEquals(10, UniversityTimetablesCatalog.getTimetableFor(context, "BCom Accounting 3", "ALL").size)

        val udsmFin2 = programs.find { it.stream == "BCom Finance 2" }
        assertTrue("UDSM BCom Finance 2 should exist under Year 2", udsmFin2 != null && udsmFin2.university == "UDSM" && udsmFin2.course == "BCom Finance" && udsmFin2.yearLevel == 2)
        val udsmFin2Sched = UniversityTimetablesCatalog.getTimetableFor(context, "BCom Finance 2", "ALL")
        assertEquals(9, udsmFin2Sched.size)
        assertTrue("Mon 13:00-14:55 FN 211 (Optional) in BTN C124 & 520", udsmFin2Sched.any { it.dayOfWeek == 1 && it.startTime == "13:00" && it.endTime == "14:55" && it.courseCode == "FN 211 (Optional)" && it.room == "BTN C124 & 520" })
        assertTrue("Tue 12:00-13:55 FN 210 (Optional) in B2-2", udsmFin2Sched.any { it.dayOfWeek == 2 && it.startTime == "12:00" && it.endTime == "13:55" && it.courseCode == "FN 210 (Optional)" && it.courseName == "FN 210" && it.room == "B2-2" })
        assertTrue("Thu 07:00-08:55 HR 200 (Optional) in NKRUMAH HALL", udsmFin2Sched.any { it.dayOfWeek == 4 && it.startTime == "07:00" && it.endTime == "08:55" && it.courseCode == "HR 200 (Optional)" && it.courseName == "Organization Behaviour" && it.room == "NKRUMAH HALL" })
        assertTrue("Fri 18:00-19:55 FN 208 (Optional) in YOMBO 1", udsmFin2Sched.any { it.dayOfWeek == 5 && it.startTime == "18:00" && it.endTime == "19:55" && it.courseCode == "FN 208 (Optional)" && it.courseName == "FN 208" && it.room == "YOMBO 1" })
        assertTrue("BCom Finance 2 normalizes NKRUMAH HALL on FN 201 and AC 200B", udsmFin2Sched.any { it.courseCode == "FN 201" && it.room == "NKRUMAH HALL" } && udsmFin2Sched.any { it.courseCode == "AC 200B" && it.room == "NKRUMAH HALL" })

        val udsmBes2 = programs.find { it.stream == "BES 2" }
        assertTrue("UDSM BES 2 should exist under SOE / Mlimani Campus Year 2", udsmBes2 != null && udsmBes2.university == "UDSM" && udsmBes2.campus == "SOE / Mlimani Campus" && udsmBes2.yearLevel == 2)
        val udsmBes2Sched = UniversityTimetablesCatalog.getTimetableFor(context, "BES 2", "ALL")
        assertEquals(14, udsmBes2Sched.size)
        assertTrue("BES 2 Mon 14:00-15:00 EC 217 Seminar in SR 13", udsmBes2Sched.any { it.dayOfWeek == 1 && it.startTime == "14:00" && it.endTime == "15:00" && it.courseCode == "EC 217" && it.room == "SR 13" })

        // IFM DraftTHREE BEF 1D blank rooms/lecturers & BEF 1C Wed 08:00 blank room
        val bef1dG1 = UniversityTimetablesCatalog.getTimetableFor(context, "BEF 1D", "G1")
        assertTrue("BEF 1D omits rooms and lecturers cleanly", bef1dG1.isNotEmpty() && bef1dG1.all { it.room.isEmpty() && it.lecturer.isEmpty() })
        val bef1cG2 = UniversityTimetablesCatalog.getTimetableFor(context, "BEF 1C", "G2")
        assertTrue("BEF 1C Wed 08:00 G2 leaves room blank and keeps Mwesigwa, P (Mr)", bef1cG2.any { it.dayOfWeek == 3 && it.startTime == "08:00" && it.courseCode == "EFU 07106" && it.room.isEmpty() && it.lecturer == "Mwesigwa, P (Mr)" })

        // MoCU (Moshi Co-operative University — Main Campus, LL.B II & BMM II Year 2)
        val mocuLlb2Prog = programs.find { it.stream == "LL.B II" }
        assertTrue(
            "MoCU LL.B II should exist under Main Campus Year 2",
            mocuLlb2Prog != null && mocuLlb2Prog.university == "MoCU" && mocuLlb2Prog.campus == "Main Campus" &&
                mocuLlb2Prog.course == "LL.B" && mocuLlb2Prog.courseName == "Bachelor of Laws" && mocuLlb2Prog.yearLevel == 2
        )
        val mocuLlb2Schedule = UniversityTimetablesCatalog.getTimetableFor(context, "LL.B II", "ALL")
        assertEquals(16, mocuLlb2Schedule.size)
        assertTrue("MoCU LL.B II Fri 15:10-16:10 LAW 212 in SOKOINE LECTURE THEATRE", mocuLlb2Schedule.any { it.dayOfWeek == 5 && it.startTime == "15:10" && it.endTime == "16:10" && it.courseCode == "LAW 212" && it.room == "SOKOINE LECTURE THEATRE" })
        assertTrue("MoCU LL.B II Fri 16:20-18:30 LAW 212 in NYERERE HALL", mocuLlb2Schedule.any { it.dayOfWeek == 5 && it.startTime == "16:20" && it.endTime == "18:30" && it.courseCode == "LAW 212" && it.room == "NYERERE HALL" })

        val mocuBmm2Prog = programs.find { it.stream == "BMM II" }
        assertTrue("MoCU BMM II should exist under Main Campus Year 2", mocuBmm2Prog != null && mocuBmm2Prog.university == "MoCU" && mocuBmm2Prog.course == "BMM" && mocuBmm2Prog.yearLevel == 2)
        val mocuBmm2Sched = UniversityTimetablesCatalog.getTimetableFor(context, "BMM II", "ALL")
        assertEquals(17, mocuBmm2Sched.size)
        assertTrue("MoCU BMM II includes Thu Practical MKT 201 with blank room", mocuBmm2Sched.any { it.dayOfWeek == 4 && it.startTime == "16:20" && it.type == "Practical" && it.courseCode == "MKT 201" && it.room.isEmpty() })

        for (prog in programs) {
            for (group in prog.availableGroups()) {
                val schedule = UniversityTimetablesCatalog.getTimetableFor(context, prog.stream, group)
                assertTrue(
                    "Schedule for ${prog.stream} ($group) should not be empty",
                    schedule.isNotEmpty()
                )
                assertTrue(
                    "Schedule for ${prog.stream} ($group) should only include ALL or $group",
                    schedule.all { it.groupName == "ALL" || group == "ALL" || it.groupName == group }
                )
            }
        }
    }

    @Test
    fun `schedule hero state stays AllDoneForToday after last lecture without looping`() {
        val mondayClass1 = TimetableItem(
            id = 1L,
            stream = "BEF 2A",
            groupName = "ALL",
            dayOfWeek = 1,
            startTime = "08:00",
            endTime = "10:00",
            type = "Lecture",
            courseCode = "EFU 07301",
            courseName = "Microeconomics II",
            room = "TH_C",
            lecturer = "Dr. Doe"
        )
        val mondayClass2 = mondayClass1.copy(
            id = 2L,
            startTime = "14:00",
            endTime = "16:00",
            courseCode = "EFU 07302",
            courseName = "Econometrics I"
        )
        val tuesdayClass = mondayClass1.copy(
            id = 3L,
            dayOfWeek = 2,
            startTime = "09:00",
            endTime = "11:00",
            courseName = "Corporate Finance"
        )
        val all = listOf(mondayClass1, mondayClass2, tuesdayClass)

        // Before first class -> NEXT UP Monday 08:00
        val before = ScheduleStateHelper.computeHeroState(all, currentDayOfWeek = 1, currentTimeStr = "07:30")
        assertTrue(before is HeroScheduleState.UpcomingOrActive)
        assertEquals("Microeconomics II", (before as HeroScheduleState.UpcomingOrActive).item.courseName)

        // After all Monday classes end -> AllDoneForToday (never loops back to Microeconomics II!)
        val after = ScheduleStateHelper.computeHeroState(all, currentDayOfWeek = 1, currentTimeStr = "16:05")
        assertTrue(after is HeroScheduleState.AllDoneForToday)
        val doneState = after as HeroScheduleState.AllDoneForToday
        assertEquals(2, doneState.completedTodayCount)
        assertEquals("Tomorrow", doneState.nextScheduledDayName)
        assertEquals("Corporate Finance", doneState.nextDayFirstClass?.courseName)

        // Entering Tuesday -> Tuesday's upcoming schedule appears cleanly
        val tuesday = ScheduleStateHelper.computeHeroState(all, currentDayOfWeek = 2, currentTimeStr = "08:00")
        assertTrue(tuesday is HeroScheduleState.UpcomingOrActive)
        assertEquals("Corporate Finance", (tuesday as HeroScheduleState.UpcomingOrActive).item.courseName)
    }

    @Test
    fun `room database persists lecture check-ins cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            dao.insertLectureCheckIn(
                LectureCheckInEntity(
                    stream = "BEF 2A",
                    courseCode = "EFU 07302",
                    courseName = "Econometrics I",
                    sessionType = "Lecture",
                    rating = "Great",
                    note = "Clear OLS derivation"
                )
            )
            val saved = dao.getAllLectureCheckIns().first()
            assertEquals(1, saved.size)
            assertEquals("Great", saved.first().rating)
            assertEquals("Clear OLS derivation", saved.first().note)
        } finally {
            db.close()
        }
    }

    @Test
    fun `room database persists active announcements and filters expired entries`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            val now = System.currentTimeMillis()
            dao.upsertAnnouncements(
                listOf(
                    AnnouncementEntity(
                        id = "active_urgent",
                        title = "Venue Change: TH_L",
                        message = "AFU 07303 moved to TH_L today",
                        priority = "URGENT",
                        createdAtMillis = now - 1000L,
                        expiresAtMillis = now + 3600_000L
                    ),
                    AnnouncementEntity(
                        id = "expired_old",
                        title = "Old Notice",
                        message = "Should be hidden",
                        priority = "NORMAL",
                        createdAtMillis = now - 7200_000L,
                        expiresAtMillis = now - 1000L
                    )
                )
            )
            val active = dao.getActiveAnnouncementsSync(now)
            assertEquals(1, active.size)
            assertEquals("active_urgent", active.first().id)

            dao.markAllAnnouncementsRead()
            val afterRead = dao.getActiveAnnouncementsSync(now)
            assertTrue(afterRead.first().isRead)
        } finally {
            db.close()
        }
    }

    @Test
    fun `incoming announcement respects stream audience and reliability check runs safely`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            val repo = Repository(dao, context)
            val now = System.currentTimeMillis()
            repo.saveUserProfile(
                com.example.data.model.UserProfile(
                    stream = "BEF 2A",
                    university = "IFM"
                )
            )
            // Mismatched stream must be ignored
            repo.handleIncomingAnnouncement(
                AnnouncementEntity(
                    id = "other_stream_notice",
                    title = "BIT Only",
                    message = "Ignore for BEF",
                    targetUniversity = "ALL",
                    targetStream = "BIT 1A",
                    createdAtMillis = now,
                    expiresAtMillis = now + 3600_000L
                ),
                notifySystemShade = false
            )
            // Matching stream must be cached
            repo.handleIncomingAnnouncement(
                AnnouncementEntity(
                    id = "bef_notice",
                    title = "BEF Room Update",
                    message = "Meet in TH_A",
                    targetUniversity = "ALL",
                    targetStream = "BEF 2A",
                    createdAtMillis = now,
                    expiresAtMillis = now + 3600_000L
                ),
                notifySystemShade = false
            )
            val cached = dao.getActiveAnnouncementsSync(now)
            assertEquals(1, cached.size)
            assertEquals("bef_notice", cached.first().id)

            // Remote-delete sync rule: prune announcements missing from active cloud IDs
            dao.upsertAnnouncement(
                AnnouncementEntity(
                    id = "stale_notice",
                    title = "Old Notice",
                    message = "Removed remotely",
                    targetUniversity = "ALL",
                    targetStream = "ALL",
                    createdAtMillis = now,
                    expiresAtMillis = now + 3600_000L
                )
            )
            assertEquals(2, dao.getActiveAnnouncementsSync(now).size)

            dao.deleteAnnouncementsNotIn(listOf("bef_notice"))
            val afterPrune = dao.getActiveAnnouncementsSync(now)
            assertEquals(1, afterPrune.size)
            assertEquals("bef_notice", afterPrune.first().id)

            repo.removeCachedAnnouncement("bef_notice")
            assertTrue(dao.getActiveAnnouncementsSync(now).isEmpty())

            val status = AlarmScheduler.getReliabilityStatus(context)
            assertTrue(status.exactAlarmsAllowed || !status.exactAlarmsAllowed)
        } finally {
            db.close()
        }
    }

    @Test
    fun `phone auth helper normalizes phone numbers and routes phone vs legacy email sign in`() {
        assertEquals("+255712345678", PhoneAuthHelper.normalizePhoneNumber("0712 345 678"))
        assertEquals("+254712345678", PhoneAuthHelper.normalizePhoneNumber("+254 712 345 678"))
        assertEquals("p_255712345678@phone.studysync.app", PhoneAuthHelper.toAuthEmail("+255712345678"))

        val phoneLogin = PhoneAuthHelper.resolveSignInIdentifier("0695 119 136")
        assertTrue(phoneLogin is PhoneAuthHelper.LoginIdentifier.Phone)
        assertEquals("+255695119136", (phoneLogin as PhoneAuthHelper.LoginIdentifier.Phone).normalizedE164)

        val emailLogin = PhoneAuthHelper.resolveSignInIdentifier("student@ifm.ac.tz")
        assertTrue(emailLogin is PhoneAuthHelper.LoginIdentifier.Email)
        assertEquals("student@ifm.ac.tz", (emailLogin as PhoneAuthHelper.LoginIdentifier.Email).email)

        val invalidLogin = PhoneAuthHelper.resolveSignInIdentifier("abc")
        assertTrue(invalidLogin is PhoneAuthHelper.LoginIdentifier.Invalid)
    }

    @Test
    fun `new routine items start empty by default and soft-delete hides deleted rows`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.populateInitialDefaults()
            val dao = db.appDao()
            // Brand-new database must not seed any hardcoded built-in routines or reminders
            assertTrue(dao.getAllRoutineItemsSync().isEmpty())
            assertTrue(dao.getAllRemindersSync().isEmpty())

            val id = dao.insertRoutineItem(
                RoutineItem(
                    title = "Evening Econometrics Practice",
                    category = "Study Session",
                    startTime = "19:30",
                    endTime = "20:30"
                )
            )
            assertEquals(1, dao.getAllRoutineItemsSync().size)

            dao.softDeleteRoutineById(id, System.currentTimeMillis())
            assertTrue(dao.getAllRoutineItemsSync().isEmpty())
            assertEquals(1, dao.getAllRoutineItemsIncludingDeletedSync().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `timetable request WhatsApp message includes personalised student and university details`() {
        val msg = com.example.ui.components.buildTimetableRequestWhatsAppMessage(
            studentName = "Joan Jackson",
            studentPhone = "0712345678",
            universityName = "UDSM",
            courseAndYear = "BSc Computer Science - Year 2",
            extraDetails = "CoICT Kijitonyama Campus"
        )
        assertTrue(msg.contains("Joan Jackson"))
        assertTrue(msg.contains("0712345678"))
        assertTrue(msg.contains("UDSM"))
        assertTrue(msg.contains("BSc Computer Science - Year 2"))
        assertTrue(msg.contains("CoICT Kijitonyama Campus"))
    }

    @Test
    fun `daily alarm briefings coalesce multiple classes per day and Room replacement stays deduplicated`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            val sampleDayItems = listOf(
                TimetableItem(id = 1L, stream = "LMV 2", groupName = "ALL", dayOfWeek = 1, startTime = "07:00", endTime = "09:00", type = "Lecture", courseCode = "LM 262", courseName = "LM 262", room = "8B (#187)", lecturer = "Prof. Lucian C."),
                TimetableItem(id = 2L, stream = "LMV 2", groupName = "ALL", dayOfWeek = 1, startTime = "09:10", endTime = "11:10", type = "Lecture", courseCode = "LM 253", courseName = "LM 253", room = "R76 (#369)", lecturer = "Mr. Muzahula D."),
                TimetableItem(id = 3L, stream = "LMV 2", groupName = "ALL", dayOfWeek = 1, startTime = "11:20", endTime = "13:20", type = "Lecture", courseCode = "RE 233", courseName = "RE 233", room = "4B (#187)", lecturer = "Mr. Simple T."),
                TimetableItem(id = 4L, stream = "LMV 2", groupName = "ALL", dayOfWeek = 1, startTime = "15:40", endTime = "17:40", type = "Lecture", courseCode = "RE 233", courseName = "RE 233 [LMV]", room = "4B (#187)", lecturer = "Mr. Simple T.")
            )

            // 4 classes on Monday must produce only 1 coalesced summary briefing (never 4 separate 07:00/19:00 alarms)
            val summaries = AlarmScheduler.buildCoalescedDailySummaries(sampleDayItems + sampleDayItems)
            assertEquals(1, summaries.size)
            assertEquals(1, summaries.first().dayOfWeek)
            assertEquals(4, summaries.first().sessionCount)
            assertEquals("LM 262", summaries.first().firstSession.courseCode)

            // Atomic replaceOfficialSyncedTimetableItems replaces prior rows cleanly
            dao.replaceOfficialSyncedTimetableItems(sampleDayItems.map { it.copy(id = 0L, isOfficialSynced = true) })
            dao.replaceOfficialSyncedTimetableItems(sampleDayItems.map { it.copy(id = 0L, isOfficialSynced = true) })
            assertEquals(4, dao.getAllTimetableItemsSync().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `universities sort alphabetically by display name ignoring leading The`() {
        val shuffled = listOf("UDOM", "UDSM", "TIA", "Water Institute", "IFM", "MUST", "MoCU", "NIT", "CBE", "DMI", "Ardhi University", "DIT")
        val sorted = com.example.ui.components.sortUniversitiesAlphabetically(shuffled)
        assertEquals(
            listOf("Ardhi University", "CBE", "DIT", "DMI", "IFM", "MUST", "MoCU", "NIT", "TIA", "UDSM", "UDOM", "Water Institute"),
            sorted
        )
    }

    @Test
    fun `assignments CRUD, multi-stage triggers, module auto-fill, and session Done toggle work cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            val repo = Repository(dao, context)
            val classItem = TimetableItem(
                stream = "BAT 2A (TFC-A)",
                groupName = "ALL",
                dayOfWeek = 1,
                startTime = "07:00",
                endTime = "09:00",
                type = "Lecture",
                courseCode = "",
                courseName = "Business Law and Ethics",
                room = "NB3/2",
                lecturer = "MBATA USANTE"
            )
            val insertedClassId = repo.insertTimetableItem(classItem)
            val savedClass = classItem.copy(id = insertedClassId)

            // Module picker options deduplicate & auto-fill lecturer
            val modules = com.example.ui.screens.buildModuleOptions(listOf(savedClass, savedClass))
            assertEquals(1, modules.size)
            assertEquals("Business Law and Ethics", modules.first().courseName)
            assertEquals("MBATA USANTE", modules.first().lecturer)

            // Session Done toggle tracks daily attendance/completion per date
            val dateKey = "2026-12-08"
            repo.toggleSessionCompletion(savedClass, dateKey)
            assertEquals(1, dao.getSessionCompletionsForDateSync(dateKey).size)
            repo.toggleSessionCompletion(savedClass, dateKey)
            assertEquals(0, dao.getSessionCompletionsForDateSync(dateKey).size)

            // Assignment multi-stage trigger computation (3d, 1d, 6h, 1h, Due)
            val now = 1_700_000_000_000L
            val due = now + 4L * 86_400_000L
            val asg = com.example.data.model.AssignmentEntity(
                id = 10L,
                title = "Company Law Case Study",
                courseCode = "",
                courseName = "Business Law and Ethics",
                lecturer = "MBATA USANTE",
                dueDateTimeMillis = due,
                notifyThreeDaysBefore = true,
                notifyOneDayBefore = true,
                notifySixHoursBefore = true,
                notifyOneHourBefore = true,
                notifyAtDueTime = true
            )
            val triggers = AlarmScheduler.computeAssignmentReminderTriggers(asg, now)
            assertEquals(5, triggers.size)
            assertEquals(due - 3L * 86_400_000L, triggers[0].triggerMillis)
            assertEquals(due - 86_400_000L, triggers[1].triggerMillis)
            assertEquals(due - 6L * 3_600_000L, triggers[2].triggerMillis)
            assertEquals(due - 3_600_000L, triggers[3].triggerMillis)
            assertEquals(due, triggers[4].triggerMillis)

            // Completed assignment produces zero alarm triggers
            assertTrue(AlarmScheduler.computeAssignmentReminderTriggers(asg.copy(isCompleted = true), now).isEmpty())

            // DAO CRUD for assignments
            val insertedAsgId = dao.insertAssignment(asg.copy(id = 0L))
            assertEquals(1, dao.getAllAssignmentsSync().size)
            dao.setAssignmentCompleted(insertedAsgId, true)
            assertTrue(dao.getAssignmentById(insertedAsgId)?.isCompleted == true)
        } finally {
            db.close()
        }
    }

    @Test
    fun `app release catalog bundles full history and merges newer cloud builds`() {
        val bundled = com.example.data.AppReleaseCatalog.bundledHistory()
        assertTrue("Bundled history should list newest build first", bundled.first().versionCode >= BuildConfig.VERSION_CODE)
        assertTrue("Bundled history should retain v1.0 through current build", bundled.any { it.versionCode == 1 } && bundled.any { com.example.data.AppReleaseCatalog.isCurrentVersion(it) })

        val remoteUpdate = com.example.data.AppReleaseNote(
            versionCode = BuildConfig.VERSION_CODE + 1,
            versionName = "1.9",
            title = "Next Release",
            changesSummary = "New timetable additions",
            downloadUrl = "https://example.com/app-v1.9.apk",
            releasedAt = "2026-12-01"
        )
        val merged = com.example.data.AppReleaseCatalog.mergeReleases(listOf(remoteUpdate))
        assertEquals(BuildConfig.VERSION_CODE + 1, merged.first().versionCode)
        assertEquals("1.9", merged.first().versionName)
    }

    @Test
    fun `pre-class alerts mute silently only when another enabled lecture is in progress`() {
        val ongoingClass = TimetableItem(
            id = 1L,
            stream = "BCom Finance 2",
            groupName = "ALL",
            dayOfWeek = 1,
            startTime = "10:00",
            endTime = "12:00",
            type = "Lecture",
            courseCode = "IM 200",
            courseName = "Quantitative Methods",
            room = "YOMBO 4",
            lecturer = "",
            isEnabled = true
        )
        val upcomingClass = TimetableItem(
            id = 2L,
            stream = "BCom Finance 2",
            groupName = "ALL",
            dayOfWeek = 1,
            startTime = "12:00",
            endTime = "14:00",
            type = "Lecture",
            courseCode = "FN 201",
            courseName = "Financial Services",
            room = "NKRUMAH HALL",
            lecturer = "",
            isEnabled = true
        )
        val disabledClass = ongoingClass.copy(id = 3L, isEnabled = false)

        // 11:00 and 11:30 pre-class alerts for 12:00 class occur during 10:00-12:00 lecture -> MUST mute
        assertTrue(
            AlarmScheduler.shouldMuteForOngoingLecture(
                items = listOf(ongoingClass, upcomingClass),
                dayOfWeek = 1,
                currentMinutesOfDay = 11 * 60,
                upcomingCourseCode = "FN 201",
                upcomingStartTime = "12:00"
            )
        )
        assertTrue(
            AlarmScheduler.shouldMuteForOngoingLecture(
                items = listOf(ongoingClass, upcomingClass),
                dayOfWeek = 1,
                currentMinutesOfDay = 11 * 60 + 30,
                upcomingCourseCode = "FN 201",
                upcomingStartTime = "12:00"
            )
        )
        // Exact end boundary (12:00) -> previous class already ended, must NOT mute
        assertTrue(
            !AlarmScheduler.shouldMuteForOngoingLecture(
                items = listOf(ongoingClass, upcomingClass),
                dayOfWeek = 1,
                currentMinutesOfDay = 12 * 60,
                upcomingCourseCode = "FN 201",
                upcomingStartTime = "12:00"
            )
        )
        // Same upcoming lecture must never mute itself
        assertTrue(
            !AlarmScheduler.shouldMuteForOngoingLecture(
                items = listOf(ongoingClass),
                dayOfWeek = 1,
                currentMinutesOfDay = 10 * 60 + 30,
                upcomingCourseCode = "IM 200",
                upcomingStartTime = "10:00"
            )
        )
        // Disabled lecture must not trigger mute
        assertTrue(
            !AlarmScheduler.shouldMuteForOngoingLecture(
                items = listOf(disabledClass, upcomingClass),
                dayOfWeek = 1,
                currentMinutesOfDay = 11 * 60,
                upcomingCourseCode = "FN 201",
                upcomingStartTime = "12:00"
            )
        )
    }

    @Test
    fun `focus session prefs saves running session and clears correctly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val endEpoch = System.currentTimeMillis() + 25 * 60 * 1000L
        com.example.data.FocusSessionPrefs.saveRunningSession(
            context = context,
            durationMinutes = 25,
            modeLabel = "25m Pomodoro",
            courseCode = "IFM 101",
            courseName = "Financial Accounting",
            soundMode = "CHIME",
            ambientKey = "sound_soft_piano",
            chimeKey = "sound_morning_chime",
            remainingSeconds = 1500,
            endEpochMillis = endEpoch
        )

        val loaded = com.example.data.FocusSessionPrefs.loadSession(context)
        assertTrue("Session must be running", loaded.isRunning)
        assertTrue("Session must not be paused", !loaded.isPaused)
        assertEquals("Financial Accounting", loaded.linkedCourseName)
        assertEquals(endEpoch, loaded.endEpochMillis)

        com.example.data.FocusSessionPrefs.clearSession(context)
        val cleared = com.example.data.FocusSessionPrefs.loadSession(context)
        assertTrue("Session must not be running after clear", !cleared.isRunning)
        assertTrue("Session must not be paused after clear", !cleared.isPaused)
    }

    @Test
    fun `focus session prefs saves paused session with remaining seconds`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.data.FocusSessionPrefs.savePausedSession(context, 750)
        val loaded = com.example.data.FocusSessionPrefs.loadSession(context)
        assertTrue("Session must not be running", !loaded.isRunning)
        assertTrue("Session must be paused", loaded.isPaused)
        assertEquals(750, loaded.remainingSeconds)
    }

    @Test
    fun `resolvePlayStoreUpdateUrl blocks external apk downloads and routes to Google Play`() {
        val playUrl = com.example.data.AppReleaseCatalog.PLAY_STORE_URL
        assertEquals(playUrl, com.example.data.AppReleaseCatalog.resolvePlayStoreUpdateUrl(null))
        assertEquals(playUrl, com.example.data.AppReleaseCatalog.resolvePlayStoreUpdateUrl(""))
        assertEquals(
            playUrl,
            com.example.data.AppReleaseCatalog.resolvePlayStoreUpdateUrl("https://example.com/releases/app-release.apk")
        )
        assertEquals(
            playUrl,
            com.example.data.AppReleaseCatalog.resolvePlayStoreUpdateUrl("https://random-cdn.example.org/download")
        )
        assertEquals(
            playUrl,
            com.example.data.AppReleaseCatalog.resolvePlayStoreUpdateUrl(playUrl)
        )
        assertEquals(
            "market://details?id=${BuildConfig.APPLICATION_ID}",
            com.example.data.AppReleaseCatalog.resolvePlayStoreUpdateUrl("market://details?id=${BuildConfig.APPLICATION_ID}")
        )
        assertEquals(
            "https://juniorjacksonmass100-spec.github.io/timetable-reminder-privacy/",
            com.example.data.AppReleaseCatalog.PRIVACY_POLICY_URL
        )
        assertEquals(
            "https://juniorjacksonmass100-spec.github.io/timetable-reminder-privacy/#delete-account",
            com.example.data.AppReleaseCatalog.ACCOUNT_DELETION_URL
        )
    }

    @Test
    fun `room bulk wipe queries clear all user-owned data for account deletion`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            dao.insertTimetableItem(
                TimetableItem(
                    stream = "BEF 2A",
                    groupName = "ALL",
                    dayOfWeek = 1,
                    startTime = "08:00",
                    endTime = "10:00",
                    type = "Lecture",
                    courseCode = "EFU 07301",
                    courseName = "Microeconomics",
                    room = "TH_C",
                    lecturer = "Dr. Doe"
                )
            )
            dao.insertRoutineItem(
                RoutineItem(
                    title = "Evening Review",
                    category = "Study",
                    startTime = "19:00",
                    endTime = "20:00"
                )
            )
            dao.insertLectureCheckIn(
                LectureCheckInEntity(
                    stream = "BEF 2A",
                    courseCode = "EFU 07301",
                    courseName = "Microeconomics",
                    sessionType = "Lecture",
                    rating = "Great",
                    note = "Helpful"
                )
            )
            dao.insertReminder(
                com.example.data.model.ReminderItem(
                    title = "Assignment 1",
                    dueDateTimeMillis = System.currentTimeMillis() + 60_000L
                )
            )
            dao.insertAssignment(
                com.example.data.model.AssignmentEntity(
                    title = "Econometrics Problem Set",
                    courseCode = "EC 219",
                    courseName = "Econometrics",
                    dueDateTimeMillis = System.currentTimeMillis() + 120_000L
                )
            )
            dao.insertSessionCompletion(
                com.example.data.model.SessionCompletionEntity(
                    timetableId = 1L,
                    courseKey = "EFU 07301",
                    dateKey = "2026-12-08"
                )
            )
            dao.insertFocusSession(
                com.example.data.model.FocusSessionEntity(
                    durationMinutes = 25,
                    completedAtMillis = System.currentTimeMillis()
                )
            )

            assertTrue(dao.getAllTimetableItemsSync().isNotEmpty())
            assertTrue(dao.getAllRoutineItemsSync().isNotEmpty())
            assertTrue(dao.getAllRemindersSync().isNotEmpty())
            assertTrue(dao.getAllAssignmentsSync().isNotEmpty())
            assertTrue(dao.getSessionCompletionsForDateSync("2026-12-08").isNotEmpty())

            dao.clearAllTimetableItems()
            dao.clearAllAssignments()
            dao.clearAllSessionCompletions()
            dao.clearAllRoutineItems()
            dao.clearAllRoutineLogs()
            dao.clearAllFocusSessions()
            dao.clearAllReminders()
            dao.clearAllLectureCheckIns()
            dao.clearAllAnnouncements()

            assertTrue(dao.getAllTimetableItemsSync().isEmpty())
            assertTrue(dao.getAllRoutineItemsIncludingDeletedSync().isEmpty())
            assertTrue(dao.getAllAssignmentsSync().isEmpty())
            assertTrue(dao.getSessionCompletionsForDateSync("2026-12-08").isEmpty())
            assertTrue(dao.getAllRemindersSync().isEmpty())
            assertTrue(dao.getAllFocusSessions().first().isEmpty())
            assertTrue(dao.getAllLectureCheckIns().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `review outreach helper computes monthly cycle reset and tailored messages accurately`() {
        val eatTz = java.util.TimeZone.getTimeZone("Africa/Dar_es_Salaam")
        val dec7Cal = java.util.Calendar.getInstance(eatTz).apply {
            set(2026, java.util.Calendar.DECEMBER, 7, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val dec7Millis = dec7Cal.timeInMillis
        assertEquals("2026-12", com.example.cloud.ReviewOutreachHelper.currentEastAfricaMonthKey(dec7Millis))
        assertEquals("December 2026", com.example.cloud.ReviewOutreachHelper.formatMonthDisplay("2026-12"))
        assertEquals("Jan 1", com.example.cloud.ReviewOutreachHelper.nextMonthResetLabel(dec7Millis))
        assertEquals(25, com.example.cloud.ReviewOutreachHelper.daysUntilMonthRefresh(dec7Millis))

        // Rollover on Jan 1 refreshes month key automatically
        val jan1Cal = java.util.Calendar.getInstance(eatTz).apply {
            set(2027, java.util.Calendar.JANUARY, 1, 0, 5, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        assertEquals("2027-01", com.example.cloud.ReviewOutreachHelper.currentEastAfricaMonthKey(jan1Cal.timeInMillis))

        // Activity tier classification
        assertEquals(
            com.example.cloud.ReviewActivityTier.NEW_USER,
            com.example.cloud.ReviewOutreachHelper.classifyActivityTier(
                createdAt = "2026-12-04T09:00:00Z",
                lastSignInAt = "2026-12-06T12:00:00Z",
                nowMillis = dec7Millis
            )
        )
        assertEquals(
            com.example.cloud.ReviewActivityTier.QUIET,
            com.example.cloud.ReviewOutreachHelper.classifyActivityTier(
                createdAt = "2026-10-01T09:00:00Z",
                lastSignInAt = "2026-11-10T12:00:00Z",
                nowMillis = dec7Millis
            )
        )
        assertEquals(
            com.example.cloud.ReviewActivityTier.ACTIVE,
            com.example.cloud.ReviewOutreachHelper.classifyActivityTier(
                createdAt = "2026-11-15T09:00:00Z",
                lastSignInAt = "2026-12-06T12:00:00Z",
                nowMillis = dec7Millis
            )
        )

        // Tailored message generation + safe WhatsApp/SMS URIs
        val msg = com.example.cloud.ReviewOutreachHelper.buildTailoredMessage(
            template = com.example.cloud.ReviewTemplateKind.MONTHLY_CHECKIN,
            fullName = "asha mohamed",
            university = "IFM",
            stream = "BEF 2A",
            monthDisplay = "December 2026"
        )
        assertTrue(msg.contains("Asha"))
        assertTrue(msg.contains("BEF 2A"))
        assertTrue(msg.contains("IFM"))
        assertTrue(msg.contains("December"))

        val waUri = com.example.cloud.ReviewOutreachHelper.buildWhatsAppUri("0712 345 678", msg)
        assertTrue(waUri != null && waUri.toString().startsWith("https://wa.me/255712345678?text="))

        val smsUri = com.example.cloud.ReviewOutreachHelper.buildSmsUri("0712 345 678")
        assertEquals("smsto:+255712345678", smsUri.toString())
    }

    @Test
    fun `app visit streak tracks consecutive days, max 2-day freeze, reset, and cloud merge`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uid = "streak_test_user_${System.currentTimeMillis()}"

        // Day 1 visit (Mon 2026-12-07)
        val day1 = com.example.data.AppStreakPrefs.recordVisitForDate(context, uid, "2026-12-07")
        assertEquals(1, day1.state.currentStreak)
        assertEquals(1, day1.state.bestStreak)
        assertEquals(0, day1.state.freezeCount)
        assertTrue(day1.isFirstVisitToday)
        assertTrue(day1.shouldShowCelebrationDialog)

        // Same day revisit does not double-count or re-trigger dialog
        com.example.data.AppStreakPrefs.markCelebratedToday(context, uid, "2026-12-07")
        val sameDay = com.example.data.AppStreakPrefs.recordVisitForDate(context, uid, "2026-12-07")
        assertEquals(1, sameDay.state.currentStreak)
        assertTrue(!sameDay.isFirstVisitToday)
        assertTrue(!sameDay.shouldShowCelebrationDialog)

        // Consecutive Days 2..7 -> earns +1 Streak Freeze on Day 7
        var latest = sameDay
        val datesToDay7 = listOf("2026-12-08", "2026-12-09", "2026-12-10", "2026-12-11", "2026-12-12", "2026-12-13")
        for (d in datesToDay7) {
            latest = com.example.data.AppStreakPrefs.recordVisitForDate(context, uid, d)
        }
        assertEquals(7, latest.state.currentStreak)
        assertEquals(1, latest.state.freezeCount)
        assertTrue(latest.freezeEarnedToday)

        // Consecutive Days 8..14 -> earns 2nd Streak Freeze (max 2) on Day 14
        val datesToDay14 = listOf("2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17", "2026-12-18", "2026-12-19", "2026-12-20")
        for (d in datesToDay14) {
            latest = com.example.data.AppStreakPrefs.recordVisitForDate(context, uid, d)
        }
        assertEquals(14, latest.state.currentStreak)
        assertEquals(2, latest.state.freezeCount)
        assertEquals(com.example.data.StreakMilestoneStage.CHAMPION, latest.state.stage)

        // Consecutive Days 15..21 -> stays capped at max 2 freezes
        val datesToDay21 = listOf("2026-12-21", "2026-12-22", "2026-12-23", "2026-12-24", "2026-12-25", "2026-12-26", "2026-12-27")
        for (d in datesToDay21) {
            latest = com.example.data.AppStreakPrefs.recordVisitForDate(context, uid, d)
        }
        assertEquals(21, latest.state.currentStreak)
        assertEquals(2, latest.state.freezeCount)

        // Miss 2 days (Dec 28, Dec 29) and return on Dec 30 -> 2 freezes consumed, streak survives to 22!
        val after2Missed = com.example.data.AppStreakPrefs.recordVisitForDate(context, uid, "2026-12-30")
        assertEquals(22, after2Missed.state.currentStreak)
        assertEquals(2, after2Missed.freezesConsumedToday)
        assertEquals(0, after2Missed.state.freezeCount)
        assertTrue(!after2Missed.wasStreakReset)
        assertTrue(after2Missed.state.frozenDates.contains("2026-12-28"))
        assertTrue(after2Missed.state.frozenDates.contains("2026-12-29"))

        // Verify current-week Mon..Sun strip reflects visited & frozen dates cleanly
        val weekStrip = com.example.data.AppStreakPrefs.buildCurrentWeekDays(after2Missed.state, "2026-12-30")
        assertEquals(7, weekStrip.size)
        assertEquals(com.example.data.StreakDayStatus.FROZEN, weekStrip[0].status) // Mon Dec 28
        assertEquals(com.example.data.StreakDayStatus.FROZEN, weekStrip[1].status) // Tue Dec 29
        assertEquals(com.example.data.StreakDayStatus.TODAY_VISITED, weekStrip[2].status) // Wed Dec 30

        // Miss 1 day on Jan 1 with 0 freezes -> resets softly to 1 while preserving bestStreak = 22
        val resetOutcome = com.example.data.AppStreakPrefs.recordVisitForDate(context, uid, "2027-01-01")
        assertEquals(1, resetOutcome.state.currentStreak)
        assertEquals(22, resetOutcome.state.bestStreak)
        assertTrue(resetOutcome.wasStreakReset)
        assertEquals(22, resetOutcome.previousStreakBeforeReset)

        // Cloud merge restores streak on a fresh device
        val freshUid = "streak_cloud_restore_${System.currentTimeMillis()}"
        val restored = com.example.data.AppStreakPrefs.mergeCloudState(
            context = context,
            userId = freshUid,
            cloudCurrentStreak = 9,
            cloudBestStreak = 15,
            cloudTotalVisitDays = 24,
            cloudFreezeCount = 2,
            cloudLastVisitDate = "2026-12-07",
            cloudVisitedDatesCsv = "2026-12-06,2026-12-07",
            cloudFrozenDatesCsv = ""
        )
        assertEquals(9, restored.currentStreak)
        assertEquals(15, restored.bestStreak)
        assertEquals(2, restored.freezeCount)
        val nextDayAfterRestore = com.example.data.AppStreakPrefs.recordVisitForDate(context, freshUid, "2026-12-08")
        assertEquals(10, nextDayAfterRestore.state.currentStreak)
    }

    @Test
    fun `CloudSyncClient attaches X-App-Version header matching BuildConfig VERSION_CODE`() {
        val original = okhttp3.Request.Builder()
            .url("https://example.supabase.co/rest/v1/timetables")
            .build()
        val tagged = com.example.cloud.CloudSyncClient.attachAppVersionHeader(original)
        assertEquals(BuildConfig.VERSION_CODE.toString(), tagged.header(com.example.cloud.CloudSyncClient.APP_VERSION_HEADER))
    }

    @Test
    fun `matchesTargetStream handles ALL, blank, single, and comma-separated multi-select streams`() {
        assertTrue(com.example.cloud.CloudSyncClient.matchesTargetStream("ALL", "BEF 2A"))
        assertTrue(com.example.cloud.CloudSyncClient.matchesTargetStream("", "BEF 2A"))
        assertTrue(com.example.cloud.CloudSyncClient.matchesTargetStream("BEF 2A", "bef 2a"))
        assertTrue(!com.example.cloud.CloudSyncClient.matchesTargetStream("BEF 2A", "BCS 2A"))

        val multiTarget = "BEF 2A, BCS 2A, BAF 1B"
        assertTrue(com.example.cloud.CloudSyncClient.matchesTargetStream(multiTarget, "BCS 2A"))
        assertTrue(com.example.cloud.CloudSyncClient.matchesTargetStream(multiTarget, "baf 1b"))
        assertTrue(!com.example.cloud.CloudSyncClient.matchesTargetStream(multiTarget, "LMV 2"))
        assertTrue(com.example.cloud.CloudSyncClient.matchesTargetStream(multiTarget, ""))
    }

    @Test
    fun `computeAssignmentReminderTriggers schedules 7d and 2h exam stages at exact offsets`() {
        val nowMillis = 1_700_000_000_000L
        val dueMillis = nowMillis + 10L * 86_400_000L // 10 days from now
        val catItem = com.example.data.model.AssignmentEntity(
            id = 42L,
            title = "CAT 1 Microeconomics",
            courseCode = "EFU 07201",
            courseName = "Microeconomics",
            dueDateTimeMillis = dueMillis,
            notifyThreeDaysBefore = false,
            notifyOneDayBefore = true,
            notifySixHoursBefore = false,
            notifyOneHourBefore = false,
            notifyAtDueTime = true,
            itemCategory = "CAT",
            venue = "Room 302",
            notifySevenDaysBefore = true,
            notifyTwoHoursBefore = true
        )

        val triggers = com.example.notification.AlarmScheduler.computeAssignmentReminderTriggers(catItem, nowMillis)
        val byOffset = triggers.associateBy { it.offset }

        assertEquals(4, triggers.size)
        assertEquals(dueMillis - 7L * 86_400_000L, byOffset[com.example.notification.AlarmScheduler.OFFSET_ASSIGNMENT_7D]?.triggerMillis)
        assertEquals(dueMillis - 86_400_000L, byOffset[com.example.notification.AlarmScheduler.OFFSET_ASSIGNMENT_1D]?.triggerMillis)
        assertEquals(dueMillis - 2L * 3_600_000L, byOffset[com.example.notification.AlarmScheduler.OFFSET_ASSIGNMENT_2H]?.triggerMillis)
        assertEquals(dueMillis, byOffset[com.example.notification.AlarmScheduler.OFFSET_ASSIGNMENT_DUE]?.triggerMillis)
    }

    @Test
    fun `FreeVenuesFinder restricts to IFM, strips brackets, enforces allowlist, separates exam dates, and merges busy blocks`() {
        val finder = com.example.data.FreeVenuesFinder
        assertTrue(finder.isSupportedForUniversity("IFM"))
        assertTrue(finder.isSupportedForUniversity("Institute of Finance Management"))
        assertTrue(!finder.isSupportedForUniversity("NIT"))
        assertTrue(!finder.isSupportedForUniversity("UDSM"))

        // F/H preserved, square & round bracket capacities and asterisks stripped, aliases canonicalized
        assertEquals(listOf("F/H"), finder.normalizeRooms("F/H[150]"))
        assertEquals(listOf("120", "117"), finder.normalizeRooms("120[51], 120[26], 117 (49) *"))
        assertEquals(listOf("IFM_MK3", "IFM_MK4"), finder.normalizeRooms("IFM_MK3[24], IFM_MK4 *"))
        assertEquals(listOf("TH_A", "115"), finder.normalizeRooms("TH-A[93], Room 115, Not stated, TBA"))
        assertEquals(listOf("LAB_1"), finder.normalizeRooms("Lab-1[15] / TBA / ONLINE"))
        assertEquals(54, finder.DEFAULT_IFM_VENUES.size)
        assertEquals(6, finder.DEFAULT_IFM_VENUES.count { it.category == com.example.data.VenueCategory.LAB })

        val allowlist = listOf(
            com.example.data.AllowedVenue("F/H", com.example.data.VenueCategory.THEATRE),
            com.example.data.AllowedVenue("IFM_MK3", com.example.data.VenueCategory.HALL),
            com.example.data.AllowedVenue("IFM_MK4", com.example.data.VenueCategory.HALL),
            com.example.data.AllowedVenue("120", com.example.data.VenueCategory.ROOM),
            com.example.data.AllowedVenue("TH_A", com.example.data.VenueCategory.THEATRE)
        )
        val sessions = listOf(
            // F/H back-to-back across two streams -> merges into 09:00-13:00
            com.example.data.FreeVenueSession(
                stream = "BEF 2A", groupName = "ALL", dayOfWeek = 1,
                startTime = "09:00", endTime = "11:00", type = "Lecture",
                courseCode = "EFU 201", courseName = "Finance", room = "F/H[150]"
            ),
            com.example.data.FreeVenueSession(
                stream = "BEF 2B", groupName = "ALL", dayOfWeek = 1,
                startTime = "09:00", endTime = "11:00", type = "Lecture",
                courseCode = "EFU 201", courseName = "Finance", room = "F/H"
            ),
            com.example.data.FreeVenueSession(
                stream = "BCS 2", groupName = "ALL", dayOfWeek = 1,
                startTime = "11:00", endTime = "13:00", type = "Lecture",
                courseCode = "CSU 209", courseName = "Networks", room = "F/H"
            ),
            // IFM_MK4: ended 09:30, next at 10:00 -> at 09:45 FREE for 15m (tight!)
            com.example.data.FreeVenueSession(
                stream = "BCS 2", groupName = "ALL", dayOfWeek = 1,
                startTime = "08:00", endTime = "09:30", type = "Lecture",
                courseCode = "CSU 201", courseName = "Databases", room = "IFM_MK3, IFM_MK4 *"
            ),
            com.example.data.FreeVenueSession(
                stream = "BCS 2", groupName = "ALL", dayOfWeek = 1,
                startTime = "10:00", endTime = "12:00", type = "Lecture",
                courseCode = "CSU 204", courseName = "Algorithms", room = "IFM_MK4"
            ),
            // Bracketed Room 120 + external IAE/Utalii + inactive LAB_1 (only 120 should count!)
            com.example.data.FreeVenueSession(
                stream = "BAcc 1A", groupName = "ALL", dayOfWeek = 1,
                startTime = "12:00", endTime = "14:00", type = "Lecture",
                courseCode = "ACU 101", courseName = "Accounting",
                room = "120[51], EcLb[180], UTL_H[140], LAB 1[15]"
            ),
            // Dated Sat Dec 12 test in TH_A must NOT block Sat Dec 19
            com.example.data.FreeVenueSession(
                stream = "BAcc 1A", groupName = "ALL", dayOfWeek = 6,
                startTime = "09:00", endTime = "11:00", type = "Test",
                courseCode = "ACU_07103", courseName = "[Sat 12th Dec] DEV STUDIES",
                room = "TH-A[93]"
            ),
            // Explicit session_date on Sat Dec 19 in 120
            com.example.data.FreeVenueSession(
                stream = "BCS 3", groupName = "ALL", dayOfWeek = 6,
                startTime = "09:00", endTime = "11:00", type = "Test",
                courseCode = "CSU_08107", courseName = "[Sat 19th Dec] STRATEGY",
                room = "120[26]", sessionDate = "2026-12-19"
            )
        )
        val snapshot = com.example.data.IfmVenuesSnapshot(
            syncedAtMillis = 1_700_000_000_000L,
            releaseFingerprint = "fp-test-1",
            activeStreamCount = 4,
            venues = allowlist,
            sessions = sessions
        )

        // Non-IFM or null snapshot returns hasSnapshot = false
        val nonIfm = finder.computeFreeVenues("NIT", snapshot, "2026-12-14", 1, "09:00", "11:00")
        assertTrue(!nonIfm.hasSnapshot)
        val missingSnap = finder.computeFreeVenues("IFM", null, "2026-12-14", 1, "09:00", "11:00")
        assertTrue(!missingSnap.hasSnapshot)

        // Live exact check Monday 09:45
        val liveResult = finder.computeFreeVenues(
            university = "IFM",
            snapshot = snapshot,
            targetDateIso = "2026-12-14",
            dayOfWeek = 1,
            slotStartHHmm = "08:00",
            slotEndHHmm = "10:00",
            isLiveNow = true,
            nowMinutesOverride = 9 * 60 + 45
        )
        assertTrue(liveResult.hasSnapshot)
        assertEquals(11, liveResult.totalKnownRooms) // 5 allowlist + LAB_1..LAB_6 restored (no EcLb, UTL_H, or duplicate 120[51])
        assertTrue(liveResult.hasActiveLabs)
        assertEquals(1, liveResult.occupiedVenues.size)
        val fh = liveResult.occupiedVenues.first()
        assertEquals("F/H", fh.roomName)
        assertEquals("13:00", fh.busyUntil) // Merged 09:00-11:00 + 11:00-13:00
        assertEquals(com.example.data.VenueCategory.THEATRE, fh.category)

        val freeByName = liveResult.freeVenues.associateBy { it.roomName }
        assertEquals(15, freeByName["IFM_MK4"]?.freeForMinutes)
        assertTrue(freeByName["IFM_MK4"]?.isTightWindow == true)
        assertEquals("12:00", freeByName["120"]?.freeUntil) // Normalized from 120[51]
        assertEquals(null, freeByName["IFM_MK3"]?.freeUntil)
        assertEquals("IFM_MK4", liveResult.freeVenues.last().roomName)

        // Fixed slot 10:00-12:00 for Room 120 (next class at 12:00) must NOT be flagged tight
        val slotResult = finder.computeFreeVenues(
            university = "IFM",
            snapshot = snapshot,
            targetDateIso = "2026-12-14",
            dayOfWeek = 1,
            slotStartHHmm = "10:00",
            slotEndHHmm = "12:00",
            isLiveNow = false
        )
        val room120Slot = slotResult.freeVenues.firstOrNull { it.roomName == "120" }
        assertTrue(room120Slot != null)
        assertTrue(room120Slot?.isTightWindow == false)
        assertEquals("12:00", room120Slot?.freeUntil)

        // Sat Dec 19: 120 is occupied, TH_A (Dec 12 only) is FREE
        val sat19 = finder.computeFreeVenues(
            university = "IFM",
            snapshot = snapshot,
            targetDateIso = "2026-12-19",
            dayOfWeek = 6,
            slotStartHHmm = "09:00",
            slotEndHHmm = "11:00",
            isLiveNow = false
        )
        assertTrue(sat19.hasDatedSessionsApplied)
        assertTrue(sat19.occupiedVenues.any { it.roomName == "120" })
        assertTrue(sat19.freeVenues.any { it.roomName == "TH_A" })

        // Expired exam-only snapshot guard (all dated sessions in the past, no recurring lectures)
        val expiredSnap = snapshot.copy(
            sessions = sessions.filter { it.type == "Test" }
        )
        val dec22 = finder.computeFreeVenues(
            university = "IFM",
            snapshot = expiredSnap,
            targetDateIso = "2026-12-22",
            dayOfWeek = 2,
            slotStartHHmm = "09:00",
            slotEndHHmm = "11:00",
            isLiveNow = false
        )
        assertTrue(dec22.isScheduleExpired)
        assertTrue(dec22.freeVenues.isEmpty())
    }

    @Test
    fun `AppReleaseCatalog invite share message uses Play Store URL only without stream or PWA links`() {
        val playUrl = com.example.data.AppReleaseCatalog.PLAY_STORE_URL
        assertTrue("Play Store URL must use com.juniormassawe.timetablereminder", playUrl.contains("com.juniormassawe.timetablereminder"))

        val en = com.example.data.AppReleaseCatalog.buildInviteShareText("BEF 2A", isSw = false)
        assertTrue(en.contains(playUrl))
        org.junit.Assert.assertFalse(en.contains("BEF 2A", ignoreCase = true))
        org.junit.Assert.assertFalse(en.contains("github.io", ignoreCase = true))
        org.junit.Assert.assertFalse(en.contains("free campus venues", ignoreCase = true))

        val sw = com.example.data.AppReleaseCatalog.buildInviteShareText("BEF 2A", isSw = true)
        assertTrue(sw.contains("Kumbusho la Ratiba"))
        assertTrue(sw.contains(playUrl))
        org.junit.Assert.assertFalse(sw.contains("BEF 2A", ignoreCase = true))
        org.junit.Assert.assertFalse(sw.contains("github.io", ignoreCase = true))
        org.junit.Assert.assertFalse(sw.contains("free campus venues", ignoreCase = true))
    }

    @Test
    fun `IfmTestTimetableCatalog covers all 84 IFM Bachelor streams, decodes legends, and excludes external venues from campus occupancy`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ifmStreams = UniversityTimetablesCatalog.getPrograms(context)
            .filter { it.university == "IFM" }
            .map { it.stream }
            .distinct()
        assertEquals(84, ifmStreams.size)

        for (stream in ifmStreams) {
            val tests = com.example.data.IfmTestTimetableCatalog.getTestsForStream(context, stream)
            assertTrue("Expected official IFM tests for stream $stream", tests.isNotEmpty())
        }

        // Verify BCsec 3 Dec 15 09:00 dual elective tests and BAIT 2A Dec 17 11:30 dual tests
        val bcsec3Dec15 = com.example.data.IfmTestTimetableCatalog.getTestsForStream(context, "BCsec 3")
            .filter { it.date == "2026-12-15" && it.startTime == "09:00" }
        assertEquals(2, bcsec3Dec15.size)
        assertEquals(setOf("CYU_08105", "CYU_08106"), bcsec3Dec15.map { it.courseCode }.toSet())

        val bait2aDec17 = com.example.data.IfmTestTimetableCatalog.getTestsForStream(context, "BAIT 2A")
            .filter { it.date == "2026-12-17" && it.startTime == "11:30" }
        assertEquals(2, bait2aDec17.size)
        assertEquals(setOf("GSU_07305", "ITU_07308"), bait2aDec17.map { it.courseCode }.toSet())

        // Verify IAE/Utalii legend decoding
        val bait1aFirst = com.example.data.IfmTestTimetableCatalog.getTestsForStream(context, "BAIT 1A").first()
        assertTrue(bait1aFirst.externalVenueNotes.contains("Elimu Club (IAE)"))
        assertTrue(bait1aFirst.externalVenueNotes.contains("Kawawa (IAE)"))

        val bsp1aFirst = com.example.data.IfmTestTimetableCatalog.getTestsForStream(context, "BSc SP 1A").first()
        assertTrue(bsp1aFirst.externalVenueNotes.contains("Utalii Hall (Utalii College)"))

        // Verify campus test occupancy includes on-campus IFM halls and excludes off-campus IAE/Utalii halls
        val satDec12Occ = com.example.data.IfmTestTimetableCatalog.getCampusTestSessionsForDate(context, "2026-12-12")
        assertTrue(satDec12Occ.any { it.roomName == "F/H" && it.startTime == "09:00" })
        assertTrue(satDec12Occ.any { it.roomName == "TH_A" && it.startTime == "09:00" })
        assertTrue(satDec12Occ.none { it.roomName.equals("EcLb", true) || it.roomName.startsWith("UTL_", true) || it.roomName.equals("KW", true) })

        // FreeVenuesFinder evaluates strictly from the provided snapshot (no bundled JSON fallback)
        val snapshotFromTests = com.example.data.IfmVenuesSnapshot(
            syncedAtMillis = 1_700_000_000_000L,
            releaseFingerprint = "sat-12-fp",
            activeStreamCount = 84,
            venues = com.example.data.FreeVenuesFinder.DEFAULT_IFM_VENUES,
            sessions = satDec12Occ.map { occ ->
                com.example.data.FreeVenueSession(
                    stream = occ.stream,
                    groupName = "ALL",
                    dayOfWeek = 6,
                    startTime = occ.startTime,
                    endTime = occ.endTime,
                    type = "Test",
                    courseCode = occ.courseLabel,
                    courseName = occ.courseLabel,
                    room = occ.roomName,
                    sessionDate = "2026-12-12"
                )
            }
        )
        val venueResult = com.example.data.FreeVenuesFinder.computeFreeVenues(
            university = "IFM",
            snapshot = snapshotFromTests,
            targetDateIso = "2026-12-12",
            dayOfWeek = 6,
            slotStartHHmm = "09:00",
            slotEndHHmm = "11:00"
        )
        assertTrue(venueResult.hasDatedSessionsApplied)
        assertTrue(venueResult.occupiedVenues.any { it.roomName == "F/H" })
        assertTrue(venueResult.occupiedVenues.any { it.roomName == "TH_A" })
        assertTrue(venueResult.freeVenues.none { it.roomName.equals("EcLb", true) || it.roomName.startsWith("UTL_", true) })
    }

    @Test
    fun `Repository syncOfficialTestsForUser syncs IFM tests idempotently while preserving user assignments`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            val repo = Repository(dao, context)
            val futureManual = com.example.data.model.AssignmentEntity(
                title = "Personal Microeconomics Essay",
                courseCode = "ECU 07306",
                courseName = "Managerial Economics",
                dueDateTimeMillis = System.currentTimeMillis() + 5L * 86_400_000L,
                itemCategory = "ASSIGNMENT"
            )
            dao.insertAssignment(futureManual)

            val befTests = com.example.data.IfmTestTimetableCatalog.getTestsForStream(context, "BEF 2A")
            assertTrue(befTests.isNotEmpty())

            repo.syncOfficialTestsForUser(university = "IFM", stream = "BEF 2A", rescheduleAlarms = false)
            val afterFirst = dao.getAllAssignmentsSync()
            assertEquals(1 + befTests.size, afterFirst.size)
            assertTrue(afterFirst.any { it.title == "Personal Microeconomics Essay" && it.officialKey.isEmpty() })

            // Official test alert stages include 7d, 3d, 1d, 2h, 1h, and due
            val sampleOfficial = afterFirst.first { it.officialKey.isNotBlank() }
            val farPastNow = sampleOfficial.dueDateTimeMillis - 14L * 86_400_000L
            val triggers = AlarmScheduler.computeAssignmentReminderTriggers(sampleOfficial, farPastNow)
            assertEquals(6, triggers.size)

            // Re-sync is idempotent (no duplicates)
            repo.syncOfficialTestsForUser(university = "IFM", stream = "BEF 2A", rescheduleAlarms = false)
            assertEquals(1 + befTests.size, dao.getAllAssignmentsSync().size)

            // Switching stream to BIT 1A replaces only official tests and preserves manual assignment
            val bitTests = com.example.data.IfmTestTimetableCatalog.getTestsForStream(context, "BIT 1A")
            repo.syncOfficialTestsForUser(university = "IFM", stream = "BIT 1A", rescheduleAlarms = false)
            val afterSwitch = dao.getAllAssignmentsSync()
            assertEquals(1 + bitTests.size, afterSwitch.size)
            assertTrue(afterSwitch.any { it.title == "Personal Microeconomics Essay" && it.officialKey.isEmpty() })

            // Switching to non-IFM university clears official tests while preserving manual assignment
            repo.syncOfficialTestsForUser(university = "NIT", stream = "BAE (60)", rescheduleAlarms = false)
            val afterNonIfm = dao.getAllAssignmentsSync()
            assertEquals(1, afterNonIfm.size)
            assertEquals("Personal Microeconomics Essay", afterNonIfm.first().title)
        } finally {
            db.close()
        }
    }

    @Test
    fun `CloudTimetableRow filtering and CloudVersionInfo cache preserve remote suspension metadata`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val suspendedPlaceholder = com.example.cloud.CloudTimetableRow(
            id = 1L,
            stream = "BEF 2A",
            groupName = "ALL",
            dayOfWeek = 0,
            startTime = "00:00",
            endTime = "00:00",
            type = "Notice",
            courseCode = "SUSPENDED",
            courseName = "Temporarily paused due to technical issue",
            room = "",
            lecturer = "",
            colorHex = "#6C5CE7"
        )
        val invalidDayRow = suspendedPlaceholder.copy(dayOfWeek = 9, courseCode = "ECU 07306")
        val validRow = suspendedPlaceholder.copy(dayOfWeek = 1, courseCode = "ECU 07306", courseName = "Managerial Economics")

        assertEquals(false, suspendedPlaceholder.isUsableClassRow())
        assertEquals(false, invalidDayRow.isUsableClassRow())
        assertTrue(validRow.isUsableClassRow())

        val versionInfo = com.example.cloud.CloudVersionInfo(
            stream = "BEF 2A",
            version = 42,
            changeSummary = "Temporary IFM pause",
            minAppVersion = 1,
            latestAppVersion = 1,
            updateUrl = "",
            isSuspended = true,
            suspensionMessage = "We incurred a technical issue and temporarily paused IFM timetables.",
            officialTestsEnabled = false
        )
        com.example.cloud.CloudSyncClient.cacheVersionInfo(context, versionInfo)
        val loaded = com.example.cloud.CloudSyncClient.loadCachedVersionInfo(context)
        assertTrue(loaded != null)
        assertEquals("BEF 2A", loaded?.stream)
        assertEquals(42, loaded?.version)
        assertEquals(true, loaded?.isSuspended)
        assertEquals("We incurred a technical issue and temporarily paused IFM timetables.", loaded?.suspensionMessage)
        assertEquals(false, loaded?.officialTestsEnabled)
    }

    @Test
    fun `syncOfficialTestsForUser wipes official tests when suspended or disabled and restores when re-enabled`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            val repo = Repository(dao, context)
            val customAssignment = com.example.data.model.AssignmentEntity(
                title = "Personal Corporate Finance Draft",
                courseCode = "AFU 07301",
                courseName = "Corporate Finance",
                dueDateTimeMillis = System.currentTimeMillis() + 6L * 86_400_000L,
                itemCategory = "ASSIGNMENT"
            )
            dao.insertAssignment(customAssignment)

            val befTests = com.example.data.IfmTestTimetableCatalog.getTestsForStream(context, "BEF 2A")
            assertTrue(befTests.isNotEmpty())

            // Active state seeds official tests alongside custom assignment
            dao.saveUserProfile(
                com.example.data.model.UserProfile(
                    university = "IFM",
                    stream = "BEF 2A",
                    groupName = "G1",
                    isTimetableSuspended = false,
                    officialTestsEnabled = true
                )
            )
            repo.syncOfficialTestsForUser("IFM", "BEF 2A", rescheduleAlarms = false)
            assertEquals(1 + befTests.size, dao.getAllAssignmentsSync().size)

            // Remote timetable suspension wipes official synced tests but preserves custom assignment
            dao.saveUserProfile(
                dao.getUserProfileSync()!!.copy(
                    isTimetableSuspended = true,
                    timetableSuspensionMessage = "Technical issue pause"
                )
            )
            repo.syncOfficialTestsForUser("IFM", "BEF 2A", rescheduleAlarms = false)
            val afterSuspended = dao.getAllAssignmentsSync()
            assertEquals(1, afterSuspended.size)
            assertEquals("Personal Corporate Finance Draft", afterSuspended.first().title)

            // Even if timetable is active, officialTestsEnabled = false keeps official tests wiped
            dao.saveUserProfile(
                dao.getUserProfileSync()!!.copy(
                    isTimetableSuspended = false,
                    timetableSuspensionMessage = "",
                    officialTestsEnabled = false
                )
            )
            repo.syncOfficialTestsForUser("IFM", "BEF 2A", rescheduleAlarms = false)
            assertEquals(1, dao.getAllAssignmentsSync().size)

            // Re-enabling both flags cleanly restores official tests
            dao.saveUserProfile(
                dao.getUserProfileSync()!!.copy(
                    isTimetableSuspended = false,
                    officialTestsEnabled = true
                )
            )
            repo.syncOfficialTestsForUser("IFM", "BEF 2A", rescheduleAlarms = false)
            assertEquals(1 + befTests.size, dao.getAllAssignmentsSync().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `suspended offline state clears official timetable and IFM venue caches while keeping custom classes`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            val repo = Repository(dao, context)

            // Seed cached IFM campus venues, an official synced class, and a user custom class
            val officialClass = TimetableItem(
                stream = "OFFLINE_SUSPENDED_TEST",
                groupName = "ALL",
                dayOfWeek = 1,
                startTime = "08:00",
                endTime = "10:00",
                type = "Lecture",
                courseCode = "TST 101",
                courseName = "Cached Official Class",
                room = "TH_A",
                lecturer = "Dr. Official",
                colorHex = "#6C5CE7",
                isOfficialSynced = true
            )
            val customClass = TimetableItem(
                stream = "OFFLINE_SUSPENDED_TEST",
                groupName = "ALL",
                dayOfWeek = 2,
                startTime = "14:00",
                endTime = "16:00",
                type = "Study",
                courseCode = "MY 201",
                courseName = "Personal Revision Block",
                room = "Library",
                lecturer = "Self",
                colorHex = "#00B894",
                isOfficialSynced = false
            )
            dao.insertTimetableItems(listOf(officialClass, customClass))
            com.example.data.FreeVenuesFinder.saveCachedSnapshot(
                context,
                com.example.data.IfmVenuesSnapshot(
                    syncedAtMillis = 1_700_000_000_000L,
                    releaseFingerprint = "test-fp",
                    activeStreamCount = 1,
                    venues = com.example.data.FreeVenuesFinder.DEFAULT_IFM_VENUES,
                    sessions = listOf(
                        com.example.data.FreeVenueSession(
                            stream = officialClass.stream,
                            groupName = officialClass.groupName,
                            dayOfWeek = officialClass.dayOfWeek,
                            startTime = officialClass.startTime,
                            endTime = officialClass.endTime,
                            type = officialClass.type,
                            courseCode = officialClass.courseCode,
                            courseName = officialClass.courseName,
                            room = officialClass.room
                        )
                    )
                )
            )
            assertTrue(com.example.data.FreeVenuesFinder.loadCachedSnapshot(context) != null)

            dao.saveUserProfile(
                com.example.data.model.UserProfile(
                    university = "IFM",
                    stream = "OFFLINE_SUSPENDED_TEST",
                    groupName = "ALL",
                    isTimetableSuspended = true,
                    timetableSuspensionMessage = "Technical issue pause",
                    officialTestsEnabled = false
                )
            )

            // Running provision while suspended must wipe official items + IFM cache yet keep custom class
            repo.provisionTimetableForUser(
                stream = "OFFLINE_SUSPENDED_TEST",
                groupName = "ALL",
                accessToken = null,
                notifyOnUpdate = false
            )

            val remaining = dao.getAllTimetableItemsSync()
            assertEquals(1, remaining.size)
            assertEquals(false, remaining.first().isOfficialSynced)
            assertEquals("Personal Revision Block", remaining.first().courseName)
            assertTrue(com.example.data.FreeVenuesFinder.loadCachedSnapshot(context) == null)
        } finally {
            com.example.data.FreeVenuesFinder.clearCachedIfmTimetables(context)
            db.close()
        }
    }

    @Test
    fun `AppDatabase MIGRATION_9_10 adds suspension and officialTestsEnabled columns with safe defaults`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_9_10_test_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        try {
            val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(9) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `user_profile` (
                                    `id` INTEGER NOT NULL PRIMARY KEY,
                                    `name` TEXT NOT NULL,
                                    `email` TEXT NOT NULL,
                                    `phoneNumber` TEXT NOT NULL,
                                    `termsAcceptedAtMillis` INTEGER NOT NULL,
                                    `university` TEXT NOT NULL,
                                    `campus` TEXT NOT NULL,
                                    `course` TEXT NOT NULL,
                                    `yearLevel` INTEGER NOT NULL,
                                    `stream` TEXT NOT NULL,
                                    `groupName` TEXT NOT NULL,
                                    `authUserId` TEXT NOT NULL,
                                    `accessToken` TEXT NOT NULL,
                                    `refreshToken` TEXT NOT NULL,
                                    `role` TEXT NOT NULL,
                                    `isLoggedIn` INTEGER NOT NULL,
                                    `isOnboarded` INTEGER NOT NULL,
                                    `lastSyncedVersion` INTEGER NOT NULL,
                                    `language` TEXT NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                INSERT INTO `user_profile` (
                                    `id`, `name`, `email`, `phoneNumber`, `termsAcceptedAtMillis`,
                                    `university`, `campus`, `course`, `yearLevel`, `stream`, `groupName`,
                                    `authUserId`, `accessToken`, `refreshToken`, `role`,
                                    `isLoggedIn`, `isOnboarded`, `lastSyncedVersion`, `language`
                                ) VALUES (
                                    1, 'Amina', 'amina@example.com', '0712000000', 1000,
                                    'IFM', 'Main Campus', 'BEF', 2, 'BEF 2A', 'G1',
                                    'uid-1', 'tok', 'ref', 'student',
                                    1, 1, 7, 'en'
                                )
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqliteDb = helper.writableDatabase
            AppDatabase.MIGRATION_9_10.migrate(sqliteDb)

            sqliteDb.query(
                "SELECT name, isTimetableSuspended, timetableSuspensionMessage, officialTestsEnabled FROM user_profile WHERE id = 1"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Amina", cursor.getString(0))
                assertEquals(0, cursor.getInt(1))
                assertEquals("", cursor.getString(2))
                assertEquals(1, cursor.getInt(3))
            }
            helper.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `KIUT BCS 2_1 resolves 12 verified sessions across 6 courses and FreeVenuesFinder stays IFM-only`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val programs = UniversityTimetablesCatalog.getPrograms(context)
        val bcsProgram = programs.find { it.university == "KIUT" && it.stream == "BCS 2.1" }
        assertTrue("Expected KIUT BCS 2.1 programme in bundled catalog", bcsProgram != null)
        assertEquals("BCS", bcsProgram?.course)
        assertEquals("Bachelor of Computer Science", bcsProgram?.courseName)
        assertEquals(2, bcsProgram?.yearLevel)

        val sessions = UniversityTimetablesCatalog.getTimetableFor(context, "BCS 2.1", "ALL")
        assertEquals("Expected 12 weekly sessions for KIUT BCS 2.1", 12, sessions.size)
        val titles = sessions.map { it.courseName }.toSet()
        val expectedTitles = setOf(
            "Computer Hardware",
            "Software Engineering",
            "Object Oriented Programming C++",
            "Introduction to Scripting Concepts",
            "Database Planning, Design and Management",
            "Introduction to Linux/Unix Systems"
        )
        assertEquals(expectedTitles, titles)

        assertTrue(com.example.data.FreeVenuesFinder.isSupportedForUniversity("IFM"))
        org.junit.Assert.assertFalse(com.example.data.FreeVenuesFinder.isSupportedForUniversity("KIUT"))
        org.junit.Assert.assertFalse(com.example.data.FreeVenuesFinder.isSupportedForUniversity("UDSM"))
        org.junit.Assert.assertFalse(com.example.data.FreeVenuesFinder.isSupportedForUniversity("NIT"))
    }

    @Test
    fun `ReviewOutreachHelper builds Play Store migration templates in EN and SW`() {
        val playUrl = com.example.data.AppReleaseCatalog.PLAY_STORE_URL
        val en = com.example.cloud.ReviewOutreachHelper.buildTailoredMessage(
            template = com.example.cloud.ReviewTemplateKind.PLAY_STORE_MIGRATION_EN,
            fullName = "Amina Juma",
            university = "KIUT",
            stream = "BCS 2.1",
            monthDisplay = "December 2026"
        )
        assertTrue(en.contains("Amina"))
        assertTrue(en.contains("uninstall", ignoreCase = true))
        assertTrue(en.contains(playUrl))

        val sw = com.example.cloud.ReviewOutreachHelper.buildTailoredMessage(
            template = com.example.cloud.ReviewTemplateKind.PLAY_STORE_MIGRATION_SW,
            fullName = "Amina Juma",
            university = "KIUT",
            stream = "BCS 2.1",
            monthDisplay = "December 2026"
        )
        assertTrue(sw.contains("Amina"))
        assertTrue(sw.contains("Futa", ignoreCase = true))
        assertTrue(sw.contains(playUrl))
    }

    @Test
    fun `PlanEntitlementHelper enforces precedence, reminder window, and billingEnabled flag`() {
        val now = 1_700_000_000_000L
        val day = java.util.concurrent.TimeUnit.DAYS.toMillis(1)

        assertEquals(
            now + 40 * day,
            com.example.data.PlanEntitlementHelper.resolveGraceEndsAtMillis(
                cloudGraceEndsAtMillis = now + 40 * day,
                createdAtMillis = now - 10 * day,
                existingLocalGraceEndsAtMillis = now + 20 * day,
                nowMillis = now
            )
        )
        assertEquals(
            (now - 10 * day) + 60 * day,
            com.example.data.PlanEntitlementHelper.resolveGraceEndsAtMillis(
                cloudGraceEndsAtMillis = 0L,
                createdAtMillis = now - 10 * day,
                existingLocalGraceEndsAtMillis = now + 20 * day,
                nowMillis = now
            )
        )
        assertEquals(
            now + 20 * day,
            com.example.data.PlanEntitlementHelper.resolveGraceEndsAtMillis(
                cloudGraceEndsAtMillis = 0L,
                createdAtMillis = null,
                existingLocalGraceEndsAtMillis = now + 20 * day,
                nowMillis = now
            )
        )

        val endingSoon = com.example.data.PlanEntitlementHelper.evaluate(
            com.example.data.model.UserProfile(graceEndsAtMillis = now + 5 * day, billingEnabled = true),
            nowMillis = now
        )
        assertTrue(endingSoon.isInGracePeriod)
        assertEquals(5, endingSoon.daysRemaining)
        assertTrue(endingSoon.showEndingSoonNotice)
        assertTrue(endingSoon.isPremiumUnlocked)

        val expiredBillingOff = com.example.data.PlanEntitlementHelper.evaluate(
            com.example.data.model.UserProfile(graceEndsAtMillis = now - day, billingEnabled = false),
            nowMillis = now
        )
        assertTrue(expiredBillingOff.isGraceEnded)
        assertEquals(com.example.data.PlanTier.FREE, expiredBillingOff.tier)
        assertTrue(expiredBillingOff.isPremiumUnlocked)

        val expiredBillingOn = com.example.data.PlanEntitlementHelper.evaluate(
            com.example.data.model.UserProfile(graceEndsAtMillis = now - day, billingEnabled = true),
            nowMillis = now
        )
        assertTrue(expiredBillingOn.isGraceEnded)
        assertEquals(com.example.data.PlanTier.FREE, expiredBillingOn.tier)
        org.junit.Assert.assertFalse(expiredBillingOn.isPremiumUnlocked)

        val premium = com.example.data.PlanEntitlementHelper.evaluate(
            com.example.data.model.UserProfile(graceEndsAtMillis = now - day, planTier = "PREMIUM", billingEnabled = true),
            nowMillis = now
        )
        assertEquals(com.example.data.PlanTier.PREMIUM, premium.tier)
        assertTrue(premium.isPremiumUnlocked)
    }

    @Test
    fun `AppDatabase MIGRATION_11_12 adds grace period and billing columns with safe defaults`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_11_12_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        try {
            val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(11) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `user_profile` (
                                    `id` INTEGER NOT NULL PRIMARY KEY,
                                    `name` TEXT NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL("INSERT INTO `user_profile` (`id`, `name`) VALUES (1, 'Amina')")
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqliteDb = helper.writableDatabase
            AppDatabase.MIGRATION_11_12.migrate(sqliteDb)

            sqliteDb.query(
                "SELECT name, graceEndsAtMillis, planTier, billingEnabled FROM user_profile WHERE id = 1"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Amina", cursor.getString(0))
                assertEquals(0L, cursor.getLong(1))
                assertEquals("GRACE", cursor.getString(2))
                assertEquals(0, cursor.getInt(3))
            }
            helper.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `AppDatabase MIGRATION_12_13 adds reminder alert mode photo and custom audio label safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_12_13_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        try {
            val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(12) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `reminders` (
                                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                    `title` TEXT NOT NULL,
                                    `description` TEXT NOT NULL,
                                    `category` TEXT NOT NULL,
                                    `dueDateTimeMillis` INTEGER NOT NULL,
                                    `priority` TEXT NOT NULL,
                                    `isCompleted` INTEGER NOT NULL,
                                    `soundKey` TEXT NOT NULL,
                                    `repeatRule` TEXT NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                "INSERT INTO `reminders` (`title`,`description`,`category`,`dueDateTimeMillis`,`priority`,`isCompleted`,`soundKey`,`repeatRule`) " +
                                    "VALUES ('Revision','Ch 1','Exam',1700000000000,'HIGH',0,'sound_classic_alarm','NONE')"
                            )
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqliteDb = helper.writableDatabase
            AppDatabase.MIGRATION_12_13.migrate(sqliteDb)

            sqliteDb.query(
                "SELECT title, alertMode, customPhotoPath, customAudioLabel FROM reminders LIMIT 1"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Revision", cursor.getString(0))
                assertEquals("FULL_SCREEN", cursor.getString(1))
                assertEquals("", cursor.getString(2))
                assertEquals("", cursor.getString(3))
            }
            helper.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `ReminderMediaManager formats snooze wake time across rollover and computes safe sample size`() {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 23)
            set(java.util.Calendar.MINUTE, 55)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        assertEquals("00:00", com.example.media.ReminderMediaManager.formatSnoozeWakeTime(cal.timeInMillis, 5))
        assertEquals("00:05", com.example.media.ReminderMediaManager.formatSnoozeWakeTime(cal.timeInMillis, 10))
        assertEquals("00:10", com.example.media.ReminderMediaManager.formatSnoozeWakeTime(cal.timeInMillis, 15))

        assertEquals(1, com.example.media.ReminderMediaManager.computeInSampleSize(1200, 900, 1600))
        assertEquals(4, com.example.media.ReminderMediaManager.computeInSampleSize(6000, 4000, 1600))
    }

    @Test
    fun `ReminderItem distinguishes full-screen and pop-up alert modes`() {
        val full = com.example.data.model.ReminderItem(
            title = "Wake up",
            dueDateTimeMillis = 1000L,
            alertMode = com.example.data.model.ReminderItem.ALERT_MODE_FULL_SCREEN
        )
        val popup = com.example.data.model.ReminderItem(
            title = "Drink water",
            dueDateTimeMillis = 2000L,
            alertMode = com.example.data.model.ReminderItem.ALERT_MODE_POP_UP
        )
        assertTrue(full.isFullScreenAlert)
        org.junit.Assert.assertFalse(popup.isFullScreenAlert)
    }

    @Test
    fun `MIGRATION_13_14 creates library_documents and study_notes while preserving reminders`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("test_mig_13_14.db")
        dbFile.delete()
        try {
            val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbFile.name)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(13) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `reminders` (
                                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                    `title` TEXT NOT NULL,
                                    `description` TEXT NOT NULL,
                                    `category` TEXT NOT NULL,
                                    `dueDateTimeMillis` INTEGER NOT NULL,
                                    `priority` TEXT NOT NULL,
                                    `isCompleted` INTEGER NOT NULL,
                                    `soundKey` TEXT NOT NULL,
                                    `repeatRule` TEXT NOT NULL,
                                    `alertMode` TEXT NOT NULL,
                                    `customPhotoPath` TEXT NOT NULL,
                                    `customAudioLabel` TEXT NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                "INSERT INTO reminders (title, description, category, dueDateTimeMillis, priority, isCompleted, soundKey, repeatRule, alertMode, customPhotoPath, customAudioLabel) VALUES ('Study', '', 'Personal', 5000, 'HIGH', 0, 'sound_gentle_bell', 'NONE', 'FULL_SCREEN', '', '')"
                            )
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqliteDb = helper.writableDatabase
            AppDatabase.MIGRATION_13_14.migrate(sqliteDb)

            sqliteDb.query("SELECT title FROM reminders LIMIT 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Study", c.getString(0))
            }
            sqliteDb.execSQL(
                "INSERT INTO library_documents (id, title, description, category, courseCode, source, storagePath, localFilePath, fileSizeBytes, lastOpenedPage, lastOpenedAtMillis, isBookmarked, createdAtMillis) VALUES ('d1', 'Past Paper', '', 'EXAM', 'EFU07302', 'LOCAL', '', '/tmp/a.pdf', 1024, 2, 100, 1, 100)"
            )
            sqliteDb.query("SELECT title, lastOpenedPage FROM library_documents WHERE id = 'd1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Past Paper", c.getString(0))
                assertEquals(2, c.getInt(1))
            }
            sqliteDb.execSQL(
                "INSERT INTO study_notes (id, title, body, checklistJson, colorTag, courseCode, linkedDocId, isPinned, isDeleted, pendingSync, updatedAtMillis) VALUES ('n1', 'Summary', 'OLS notes', '[]', 'SAGE', 'EFU07302', 'd1', 1, 0, 1, 200)"
            )
            sqliteDb.query("SELECT title, colorTag FROM study_notes WHERE id = 'n1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Summary", c.getString(0))
                assertEquals("SAGE", c.getString(1))
            }
            helper.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `LibraryPdfManager validates PDF header and formats file sizes safely`() {
        val valid = "%PDF-1.7\n".toByteArray(Charsets.US_ASCII)
        val invalid = "PNG\r\n\u001a\n".toByteArray(Charsets.US_ASCII)
        val tooShort = "%PDF".toByteArray(Charsets.US_ASCII)

        assertTrue(com.example.media.LibraryPdfManager.hasPdfHeader(valid, valid.size))
        org.junit.Assert.assertFalse(com.example.media.LibraryPdfManager.hasPdfHeader(invalid, invalid.size))
        org.junit.Assert.assertFalse(com.example.media.LibraryPdfManager.hasPdfHeader(tooShort, tooShort.size))

        assertEquals("—", com.example.media.LibraryPdfManager.formatFileSize(0L))
        assertEquals("1 KB", com.example.media.LibraryPdfManager.formatFileSize(512L))
        assertEquals("2.0 MB", com.example.media.LibraryPdfManager.formatFileSize(2L * 1024L * 1024L))
        assertEquals("Lecture 03 Intro", com.example.media.LibraryPdfManager.cleanTitleFromFilename("Lecture_03_Intro.pdf"))
    }

    @Test
    fun `NoteChecklistCodec round-trips checklist items and handles malformed JSON`() {
        val items = listOf(
            com.example.data.model.NoteChecklistItem(id = "c1", text = "Revise Chapter 4", checked = true),
            com.example.data.model.NoteChecklistItem(id = "c2", text = "Practice regressions", checked = false),
            com.example.data.model.NoteChecklistItem(id = "c3", text = "   ", checked = false)
        )
        val encoded = com.example.data.model.NoteChecklistCodec.encode(items)
        val decoded = com.example.data.model.NoteChecklistCodec.decode(encoded)

        assertEquals(2, decoded.size)
        assertEquals("Revise Chapter 4", decoded[0].text)
        assertTrue(decoded[0].checked)
        assertEquals("Practice regressions", decoded[1].text)
        org.junit.Assert.assertFalse(decoded[1].checked)

        assertTrue(com.example.data.model.NoteChecklistCodec.decode("{not-json").isEmpty())
    }

    @Test
    fun `MIGRATION_14_15 creates goals, habits, habit_logs, and diary_entries tables cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("test_mig_14_15.db")
        dbFile.delete()
        try {
            val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbFile.name)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(14) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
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
                            db.execSQL(
                                "INSERT INTO study_notes VALUES ('n1', 'Existing', 'Keep me', '[]', 'DEFAULT', '', '', 0, 0, 0, 100)"
                            )
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqliteDb = helper.writableDatabase
            AppDatabase.MIGRATION_14_15.migrate(sqliteDb)

            sqliteDb.query("SELECT title FROM study_notes WHERE id = 'n1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Existing", c.getString(0))
            }
            sqliteDb.execSQL(
                "INSERT INTO personal_goals VALUES ('g1', 'GPA 4.0', '', 'ACADEMIC', 100.0, 50.0, '%', '[]', 0, 0, 0, 1, 200)"
            )
            sqliteDb.execSQL(
                "INSERT INTO habit_items VALUES ('h1', 'Read 30m', 'STUDY', '1,2,3,4,5,6,7', '07:00', 7, 0, 0, 0, 1, 200)"
            )
            sqliteDb.execSQL(
                "INSERT INTO habit_logs VALUES ('l1', 'h1', '2026-12-18', 1000, 5, 7, 0, 1, 200)"
            )
            sqliteDb.execSQL(
                "INSERT INTO diary_entries VALUES ('d1', '2026-12-18', 'Today', 'Focused day', 'GOOD', '', 1000, 1000)"
            )
            sqliteDb.query("SELECT title FROM personal_goals WHERE id = 'g1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("GPA 4.0", c.getString(0))
            }
            sqliteDb.query("SELECT title FROM diary_entries WHERE id = 'd1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Today", c.getString(0))
            }
            helper.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `PersonalGoalEntity computes progress from milestones and numeric target`() {
        val ms = listOf(
            com.example.data.model.GoalMilestone(id = "1", title = "Step 1", completed = true),
            com.example.data.model.GoalMilestone(id = "2", title = "Step 2", completed = false)
        )
        val encoded = com.example.data.model.GoalMilestoneCodec.encode(ms)
        val withMs = com.example.data.model.PersonalGoalEntity(
            title = "Pass exams",
            milestonesJson = encoded
        )
        assertEquals(0.5f, withMs.progressFraction(), 0.001f)

        val numeric = com.example.data.model.PersonalGoalEntity(
            title = "Read chapters",
            currentValue = 3.0,
            targetValue = 12.0,
            unitLabel = "ch"
        )
        assertEquals(0.25f, numeric.progressFraction(), 0.001f)
    }

    @Test
    fun `HabitStatsHelper computes streaks and learns most common completion hour`() {
        val habit = com.example.data.model.HabitItemEntity(id = "h_read", title = "Read")
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val now = sdf.parse("2026-12-18")!!.time
        val logs = listOf(
            com.example.data.model.HabitLogEntity(id = "l1", habitId = "h_read", dateKey = "2026-12-18", completedAtMillis = now, dayOfWeek = 5, hourOfDay = 20),
            com.example.data.model.HabitLogEntity(id = "l2", habitId = "h_read", dateKey = "2026-12-17", completedAtMillis = now - 86_400_000L, dayOfWeek = 4, hourOfDay = 20),
            com.example.data.model.HabitLogEntity(id = "l3", habitId = "h_read", dateKey = "2026-12-16", completedAtMillis = now - 2 * 86_400_000L, dayOfWeek = 3, hourOfDay = 8)
        )
        val stats = com.example.domain.HabitStatsHelper.computeStats(habit, logs, now)
        assertEquals(3, stats.currentStreakDays)
        assertEquals(3, stats.bestStreakDays)
        assertEquals(3, stats.last7DaysCompleted)
        assertEquals(20, stats.learnedBestHour)
    }

    @Test
    fun `DiaryLockManager hashes PIN with salt and validates format`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.security.DiaryLockManager.clearAllLockPrefs(context)

        org.junit.Assert.assertFalse(com.example.security.DiaryLockManager.isValidPinFormat("12"))
        org.junit.Assert.assertFalse(com.example.security.DiaryLockManager.isValidPinFormat("12ab"))
        assertTrue(com.example.security.DiaryLockManager.isValidPinFormat("2468"))
        assertTrue(com.example.security.DiaryLockManager.setPin(context, "2468"))
        assertTrue(com.example.security.DiaryLockManager.isPinEnabled(context))
        assertTrue(com.example.security.DiaryLockManager.verifyPin(context, "2468"))
        org.junit.Assert.assertFalse(com.example.security.DiaryLockManager.verifyPin(context, "9999"))

        com.example.security.DiaryLockManager.clearPin(context)
        org.junit.Assert.assertFalse(com.example.security.DiaryLockManager.isPinEnabled(context))
    }

    @Test
    fun `MIGRATION_15_16 creates achievement_states, xp_events, and smart_preferences while preserving diary_entries`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("migration_15_16_test.db")
        if (dbFile.exists()) dbFile.delete()
        try {
            val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbFile.absolutePath)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(15) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `diary_entries` (
                                    `id` TEXT NOT NULL PRIMARY KEY,
                                    `dateKey` TEXT NOT NULL,
                                    `title` TEXT NOT NULL,
                                    `body` TEXT NOT NULL,
                                    `moodTag` TEXT NOT NULL,
                                    `photoPath` TEXT NOT NULL,
                                    `createdAtMillis` INTEGER NOT NULL,
                                    `updatedAtMillis` INTEGER NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                "INSERT INTO diary_entries VALUES ('d_keep', '2026-12-18', 'Private', 'Only on device', 'CALM', '', 1000, 1000)"
                            )
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqliteDb = helper.writableDatabase
            AppDatabase.MIGRATION_15_16.migrate(sqliteDb)

            sqliteDb.query("SELECT title FROM diary_entries WHERE id = 'd_keep'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Private", c.getString(0))
            }
            sqliteDb.execSQL(
                "INSERT INTO achievement_states VALUES ('STREAK_7', 5000, 7, 1, 5000)"
            )
            sqliteDb.execSQL(
                "INSERT INTO xp_events VALUES ('badge_STREAK_7', 'BADGE', 'STREAK_7', 120, '2026-12-18', 5000, 1)"
            )
            sqliteDb.execSQL(
                "INSERT INTO smart_preferences VALUES (1, 1, 7, 20, 22, 6, '{}', '', '')"
            )
            sqliteDb.query("SELECT badgeId FROM achievement_states WHERE badgeId = 'STREAK_7'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("STREAK_7", c.getString(0))
            }
            sqliteDb.query("SELECT xpAmount FROM xp_events WHERE id = 'badge_STREAK_7'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(120, c.getInt(0))
            }
            sqliteDb.query("SELECT smartNotificationsEnabled FROM smart_preferences WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
            }
            helper.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `SmartCompanionEngine finds free study windows, learns peak hour, and honors dismissed cooldowns`() {
        val mondayClasses = listOf(
            TimetableItem(id = 1L, stream = "BEF 2A", groupName = "ALL", dayOfWeek = 1, startTime = "08:00", endTime = "10:00", type = "Lecture", courseCode = "C1", courseName = "Macroeconomics", room = "TH_A", lecturer = "Dr. A"),
            TimetableItem(id = 2L, stream = "BEF 2A", groupName = "ALL", dayOfWeek = 1, startTime = "12:00", endTime = "14:00", type = "Lecture", courseCode = "C2", courseName = "Econometrics", room = "TH_B", lecturer = "Dr. B")
        )
        val windows = com.example.domain.SmartCompanionEngine.findFreeStudyWindows(mondayClasses, currentMinutes = 8 * 60)
        assertTrue(windows.any { it.startTime == "10:00" && it.endTime == "12:00" && it.durationMinutes == 120 })
        assertTrue(windows.any { it.startTime == "14:00" && it.endTime == "20:00" && it.durationMinutes == 360 })

        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 14, 15, 0, 0) // Monday 15:00
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val focusSessions = listOf(
            com.example.data.model.FocusSessionEntity(durationMinutes = 25, completedAtMillis = cal.timeInMillis),
            com.example.data.model.FocusSessionEntity(durationMinutes = 50, completedAtMillis = cal.timeInMillis)
        )
        assertEquals(15, com.example.domain.SmartCompanionEngine.learnPeakProductivityHour(focusSessions, emptyList(), emptyList()))

        val cooled = com.example.domain.SmartCompanionEngine.buildSnapshot(
            allTimetables = mondayClasses,
            assignments = emptyList(),
            habits = emptyList(),
            habitLogs = emptyList(),
            goals = emptyList(),
            focusSessions = focusSessions,
            routineLogs = emptyList(),
            dismissedCooldowns = mapOf("study_window_10:00" to cal.timeInMillis + 3_600_000L),
            nowMillis = cal.timeInMillis - 6 * 3_600_000L // 09:00 Monday
        )
        org.junit.Assert.assertFalse(cooled.suggestions.any { it.id == "study_window_10:00" })
    }

    @Test
    fun `SmartCompanionEngine handles overnight quiet hours accurately`() {
        assertTrue(com.example.domain.SmartCompanionEngine.isQuietHour(22, quietStart = 22, quietEnd = 6))
        assertTrue(com.example.domain.SmartCompanionEngine.isQuietHour(2, quietStart = 22, quietEnd = 6))
        assertTrue(com.example.domain.SmartCompanionEngine.isQuietHour(5, quietStart = 22, quietEnd = 6))
        org.junit.Assert.assertFalse(com.example.domain.SmartCompanionEngine.isQuietHour(6, quietStart = 22, quietEnd = 6))
        org.junit.Assert.assertFalse(com.example.domain.SmartCompanionEngine.isQuietHour(14, quietStart = 22, quietEnd = 6))
        org.junit.Assert.assertFalse(com.example.domain.SmartCompanionEngine.isQuietHour(21, quietStart = 22, quietEnd = 6))
    }

    @Test
    fun `AchievementEngine computes XP, rank tiers, and unlocks streak-freeze badges`() {
        val streak = com.example.data.AppStreakState(
            currentStreak = 14,
            bestStreak = 14,
            totalVisitDays = 14,
            freezeCount = 1
        )
        val focus = listOf(
            com.example.data.model.FocusSessionEntity(durationMinutes = 70, completedAtMillis = System.currentTimeMillis())
        )
        val overview = com.example.domain.AchievementEngine.evaluate(
            streak = streak,
            focusSessions = focus,
            habitLogs = emptyList(),
            goals = listOf(com.example.data.model.PersonalGoalEntity(title = "Ship app", isCompleted = true)),
            notes = emptyList(),
            libraryDocs = emptyList(),
            storedStates = emptyMap(),
            bonusXpEventsTotal = 0
        )
        val streak7 = overview.badges.first { it.definition.id == "STREAK_7" }
        val streak14 = overview.badges.first { it.definition.id == "STREAK_14" }
        val goalBadge = overview.badges.first { it.definition.id == "GOAL_FINISHER" }
        assertTrue(streak7.isUnlocked && streak7.definition.grantsFreezeBonus)
        assertTrue(streak14.isUnlocked && streak14.definition.grantsFreezeBonus)
        assertTrue(goalBadge.isUnlocked)
        assertTrue(overview.totalXp >= 600)
        assertEquals("Scholar", overview.rank.nameEn)
    }

    @Test
    fun `LibraryOrganizationHelper groups course modules and separates personal PDFs`() {
        val timetable = listOf(
            TimetableItem(
                id = 1L,
                stream = "BEF 2A",
                groupName = "ALL",
                dayOfWeek = 1,
                startTime = "08:00",
                endTime = "10:00",
                type = "Lecture",
                courseCode = "efu 07301",
                courseName = "Microeconomics II",
                room = "TH_A",
                lecturer = "Dr. A"
            )
        )
        val moduleDoc = com.example.data.model.LibraryDocumentEntity(
            id = "doc_mod_1",
            title = "Microeconomics Past Paper",
            category = com.example.data.model.LibraryDocumentEntity.CATEGORY_EXAM,
            courseCode = "EFU  07301",
            source = com.example.data.model.LibraryDocumentEntity.SOURCE_LOCAL
        )
        val extraModuleDoc = com.example.data.model.LibraryDocumentEntity(
            id = "doc_mod_2",
            title = "Econometrics Assignment",
            category = com.example.data.model.LibraryDocumentEntity.CATEGORY_ASSIGNMENT,
            courseCode = "afu 07305",
            source = com.example.data.model.LibraryDocumentEntity.SOURCE_ADMIN
        )
        val personalDoc = com.example.data.model.LibraryDocumentEntity(
            id = "doc_personal_1",
            title = "Scholarship Handbook",
            category = com.example.data.model.LibraryDocumentEntity.CATEGORY_GUIDE,
            courseCode = "",
            source = com.example.data.model.LibraryDocumentEntity.SOURCE_LOCAL
        )
        val allDocs = listOf(moduleDoc, extraModuleDoc, personalDoc)

        val modules = com.example.ui.screens.LibraryOrganizationHelper.extractModuleCodes(
            timetables = timetable,
            localDocs = allDocs,
            cloudDocs = emptyList()
        )
        assertEquals(listOf("EFU 07301", "AFU 07305"), modules)

        val allModuleDocs = com.example.ui.screens.LibraryOrganizationHelper.filterModuleDocs(
            localDocs = allDocs,
            selectedModule = com.example.ui.screens.LibraryOrganizationHelper.ALL_MODULES,
            selectedCategory = "ALL",
            query = ""
        )
        assertEquals(listOf("doc_mod_1", "doc_mod_2"), allModuleDocs.map { it.id })

        val filteredByModuleAndCat = com.example.ui.screens.LibraryOrganizationHelper.filterModuleDocs(
            localDocs = allDocs,
            selectedModule = "efu 07301",
            selectedCategory = com.example.data.model.LibraryDocumentEntity.CATEGORY_EXAM,
            query = "past"
        )
        assertEquals(listOf("doc_mod_1"), filteredByModuleAndCat.map { it.id })

        val personalOnly = com.example.ui.screens.LibraryOrganizationHelper.filterPersonalDocs(
            localDocs = allDocs,
            selectedCategory = "ALL",
            query = ""
        )
        assertEquals(listOf("doc_personal_1"), personalOnly.map { it.id })
    }

    @Test
    fun `AppDao updateLibraryDocumentMetadata moves PDF between Course Modules and Personal Library`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            val original = com.example.data.model.LibraryDocumentEntity(
                id = "move_doc_1",
                title = "Lecture 1 Slides",
                category = com.example.data.model.LibraryDocumentEntity.CATEGORY_NOTES,
                courseCode = "EFU 07301",
                source = com.example.data.model.LibraryDocumentEntity.SOURCE_LOCAL
            )
            dao.upsertLibraryDocument(original)

            // Move to Personal Library by clearing courseCode
            dao.updateLibraryDocumentMetadata(
                id = original.id,
                title = "Personal Reading Copy",
                category = com.example.data.model.LibraryDocumentEntity.CATEGORY_BOOK,
                courseCode = ""
            )
            val movedToPersonal = dao.getAllLibraryDocuments().first().first { it.id == original.id }
            assertEquals("Personal Reading Copy", movedToPersonal.title)
            assertEquals(com.example.data.model.LibraryDocumentEntity.CATEGORY_BOOK, movedToPersonal.category)
            assertEquals("", movedToPersonal.courseCode)

            // Move back to a Course Module
            dao.updateLibraryDocumentMetadata(
                id = original.id,
                title = "AFU Exam Prep",
                category = com.example.data.model.LibraryDocumentEntity.CATEGORY_EXAM,
                courseCode = "AFU 07305"
            )
            val movedToModule = dao.getAllLibraryDocuments().first().first { it.id == original.id }
            assertEquals("AFU Exam Prep", movedToModule.title)
            assertEquals(com.example.data.model.LibraryDocumentEntity.CATEGORY_EXAM, movedToModule.category)
            assertEquals("AFU 07305", movedToModule.courseCode)
        } finally {
            db.close()
        }
    }

    @Test
    fun `isExpiredExamSession hides past dated exams and preserves today, future, and lectures`() {
        val today = java.util.Calendar.getInstance().apply {
            clear()
            set(2026, java.util.Calendar.DECEMBER, 19)
        }
        val pastExam = TimetableItem(
            stream = "BEF 2A",
            groupName = "ALL",
            dayOfWeek = 6,
            startTime = "09:00",
            endTime = "11:00",
            type = "Test",
            courseCode = "GSU 07301",
            courseName = "[Sat 12th Dec] DEVELOPMENT STUDIES",
            room = "Hall A",
            lecturer = "TBA"
        )
        val todayExam = pastExam.copy(courseName = "[Sat 19th Dec] MICROECONOMICS II")
        val futureExam = pastExam.copy(courseName = "[Mon 4th Jan] ECONOMETRICS")
        val regularLecture = pastExam.copy(type = "Lecture", courseName = "[Sat 12th Dec] REVIEW LECTURE")

        assertTrue(com.example.data.ScheduleStateHelper.isExpiredExamSession(pastExam, today))
        assertTrue(!com.example.data.ScheduleStateHelper.isExpiredExamSession(todayExam, today))
        assertTrue(!com.example.data.ScheduleStateHelper.isExpiredExamSession(futureExam, today))
        assertTrue(!com.example.data.ScheduleStateHelper.isExpiredExamSession(regularLecture, today))

        val filtered = com.example.data.ScheduleStateHelper.filterUpcomingTimetables(
            listOf(pastExam, todayExam, futureExam, regularLecture),
            today
        )
        assertEquals(3, filtered.size)
        assertTrue(filtered.none { it.courseName.contains("DEVELOPMENT STUDIES") })
    }

    @Test
    fun `LibraryOrganizationHelper formats module labels with subject name and falls back to code`() {
        val items = listOf(
            TimetableItem(
                stream = "BEF 2A",
                groupName = "ALL",
                dayOfWeek = 1,
                startTime = "08:00",
                endTime = "10:00",
                type = "Lecture",
                courseCode = "EFU 07301",
                courseName = "[Mon 14th Dec] Microeconomics II",
                room = "TH_C",
                lecturer = "Dr. A"
            ),
            TimetableItem(
                stream = "BEF 2A",
                groupName = "ALL",
                dayOfWeek = 2,
                startTime = "10:00",
                endTime = "12:00",
                type = "Lecture",
                courseCode = "AFU 07305",
                courseName = "AFU 07305",
                room = "TH_A",
                lecturer = "Dr. B"
            )
        )
        val map = com.example.ui.screens.LibraryOrganizationHelper.buildSubjectNameMap(items)
        assertEquals(
            "EFU 07301 • Microeconomics II",
            com.example.ui.screens.LibraryOrganizationHelper.formatModuleLabel("efu  07301", map)
        )
        assertEquals(
            "AFU 07305",
            com.example.ui.screens.LibraryOrganizationHelper.formatModuleLabel("AFU 07305", map)
        )
        assertEquals(
            "CS 101",
            com.example.ui.screens.LibraryOrganizationHelper.formatModuleLabel("CS 101", map)
        )
    }

    @Test
    fun `DailyWelcomePrefs shows once per calendar day`() {
        assertTrue(com.example.ui.components.DailyWelcomePrefs.shouldShowForDate("", "2026-12-19"))
        assertTrue(!com.example.ui.components.DailyWelcomePrefs.shouldShowForDate("2026-12-19", "2026-12-19"))
        assertTrue(com.example.ui.components.DailyWelcomePrefs.shouldShowForDate("2026-12-18", "2026-12-19"))
    }

    @Test
    fun `MarkdownLiteHelper handles snippets word count csv and formatting`() {
        assertEquals(0, com.example.domain.MarkdownLiteHelper.countWords("   "))
        assertEquals(4, com.example.domain.MarkdownLiteHelper.countWords("# Hello **world** today 1"))

        assertEquals(
            "Intro\n- Item",
            com.example.domain.MarkdownLiteHelper.appendSnippet("Intro", "- Item")
        )
        assertEquals(
            "Intro **bold**",
            com.example.domain.MarkdownLiteHelper.appendSnippet("Intro", "**bold**")
        )

        val csv = com.example.domain.MarkdownLiteHelper.encodeCsv(listOf("exam", " formula ", "exam", "a,b"))
        assertEquals(listOf("exam", "formula", "ab"), com.example.domain.MarkdownLiteHelper.parseCsv(csv))

        val rendered = com.example.domain.MarkdownLiteHelper.toAnnotatedString(
            "# Title\n- **Bold** and *italic* with `code`\n> Quote",
            androidx.compose.ui.graphics.Color.Blue,
            androidx.compose.ui.graphics.Color.Gray
        )
        assertTrue(rendered.text.contains("Title"))
        assertTrue(rendered.text.contains("• Bold and italic with code"))
        assertTrue(rendered.text.contains("│ Quote"))
    }

    @Test
    fun `LocalMediaStore JSON codecs roundtrip photos and attachments safely`() {
        val encodedPhotos = com.example.media.LocalMediaStore.encodeStringList(listOf("/a.jpg", "/b.jpg", "/a.jpg"))
        assertEquals(
            listOf("/legacy.jpg", "/a.jpg", "/b.jpg"),
            com.example.media.LocalMediaStore.decodeStringList(encodedPhotos, legacySingle = "/legacy.jpg")
        )

        val refs = listOf(
            com.example.media.LocalAttachmentRef(path = "/files/notes.pdf", displayName = "notes.pdf", mimeType = "application/pdf"),
            com.example.media.LocalAttachmentRef(path = "/files/notes.pdf", displayName = "dup.pdf", mimeType = "application/pdf"),
            com.example.media.LocalAttachmentRef(path = "/files/slides.pptx", displayName = "slides.pptx", mimeType = "application/vnd.ms-powerpoint")
        )
        val encodedAtt = com.example.media.LocalMediaStore.encodeAttachments(refs)
        val decodedAtt = com.example.media.LocalMediaStore.decodeAttachments(encodedAtt)
        assertEquals(2, decodedAtt.size)
        assertEquals("notes.pdf", decodedAtt[0].displayName)
        assertEquals("application/pdf", decodedAtt[0].mimeType)
        assertEquals("slides.pptx", decodedAtt[1].displayName)
    }

    @Test
    fun `Room persists v17 Diary and StudyNote metadata fields cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            val diary = com.example.data.model.DiaryEntryEntity(
                id = "d_v17",
                dateKey = "2026-12-19",
                title = "Great Study Day",
                body = "# Morning\nFocused well",
                isFavorite = true,
                isPrivate = true,
                templateType = com.example.data.model.DiaryEntryEntity.TEMPLATE_MORNING,
                photoPathsJson = "[\"/p1.jpg\"]",
                attachmentPathsJson = "[{\"path\":\"/a.pdf\",\"name\":\"a.pdf\",\"mime\":\"application/pdf\"}]",
                linkedNoteIdsCsv = "n_v17"
            )
            dao.upsertDiaryEntry(diary)
            val loadedDiary = dao.getDiaryEntryById("d_v17")
            assertEquals(true, loadedDiary?.isFavorite)
            assertEquals(true, loadedDiary?.isPrivate)
            assertEquals("n_v17", loadedDiary?.linkedNoteIdsCsv)

            val note = com.example.data.model.StudyNoteEntity(
                id = "n_v17",
                title = "Calculus Summary",
                categoryType = com.example.data.model.StudyNoteEntity.CATEGORY_PERSONAL,
                notebookName = "Ideas",
                tagsCsv = "exam,calculus",
                isFavorite = true,
                templateType = com.example.data.model.StudyNoteEntity.TEMPLATE_CORNELL,
                linkedDiaryEntryIdsCsv = "d_v17",
                lastAccessedAtMillis = 123456L
            )
            dao.upsertStudyNote(note)
            val loadedNote = dao.getStudyNoteById("n_v17")
            assertEquals("Ideas", loadedNote?.notebookName)
            assertEquals("exam,calculus", loadedNote?.tagsCsv)
            assertEquals(true, loadedNote?.isFavorite)
            assertEquals("d_v17", loadedNote?.linkedDiaryEntryIdsCsv)
            assertEquals(123456L, loadedNote?.lastAccessedAtMillis)
        } finally {
            db.close()
        }
    }

    @Test
    fun `SessionPrefs caches signed in state accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.ui.SessionPrefs.setLoggedIn(context, false)
        assertTrue(!com.example.ui.SessionPrefs.isLoggedIn(context))
        com.example.ui.SessionPrefs.setLoggedIn(context, true)
        assertTrue(com.example.ui.SessionPrefs.isLoggedIn(context))
        com.example.ui.SessionPrefs.setLoggedIn(context, false)
        assertTrue(!com.example.ui.SessionPrefs.isLoggedIn(context))
    }

    @Test
    fun `CatalogLookupHelper builds full-name options and matches 10MB submission limit`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val programs = UniversityTimetablesCatalog.getPrograms(context)
        val entries = UniversityTimetablesCatalog.getAllEntries(context)

        val uniOptions = com.example.ui.components.CatalogLookupHelper.buildUniversityOptions(programs, includeAll = true)
        assertEquals(15, uniOptions.size) // ALL + 14 universities
        assertTrue(uniOptions.any { it.value == "IFM" && it.title.contains("Institute of Finance Management") })
        assertTrue(uniOptions.any { it.value == "UDOM" && it.title.contains("Dodoma") })

        val ifmCourses = com.example.ui.components.CatalogLookupHelper.buildCourseOptions(programs, "IFM", includeAll = false)
        assertTrue("IFM should expose more than 3 courses in picker", ifmCourses.size > 3)
        assertTrue(ifmCourses.any { it.value == "BEF" && it.title.contains("—") })

        val allModules = com.example.ui.components.CatalogLookupHelper.buildModuleOptions(
            programs = programs,
            catalogEntries = entries,
            extraCodes = listOf("CUSTOM101"),
            selectedUniversity = "ALL",
            selectedCourse = "ALL",
            selectedYear = 0,
            includeAll = false
        )
        assertTrue("All catalog modules should be browsable", allModules.size > 50)
        assertTrue(allModules.any { it.value == "CUSTOM101" })
        assertTrue(allModules.any { it.subtitle.isNotBlank() && it.title.contains("—") })

        assertEquals(
            10L * 1024L * 1024L,
            com.example.cloud.LibrarySubmissionsCloudSync.MAX_SUBMISSION_BYTES
        )
        assertEquals(
            com.example.media.LibraryPdfManager.MAX_SUBMISSION_PDF_BYTES,
            com.example.cloud.LibrarySubmissionsCloudSync.MAX_SUBMISSION_BYTES
        )
    }

    @Test
    fun `AppCryptoHelper and EncryptedTokenStore protect tokens and keep SQLite columns empty`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.security.EncryptedTokenStore.clear(context)

        val secretPayload = "sensitive-diary-bytes".toByteArray(Charsets.UTF_8)
        val encrypted = com.example.security.AppCryptoHelper.encryptBytes(secretPayload)
        assertTrue(com.example.security.AppCryptoHelper.isEncryptedBytes(encrypted))
        assertEquals(
            "sensitive-diary-bytes",
            String(com.example.security.AppCryptoHelper.decryptBytes(encrypted), Charsets.UTF_8)
        )
        // Legacy plaintext bytes pass through untouched
        assertEquals(
            "plain",
            String(com.example.security.AppCryptoHelper.decryptBytes("plain".toByteArray()), Charsets.UTF_8)
        )

        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.appDao()
            val repo = Repository(dao, context)
            repo.saveUserProfile(
                com.example.data.model.UserProfile(
                    name = "Student",
                    isLoggedIn = true,
                    accessToken = "jwt-access-123",
                    refreshToken = "jwt-refresh-456"
                )
            )
            // SQLite table must NOT contain plaintext bearer tokens
            val rawDbRow = dao.getUserProfileSync()
            assertEquals("", rawDbRow?.accessToken)
            assertEquals("", rawDbRow?.refreshToken)

            // Repository hydrates tokens cleanly in memory
            val hydrated = repo.getUserProfileSync()
            assertEquals("jwt-access-123", hydrated?.accessToken)
            assertEquals("jwt-refresh-456", hydrated?.refreshToken)

            // Signing out clears EncryptedTokenStore completely
            repo.signOut()
            assertEquals("", com.example.security.EncryptedTokenStore.getAccessToken(context))
            assertEquals("", com.example.security.EncryptedTokenStore.getRefreshToken(context))
        } finally {
            db.close()
        }
    }

    @Test
    fun `DiaryLockManager uses PBKDF2 hashing and enforces brute-force lockout`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.security.DiaryLockManager.clearAllLockPrefs(context)

        val hash = com.example.security.DiaryLockManager.hashPinHex("1357", ByteArray(16) { 7 })
        assertTrue(hash.startsWith("v2$120000$"))

        assertTrue(com.example.security.DiaryLockManager.setPin(context, "1357"))
        val t0 = 1_000_000L
        for (attempt in 1..4) {
            val fail = com.example.security.DiaryLockManager.verifyPinDetailed(context, "0000", nowMillis = t0)
            assertTrue(!fail.success && !fail.isLockedOut)
            assertEquals(5 - attempt, fail.remainingAttemptsBeforeLockout)
        }
        val fifthFail = com.example.security.DiaryLockManager.verifyPinDetailed(context, "0000", nowMillis = t0)
        assertTrue(!fifthFail.success && fifthFail.isLockedOut && fifthFail.lockoutSecondsRemaining == 30)

        // Even the correct PIN is blocked during the 30s lockout window
        val duringLock = com.example.security.DiaryLockManager.verifyPinDetailed(context, "1357", nowMillis = t0 + 10_000L)
        assertTrue(!duringLock.success && duringLock.isLockedOut)

        // Unlocks after lockout expires
        val afterLock = com.example.security.DiaryLockManager.verifyPinDetailed(context, "1357", nowMillis = t0 + 31_000L)
        assertTrue(afterLock.success && !afterLock.isLockedOut)

        com.example.security.DiaryLockManager.clearAllLockPrefs(context)
    }

    @Test
    fun `home urgent exam and assignment banners appear only inside 3-day window and hide when finished`() {
        val now = 1_700_000_000_000L
        val hourMs = 3_600_000L
        val dayMs = 24L * hourMs

        val ongoingTodayExam = com.example.data.model.AssignmentEntity(
            id = 1L,
            title = "Econometrics (Test)",
            courseCode = "EFU 07302",
            courseName = "Econometrics I",
            dueDateTimeMillis = now - hourMs, // started 1h ago
            notes = "Time: 09:00 – 11:00",  // ends in 1h
            itemCategory = "CAT",
            officialKey = "official_econ"
        )
        val finishedTodayExam = ongoingTodayExam.copy(
            id = 2L,
            title = "Finished Test",
            dueDateTimeMillis = now - 3L * hourMs, // ended 1h ago
            officialKey = "official_fin"
        )
        val distantExam = ongoingTodayExam.copy(
            id = 3L,
            title = "Far Exam",
            dueDateTimeMillis = now + 5L * dayMs, // outside 3-day window
            officialKey = "official_far"
        )
        val urgentAssignment = com.example.data.model.AssignmentEntity(
            id = 4L,
            title = "OLS Problem Set",
            courseCode = "EFU 07302",
            courseName = "Econometrics I",
            dueDateTimeMillis = now + 2L * dayMs, // inside 3-day window
            itemCategory = "ASSIGNMENT"
        )
        val distantAssignment = urgentAssignment.copy(
            id = 5L,
            title = "Term Paper",
            dueDateTimeMillis = now + 4L * dayMs // outside 3-day window
        )
        val completedAssignment = urgentAssignment.copy(
            id = 6L,
            title = "Done HW",
            isCompleted = true
        )

        val allItems = listOf(
            ongoingTodayExam,
            finishedTodayExam,
            distantExam,
            urgentAssignment,
            distantAssignment,
            completedAssignment
        )

        val urgentExams = ScheduleStateHelper.filterUrgentUpcomingExams(allItems, nowMillis = now)
        assertEquals(listOf(1L), urgentExams.map { it.id })

        // Once today's 2-hour exam ends (at now + 2h), the exam card disappears completely
        val afterExamEnds = ScheduleStateHelper.filterUrgentUpcomingExams(allItems, nowMillis = now + 2L * hourMs)
        assertTrue(afterExamEnds.isEmpty())

        val urgentAssignments = ScheduleStateHelper.filterUrgentUpcomingAssignments(allItems, nowMillis = now)
        assertEquals(listOf(4L), urgentAssignments.map { it.id })
    }

    @Test
    fun `weekly check-in triggers on sunday and catches up on monday only if unseen`() {
        val sundayMorning = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 20, 9, 30, 0) // Sunday
        }
        val sundayEarly = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 20, 7, 15, 0) // Sunday before 9 AM
        }
        val mondayMorning = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 21, 8, 0, 0) // Monday
        }
        val tuesdayMorning = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 22, 8, 0, 0) // Tuesday
        }

        val sunKey = com.example.data.UserExperiencePrefs.sundayAnchoredWeekKey(sundayMorning)
        val monKey = com.example.data.UserExperiencePrefs.sundayAnchoredWeekKey(mondayMorning)
        assertEquals(sunKey, monKey)

        assertTrue(com.example.data.UserExperiencePrefs.shouldShowWeeklyCheckIn(sundayMorning, ""))
        assertTrue(com.example.data.UserExperiencePrefs.shouldShowWeeklyCheckIn(mondayMorning, ""))
        org.junit.Assert.assertFalse(com.example.data.UserExperiencePrefs.shouldShowWeeklyCheckIn(mondayMorning, sunKey))
        org.junit.Assert.assertFalse(com.example.data.UserExperiencePrefs.shouldShowWeeklyCheckIn(tuesdayMorning, ""))

        org.junit.Assert.assertFalse(com.example.data.UserExperiencePrefs.shouldSendWeeklyNotification(sundayEarly, ""))
        assertTrue(com.example.data.UserExperiencePrefs.shouldSendWeeklyNotification(sundayMorning, ""))
        org.junit.Assert.assertFalse(com.example.data.UserExperiencePrefs.shouldSendWeeklyNotification(sundayMorning, sunKey))
    }

    @Test
    fun `focus early stop logs elapsed minutes when 1 minute or more has passed`() {
        val underOneMin = com.example.data.UserExperiencePrefs.computeElapsedFocusMinutes(
            durationMinutes = 25,
            remainingSeconds = 24 * 60 + 20, // 40s elapsed
            isRunning = false,
            endEpochMillis = 0L
        )
        assertEquals(0, underOneMin)

        val sevenMin = com.example.data.UserExperiencePrefs.computeElapsedFocusMinutes(
            durationMinutes = 25,
            remainingSeconds = 18 * 60,
            isRunning = false,
            endEpochMillis = 0L
        )
        assertEquals(7, sevenMin)

        val earlyLabel = com.example.data.UserExperiencePrefs.formatFocusModeLabel("25m Pomodoro", endedEarly = true)
        assertTrue(com.example.data.UserExperiencePrefs.isEndedEarlyFocusLabel(earlyLabel))
        val doneLabel = com.example.data.UserExperiencePrefs.formatFocusModeLabel(earlyLabel, endedEarly = false)
        org.junit.Assert.assertFalse(com.example.data.UserExperiencePrefs.isEndedEarlyFocusLabel(doneLabel))
    }

    @Test
    fun `diary live visual transformation hides bold italic underline codes with safe offset mapping`() {
        val raw = "Today **won** *calmly* __always__!"
        val tf = com.example.domain.MarkdownLiteHelper.liveVisualTransformation(
            accentColor = androidx.compose.ui.graphics.Color.Blue,
            mutedColor = androidx.compose.ui.graphics.Color.Gray
        )
        val result = tf.filter(androidx.compose.ui.text.AnnotatedString(raw))
        assertEquals("Today won calmly always!", result.text.text)

        // Verify OffsetMapping stays strictly in bounds and monotonic across every index
        var prevTrans = -1
        for (i in 0..raw.length) {
            val t = result.offsetMapping.originalToTransformed(i)
            assertTrue("origToTrans($i)=$t out of range", t in 0..result.text.text.length)
            assertTrue("origToTrans not monotonic at $i", t >= prevTrans)
            prevTrans = t
        }
        var prevOrig = -1
        for (j in 0..result.text.text.length) {
            val o = result.offsetMapping.transformedToOriginal(j)
            assertTrue("transToOrig($j)=$o out of range", o in 0..raw.length)
            assertTrue("transToOrig not monotonic at $j", o >= prevOrig)
            prevOrig = o
        }

        // Verify underline toggle wraps and unwraps selection
        val initial = androidx.compose.ui.text.input.TextFieldValue(
            text = "Hello world",
            selection = androidx.compose.ui.text.TextRange(6, 11)
        )
        val wrapped = com.example.domain.MarkdownLiteHelper.applyInlineFormat(initial, "__", "underline")
        assertEquals("Hello __world__", wrapped.text)
        val unwrapped = com.example.domain.MarkdownLiteHelper.applyInlineFormat(wrapped, "__", "underline")
        assertEquals("Hello world", unwrapped.text)
    }

    @Test
    fun `theme catalog resolves all 10 themes in light and dark modes with safe contrast and glass toggle`() {
        val presets = com.example.ui.theme.AppThemeCatalog.allPresets
        assertEquals(10, presets.size)
        assertTrue(com.example.ui.theme.AppThemeCatalog.presetsForGroup(com.example.ui.theme.ThemeGroup.SUBTLE).isNotEmpty())
        assertTrue(com.example.ui.theme.AppThemeCatalog.presetsForGroup(com.example.ui.theme.ThemeGroup.GRADIENT).isNotEmpty())
        assertTrue(com.example.ui.theme.AppThemeCatalog.presetsForGroup(com.example.ui.theme.ThemeGroup.PREMIUM).isNotEmpty())

        presets.forEach { preset ->
            listOf(true, false).forEach { isDark ->
                val glass = com.example.ui.theme.AppThemeCatalog.resolvePalette(
                    selectedThemeId = preset.id,
                    category = com.example.ui.theme.TimeCategory.MORNING,
                    isDark = isDark,
                    isGlassMode = true,
                    legacyStyle = preset.baseStyle
                )
                val solid = com.example.ui.theme.AppThemeCatalog.resolvePalette(
                    selectedThemeId = preset.id,
                    category = com.example.ui.theme.TimeCategory.MORNING,
                    isDark = isDark,
                    isGlassMode = false,
                    legacyStyle = preset.baseStyle
                )
                assertTrue(glass.isGlassMode)
                org.junit.Assert.assertFalse(solid.isGlassMode)
                assertEquals(preset.id, glass.activeThemeId)
                assertTrue(
                    "Glass card should be translucent for ${preset.id} dark=$isDark",
                    glass.cardBackground.alpha < solid.cardBackground.alpha
                )
                assertEquals(1f, solid.cardBackground.alpha, 0.001f)
            }
        }

        // Bright gold dark-mode primary must receive dark foreground ink (not unreadable white)
        val blackGoldDark = com.example.ui.theme.AppThemeCatalog.resolvePalette(
            selectedThemeId = com.example.ui.theme.AppThemeCatalog.KEY_BLACK_GOLD,
            category = com.example.ui.theme.TimeCategory.NIGHT,
            isDark = true,
            isGlassMode = true,
            legacyStyle = com.example.ui.theme.ThemeStyle.GENTS
        )
        assertTrue(blackGoldDark.onPrimary != androidx.compose.ui.graphics.Color.White)
    }

    @Test
    fun `all themes use opaque primaryContainer borderless light cards and higher dock opacity`() {
        com.example.ui.theme.AppThemeCatalog.allPresets.forEach { preset ->
            listOf(true, false).forEach { isDark ->
                val p = com.example.ui.theme.AppThemeCatalog.resolvePalette(
                    selectedThemeId = preset.id,
                    category = com.example.ui.theme.TimeCategory.AFTERNOON,
                    isDark = isDark,
                    isGlassMode = true,
                    legacyStyle = preset.baseStyle
                )
                assertEquals("primaryContainer must be opaque for ${preset.id}", 1f, p.primaryContainer.alpha, 0.001f)
                val l1 = maxOf(
                    androidx.core.graphics.ColorUtils.calculateLuminance(android.graphics.Color.argb(255, (p.primaryContainer.red * 255).toInt(), (p.primaryContainer.green * 255).toInt(), (p.primaryContainer.blue * 255).toInt())),
                    androidx.core.graphics.ColorUtils.calculateLuminance(android.graphics.Color.argb(255, (p.onPrimaryContainer.red * 255).toInt(), (p.onPrimaryContainer.green * 255).toInt(), (p.onPrimaryContainer.blue * 255).toInt()))
                )
                val l2 = minOf(
                    androidx.core.graphics.ColorUtils.calculateLuminance(android.graphics.Color.argb(255, (p.primaryContainer.red * 255).toInt(), (p.primaryContainer.green * 255).toInt(), (p.primaryContainer.blue * 255).toInt())),
                    androidx.core.graphics.ColorUtils.calculateLuminance(android.graphics.Color.argb(255, (p.onPrimaryContainer.red * 255).toInt(), (p.onPrimaryContainer.green * 255).toInt(), (p.onPrimaryContainer.blue * 255).toInt()))
                )
                val contrast = (l1 + 0.05) / (l2 + 0.05)
                assertTrue("Contrast too low ($contrast) for ${preset.id} dark=$isDark", contrast >= 4.5)
                assertTrue("dockSurfaceColor alpha too low for ${preset.id}", p.dockSurfaceColor.alpha >= 0.89f)
                if (isDark) {
                    assertTrue("Dark mode should keep subtle rim border for ${preset.id}", p.cardBorder.alpha > 0f)
                } else {
                    assertEquals("Light mode should be borderless for ${preset.id}", 0f, p.cardBorder.alpha, 0.001f)
                }
            }
        }
    }

    @Test
    fun `status updates follow active theme while keeping urgent strictly red`() {
        val announcements = listOf(
            com.example.data.model.AnnouncementEntity(
                id = "urg_1",
                title = "Urgent Alert",
                message = "Venue changed",
                priority = "URGENT"
            ),
            com.example.data.model.AnnouncementEntity(
                id = "update_2",
                title = "App update v2",
                message = "New features",
                priority = "NORMAL"
            )
        )
        val strings = com.example.i18n.stringsFor("en")
        val ocean = com.example.ui.theme.AppThemeCatalog.resolvePalette(
            selectedThemeId = com.example.ui.theme.AppThemeCatalog.KEY_OCEAN_AURORA,
            category = com.example.ui.theme.TimeCategory.MORNING,
            isDark = true,
            isGlassMode = true,
            legacyStyle = com.example.ui.theme.ThemeStyle.GENTS
        )
        val sand = com.example.ui.theme.AppThemeCatalog.resolvePalette(
            selectedThemeId = com.example.ui.theme.AppThemeCatalog.KEY_WARM_SAND,
            category = com.example.ui.theme.TimeCategory.MORNING,
            isDark = false,
            isGlassMode = true,
            legacyStyle = com.example.ui.theme.ThemeStyle.CLASSIC
        )

        val oceanCats = com.example.ui.components.buildStatusCategories(
            announcements = announcements,
            todayClasses = emptyList(),
            currentTimeStr = "09:00",
            universityLabel = "IFM",
            todayClassesViewed = false,
            strings = strings,
            palette = ocean
        )
        val sandCats = com.example.ui.components.buildStatusCategories(
            announcements = announcements,
            todayClasses = emptyList(),
            currentTimeStr = "09:00",
            universityLabel = "IFM",
            todayClassesViewed = false,
            strings = strings,
            palette = sand
        )

        val oceanUrgent = oceanCats.first { it.id == "urgent" }
        val sandUrgent = sandCats.first { it.id == "urgent" }
        assertEquals(oceanUrgent.ringColors, sandUrgent.ringColors)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFFF4757), oceanUrgent.ringColors.first())

        val oceanUpdates = oceanCats.first { it.id == "updates" }
        val sandUpdates = sandCats.first { it.id == "updates" }
        assertTrue(oceanUpdates.ringColors != sandUpdates.ringColors)
        assertEquals(ocean.primary, oceanUpdates.ringColors.first())
        assertEquals(sand.primary, sandUpdates.ringColors.first())
    }

    @Test
    fun `iphone notes date bucketing groups pinned today previous 7 days and earlier`() {
        val now = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.MAY, 15, 14, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val pinned = com.example.data.model.StudyNoteEntity(id = "n1", title = "Pinned", isPinned = true, updatedAtMillis = now - 20L * 86_400_000L)
        val today = com.example.data.model.StudyNoteEntity(id = "n2", title = "Today", updatedAtMillis = now - 3_600_000L)
        val prev7 = com.example.data.model.StudyNoteEntity(id = "n3", title = "Week", updatedAtMillis = now - 3L * 86_400_000L)
        val earlier = com.example.data.model.StudyNoteEntity(id = "n4", title = "Old", updatedAtMillis = now - 14L * 86_400_000L)

        val grouped = com.example.ui.screens.groupNotesByDateBucket(listOf(earlier, prev7, pinned, today), nowMillis = now)
        assertEquals(4, grouped.size)
        assertEquals(com.example.ui.screens.NoteDateBucket.PINNED, grouped[0].first)
        assertEquals(com.example.ui.screens.NoteDateBucket.TODAY, grouped[1].first)
        assertEquals(com.example.ui.screens.NoteDateBucket.PREVIOUS_7_DAYS, grouped[2].first)
        assertEquals(com.example.ui.screens.NoteDateBucket.EARLIER, grouped[3].first)
    }

    @Test
    fun `tcu 5_0 gpa calculator truncates to 1 decimal and classifies degree bands`() {
        assertEquals(4.3, com.example.domain.TcuGpaCalculator.truncateOneDecimal(4.39), 0.0001)
        assertEquals(3.4, com.example.domain.TcuGpaCalculator.truncateOneDecimal(3.499), 0.0001)
        assertEquals("4.3", com.example.domain.TcuGpaCalculator.formatGpa(4.39))
        assertEquals(com.example.domain.TcuDegreeClass.FIRST_CLASS, com.example.domain.TcuGpaCalculator.classify(4.4))
        assertEquals(com.example.domain.TcuDegreeClass.UPPER_SECOND, com.example.domain.TcuGpaCalculator.classify(4.39))
        assertEquals(com.example.domain.TcuDegreeClass.LOWER_SECOND, com.example.domain.TcuGpaCalculator.classify(3.4))
        assertEquals(com.example.domain.TcuDegreeClass.PASS, com.example.domain.TcuGpaCalculator.classify(2.0))
        assertEquals(com.example.domain.TcuDegreeClass.FAIL, com.example.domain.TcuGpaCalculator.classify(1.9))

        val courses = listOf(
            com.example.domain.GpaCourseEntry("1", "CS101", "Intro", 3.0, com.example.domain.TcuGrade.A),
            com.example.domain.GpaCourseEntry("2", "CS102", "Math", 3.0, com.example.domain.TcuGrade.B_PLUS),
            com.example.domain.GpaCourseEntry("3", "GS100", "PassOnly", 2.0, com.example.domain.TcuGrade.PASS),
            com.example.domain.GpaCourseEntry("4", "CS103", "Unmarked", 4.0, com.example.domain.TcuGrade.PENDING)
        )
        val summary = com.example.domain.TcuGpaCalculator.calculateCourses(courses)
        assertEquals(6.0, summary.totalCredits, 0.001)
        assertEquals(4.5, summary.gpa, 0.001)

        val est = com.example.domain.TcuGpaCalculator.requiredGpaForTarget(
            currentQualityPoints = 27.0,
            completedCredits = 6.0,
            remainingCredits = 6.0,
            targetGpa = 4.4
        )
        assertTrue(est.achievable)
        assertEquals(4.3, est.requiredAverageGpa, 0.01)
    }

    @Test
    fun `ifm free venues includes default LAB_1 to LAB_6 plus synced lab rooms`() {
        val result = com.example.data.FreeVenuesFinder.computeFreeVenues(
            university = "IFM",
            snapshot = com.example.data.IfmVenuesSnapshot(
                syncedAtMillis = System.currentTimeMillis(),
                releaseFingerprint = "test",
                activeStreamCount = 1,
                venues = listOf(
                    com.example.data.AllowedVenue("TH_A", com.example.data.VenueCategory.THEATRE),
                    com.example.data.AllowedVenue("TH_B", com.example.data.VenueCategory.THEATRE)
                ),
                sessions = listOf(
                    com.example.data.FreeVenueSession(
                        stream = "BIT 1A",
                        groupName = "ALL",
                        dayOfWeek = 1,
                        startTime = "08:00",
                        endTime = "10:00",
                        type = "Lab",
                        courseCode = "IT101",
                        courseName = "IT Basics",
                        room = "LAB_9"
                    )
                )
            ),
            targetDateIso = "2026-12-21",
            dayOfWeek = 1,
            slotStartHHmm = "12:00",
            slotEndHHmm = "14:00",
            isLiveNow = false,
            nowMinutesOverride = 12 * 60
        )
        val freeNames = result.freeVenues.map { it.roomName }
        for (i in 1..6) {
            assertTrue("Expected LAB_$i in IFM free venues", "LAB_$i" in freeNames)
        }
        assertTrue("Expected synced LAB_9 in IFM free venues", "LAB_9" in freeNames)
        assertTrue("Expected hasActiveLabs to be true", result.hasActiveLabs)
    }

    @Test
    fun `admin duplicate name grouping normalizes case and spacing`() {
        fun row(id: String, name: String, phone: String) = com.example.cloud.CloudActiveUserRow(
            id = id,
            fullName = name,
            university = "IFM",
            campus = "Main Campus",
            course = "BEF",
            yearLevel = 2,
            stream = "BEF 2A",
            groupName = "ALL",
            phoneNumber = phone,
            email = "",
            contactType = "Phone",
            contactValue = phone,
            role = "student",
            createdAt = "2026-12-01",
            lastSignInAt = "2026-12-21",
            updatedAt = "2026-12-21"
        )
        val users = listOf(
            row("u1", "John  Doe", "0711111111"),
            row("u2", "john doe", "0722222222"),
            row("u3", "Amina Said", "0733333333"),
            row("u4", "Student", "0744444444"),
            row("u5", "student", "0755555555")
        )
        val groups = com.example.ui.screens.findDuplicateNameGroups(users)
        assertEquals(1, groups.size)
        assertEquals(2, groups.first().second.size)
    }

    @Test
    fun `lecture check-in helper returns most recent ended class within 120m window`() {
        val morning = TimetableItem(
            id = 1L, stream = "BEF 2A", groupName = "ALL", dayOfWeek = 1,
            startTime = "08:00", endTime = "10:00", type = "Lecture",
            courseCode = "EFU 07301", courseName = "Micro", room = "TH_A", lecturer = ""
        )
        val noon = morning.copy(id = 2L, startTime = "11:00", endTime = "12:00", courseCode = "EFU 07302", courseName = "Macro")
        val dateKey = "2026-12-21"

        val picked = com.example.data.LectureCheckInHelper.findRecentlyEndedLecture(
            todaySessions = listOf(morning, noon),
            nowMinutesOfDay = 12 * 60 + 30,
            dismissedKeys = emptySet(),
            dateKey = dateKey
        )
        assertEquals("EFU 07302", picked?.courseCode)

        val afterDismiss = com.example.data.LectureCheckInHelper.findRecentlyEndedLecture(
            todaySessions = listOf(morning, noon),
            nowMinutesOfDay = 12 * 60 + 30,
            dismissedKeys = setOf(com.example.data.LectureCheckInHelper.sessionKey(dateKey, noon)),
            dateKey = dateKey
        )
        org.junit.Assert.assertNull(afterDismiss)
    }

    @Test
    fun `focus session tryClaimSessionLog allows only one log per session key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = "test_run_${System.nanoTime()}"
        assertTrue(com.example.data.FocusSessionPrefs.tryClaimSessionLog(context, key))
        assertTrue(!com.example.data.FocusSessionPrefs.tryClaimSessionLog(context, key))
    }

    @Test
    fun `ardhi morogoro campus catalog includes all 11 classes with exact weekly hours`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val programs = UniversityTimetablesCatalog.getPrograms(context)
        val expectedHours = mapOf(
            "GM4" to 43, "GM5" to 40, "GM6" to 42,
            "URP4" to 40, "URP5" to 38, "URP6" to 42,
            "GIS4" to 31, "GIS5" to 36, "GIS6" to 33,
            "LMV4" to 29, "LMV5" to 30
        )

        var totalHours = 0
        expectedHours.forEach { (stream, expected) ->
            val prog = programs.find { it.stream == stream }
            assertTrue("Missing ARIMO program $stream", prog != null)
            assertEquals("Ardhi University", prog!!.university)
            assertEquals("Morogoro Campus", prog.campus)

            val schedule = UniversityTimetablesCatalog.getTimetableFor(context, stream, "ALL")
            assertTrue("Schedule for $stream must not be empty", schedule.isNotEmpty())
            assertTrue("All $stream days must be Mon..Fri", schedule.all { it.dayOfWeek in 1..5 })

            val hours = schedule.sumOf { item ->
                val (sh, sm) = item.startTime.split(":").map { it.toInt() }
                val (eh, em) = item.endTime.split(":").map { it.toInt() }
                val mins = (eh * 60 + em) - (sh * 60 + sm)
                if (mins == 125) 2 else mins / 60
            }
            assertEquals("Weekly hours mismatch for $stream", expected, hours)
            totalHours += hours
        }
        assertEquals(404, totalHours)

        // Combined Research Methodology (Wed & Fri 07:30-09:30, Room 2)
        listOf("GM6" to "GST 06103", "URP6" to "GST 06103", "GIS6" to "GIT 06104").forEach { (stream, code) ->
            val schedule = UniversityTimetablesCatalog.getTimetableFor(context, stream, "ALL")
            assertTrue(
                "$stream must include Wed combined Research Methodology",
                schedule.any { it.dayOfWeek == 3 && it.startTime == "07:30" && it.endTime == "09:30" && it.room == "Room 2" && it.courseCode == code }
            )
            assertTrue(
                "$stream must include Fri combined Research Methodology",
                schedule.any { it.dayOfWeek == 5 && it.startTime == "07:30" && it.endTime == "09:30" && it.room == "Room 2" && it.courseCode == code }
            )
        }

        // Provisional GIS6 slot
        val gis6 = UniversityTimetablesCatalog.getTimetableFor(context, "GIS6", "ALL")
        assertTrue(
            "GIS6 Friday 17:10-18:10 provisional GST 04205 must be present",
            gis6.any { it.dayOfWeek == 5 && it.startTime == "17:10" && it.endTime == "18:10" && it.courseCode == "GST 04205" && it.courseName.contains("Provisional", ignoreCase = true) }
        )

        // Dar es Salaam SERBI LMV 2 remains untouched
        val serbiLmv2 = programs.find { it.stream == "LMV 2" }
        assertTrue(serbiLmv2 != null && serbiLmv2.campus.contains("SERBI"))
        assertEquals(15, UniversityTimetablesCatalog.getTimetableFor(context, "LMV 2", "ALL").size)
    }

    @Test
    fun `udom bb1 timetable has 13 sessions with no tutorial groups`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prog = UniversityTimetablesCatalog.getPrograms(context).find { it.stream == "BB1" }
        assertTrue("UDOM BB1 must exist", prog != null)
        assertEquals("UDOM", prog!!.university)
        assertEquals("College of Natural and Mathematical Sciences", prog.campus)
        assertEquals("Bachelor of Science in Biotechnology / Biology (BB)", prog.courseName)
        assertEquals(listOf("ALL"), prog.availableGroups())

        val schedule = UniversityTimetablesCatalog.getTimetableFor(context, "BB1", "ALL")
        assertEquals(13, schedule.size)
        assertTrue(schedule.any { it.dayOfWeek == 1 && it.startTime == "09:30" && it.courseCode == "BB 1102" && it.lecturer.isEmpty() })
        assertTrue(schedule.any { it.dayOfWeek == 2 && it.startTime == "11:00" && it.courseCode == "BB 1102" && it.type == "Seminar" && it.lecturer.isEmpty() })
        assertTrue(schedule.any { it.dayOfWeek == 5 && it.startTime == "17:00" && it.courseCode == "DS 102" && it.lecturer.contains("Deborah Ngusa") })
    }

    @Test
    fun `tcu gpa module estimator supports 40-60, 50-50, remaining cw targets and min ue floor`() {
        // 40/60 complete CW = 32 -> needs 38/60 for A (70%)
        val est4060 = com.example.domain.TcuGpaCalculator.estimateModuleTarget(
            cwWeight = 40.0,
            currentCwScore = 32.0,
            gradedCwWeight = 40.0,
            targetGrade = com.example.domain.TcuGrade.A,
            minUePassPercent = 40.0
        )
        assertTrue(est4060.achievable)
        assertEquals(38.0, est4060.requiredUeMarks, 0.01)

        // 50/50 complete CW = 30 -> needs 40/50 for A (70%)
        val est5050 = com.example.domain.TcuGpaCalculator.estimateModuleTarget(
            cwWeight = 50.0,
            currentCwScore = 30.0,
            gradedCwWeight = 50.0,
            targetGrade = com.example.domain.TcuGrade.A,
            minUePassPercent = null
        )
        assertTrue(est5050.achievable)
        assertEquals(40.0, est5050.requiredUeMarks, 0.01)

        // Impossible A when 40/60 CW = 5
        val impossible = com.example.domain.TcuGpaCalculator.estimateModuleTarget(
            cwWeight = 40.0,
            currentCwScore = 5.0,
            gradedCwWeight = 40.0,
            targetGrade = com.example.domain.TcuGrade.A
        )
        assertTrue(!impossible.achievable)

        // Min UE pass floor overrides low raw UE needed for C (40%)
        val floorCheck = com.example.domain.TcuGpaCalculator.estimateModuleTarget(
            cwWeight = 40.0,
            currentCwScore = 38.0,
            gradedCwWeight = 40.0,
            targetGrade = com.example.domain.TcuGrade.C,
            minUePassPercent = 40.0
        )
        assertEquals(24.0, floorCheck.requiredUeMarks, 0.01) // 40% of 60 UE
    }

    @Test
    fun `curated events helper prioritizes live announcements and december holiday break`() {
        val decCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 22, 10, 0)
        }
        val live = AnnouncementEntity(
            id = "ann_1",
            title = "Holiday Break",
            message = "IFM tests completed.",
            priority = "NORMAL",
            targetUniversity = "IFM",
            targetStream = "ALL",
            createdAtMillis = 100L
        )
        val feed = com.example.domain.CuratedEventsHelper.buildFeed(
            cal = decCal,
            announcements = listOf(live),
            isIfmUser = true,
            isSw = false,
            upcomingClassCount = 0
        )
        assertTrue(feed.first().kind == com.example.domain.CuratedEventKind.LIVE_ANNOUNCEMENT)
        assertTrue(feed.any { it.id == "season_holiday_dec" })
    }

    @Test
    fun `library sort helper orders documents by newest, oldest, title, course, and size`() {
        val a = com.example.data.model.LibraryDocumentEntity(id = "1", title = "Zebra Notes", category = "Notes", courseCode = "CS 201", localFilePath = "", fileSizeBytes = 100L, createdAtMillis = 10L)
        val b = com.example.data.model.LibraryDocumentEntity(id = "2", title = "Alpha Guide", category = "Notes", courseCode = "AC 101", localFilePath = "", fileSizeBytes = 500L, createdAtMillis = 30L)
        val c = com.example.data.model.LibraryDocumentEntity(id = "3", title = "Middle Lab", category = "Notes", courseCode = "CS 101", localFilePath = "", fileSizeBytes = 250L, createdAtMillis = 20L)
        val docs = listOf(a, b, c)

        assertEquals(listOf("2", "3", "1"), com.example.ui.screens.LibraryOrganizationHelper.sortLocalDocs(docs, com.example.ui.screens.LibrarySortOption.NEWEST).map { it.id })
        assertEquals(listOf("1", "3", "2"), com.example.ui.screens.LibraryOrganizationHelper.sortLocalDocs(docs, com.example.ui.screens.LibrarySortOption.OLDEST).map { it.id })
        assertEquals(listOf("2", "3", "1"), com.example.ui.screens.LibraryOrganizationHelper.sortLocalDocs(docs, com.example.ui.screens.LibrarySortOption.TITLE_AZ).map { it.id })
        assertEquals(listOf("2", "3", "1"), com.example.ui.screens.LibraryOrganizationHelper.sortLocalDocs(docs, com.example.ui.screens.LibrarySortOption.COURSE).map { it.id })
        assertEquals(listOf("2", "3", "1"), com.example.ui.screens.LibraryOrganizationHelper.sortLocalDocs(docs, com.example.ui.screens.LibrarySortOption.SIZE_DESC).map { it.id })
    }

    @Test
    fun `coursework mark sources default to 10 percent each, persist deletions, and distribute targets`() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = ctx.getSharedPreferences("studysync_gpa_tracker_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val defaults = com.example.data.GpaTrackerPrefs.loadEstimatorSources(ctx)
        assertEquals(2, defaults.size)
        assertEquals("Individual Assignments", defaults[0].label)
        assertEquals(10.0, defaults[0].weightPercent, 0.001)
        assertEquals("Tutorials", defaults[1].label)
        assertEquals(10.0, defaults[1].weightPercent, 0.001)

        // Explicit delete-all must stay empty and not resurrect defaults
        com.example.data.GpaTrackerPrefs.saveEstimatorSources(ctx, emptyList())
        assertTrue(com.example.data.GpaTrackerPrefs.loadEstimatorSources(ctx).isEmpty())

        // Custom sources round-trip inside course entries
        val customSources = listOf(
            com.example.domain.GpaAssessmentItem("Individual Assignments", 10.0, 8.0),
            com.example.domain.GpaAssessmentItem("Midterm", 20.0, null),
            com.example.domain.GpaAssessmentItem("Group Work", 10.0, null)
        )
        val sem = com.example.domain.GpaSemester(
            id = "s1",
            title = "Sem 1",
            courses = listOf(
                com.example.domain.GpaCourseEntry(
                    id = "c1",
                    courseCode = "BB 1101",
                    courseName = "Cell Biology",
                    credits = 3.0,
                    cwWeight = 40.0,
                    assessments = customSources
                )
            )
        )
        com.example.data.GpaTrackerPrefs.saveSemesters(ctx, listOf(sem))
        val loadedCourse = com.example.data.GpaTrackerPrefs.loadSemesters(ctx).first().courses.first()
        assertEquals(3, loadedCourse.assessments.size)
        assertEquals(8.0, loadedCourse.effectiveCwScore() ?: -1.0, 0.001)
        assertEquals(10.0, loadedCourse.gradedCwWeight(), 0.001)

        // Proportional target hints only include ungraded sources
        val hints = com.example.domain.TcuGpaCalculator.estimateSourceTargets(customSources, 24.0)
        assertEquals(2, hints.size)
        assertEquals("Midterm", hints[0].label)
        assertEquals(16.0, hints[0].recommendedScore, 0.001)
        assertEquals("Group Work", hints[1].label)
        assertEquals(8.0, hints[1].recommendedScore, 0.001)
    }

    @Test
    fun `auto coursework estimator sums source points cleanly and flags totals over 100`() {
        val sources = listOf(
            com.example.domain.GpaAssessmentItem("Assignment 1", 10.0, 8.0),
            com.example.domain.GpaAssessmentItem("Tutorial", 10.0, null),
            com.example.domain.GpaAssessmentItem("Midterm", 20.0, null)
        )
        val est = com.example.domain.TcuGpaCalculator.estimateFromSources(
            sources = sources,
            targetGrade = com.example.domain.TcuGrade.A,
            minUePassPercent = 40.0
        )
        assertEquals(40.0, est.totalCwPoints, 0.001)
        assertEquals(60.0, est.uePoints, 0.001)
        assertEquals(8.0, est.earnedCwPoints, 0.001)
        assertEquals(10.0, est.gradedCwPoints, 0.001)
        assertEquals(30.0, est.remainingCwPoints, 0.001)
        org.junit.Assert.assertFalse(est.exceedsHundred)
        assertTrue(est.moduleEstimate.achievable)
        assertEquals(2, est.sourceTargetHints.size)
        // Midterm (20, index 1) should receive twice the recommended share of Tutorial (10, index 0)
        assertEquals(
            est.sourceTargetHints[0].recommendedScore * 2.0,
            est.sourceTargetHints[1].recommendedScore,
            0.001
        )

        val overHundred = listOf(
            com.example.domain.GpaAssessmentItem("Exam 1", 60.0, null),
            com.example.domain.GpaAssessmentItem("Exam 2", 50.0, null)
        )
        val overEst = com.example.domain.TcuGpaCalculator.estimateFromSources(overHundred, com.example.domain.TcuGrade.A)
        assertTrue(overEst.exceedsHundred)
        assertEquals(0.0, overEst.uePoints, 0.001)

        // Empty list stays safe (0 CW / 100 UE)
        val emptyEst = com.example.domain.TcuGpaCalculator.estimateFromSources(emptyList(), com.example.domain.TcuGrade.B)
        assertEquals(0.0, emptyEst.totalCwPoints, 0.001)
        assertEquals(100.0, emptyEst.uePoints, 0.001)
    }

    @Test
    fun `gentle haptics guard suppresses disabled state and rapid double fires`() {
        org.junit.Assert.assertFalse(com.example.ui.theme.AppHaptics.canTriggerForTest(enabled = false, lastMs = 0L, nowMs = 100L))
        assertTrue(com.example.ui.theme.AppHaptics.canTriggerForTest(enabled = true, lastMs = 0L, nowMs = 100L))
        org.junit.Assert.assertFalse(com.example.ui.theme.AppHaptics.canTriggerForTest(enabled = true, lastMs = 100L, nowMs = 115L))
        assertTrue(com.example.ui.theme.AppHaptics.canTriggerForTest(enabled = true, lastMs = 100L, nowMs = 140L))
    }

    @Test
    fun `coursework score percent auto-scales into earned CW credit points and migrates legacy json`() {
        val item = com.example.domain.GpaAssessmentItem(
            label = "Individual Assignments",
            weightPercent = 10.0,
            scorePercent = 90.0
        )
        assertEquals(9.0, item.earnedPoints() ?: -1.0, 0.001)
        assertEquals(90.0, item.resolvedScorePercent() ?: -1.0, 0.001)

        val over = com.example.domain.GpaAssessmentItem(
            label = "Quiz",
            weightPercent = 10.0,
            scorePercent = 135.0
        )
        assertEquals(10.0, over.earnedPoints() ?: -1.0, 0.001)

        val sum = com.example.domain.TcuGpaCalculator.totalScoredFromSources(
            listOf(
                com.example.domain.GpaAssessmentItem("Assignments", 10.0, scorePercent = 90.0), // 9.0
                com.example.domain.GpaAssessmentItem("Tutorials", 10.0, scorePercent = 80.0),   // 8.0
                com.example.domain.GpaAssessmentItem("Midterm", 20.0, scorePercent = 75.0)      // 15.0
            )
        )
        assertEquals(32.0, sum ?: -1.0, 0.001)

        // Legacy raw scoreObtained JSON must migrate cleanly to scorePercent
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("studysync_gpa_tracker_prefs", Context.MODE_PRIVATE)
        val legacyJson = """
            [{"id":"s_leg","title":"Legacy Sem","courses":[
              {"id":"c_leg","courseCode":"CS 101","courseName":"Intro","credits":3.0,"grade":"A","cwWeight":40.0,
               "assessments":[{"label":"Individual Assignments","weightPercent":10.0,"scoreObtained":9.0}]}
            ]}]
        """.trimIndent()
        prefs.edit().putString("semesters_json_v1", legacyJson).commit()
        val migrated = com.example.data.GpaTrackerPrefs.loadSemesters(ctx).first().courses.first().assessments.first()
        assertEquals(90.0, migrated.resolvedScorePercent() ?: -1.0, 0.001)
        assertEquals(9.0, migrated.earnedPoints() ?: -1.0, 0.001)
    }

    @Test
    fun `smart gpa estimator prioritizes easy courses over hard and persists preferences`() {
        val plans = listOf(
            com.example.domain.EstimatorCoursePlan("c1", "E1", "Easy One", 3.0, com.example.domain.CourseDifficulty.EASY, 40.0,
                listOf(com.example.domain.GpaAssessmentItem("Assignments", 10.0, scorePercent = 90.0))),
            com.example.domain.EstimatorCoursePlan("c2", "E2", "Easy Two", 3.0, com.example.domain.CourseDifficulty.EASY, 50.0),
            com.example.domain.EstimatorCoursePlan("c3", "M1", "Medium One", 3.0, com.example.domain.CourseDifficulty.MEDIUM, 40.0),
            com.example.domain.EstimatorCoursePlan("c4", "H1", "Hard One", 3.0, com.example.domain.CourseDifficulty.HARD, 30.0)
        )
        val result = com.example.domain.TcuGpaCalculator.allocateTargetGradesByDifficulty(
            courses = plans,
            targetGpa = 4.5,
            enforceMinUePass = true
        )
        assertTrue(result.achievable)
        assertEquals(4.5, result.projectedGpa, 0.001)
        val byId = result.allocations.associateBy { it.course.id }
        assertEquals(com.example.domain.TcuGrade.A, byId["c1"]!!.recommendedGrade)
        assertEquals(com.example.domain.TcuGrade.A, byId["c2"]!!.recommendedGrade)
        assertEquals(com.example.domain.TcuGrade.A, byId["c3"]!!.recommendedGrade)
        assertEquals(com.example.domain.TcuGrade.B, byId["c4"]!!.recommendedGrade)
        // Custom CW/UE splits respected per course
        assertEquals(50.0, byId["c2"]!!.moduleEstimate.ueWeight, 0.001)
        assertEquals(70.0, byId["c4"]!!.moduleEstimate.ueWeight, 0.001)
        assertEquals(9.0, byId["c1"]!!.earnedCwPoints, 0.001)

        // Unreachable target with prior low CGPA flags achievable = false
        val unreachable = com.example.domain.TcuGpaCalculator.allocateTargetGradesByDifficulty(
            courses = listOf(plans.first()),
            targetGpa = 4.8,
            completedQualityPoints = 6.0, // 2.0 across 3 cr
            completedCredits = 3.0
        )
        org.junit.Assert.assertFalse(unreachable.achievable)
        assertEquals(3.5, unreachable.maxPossibleGpa, 0.001)

        // Persistence round-trip
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        com.example.data.GpaTrackerPrefs.saveEstimatorCourses(ctx, plans)
        com.example.data.GpaTrackerPrefs.saveEstimatorTargetGpa(ctx, 4.6)
        com.example.data.GpaTrackerPrefs.saveEstimatorIncludeCurrentCgpa(ctx, true)
        com.example.data.GpaTrackerPrefs.saveEstimatorMinUePass(ctx, false)
        assertEquals(4, com.example.data.GpaTrackerPrefs.loadEstimatorCourses(ctx).size)
        assertEquals(com.example.domain.CourseDifficulty.HARD, com.example.data.GpaTrackerPrefs.loadEstimatorCourses(ctx)[3].difficulty)
        assertEquals(4.6, com.example.data.GpaTrackerPrefs.loadEstimatorTargetGpa(ctx), 0.01)
        assertTrue(com.example.data.GpaTrackerPrefs.loadEstimatorIncludeCurrentCgpa(ctx))
        org.junit.Assert.assertFalse(com.example.data.GpaTrackerPrefs.loadEstimatorMinUePass(ctx))
    }

    @Test
    fun `haptic strength preference defaults to normal and persists selection`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("studysync_ux_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        assertEquals(com.example.data.UserExperiencePrefs.HapticStrength.NORMAL, com.example.data.UserExperiencePrefs.getHapticStrength(ctx))
        com.example.data.UserExperiencePrefs.setHapticStrength(ctx, com.example.data.UserExperiencePrefs.HapticStrength.CRISP)
        assertEquals(com.example.data.UserExperiencePrefs.HapticStrength.CRISP, com.example.data.UserExperiencePrefs.getHapticStrength(ctx))
        com.example.data.UserExperiencePrefs.setHapticStrength(ctx, com.example.data.UserExperiencePrefs.HapticStrength.LIGHT)
        assertEquals(com.example.data.UserExperiencePrefs.HapticStrength.LIGHT, com.example.data.UserExperiencePrefs.getHapticStrength(ctx))
    }
}
