package com.example.domain

import kotlin.math.floor

/**
 * Official Tanzania Commission for Universities (TCU) 5.0 undergraduate grading scale
 * with 1-decimal truncation (never rounding up, e.g. 4.39 -> 4.3).
 */
enum class TcuGrade(
    val label: String,
    val gradePoint: Double?,
    val percentRange: String,
    val countsInGpa: Boolean
) {
    A("A", 5.0, "70–100%", true),
    B_PLUS("B+", 4.0, "60–69.9%", true),
    B("B", 3.0, "50–59.9%", true),
    C("C", 2.0, "40–49.9%", true),
    D("D", 1.0, "35–39.9%", true),
    E("E/F", 0.0, "0–34.9%", true),
    PASS("P", null, "Pass", false),
    PENDING("—", null, "Pending", false);

    companion object {
        fun fromStored(raw: String): TcuGrade =
            entries.firstOrNull { it.name == raw || it.label.equals(raw, ignoreCase = true) } ?: PENDING

        fun fromPercentage(score: Double): TcuGrade = when {
            score >= 70.0 -> A
            score >= 60.0 -> B_PLUS
            score >= 50.0 -> B
            score >= 40.0 -> C
            score >= 35.0 -> D
            else -> E
        }
    }
}

enum class TcuDegreeClass(
    val label: String,
    val labelSw: String,
    val minGpa: Double,
    val maxGpa: Double
) {
    FIRST_CLASS("First Class", "Daraja la Kwanza", 4.4, 5.0),
    UPPER_SECOND("Upper Second", "Daraja la Pili Juu", 3.5, 4.3),
    LOWER_SECOND("Lower Second", "Daraja la Pili Chini", 2.7, 3.4),
    PASS("Pass", "Ufaulu", 2.0, 2.6),
    FAIL("Fail / Discontinue", "Kufeli", 0.0, 1.9);
}

data class GpaCourseEntry(
    val id: String,
    val courseCode: String,
    val courseName: String,
    val credits: Double,
    val grade: TcuGrade = TcuGrade.PENDING
)

data class GpaSemester(
    val id: String,
    val title: String,
    val courses: List<GpaCourseEntry> = emptyList()
)

data class GpaSummary(
    val gpa: Double,
    val totalCredits: Double,
    val totalQualityPoints: Double,
    val degreeClass: TcuDegreeClass
)

data class TargetGpaEstimate(
    val achievable: Boolean,
    val requiredAverageGpa: Double,
    val message: String
)

object TcuGpaCalculator {

    /**
     * TCU official 1-decimal truncation: e.g. 4.39 -> 4.3, 3.499 -> 3.4.
     * Adds tiny epsilon (1e-9) before floor to avoid IEEE-754 drift like 4.3 * 10 = 42.999999999.
     */
    fun truncateOneDecimal(value: Double): Double {
        if (!value.isFinite()) return 0.0
        val clamped = value.coerceIn(0.0, 5.0)
        return floor(clamped * 10.0 + 1e-9) / 10.0
    }

    fun formatGpa(value: Double): String =
        String.format(java.util.Locale.US, "%.1f", truncateOneDecimal(value))

    fun classify(truncatedGpa: Double): TcuDegreeClass {
        val g = truncateOneDecimal(truncatedGpa)
        return when {
            g >= 4.4 -> TcuDegreeClass.FIRST_CLASS
            g >= 3.5 -> TcuDegreeClass.UPPER_SECOND
            g >= 2.7 -> TcuDegreeClass.LOWER_SECOND
            g >= 2.0 -> TcuDegreeClass.PASS
            else -> TcuDegreeClass.FAIL
        }
    }

    fun calculateCourses(courses: List<GpaCourseEntry>): GpaSummary {
        var weightedSum = 0.0
        var totalCredits = 0.0
        for (course in courses) {
            val gp = course.grade.gradePoint
            if (course.grade.countsInGpa && gp != null && course.credits > 0.0) {
                weightedSum += gp * course.credits
                totalCredits += course.credits
            }
        }
        val raw = if (totalCredits > 0.0) weightedSum / totalCredits else 0.0
        val truncated = truncateOneDecimal(raw)
        return GpaSummary(
            gpa = truncated,
            totalCredits = totalCredits,
            totalQualityPoints = weightedSum,
            degreeClass = classify(truncated)
        )
    }

    fun calculateCumulative(semesters: List<GpaSemester>): GpaSummary =
        calculateCourses(semesters.flatMap { it.courses })

    fun requiredGpaForTarget(
        currentQualityPoints: Double,
        completedCredits: Double,
        remainingCredits: Double,
        targetGpa: Double
    ): TargetGpaEstimate {
        if (remainingCredits <= 0.0) {
            return TargetGpaEstimate(
                achievable = false,
                requiredAverageGpa = 0.0,
                message = "Enter remaining credits greater than 0."
            )
        }
        val target = targetGpa.coerceIn(0.0, 5.0)
        val neededTotal = target * (completedCredits + remainingCredits)
        val required = (neededTotal - currentQualityPoints) / remainingCredits
        return when {
            required <= 0.0 -> TargetGpaEstimate(
                achievable = true,
                requiredAverageGpa = 0.0,
                message = "You have already secured ${String.format(java.util.Locale.US, "%.1f", target)} GPA."
            )
            required > 5.0 -> TargetGpaEstimate(
                achievable = false,
                requiredAverageGpa = required,
                message = "Needs ${String.format(java.util.Locale.US, "%.2f", required)} across remaining credits (above 5.0 max)."
            )
            else -> TargetGpaEstimate(
                achievable = true,
                requiredAverageGpa = required,
                message = "Average at least ${String.format(java.util.Locale.US, "%.2f", required)} GPA over your remaining credits."
            )
        }
    }
}
