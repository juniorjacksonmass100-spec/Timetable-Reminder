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

enum class AssessmentSplitPreset(
    val label: String,
    val cwWeight: Double,
    val ueWeight: Double
) {
    SPLIT_40_60("40 / 60", 40.0, 60.0),
    SPLIT_50_50("50 / 50", 50.0, 50.0),
    SPLIT_30_70("30 / 70", 30.0, 70.0),
    CUSTOM("Custom", 40.0, 60.0);

    companion object {
        fun fromCwWeight(cw: Double): AssessmentSplitPreset = when {
            kotlin.math.abs(cw - 40.0) < 0.01 -> SPLIT_40_60
            kotlin.math.abs(cw - 50.0) < 0.01 -> SPLIT_50_50
            kotlin.math.abs(cw - 30.0) < 0.01 -> SPLIT_30_70
            else -> CUSTOM
        }
    }
}

data class GpaAssessmentItem(
    val label: String,
    val weightPercent: Double,
    val scoreObtained: Double? = null
)

data class GpaCourseEntry(
    val id: String,
    val courseCode: String,
    val courseName: String,
    val credits: Double,
    val grade: TcuGrade = TcuGrade.PENDING,
    val cwWeight: Double = 40.0,
    val courseworkScore: Double? = null,
    val minUePassPercent: Double? = null,
    val assessments: List<GpaAssessmentItem> = emptyList()
) {
    val ueWeight: Double get() = (100.0 - cwWeight.coerceIn(0.0, 100.0)).coerceIn(0.0, 100.0)

    fun effectiveCwScore(): Double? =
        TcuGpaCalculator.totalScoredFromSources(assessments)
            ?: courseworkScore?.coerceIn(0.0, cwWeight.coerceAtLeast(0.0))

    fun gradedCwWeight(): Double =
        if (assessments.any { it.scoreObtained != null }) {
            TcuGpaCalculator.totalGradedWeightFromSources(assessments)
        } else if (courseworkScore != null) {
            cwWeight.coerceIn(0.0, 100.0)
        } else {
            0.0
        }
}

data class SourceTargetHint(
    val label: String,
    val weightPercent: Double,
    val recommendedScore: Double
)

data class CourseTargetEstimate(
    val targetGrade: TcuGrade,
    val requiredTotalPercent: Double,
    val cwWeight: Double,
    val ueWeight: Double,
    val currentCwScore: Double,
    val remainingCwWeight: Double,
    val recommendedRemainingCwMarks: Double,
    val requiredUeMarks: Double,
    val requiredUePercent: Double,
    val minUePassFloorMarks: Double?,
    val achievable: Boolean,
    val summary: String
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

    fun minPercentForGrade(grade: TcuGrade): Double = when (grade) {
        TcuGrade.A -> 70.0
        TcuGrade.B_PLUS -> 60.0
        TcuGrade.B -> 50.0
        TcuGrade.C -> 40.0
        TcuGrade.D -> 35.0
        else -> 0.0
    }

    fun nearestTargetGrade(requiredAverageGpa: Double): TcuGrade = when {
        requiredAverageGpa > 4.0 -> TcuGrade.A
        requiredAverageGpa > 3.0 -> TcuGrade.B_PLUS
        requiredAverageGpa > 2.0 -> TcuGrade.B
        requiredAverageGpa > 1.0 -> TcuGrade.C
        else -> TcuGrade.D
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

    /**
     * Estimates exact remaining Coursework (CW) and University Exam (UE) marks required
     * to reach [targetGrade] under a custom CW/UE split (default 40/60, supports 50/50 & custom).
     */
    fun estimateModuleTarget(
        cwWeight: Double,
        currentCwScore: Double?,
        gradedCwWeight: Double? = null,
        targetGrade: TcuGrade,
        minUePassPercent: Double? = null
    ): CourseTargetEstimate {
        val cleanCwWeight = cwWeight.coerceIn(0.0, 100.0)
        val cleanUeWeight = (100.0 - cleanCwWeight).coerceIn(0.0, 100.0)
        val requiredTotal = minPercentForGrade(targetGrade)
        val currentCw = (currentCwScore ?: 0.0).coerceIn(0.0, cleanCwWeight)
        val effectiveGradedCw = (gradedCwWeight ?: if (currentCwScore != null) cleanCwWeight else 0.0)
            .coerceIn(0.0, cleanCwWeight)
        val remainingCwWeight = (cleanCwWeight - effectiveGradedCw).coerceAtLeast(0.0)
        val minUeFloor = minUePassPercent?.takeIf { it > 0.0 }?.let { cleanUeWeight * (it.coerceIn(0.0, 100.0) / 100.0) }

        val targetRate = (requiredTotal / 100.0).coerceIn(0.0, 1.0)
        // Balanced recommendation: aim at targetRate (slightly boosted by 5% buffer capped at remaining weight) for CW still ahead
        val recommendedRemainingCw = if (remainingCwWeight > 0.0) {
            (remainingCwWeight * (targetRate + 0.05).coerceAtMost(0.95)).coerceIn(0.0, remainingCwWeight)
        } else {
            0.0
        }

        val rawNeededFromUe = requiredTotal - currentCw - recommendedRemainingCw
        val ueMarksNeededWithPlan = maxOf(rawNeededFromUe, minUeFloor ?: 0.0).coerceAtLeast(0.0)

        // Strict feasibility check: even scoring 100% on remaining CW, can the student still hit targetTotal?
        val minPossibleUe = maxOf(requiredTotal - currentCw - remainingCwWeight, minUeFloor ?: 0.0).coerceAtLeast(0.0)
        val achievable = minPossibleUe <= cleanUeWeight + 1e-6

        val finalUeMarks = if (ueMarksNeededWithPlan <= cleanUeWeight) ueMarksNeededWithPlan else minPossibleUe
        val uePercent = if (cleanUeWeight > 0.0) (finalUeMarks / cleanUeWeight) * 100.0 else 0.0

        val fmt = { v: Double -> String.format(java.util.Locale.US, "%.1f", v).removeSuffix(".0") }
        val summary = when {
            !achievable -> "Even with full remaining coursework, ${targetGrade.label} (${fmt(requiredTotal)}%) needs ${fmt(minPossibleUe)}/${fmt(cleanUeWeight)} in UE (above max)."
            remainingCwWeight > 0.0 -> "Aim for ${fmt(recommendedRemainingCw)}/${fmt(remainingCwWeight)} in remaining tests/assignments and ${fmt(finalUeMarks)}/${fmt(cleanUeWeight)} (${fmt(uePercent)}%) in UE for ${targetGrade.label}."
            else -> "With ${fmt(currentCw)}/${fmt(cleanCwWeight)} CW, score at least ${fmt(finalUeMarks)}/${fmt(cleanUeWeight)} (${fmt(uePercent)}%) in UE for ${targetGrade.label}."
        }

        return CourseTargetEstimate(
            targetGrade = targetGrade,
            requiredTotalPercent = requiredTotal,
            cwWeight = cleanCwWeight,
            ueWeight = cleanUeWeight,
            currentCwScore = currentCw,
            remainingCwWeight = remainingCwWeight,
            recommendedRemainingCwMarks = recommendedRemainingCw,
            requiredUeMarks = finalUeMarks,
            requiredUePercent = uePercent,
            minUePassFloorMarks = minUeFloor,
            achievable = achievable,
            summary = summary
        )
    }

    /**
     * Starter coursework mark sources (10% each, fully editable and deletable by the student).
     */
    fun defaultCourseworkSources(): List<GpaAssessmentItem> = listOf(
        GpaAssessmentItem(label = "Individual Assignments", weightPercent = 10.0, scoreObtained = null),
        GpaAssessmentItem(label = "Tutorials", weightPercent = 10.0, scoreObtained = null)
    )

    fun totalAllocatedWeight(sources: List<GpaAssessmentItem>): Double =
        sources.sumOf { it.weightPercent.coerceAtLeast(0.0) }

    fun totalScoredFromSources(sources: List<GpaAssessmentItem>): Double? =
        if (sources.any { it.scoreObtained != null }) {
            sources.sumOf { (it.scoreObtained ?: 0.0).coerceIn(0.0, it.weightPercent.coerceAtLeast(0.0)) }
        } else {
            null
        }

    fun totalGradedWeightFromSources(sources: List<GpaAssessmentItem>): Double =
        sources.filter { it.scoreObtained != null }.sumOf { it.weightPercent.coerceAtLeast(0.0) }

    /**
     * Distributes recommended remaining CW marks across ungraded sources proportionally to each source's weight.
     */
    fun estimateSourceTargets(
        sources: List<GpaAssessmentItem>,
        recommendedRemainingCwMarks: Double
    ): List<SourceTargetHint> {
        val ungraded = sources.filter { it.scoreObtained == null && it.weightPercent > 0.0 }
        val totalUngradedWeight = ungraded.sumOf { it.weightPercent }
        if (ungraded.isEmpty() || totalUngradedWeight <= 0.0) return emptyList()
        val targetMarks = recommendedRemainingCwMarks.coerceAtLeast(0.0)
        return ungraded.map { item ->
            val share = (item.weightPercent / totalUngradedWeight) * targetMarks
            SourceTargetHint(
                label = item.label.ifBlank { "Source" },
                weightPercent = item.weightPercent,
                recommendedScore = share.coerceIn(0.0, item.weightPercent)
            )
        }
    }

    /**
     * Single-source-of-truth coursework estimator: derives total CW points, UE points (100 - CW),
     * earned marks, remaining marks, and per-source target hints directly from the student's
     * coursework sources without requiring any manual CW% input.
     */
    fun estimateFromSources(
        sources: List<GpaAssessmentItem>,
        targetGrade: TcuGrade,
        minUePassPercent: Double? = null
    ): AutoCourseworkEstimate {
        val rawTotalCw = totalAllocatedWeight(sources)
        val exceedsHundred = rawTotalCw > 100.0 + 1e-6
        val cwPoints = rawTotalCw.coerceIn(0.0, 100.0)
        val uePoints = (100.0 - cwPoints).coerceAtLeast(0.0)
        val hasAnyScore = sources.any { it.scoreObtained != null }
        val earned = totalScoredFromSources(sources) ?: 0.0
        val graded = totalGradedWeightFromSources(sources).coerceIn(0.0, cwPoints)
        val remaining = (cwPoints - graded).coerceAtLeast(0.0)

        val moduleEstimate = estimateModuleTarget(
            cwWeight = cwPoints,
            currentCwScore = if (hasAnyScore) earned else null,
            gradedCwWeight = graded,
            targetGrade = targetGrade,
            minUePassPercent = minUePassPercent
        )
        val sourceHints = estimateSourceTargets(
            sources = sources,
            recommendedRemainingCwMarks = moduleEstimate.recommendedRemainingCwMarks
        )

        return AutoCourseworkEstimate(
            totalCwPoints = rawTotalCw,
            uePoints = uePoints,
            earnedCwPoints = earned,
            gradedCwPoints = graded,
            remainingCwPoints = remaining,
            exceedsHundred = exceedsHundred,
            moduleEstimate = moduleEstimate,
            sourceTargetHints = sourceHints
        )
    }
}

data class AutoCourseworkEstimate(
    val totalCwPoints: Double,
    val uePoints: Double,
    val earnedCwPoints: Double,
    val gradedCwPoints: Double,
    val remainingCwPoints: Double,
    val exceedsHundred: Boolean,
    val moduleEstimate: CourseTargetEstimate,
    val sourceTargetHints: List<SourceTargetHint>
)
