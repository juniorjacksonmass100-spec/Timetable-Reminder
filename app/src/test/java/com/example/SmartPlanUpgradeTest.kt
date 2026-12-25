package com.example

import com.example.data.HeroScheduleState
import com.example.data.ScheduleStateHelper
import com.example.data.SmartPlanPrefs
import com.example.data.model.AssignmentEntity
import com.example.data.model.TimetableItem
import com.example.domain.*
import org.junit.Assert.*
import org.junit.Test

class SmartPlanUpgradeTest {

    @Test
    fun singleAssessmentNeverClassifiedAsWeak() {
        val cw = CourseworkRecord(
            courseCode = "STA101",
            courseName = "Statistics",
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            components = listOf(
                AssessmentComponent(label = "Quiz 1", maxMarks = 20.0, weight = 10.0, obtainedMarks = 4.0) // 20%
            )
        )
        val result = SubjectPerformanceEngine.analyze(
            semesters = emptyList(),
            standaloneCoursework = listOf(cw),
            estimatorSubjects = emptyList(),
            assignments = emptyList()
        )
        assertEquals(1, result.profiles.size)
        val stats = result.profiles.first()
        assertEquals(1, stats.gradedCount)
        assertEquals(SubjectStatus.INSUFFICIENT_DATA, stats.status)
        assertEquals(0, result.weakCount)
        assertEquals(1, result.insufficientDataCount)
    }

    @Test
    fun missingMarksExcludedRatherThanTreatedAsZero() {
        val cw = CourseworkRecord(
            courseCode = "ECO101",
            courseName = "Economics",
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            components = listOf(
                AssessmentComponent(label = "Test 1", maxMarks = 20.0, weight = 20.0, obtainedMarks = 16.0), // 80%
                AssessmentComponent(label = "Test 2", maxMarks = 20.0, weight = 20.0, obtainedMarks = 16.0), // 80%
                AssessmentComponent(label = "Final Assignment", maxMarks = 20.0, weight = 20.0, obtainedMarks = null) // missing!
            )
        )
        val result = SubjectPerformanceEngine.analyze(
            semesters = emptyList(),
            standaloneCoursework = listOf(cw),
            estimatorSubjects = emptyList(),
            assignments = emptyList()
        )
        val eco = result.profiles.first()
        assertEquals(2, eco.gradedCount)
        assertEquals(1, eco.missingAssessmentCount)
        assertEquals(80.0, eco.weightedAveragePercent!!, 0.01)
        assertEquals(SubjectStatus.STRONG, eco.status)
    }

    @Test
    fun honorsConfirmedThresholdsAndRanksWeakSubjectHighest() {
        val econ = CourseworkRecord(
            courseCode = "ECO101",
            courseName = "Economics",
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            components = listOf(
                AssessmentComponent(label = "Test 1", maxMarks = 100.0, weight = 20.0, obtainedMarks = 80.0),
                AssessmentComponent(label = "Test 2", maxMarks = 100.0, weight = 20.0, obtainedMarks = 84.0)
            )
        )
        val accounting = CourseworkRecord(
            courseCode = "ACC101",
            courseName = "Accounting",
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            components = listOf(
                AssessmentComponent(label = "Test 1", maxMarks = 100.0, weight = 20.0, obtainedMarks = 46.0),
                AssessmentComponent(label = "Test 2", maxMarks = 100.0, weight = 20.0, obtainedMarks = 44.0)
            )
        )
        val statistics = CourseworkRecord(
            courseCode = "STA101",
            courseName = "Statistics",
            maxCwMarks = 50.0,
            maxUeMarks = 50.0,
            components = listOf(
                AssessmentComponent(label = "Test 1", maxMarks = 25.0, weight = 10.0, obtainedMarks = 10.0), // 40%
                AssessmentComponent(label = "Test 2", maxMarks = 50.0, weight = 40.0, obtainedMarks = 18.75) // 37.5%
            )
        )

        val result = SubjectPerformanceEngine.analyze(
            semesters = emptyList(),
            standaloneCoursework = listOf(econ, accounting, statistics),
            estimatorSubjects = emptyList(),
            assignments = emptyList()
        )

        assertEquals(3, result.profiles.size)
        assertEquals("STA101", result.profiles[0].courseCode)
        assertEquals(SubjectStatus.WEAK, result.profiles[0].status)
        assertEquals("ACC101", result.profiles[1].courseCode)
        assertEquals(SubjectStatus.NEEDS_ATTENTION, result.profiles[1].status)
        assertEquals("ECO101", result.profiles[2].courseCode)
        assertEquals(SubjectStatus.STRONG, result.profiles[2].status)

        // Statistics weighted: (4 + 15) / 50 * 100 = 38.0%
        assertEquals(38.0, result.profiles[0].weightedAveragePercent!!, 0.05)
        // Weak subject receives strictly more study time than strong subject
        assertTrue(result.profiles[0].recommendedMinutes > result.profiles[2].recommendedMinutes)
    }

    @Test
    fun respectsConfigurableThresholdsAndMinimumAssessments() {
        val cw = CourseworkRecord(
            courseCode = "MAT102",
            courseName = "Calculus",
            components = listOf(
                AssessmentComponent(label = "Quiz 1", maxMarks = 100.0, weight = 10.0, obtainedMarks = 45.0),
                AssessmentComponent(label = "Quiz 2", maxMarks = 100.0, weight = 10.0, obtainedMarks = 45.0)
            )
        )
        // Default: weak < 40%, min 2 -> NEEDS_ATTENTION
        val def = SubjectPerformanceEngine.analyze(
            semesters = emptyList(),
            standaloneCoursework = listOf(cw),
            estimatorSubjects = emptyList(),
            assignments = emptyList()
        )
        assertEquals(SubjectStatus.NEEDS_ATTENTION, def.profiles.first().status)

        // Raised weak threshold to 50% -> WEAK
        val strict = SubjectPerformanceEngine.analyze(
            semesters = emptyList(),
            standaloneCoursework = listOf(cw),
            estimatorSubjects = emptyList(),
            assignments = emptyList(),
            thresholds = SmartPlanThresholds(weakThresholdPercent = 50.0, attentionCeilingPercent = 65.0, minGradedAssessments = 2)
        )
        assertEquals(SubjectStatus.WEAK, strict.profiles.first().status)

        // Raised min assessments to 3 -> INSUFFICIENT_DATA
        val higherMin = SubjectPerformanceEngine.analyze(
            semesters = emptyList(),
            standaloneCoursework = listOf(cw),
            estimatorSubjects = emptyList(),
            assignments = emptyList(),
            thresholds = SmartPlanThresholds(weakThresholdPercent = 50.0, attentionCeilingPercent = 65.0, minGradedAssessments = 3)
        )
        assertEquals(SubjectStatus.INSUFFICIENT_DATA, higherMin.profiles.first().status)
    }

    @Test
    fun detectsImprovingAndDecliningTrendsAndRespectsManualOverrides() {
        val improvingCw = CourseworkRecord(
            courseCode = "CSC101",
            courseName = "Programming",
            components = listOf(
                AssessmentComponent(label = "Lab 1", maxMarks = 100.0, weight = 10.0, obtainedMarks = 50.0),
                AssessmentComponent(label = "Lab 2", maxMarks = 100.0, weight = 10.0, obtainedMarks = 72.0)
            )
        )
        val decliningCw = CourseworkRecord(
            courseCode = "FIN101",
            courseName = "Finance",
            components = listOf(
                AssessmentComponent(label = "Test 1", maxMarks = 100.0, weight = 10.0, obtainedMarks = 78.0),
                AssessmentComponent(label = "Test 2", maxMarks = 100.0, weight = 10.0, obtainedMarks = 52.0)
            )
        )
        val overrides = mapOf(
            "csc101" to ManualSubjectOverride(
                subjectKey = "csc101",
                customMinutes = 105,
                isPinned = true
            )
        )
        val now = 1_700_000_000_000L
        val upcomingExam = AssignmentEntity(
            id = 10,
            title = "Finance Midterm Exam",
            courseCode = "FIN101",
            courseName = "Finance",
            dueDateTimeMillis = now + 2L * 24L * 3_600_000L,
            itemCategory = "CAT"
        )

        val res = SubjectPerformanceEngine.analyze(
            semesters = emptyList(),
            standaloneCoursework = listOf(improvingCw, decliningCw),
            estimatorSubjects = emptyList(),
            assignments = listOf(upcomingExam),
            manualOverrides = overrides,
            nowMillis = now
        )

        // Pinned subject stays first despite lower natural urgency
        assertEquals("CSC101", res.profiles[0].courseCode)
        assertEquals(SubjectTrend.IMPROVING, res.profiles[0].trend)
        assertEquals(105, res.profiles[0].recommendedMinutes)
        assertTrue(res.profiles[0].isPinned)
        assertTrue(res.profiles[0].isManuallyAdjusted)

        val fin = res.profiles.first { it.courseCode == "FIN101" }
        assertEquals(SubjectTrend.DECLINING, fin.trend)
        assertEquals(2, fin.daysToNextExam)
    }

    @Test
    fun distinguishesFreeDayFromAllClassesEnded() {
        val mondayClass = TimetableItem(
            id = 1,
            courseCode = "STA101",
            courseName = "Statistics",
            lecturer = "Dr. A",
            room = "Hall 1",
            dayOfWeek = 1,
            startTime = "08:00",
            endTime = "10:00",
            type = "Lecture",
            isEnabled = true
        )
        // On Monday after 10:00 -> AllDoneForToday
        val endedState = ScheduleStateHelper.computeHeroState(
            allTimetables = listOf(mondayClass),
            currentDayOfWeek = 1,
            currentTimeStr = "14:00"
        )
        assertTrue(endedState is HeroScheduleState.AllDoneForToday)
        assertEquals(1, (endedState as HeroScheduleState.AllDoneForToday).completedTodayCount)

        // On Tuesday (empty timetable for day 2) -> NoClassesToday (NOT AllDoneForToday!)
        val freeDayState = ScheduleStateHelper.computeHeroState(
            allTimetables = listOf(mondayClass),
            currentDayOfWeek = 2,
            currentTimeStr = "14:00"
        )
        assertTrue(freeDayState is HeroScheduleState.NoClassesToday)
    }

    @Test
    fun introKeyIsScopedPerAccountAndNormalized() {
        val a1 = SmartPlanPrefs.introKeyForAccount("Joan.Jackson@gmail.com ")
        val a2 = SmartPlanPrefs.introKeyForAccount("joan.jackson@gmail.com")
        val b = SmartPlanPrefs.introKeyForAccount("other@student.tz")
        assertEquals(a1, a2)
        assertNotEquals(a1, b)
    }
}
