package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AcademicPrefs
import com.example.data.GpaTrackerPrefs
import com.example.data.UserExperiencePrefs
import com.example.data.model.TimetableItem
import com.example.domain.*
import com.example.ui.components.TimetableModuleHelper
import com.example.ui.theme.AppHaptics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AcademicEngineTest {

    @Test
    fun `coursework weighted formula calculates 90 out of 100 with weight 10 as 9 out of 10`() {
        val weighted = CourseworkEngine.computeWeightedScore(obtainedMarks = 90.0, maxMarks = 100.0, weight = 10.0)
        assertNotNull(weighted)
        assertEquals(9.0, weighted!!, 0.0001)

        // Different denominator: 18/20 with weight 10 = 9.0
        val quiz = CourseworkEngine.computeWeightedScore(obtainedMarks = 18.0, maxMarks = 20.0, weight = 10.0)
        assertEquals(9.0, quiz!!, 0.0001)
    }

    @Test
    fun `multiple coursework assessments sum accurately and combine cleanly with UE`() {
        val rec = CourseworkRecord(
            courseCode = "CS 201",
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            components = listOf(
                AssessmentComponent(label = "Individual Assignment", maxMarks = 100.0, weight = 10.0, obtainedMarks = 90.0), // 9.0
                AssessmentComponent(label = "Midterm", maxMarks = 50.0, weight = 20.0, obtainedMarks = 40.0),                // 16.0
                AssessmentComponent(label = "Lab", maxMarks = 20.0, weight = 10.0, obtainedMarks = 15.0)                     // 7.5
            ),
            ueObtainedMarks = 45.0
        )
        val res = CourseworkEngine.evaluate(rec)
        assertFalse(res.hasValidationErrors)
        assertTrue(res.weightMatchesMaxCw)
        assertTrue(res.isCourseworkComplete)
        assertEquals(32.5, res.earnedCwMarks, 0.001)
        assertEquals(0.0, res.remainingCwWeight, 0.001)
        assertEquals(81.25, res.cwPercentageOfMax, 0.01)
        assertEquals(77.5, res.finalCombinedMarks!!, 0.001)
    }

    @Test
    fun `coursework validation catches overflow, negative, weight mismatch, and duplicate labels`() {
        val rec = CourseworkRecord(
            courseCode = "MT 101",
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            components = listOf(
                AssessmentComponent(label = "Assignment", maxMarks = 100.0, weight = 10.0, obtainedMarks = 80.0),
                AssessmentComponent(label = " assignment ", maxMarks = 100.0, weight = 10.0, obtainedMarks = 90.0), // duplicate!
                AssessmentComponent(label = "Test", maxMarks = 50.0, weight = 15.0, obtainedMarks = 60.0),           // > max!
                AssessmentComponent(label = "Quiz", maxMarks = 10.0, weight = 5.0, obtainedMarks = -2.0)             // negative!
            )
        )
        val res = CourseworkEngine.evaluate(rec)
        assertTrue(res.hasValidationErrors)
        assertTrue(res.duplicateLabels.contains("assignment"))
        assertTrue(res.evaluations[1].skippedAsDuplicate)
        // Duplicate excluded from sum -> only first valid 8.0 counted!
        assertEquals(8.0, res.earnedCwMarks, 0.001)
        assertEquals(2, res.evaluations[2].issues.count { it == AssessmentIssue.EXCEEDS_MAX_MARKS } + res.evaluations[3].issues.count { it == AssessmentIssue.NEGATIVE_OBTAINED })
        assertNull(res.finalCombinedMarks)
    }

    @Test
    fun `incomplete coursework displays earned plus remaining weight without misleading complete flag`() {
        val rec = CourseworkRecord(
            courseCode = "BIO 102",
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            components = listOf(
                AssessmentComponent(label = "Assignment 1", maxMarks = 100.0, weight = 10.0, obtainedMarks = 80.0),
                AssessmentComponent(label = "Midterm", maxMarks = 100.0, weight = 30.0, obtainedMarks = null)
            )
        )
        val res = CourseworkEngine.evaluate(rec)
        assertFalse(res.hasValidationErrors)
        assertFalse(res.isCourseworkComplete)
        assertEquals(8.0, res.earnedCwMarks, 0.001)
        assertEquals(10.0, res.gradedWeight, 0.001)
        assertEquals(30.0, res.remainingCwWeight, 0.001)
        assertEquals(80.0, res.cwPercentageOfGraded!!, 0.01)
        assertTrue(res.statusMessage.contains("remaining"))
    }

    @Test
    fun `different university grading scales map marks accurately and skip missing credits`() {
        val tcu = GradingScaleConfig.tcu5Default()
        val scale4 = GradingScaleConfig.scale4Default()

        val courses = listOf(
            AcademicCourseRecord(courseCode = "C1", credits = 6.0, directFinalMark = 74.0),  // TCU: A(5.0), 4.0: B(3.0)? wait 74 -> B- (2.7)
            AcademicCourseRecord(courseCode = "C2", credits = 3.0, directFinalMark = 62.0),  // TCU: B+(4.0), 4.0: C(2.0)
            AcademicCourseRecord(courseCode = "C3", credits = null, directFinalMark = 95.0)  // missing credits -> MUST be skipped!
        )

        val tcuSummary = GpaEngine.computeSummary(courses, tcu)
        // (5.0*6 + 4.0*3) / 9 = 42 / 9 = 4.666 -> truncated 1 dec = 4.6
        assertEquals(9.0, tcuSummary.totalCredits, 0.001)
        assertEquals(1, tcuSummary.missingCreditsCount)
        assertEquals(4.6, tcuSummary.gpa, 0.001)

        val s4Summary = GpaEngine.computeSummary(courses, scale4)
        // (2.7*6 + 2.0*3) / 9 = 22.2 / 9 = 2.466 -> rounded 2 dec = 2.47
        assertEquals(9.0, s4Summary.totalCredits, 0.001)
        assertEquals(2.47, s4Summary.gpa, 0.01)
    }

    @Test
    fun `estimator supports three strategies, difficulty ordering, live CW updates, and impossible targets`() {
        val scale = GradingScaleConfig.tcu5Default()
        val subjects = listOf(
            EstimatorSubjectPlan("e1", "EASY1", credits = 3.0, difficulty = CourseDifficulty.EASY, maxCwMarks = 40.0, maxUeMarks = 60.0),
            EstimatorSubjectPlan("m1", "MED1", credits = 3.0, difficulty = CourseDifficulty.MEDIUM, maxCwMarks = 40.0, maxUeMarks = 60.0),
            EstimatorSubjectPlan("h1", "HARD1", credits = 3.0, difficulty = CourseDifficulty.HARD, maxCwMarks = 40.0, maxUeMarks = 60.0)
        )

        val minRes = GpaEstimatorEngine.estimate(subjects, targetGpa = 4.0, strategy = PlanningStrategy.MINIMUM, scale = scale)
        val balRes = GpaEstimatorEngine.estimate(subjects, targetGpa = 4.0, strategy = PlanningStrategy.BALANCED, scale = scale)
        val highRes = GpaEstimatorEngine.estimate(subjects, targetGpa = 4.0, strategy = PlanningStrategy.HIGH_PERFORMANCE, scale = scale)

        assertTrue(minRes.achievable)
        assertTrue(balRes.achievable)
        assertTrue(highRes.achievable)
        assertTrue(highRes.projectedGpa >= minRes.projectedGpa)
        // In Minimum strategy, EASY should receive >= HARD grade point
        val minById = minRes.subjectPlans.associateBy { it.subject.id }
        assertTrue(minById["e1"]!!.requiredGradePoint >= minById["h1"]!!.requiredGradePoint)
        // Practical combinations returned for incomplete subjects
        assertTrue(minById["e1"]!!.practicalCombos.isNotEmpty())

        // Changing coursework automatically updates remaining marks needed
        val withCw = subjects.map {
            if (it.id == "e1") it.copy(
                components = listOf(AssessmentComponent(label = "Midterm", maxMarks = 100.0, weight = 30.0, obtainedMarks = 90.0))
            ) else it
        }
        val updatedRes = GpaEstimatorEngine.estimate(withCw, targetGpa = 4.0, strategy = PlanningStrategy.MINIMUM, scale = scale)
        val updatedE1 = updatedRes.subjectPlans.first { it.subject.id == "e1" }
        assertEquals(27.0, updatedE1.currentEarnedCw, 0.001)
        assertTrue(updatedE1.remainingMarksNeeded < minById["e1"]!!.remainingMarksNeeded)

        // Impossible target detected cleanly
        val impossible = GpaEstimatorEngine.estimate(
            subjects = listOf(subjects.first()),
            targetGpa = 4.8,
            strategy = PlanningStrategy.BALANCED,
            scale = scale,
            completedQualityPoints = 6.0, // 2.0 across 3 cr
            completedCredits = 3.0
        )
        assertFalse(impossible.achievable)
        assertEquals(3.5, impossible.maxPossibleGpa, 0.001)
    }

    @Test
    fun `haptics default to off and typing suppression guards rapid buzzes`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("studysync_user_experience_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        assertFalse("Haptics must default to OFF", UserExperiencePrefs.isHapticsEnabled(ctx))
        assertFalse(AppHaptics.canTriggerForTest(enabled = false, lastMs = 0L, nowMs = 500L))
        assertFalse(AppHaptics.canTriggerForTest(enabled = true, lastMs = 0L, nowMs = 500L, lastTypingMs = 450L))
        assertTrue(AppHaptics.canTriggerForTest(enabled = true, lastMs = 0L, nowMs = 800L, lastTypingMs = 450L))
    }

    @Test
    fun `academic prefs non-destructively migrates legacy semesters`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("studysync_academic_engine_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("studysync_gpa_tracker_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        GpaTrackerPrefs.saveSemesters(
            ctx,
            listOf(
                GpaSemester(
                    id = "legacy_s1",
                    title = "Old Sem 1",
                    courses = listOf(
                        GpaCourseEntry(
                            id = "legacy_c1",
                            courseCode = "AFU 101",
                            courseName = "Accounting",
                            credits = 4.0,
                            grade = TcuGrade.A,
                            cwWeight = 40.0,
                            assessments = listOf(GpaAssessmentItem("Assignment", 10.0, scorePercent = 90.0))
                        )
                    )
                )
            )
        )

        val migrated = AcademicPrefs.loadSemesters(ctx)
        assertEquals("Old Sem 1", migrated.first().title)
        assertEquals(4.0, migrated.first().courses.first().credits!!, 0.001)
        assertEquals(90.0, migrated.first().courses.first().coursework!!.components.first().obtainedMarks!!, 0.001)
    }

    @Test
    fun `ue percentage auto scales by split and derives grade automatically`() {
        val cw = CourseworkRecord(
            courseCode = "CS 301",
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            components = listOf(
                AssessmentComponent(label = "Assignment", maxMarks = 100.0, weight = 40.0, obtainedMarks = 80.0) // 32.0
            ),
            ueScorePercent = 80.0 // 80% of 60 = 48.0
        )
        val eval = CourseworkEngine.evaluate(cw)
        assertFalse(eval.hasValidationErrors)
        assertEquals(80.0, eval.ueScorePercent!!, 0.001)
        assertEquals(48.0, eval.ueObtainedMarks!!, 0.001)
        assertEquals(80.0, eval.finalCombinedMarks!!, 0.001)

        val course = AcademicCourseRecord(
            courseCode = "CS 301",
            credits = 3.0,
            coursework = cw,
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            ueScorePercent = 80.0
        )
        val resolved = GpaEngine.resolveCourseGrade(course, GradingScaleConfig.tcu5Default())
        assertFalse(resolved.failedMinUePass)
        assertFalse(resolved.isLegacyReadOnly)
        assertEquals(80.0, resolved.finalMark!!, 0.001)
        assertEquals("A", resolved.band?.label)
        assertEquals(5.0, resolved.band?.gradePoint!!, 0.001)
    }

    @Test
    fun `minimum UE pass rule overrides passing total and respects toggle`() {
        val scaleWithRule = GradingScaleConfig.tcu5Default().copy(
            enforceMinUePass = true,
            minUePassPercent = 40.0
        )
        val scaleWithoutRule = scaleWithRule.copy(enforceMinUePass = false)

        // CW 40 + UE 30% of 60 (= 18) = 58 total (normally B, but UE < 40%)
        val course = AcademicCourseRecord(
            courseCode = "EE 204",
            credits = 4.0,
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            manualCwMarks = 40.0,
            ueScorePercent = 30.0
        )
        val failed = GpaEngine.resolveCourseGrade(course, scaleWithRule)
        assertTrue(failed.failedMinUePass)
        assertEquals(58.0, failed.finalMark!!, 0.001)
        assertEquals("E/F", failed.band?.label)
        assertEquals(0.0, failed.band?.gradePoint!!, 0.001)

        val passed = GpaEngine.resolveCourseGrade(course, scaleWithoutRule)
        assertFalse(passed.failedMinUePass)
        assertEquals("B", passed.band?.label)
        assertEquals(3.0, passed.band?.gradePoint!!, 0.001)
    }

    @Test
    fun `legacy manual grades stay read-only until CW and UE marks are entered`() {
        val scale = GradingScaleConfig.tcu5Default()
        val legacyCourse = AcademicCourseRecord(
            courseCode = "LAW 101",
            credits = 3.0,
            legacyGradeLabel = "B+"
        )
        val r1 = GpaEngine.resolveCourseGrade(legacyCourse, scale)
        assertTrue(r1.isLegacyReadOnly)
        assertNull(r1.finalMark)
        assertEquals("B+", r1.band?.label)

        val upgradedCourse = legacyCourse.copy(
            maxCwMarks = 40.0,
            maxUeMarks = 60.0,
            manualCwMarks = 32.0,
            ueScorePercent = 70.0 // 42.0 -> total 74.0 -> A
        )
        val r2 = GpaEngine.resolveCourseGrade(upgradedCourse, scale)
        assertFalse(r2.isLegacyReadOnly)
        assertEquals(74.0, r2.finalMark!!, 0.001)
        assertEquals("A", r2.band?.label)
    }

    @Test
    fun `academic prefs persists min UE pass config and migrates legacy ueObtainedMarks to percent`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("studysync_academic_engine_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val customScale = GradingScaleConfig.tcu5Default().copy(
            enforceMinUePass = true,
            minUePassPercent = 45.0
        )
        AcademicPrefs.saveGradingScale(ctx, customScale)
        val loadedScale = AcademicPrefs.loadGradingScale(ctx)
        assertTrue(loadedScale.enforceMinUePass)
        assertEquals(45.0, loadedScale.minUePassPercent, 0.001)

        // Seed raw legacy JSON containing ueObtainedMarks (48 out of 60 -> 80%)
        val legacyCwJson = """
            [{
              "id":"cw_mig_1",
              "courseCode":"IS 202",
              "courseName":"Systems",
              "maxCwMarks":40.0,
              "maxUeMarks":60.0,
              "ueObtainedMarks":48.0,
              "components":[]
            }]
        """.trimIndent()
        prefs.edit().putString("coursework_records_v2", legacyCwJson).commit()

        val loadedCw = AcademicPrefs.loadCourseworkRecords(ctx)
        assertEquals(1, loadedCw.size)
        assertEquals(80.0, loadedCw.first().resolvedUePercent()!!, 0.001)
        assertEquals(48.0, loadedCw.first().scaledUeMarks()!!, 0.001)
    }

    @Test
    fun `timetable module helper deduplicates sessions, flags added modules, and filters by code or name`() {
        val items = listOf(
            TimetableItem(dayOfWeek = 1, startTime = "08:00", endTime = "10:00", type = "Lecture", courseCode = "CS 201", courseName = "Data Structures", room = "LT1", lecturer = "Dr A"),
            TimetableItem(dayOfWeek = 3, startTime = "10:00", endTime = "12:00", type = "Tutorial", courseCode = "cs 201", courseName = "Data Structures", room = "R2", lecturer = "Dr A"),
            TimetableItem(dayOfWeek = 2, startTime = "14:00", endTime = "16:00", type = "Lecture", courseCode = "AFU 102", courseName = "Financial Accounting", room = "LT2", lecturer = "Dr B")
        )
        val options = TimetableModuleHelper.buildModuleOptions(items, addedKeys = setOf("CS 201"))
        assertEquals(2, options.size)
        assertEquals("AFU 102", options[0].courseCode)
        assertFalse(options[0].isAlreadyAdded)
        assertEquals("CS 201", options[1].courseCode)
        assertTrue(options[1].isAlreadyAdded)

        val byName = TimetableModuleHelper.filterOptions(options, "accounting")
        assertEquals(1, byName.size)
        assertEquals("AFU 102", byName.first().courseCode)

        val byCode = TimetableModuleHelper.filterOptions(options, "cs 201")
        assertEquals(1, byCode.size)
        assertEquals("Data Structures", byCode.first().courseName)
    }
}
