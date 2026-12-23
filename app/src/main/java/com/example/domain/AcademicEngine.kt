package com.example.domain

import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

// ──────────────────────────────────────────────────────────────────────────────
// 1. AUTOMATIC WEIGHTED COURSEWORK ENGINE (Strictly Grade-Free)
// ──────────────────────────────────────────────────────────────────────────────

enum class AssessmentIssue {
    INVALID_MAX_MARKS,
    NEGATIVE_WEIGHT,
    NEGATIVE_OBTAINED,
    EXCEEDS_MAX_MARKS,
    DUPLICATE_LABEL
}

data class AssessmentComponent(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val maxMarks: Double = 100.0,
    val weight: Double = 10.0,
    val obtainedMarks: Double? = null
) {
    val isCompleted: Boolean get() = obtainedMarks != null
}

data class CourseworkRecord(
    val id: String = UUID.randomUUID().toString(),
    val courseCode: String,
    val courseName: String = "",
    val maxCwMarks: Double = 40.0,
    val maxUeMarks: Double = 60.0,
    val components: List<AssessmentComponent> = emptyList(),
    val ueObtainedMarks: Double? = null,
    val ueScorePercent: Double? = null
) {
    /** Resolves UE score out of 100%, migrating legacy raw [ueObtainedMarks] if needed. */
    fun resolvedUePercent(): Double? = when {
        ueScorePercent != null && ueScorePercent.isFinite() -> ueScorePercent
        ueObtainedMarks != null && ueObtainedMarks.isFinite() && maxUeMarks > 0.0 ->
            (ueObtainedMarks / maxUeMarks) * 100.0
        else -> null
    }

    /** Auto-scaled UE marks = (UE % / 100) × maxUeMarks. */
    fun scaledUeMarks(): Double? {
        val pct = resolvedUePercent() ?: return null
        if (pct < 0.0 || pct > 100.0 + 1e-4 || maxUeMarks < 0.0) return null
        return (pct / 100.0) * maxUeMarks
    }
}

data class ComponentEvaluation(
    val component: AssessmentComponent,
    val weightedScore: Double?,
    val percentObtained: Double?,
    val issues: List<AssessmentIssue>,
    val skippedAsDuplicate: Boolean
) {
    val isValid: Boolean get() = issues.isEmpty()
}

/**
 * Result of evaluating a [CourseworkRecord]. Intentionally contains NO letter grade —
 * grades are computed exclusively from combined CW + UE marks via [GpaEngine].
 */
data class CourseworkCalculationResult(
    val evaluations: List<ComponentEvaluation>,
    val maxCwMarks: Double,
    val maxUeMarks: Double,
    val maxTotalValid: Boolean,
    val totalAllocatedWeight: Double,
    val weightMatchesMaxCw: Boolean,
    val weightDifference: Double,
    val duplicateLabels: Set<String>,
    val earnedCwMarks: Double,
    val gradedWeight: Double,
    val remainingCwWeight: Double,
    val cwPercentageOfMax: Double,
    val cwPercentageOfGraded: Double?,
    val isCourseworkComplete: Boolean,
    val ueObtainedMarks: Double?,
    val ueScorePercent: Double? = null,
    val ueError: String?,
    val finalCombinedMarks: Double?,
    val hasValidationErrors: Boolean,
    val statusMessage: String
)

object CourseworkEngine {
    private const val EPS = 1e-4

    fun normalizeLabel(label: String): String =
        label.trim().replace(Regex("\\s+"), " ").lowercase(Locale.US)

    /**
     * Formula: Weighted Score = (Obtained Marks / Maximum Possible Marks) × Assessment Weight.
     */
    fun computeWeightedScore(obtainedMarks: Double, maxMarks: Double, weight: Double): Double? {
        if (!obtainedMarks.isFinite() || !maxMarks.isFinite() || !weight.isFinite()) return null
        if (maxMarks <= 0.0 || weight < 0.0 || obtainedMarks < 0.0 || obtainedMarks > maxMarks + EPS) return null
        return (obtainedMarks / maxMarks) * weight
    }

    fun evaluate(record: CourseworkRecord): CourseworkCalculationResult {
        val cleanMaxCw = record.maxCwMarks.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val cleanMaxUe = record.maxUeMarks.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val maxTotalValid = cleanMaxCw > 0.0 && abs((cleanMaxCw + cleanMaxUe) - 100.0) <= 0.05

        // Detect duplicate labels (non-blank) while keeping first occurrence in calculations
        val labelCounts = mutableMapOf<String, Int>()
        record.components.forEach { comp ->
            val key = normalizeLabel(comp.label)
            if (key.isNotEmpty()) labelCounts[key] = (labelCounts[key] ?: 0) + 1
        }
        val duplicateKeys = labelCounts.filterValues { it > 1 }.keys
        val seenKeys = mutableSetOf<String>()

        var totalAllocatedWeight = 0.0
        var earnedCw = 0.0
        var gradedWeight = 0.0
        var anyComponentIssue = false

        val evaluations = record.components.map { comp ->
            val issues = mutableListOf<AssessmentIssue>()
            val key = normalizeLabel(comp.label)
            val isDuplicate = key.isNotEmpty() && key in duplicateKeys
            val skippedAsDuplicate = if (isDuplicate) {
                if (seenKeys.contains(key)) {
                    true
                } else {
                    seenKeys.add(key)
                    false
                }
            } else false

            if (isDuplicate) issues.add(AssessmentIssue.DUPLICATE_LABEL)
            if (!comp.maxMarks.isFinite() || comp.maxMarks <= 0.0) issues.add(AssessmentIssue.INVALID_MAX_MARKS)
            if (!comp.weight.isFinite() || comp.weight < 0.0) issues.add(AssessmentIssue.NEGATIVE_WEIGHT)

            val obt = comp.obtainedMarks
            if (obt != null) {
                if (!obt.isFinite() || obt < 0.0) {
                    issues.add(AssessmentIssue.NEGATIVE_OBTAINED)
                } else if (comp.maxMarks > 0.0 && obt > comp.maxMarks + EPS) {
                    issues.add(AssessmentIssue.EXCEEDS_MAX_MARKS)
                }
            }

            if (issues.isNotEmpty()) anyComponentIssue = true

            val numericValid = issues.none {
                it == AssessmentIssue.INVALID_MAX_MARKS ||
                    it == AssessmentIssue.NEGATIVE_WEIGHT ||
                    it == AssessmentIssue.NEGATIVE_OBTAINED ||
                    it == AssessmentIssue.EXCEEDS_MAX_MARKS
            }

            val weighted = if (obt != null && numericValid) {
                computeWeightedScore(obt, comp.maxMarks, comp.weight)
            } else null
            val pct = if (obt != null && comp.maxMarks > 0.0 && obt >= 0.0 && obt <= comp.maxMarks + EPS) {
                (obt / comp.maxMarks) * 100.0
            } else null

            if (!skippedAsDuplicate) {
                if (comp.weight.isFinite() && comp.weight >= 0.0) {
                    totalAllocatedWeight += comp.weight
                }
                if (weighted != null) {
                    earnedCw += weighted
                    gradedWeight += comp.weight.coerceAtLeast(0.0)
                }
            }

            ComponentEvaluation(
                component = comp,
                weightedScore = weighted,
                percentObtained = pct,
                issues = issues,
                skippedAsDuplicate = skippedAsDuplicate
            )
        }

        val weightDiff = totalAllocatedWeight - cleanMaxCw
        val weightMatchesMaxCw = record.components.isNotEmpty() && abs(weightDiff) <= 0.05
        val remainingCw = (cleanMaxCw - gradedWeight).coerceAtLeast(0.0)
        val cwPctOfMax = if (cleanMaxCw > 0.0) (earnedCw / cleanMaxCw) * 100.0 else 0.0
        val cwPctOfGraded = if (gradedWeight > 0.0) (earnedCw / gradedWeight) * 100.0 else null
        val isComplete = record.components.isNotEmpty() &&
            !anyComponentIssue &&
            weightMatchesMaxCw &&
            remainingCw <= 0.05

        val uePct = record.resolvedUePercent()
        val ueError = when {
            uePct == null -> null
            !uePct.isFinite() || uePct < 0.0 -> "UE score % cannot be negative."
            uePct > 100.0 + EPS -> "UE score % cannot exceed 100%."
            else -> null
        }

        val scaledUe = if (uePct != null && ueError == null) {
            (uePct / 100.0) * cleanMaxUe
        } else null

        val finalCombined = if (scaledUe != null && !anyComponentIssue) {
            earnedCw + scaledUe
        } else null

        val hasErrors = anyComponentIssue || !maxTotalValid || (record.components.isNotEmpty() && !weightMatchesMaxCw) || ueError != null

        val statusMessage = when {
            !maxTotalValid -> "Max CW (${fmtNum(cleanMaxCw)}) + Max UE (${fmtNum(cleanMaxUe)}) must equal 100."
            duplicateKeys.isNotEmpty() -> "Duplicate assessment found (${duplicateKeys.first()}). Rename or remove duplicate."
            anyComponentIssue -> "Fix highlighted assessment values to keep totals accurate."
            record.components.isEmpty() -> "Add coursework assessments whose weights sum to ${fmtNum(cleanMaxCw)}."
            !weightMatchesMaxCw -> {
                val dir = if (weightDiff > 0) "over" else "short of"
                "Weights total ${fmtNum(totalAllocatedWeight)} (${fmtNum(abs(weightDiff))} $dir Max CW ${fmtNum(cleanMaxCw)})."
            }
            !isComplete -> "Earned ${fmtNum(earnedCw)} / ${fmtNum(cleanMaxCw)} CW • ${fmtNum(remainingCw)} remaining."
            finalCombined != null && scaledUe != null ->
                "Final combined mark: ${fmtNum(finalCombined)} / 100 (CW ${fmtNum(earnedCw)} + UE ${fmtNum(scaledUe)})."
            else -> "Coursework complete: ${fmtNum(earnedCw)} / ${fmtNum(cleanMaxCw)} (${fmtNum(cwPctOfMax)}%). Enter UE % for final mark."
        }

        return CourseworkCalculationResult(
            evaluations = evaluations,
            maxCwMarks = cleanMaxCw,
            maxUeMarks = cleanMaxUe,
            maxTotalValid = maxTotalValid,
            totalAllocatedWeight = totalAllocatedWeight,
            weightMatchesMaxCw = weightMatchesMaxCw,
            weightDifference = weightDiff,
            duplicateLabels = duplicateKeys,
            earnedCwMarks = earnedCw,
            gradedWeight = gradedWeight,
            remainingCwWeight = remainingCw,
            cwPercentageOfMax = cwPctOfMax,
            cwPercentageOfGraded = cwPctOfGraded,
            isCourseworkComplete = isComplete,
            ueObtainedMarks = scaledUe,
            ueScorePercent = uePct,
            ueError = ueError,
            finalCombinedMarks = finalCombined,
            hasValidationErrors = hasErrors,
            statusMessage = statusMessage
        )
    }

    fun fmtNum(value: Double): String =
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
}

// ──────────────────────────────────────────────────────────────────────────────
// 2. CONFIGURABLE GRADING SCALE & ACTUAL GPA ENGINE
// ──────────────────────────────────────────────────────────────────────────────

enum class GradingScalePreset(val labelEn: String, val labelSw: String) {
    TCU_5("TCU 5.0", "TCU 5.0"),
    SCALE_4("4.0 Scale", "Kiwango 4.0"),
    CUSTOM("Custom", "Maalum");

    companion object {
        fun fromStored(raw: String?): GradingScalePreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TCU_5
    }
}

enum class TruncationMode(val labelEn: String, val labelSw: String) {
    TRUNCATE_1_DECIMAL("1-dec truncate (4.39 → 4.3)", "Desimali 1 (4.39 → 4.3)"),
    ROUND_2_DECIMALS("2-dec round (3.567 → 3.57)", "Desimali 2 (3.567 → 3.57)");

    companion object {
        fun fromStored(raw: String?): TruncationMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TRUNCATE_1_DECIMAL
    }
}

data class GradeBand(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val minPercent: Double,
    val maxPercent: Double,
    val gradePoint: Double?,
    val countsInGpa: Boolean = true
)

data class DegreeClassBand(
    val label: String,
    val minGpa: Double,
    val maxGpa: Double
)

data class GradingScaleConfig(
    val id: String,
    val name: String,
    val preset: GradingScalePreset,
    val maxGradePoint: Double,
    val truncationMode: TruncationMode,
    val bands: List<GradeBand>,
    val degreeClasses: List<DegreeClassBand> = emptyList(),
    val enforceMinUePass: Boolean = true,
    val minUePassPercent: Double = 40.0
) {
    companion object {
        fun tcu5Default(): GradingScaleConfig = GradingScaleConfig(
            id = "preset_tcu_5",
            name = "TCU 5.0 (Tanzania)",
            preset = GradingScalePreset.TCU_5,
            maxGradePoint = 5.0,
            truncationMode = TruncationMode.TRUNCATE_1_DECIMAL,
            bands = listOf(
                GradeBand("tcu_a", "A", 70.0, 100.0, 5.0, true),
                GradeBand("tcu_bp", "B+", 60.0, 69.99, 4.0, true),
                GradeBand("tcu_b", "B", 50.0, 59.99, 3.0, true),
                GradeBand("tcu_c", "C", 40.0, 49.99, 2.0, true),
                GradeBand("tcu_d", "D", 35.0, 39.99, 1.0, true),
                GradeBand("tcu_e", "E/F", 0.0, 34.99, 0.0, true)
            ),
            degreeClasses = listOf(
                DegreeClassBand("First Class", 4.4, 5.0),
                DegreeClassBand("Upper Second", 3.5, 4.3),
                DegreeClassBand("Lower Second", 2.7, 3.4),
                DegreeClassBand("Pass", 2.0, 2.6),
                DegreeClassBand("Fail / Discontinue", 0.0, 1.9)
            )
        )

        fun scale4Default(): GradingScaleConfig = GradingScaleConfig(
            id = "preset_scale_4",
            name = "Standard 4.0 Scale",
            preset = GradingScalePreset.SCALE_4,
            maxGradePoint = 4.0,
            truncationMode = TruncationMode.ROUND_2_DECIMALS,
            bands = listOf(
                GradeBand("s4_a", "A", 90.0, 100.0, 4.0, true),
                GradeBand("s4_am", "A-", 85.0, 89.99, 3.7, true),
                GradeBand("s4_bp", "B+", 80.0, 84.99, 3.3, true),
                GradeBand("s4_b", "B", 75.0, 79.99, 3.0, true),
                GradeBand("s4_bm", "B-", 70.0, 74.99, 2.7, true),
                GradeBand("s4_cp", "C+", 65.0, 69.99, 2.3, true),
                GradeBand("s4_c", "C", 60.0, 64.99, 2.0, true),
                GradeBand("s4_d", "D", 50.0, 59.99, 1.0, true),
                GradeBand("s4_f", "F", 0.0, 49.99, 0.0, true)
            ),
            degreeClasses = listOf(
                DegreeClassBand("Summa Cum Laude", 3.8, 4.0),
                DegreeClassBand("Magna Cum Laude", 3.5, 3.79),
                DegreeClassBand("Cum Laude", 3.2, 3.49),
                DegreeClassBand("Good Standing", 2.0, 3.19),
                DegreeClassBand("Academic Probation", 0.0, 1.99)
            )
        )

        fun customFromBase(base: GradingScaleConfig = tcu5Default()): GradingScaleConfig =
            base.copy(
                id = "custom_scale",
                name = "Custom University Scale",
                preset = GradingScalePreset.CUSTOM,
                bands = base.bands.map { it.copy(id = UUID.randomUUID().toString()) }
            )

        fun forPreset(preset: GradingScalePreset): GradingScaleConfig = when (preset) {
            GradingScalePreset.TCU_5 -> tcu5Default()
            GradingScalePreset.SCALE_4 -> scale4Default()
            GradingScalePreset.CUSTOM -> customFromBase()
        }
    }
}

/**
 * Course record inside the Actual GPA Calculator.
 * [credits] is nullable — NEVER auto-defaulted to 3.0 — so GPA math skips incomplete entries.
 * Grades are NEVER entered manually; they are auto-derived from CW + auto-scaled UE % via [GpaEngine].
 */
data class AcademicCourseRecord(
    val id: String = UUID.randomUUID().toString(),
    val courseCode: String,
    val courseName: String = "",
    val credits: Double? = null,
    val coursework: CourseworkRecord? = null,
    val directFinalMark: Double? = null,
    val legacyGradeLabel: String? = null,
    val maxCwMarks: Double = 40.0,
    val maxUeMarks: Double = 60.0,
    val manualCwMarks: Double? = null,
    val ueScorePercent: Double? = null
) {
    fun effectiveMaxCw(): Double = coursework?.maxCwMarks ?: maxCwMarks
    fun effectiveMaxUe(): Double = coursework?.maxUeMarks ?: maxUeMarks

    fun resolveCwMarks(): Double? {
        val cw = coursework
        if (cw != null && cw.components.isNotEmpty()) {
            return CourseworkEngine.evaluate(cw).earnedCwMarks.coerceIn(0.0, cw.maxCwMarks.coerceAtLeast(0.0))
        }
        return manualCwMarks?.takeIf { it.isFinite() }?.coerceIn(0.0, effectiveMaxCw().coerceAtLeast(0.0))
    }

    fun resolveUePercent(): Double? {
        if (ueScorePercent != null && ueScorePercent.isFinite()) {
            return ueScorePercent.coerceIn(0.0, 100.0)
        }
        return coursework?.resolvedUePercent()?.coerceIn(0.0, 100.0)
    }

    fun resolveScaledUeMarks(): Double? {
        val pct = resolveUePercent() ?: return null
        return (pct / 100.0) * effectiveMaxUe().coerceAtLeast(0.0)
    }

    fun resolveFinalMark(): Double? {
        val cw = resolveCwMarks()
        val ue = resolveScaledUeMarks()
        if (cw != null && ue != null) {
            return (cw + ue).coerceIn(0.0, 100.0)
        }
        if (directFinalMark != null && directFinalMark.isFinite()) {
            return directFinalMark.coerceIn(0.0, 100.0)
        }
        return null
    }
}

data class ResolvedCourseGrade(
    val band: GradeBand?,
    val finalMark: Double?,
    val uePercent: Double?,
    val isLegacyReadOnly: Boolean,
    val failedMinUePass: Boolean
)

data class AcademicSemester(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val courses: List<AcademicCourseRecord> = emptyList()
)

data class ComputedGpaSummary(
    val gpa: Double,
    val totalCredits: Double,
    val totalQualityPoints: Double,
    val gradedCourseCount: Int,
    val missingCreditsCount: Int,
    val pendingMarksCount: Int,
    val classification: String?,
    val maxGradePoint: Double,
    val truncationMode: TruncationMode
)

object GpaEngine {
    fun applyRounding(value: Double, mode: TruncationMode, maxGpa: Double): Double {
        if (!value.isFinite()) return 0.0
        val clamped = value.coerceIn(0.0, maxGpa.coerceAtLeast(0.0))
        return when (mode) {
            TruncationMode.TRUNCATE_1_DECIMAL -> floor(clamped * 10.0 + 1e-9) / 10.0
            TruncationMode.ROUND_2_DECIMALS -> round(clamped * 100.0) / 100.0
        }
    }

    fun formatGpa(value: Double, mode: TruncationMode): String = when (mode) {
        TruncationMode.TRUNCATE_1_DECIMAL -> String.format(Locale.US, "%.1f", value)
        TruncationMode.ROUND_2_DECIMALS -> String.format(Locale.US, "%.2f", value)
    }

    /** Maps a final combined numeric mark (0–100) into the matching configured [GradeBand]. */
    fun resolveGrade(finalMark: Double?, scale: GradingScaleConfig): GradeBand? {
        if (finalMark == null || !finalMark.isFinite()) return null
        val clean = finalMark.coerceIn(0.0, 100.0)
        val sorted = scale.bands.sortedByDescending { it.minPercent }
        return sorted.firstOrNull { clean >= it.minPercent - 1e-6 && clean <= it.maxPercent + 1e-6 }
            ?: sorted.firstOrNull { clean >= it.minPercent - 1e-6 }
            ?: sorted.lastOrNull()
    }

    fun resolveLegacyGradeByLabel(label: String?, scale: GradingScaleConfig): GradeBand? {
        if (label.isNullOrBlank()) return null
        return scale.bands.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) }
    }

    /**
     * Derives a course's grade strictly from CW + auto-scaled UE % and the configurable
     * minimum UE pass rule. Falls back to read-only legacy grade ONLY if no CW/UE final exists.
     */
    fun resolveCourseGrade(course: AcademicCourseRecord, scale: GradingScaleConfig): ResolvedCourseGrade {
        val uePct = course.resolveUePercent()
        val finalMark = course.resolveFinalMark()
        if (finalMark != null) {
            val failedUe = scale.enforceMinUePass && uePct != null && uePct < scale.minUePassPercent - 1e-6
            val band = if (failedUe) {
                scale.bands
                    .filter { it.countsInGpa && it.gradePoint != null }
                    .minByOrNull { it.gradePoint ?: Double.MAX_VALUE }
            } else {
                resolveGrade(finalMark, scale)
            }
            return ResolvedCourseGrade(
                band = band,
                finalMark = finalMark,
                uePercent = uePct,
                isLegacyReadOnly = false,
                failedMinUePass = failedUe
            )
        }
        val legacyBand = resolveLegacyGradeByLabel(course.legacyGradeLabel, scale)
        return ResolvedCourseGrade(
            band = legacyBand,
            finalMark = null,
            uePercent = uePct,
            isLegacyReadOnly = legacyBand != null,
            failedMinUePass = false
        )
    }

    fun classify(gpa: Double, scale: GradingScaleConfig): String? {
        val sorted = scale.degreeClasses.sortedByDescending { it.minGpa }
        return sorted.firstOrNull { gpa >= it.minGpa - 1e-6 }?.label
    }

    fun computeSummary(courses: List<AcademicCourseRecord>, scale: GradingScaleConfig): ComputedGpaSummary {
        var weightedSum = 0.0
        var totalCredits = 0.0
        var gradedCount = 0
        var missingCreditsCount = 0
        var pendingMarksCount = 0

        for (course in courses) {
            val cr = course.credits
            if (cr == null || !cr.isFinite() || cr <= 0.0) {
                missingCreditsCount++
                continue
            }
            val resolved = resolveCourseGrade(course, scale)
            val band = resolved.band
            val gp = band?.gradePoint
            if (band != null && band.countsInGpa && gp != null) {
                weightedSum += gp * cr
                totalCredits += cr
                gradedCount++
            } else {
                pendingMarksCount++
            }
        }

        val raw = if (totalCredits > 0.0) weightedSum / totalCredits else 0.0
        val gpa = applyRounding(raw, scale.truncationMode, scale.maxGradePoint)
        return ComputedGpaSummary(
            gpa = gpa,
            totalCredits = totalCredits,
            totalQualityPoints = weightedSum,
            gradedCourseCount = gradedCount,
            missingCreditsCount = missingCreditsCount,
            pendingMarksCount = pendingMarksCount,
            classification = if (totalCredits > 0.0) classify(gpa, scale) else null,
            maxGradePoint = scale.maxGradePoint,
            truncationMode = scale.truncationMode
        )
    }

    fun computeCumulative(semesters: List<AcademicSemester>, scale: GradingScaleConfig): ComputedGpaSummary =
        computeSummary(semesters.flatMap { it.courses }, scale)
}

// ──────────────────────────────────────────────────────────────────────────────
// 3. INDEPENDENT INTELLIGENT GPA ESTIMATOR (3 Strategies + Practical Combos)
// ──────────────────────────────────────────────────────────────────────────────

enum class PlanningStrategy(
    val labelEn: String,
    val labelSw: String,
    val shortDescEn: String
) {
    MINIMUM("Minimum", "Kima cha Chini", "Lowest practical grades that still hit your target"),
    BALANCED("Balanced", "Wastani", "Spreads effort evenly across all subjects"),
    HIGH_PERFORMANCE("High", "Juu Zaidi", "Builds a +0.3 GPA safety buffer above target");

    companion object {
        fun fromStored(raw: String?): PlanningStrategy =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

data class PracticalCombo(
    val label: String,
    val cwMarks: Double,
    val ueMarks: Double,
    val uePercent: Double,
    val tradeOff: String
)

data class EstimatorSubjectPlan(
    val id: String = UUID.randomUUID().toString(),
    val courseCode: String,
    val courseName: String = "",
    val credits: Double? = null,
    val difficulty: CourseDifficulty = CourseDifficulty.MEDIUM,
    val maxCwMarks: Double = 40.0,
    val maxUeMarks: Double = 60.0,
    val components: List<AssessmentComponent> = emptyList(),
    val ueObtainedMarks: Double? = null,
    val whatIfFinalPercent: Double? = null
)

data class SubjectTargetPlan(
    val subject: EstimatorSubjectPlan,
    val hasValidCredits: Boolean,
    val requiredGradeLabel: String,
    val requiredGradePoint: Double,
    val requiredFinalMarks: Double,
    val currentEarnedCw: Double,
    val remainingCwWeight: Double,
    val requiredCwTotal: Double,
    val requiredUeMarks: Double,
    val requiredUePercent: Double,
    val remainingMarksNeeded: Double,
    val maxPossibleFinalMark: Double,
    val achievable: Boolean,
    val studyRecommendation: String,
    val practicalCombos: List<PracticalCombo>
)

data class EstimatorStrategyResult(
    val strategy: PlanningStrategy,
    val targetGpa: Double,
    val effectiveGoalGpa: Double,
    val projectedGpa: Double,
    val maxPossibleGpa: Double,
    val achievable: Boolean,
    val missingCreditsCount: Int,
    val subjectPlans: List<SubjectTargetPlan>,
    val assumptions: List<String>,
    val summaryMessage: String
)

object GpaEstimatorEngine {
    private const val EPS = 1e-6

    fun estimate(
        subjects: List<EstimatorSubjectPlan>,
        targetGpa: Double,
        strategy: PlanningStrategy,
        scale: GradingScaleConfig,
        completedQualityPoints: Double = 0.0,
        completedCredits: Double = 0.0,
        enforceMinUePassPercent: Double? = 40.0
    ): EstimatorStrategyResult {
        val cleanTarget = targetGpa.coerceIn(0.0, scale.maxGradePoint)
        val effectiveGoal = if (strategy == PlanningStrategy.HIGH_PERFORMANCE) {
            (cleanTarget + 0.3).coerceAtMost(scale.maxGradePoint)
        } else {
            cleanTarget
        }

        val countingBands = scale.bands
            .filter { it.countsInGpa && it.gradePoint != null }
            .sortedBy { it.gradePoint }

        val assumptions = buildList {
            add("Grading scale: ${scale.name} (${scale.truncationMode.labelEn})")
            add("GPA is credit-weighted: Sum(Grade Points × Credits) ÷ Total Credits")
            if (enforceMinUePassPercent != null && enforceMinUePassPercent > 0.0) {
                add("Minimum exam pass rule: ${CourseworkEngine.fmtNum(enforceMinUePassPercent)}% of Max UE")
            }
            if (completedCredits > 0.0) {
                val base = GpaEngine.applyRounding(completedQualityPoints / completedCredits, scale.truncationMode, scale.maxGradePoint)
                add("Includes current CGPA: ${GpaEngine.formatGpa(base, scale.truncationMode)} across ${CourseworkEngine.fmtNum(completedCredits)} credits")
            }
            add("Difficulty guides target priority & study focus without changing GPA math")
        }

        if (subjects.isEmpty() || countingBands.isEmpty()) {
            val base = if (completedCredits > 0.0) {
                GpaEngine.applyRounding(completedQualityPoints / completedCredits, scale.truncationMode, scale.maxGradePoint)
            } else 0.0
            return EstimatorStrategyResult(
                strategy = strategy,
                targetGpa = cleanTarget,
                effectiveGoalGpa = effectiveGoal,
                projectedGpa = base,
                maxPossibleGpa = base,
                achievable = completedCredits > 0.0 && base + EPS >= cleanTarget,
                missingCreditsCount = 0,
                subjectPlans = emptyList(),
                assumptions = assumptions,
                summaryMessage = "Add subjects with credit units to generate your plan."
            )
        }

        // Evaluate locked CW / UE bounds for every subject
        data class SubjectBounds(
            val index: Int,
            val subject: EstimatorSubjectPlan,
            val validCredits: Double?,
            val earnedCw: Double,
            val gradedCwWeight: Double,
            val remainingCwWeight: Double,
            val maxPossibleFinal: Double,
            val minPossibleFinal: Double,
            val achievableBandIndices: List<Int>,
            val lockedWhatIfBandIdx: Int?
        )

        var missingCreditsCount = 0
        val boundsList = subjects.mapIndexed { idx, subj ->
            val cr = subj.credits?.takeIf { it.isFinite() && it > 0.0 }
            if (cr == null) missingCreditsCount++

            val cwEval = CourseworkEngine.evaluate(
                CourseworkRecord(
                    id = subj.id,
                    courseCode = subj.courseCode,
                    courseName = subj.courseName,
                    maxCwMarks = subj.maxCwMarks,
                    maxUeMarks = subj.maxUeMarks,
                    components = subj.components,
                    ueObtainedMarks = subj.ueObtainedMarks
                )
            )
            val earnedCw = cwEval.earnedCwMarks.coerceIn(0.0, subj.maxCwMarks.coerceAtLeast(0.0))
            val gradedCw = cwEval.gradedWeight.coerceIn(0.0, subj.maxCwMarks.coerceAtLeast(0.0))
            val remainingCw = (subj.maxCwMarks - gradedCw).coerceAtLeast(0.0)
            val ueLocked = subj.ueObtainedMarks?.takeIf { it.isFinite() && it >= 0.0 && it <= subj.maxUeMarks + EPS }
            val maxFinal = (earnedCw + remainingCw + (ueLocked ?: subj.maxUeMarks)).coerceIn(0.0, 100.0)
            val minFinal = (earnedCw + (ueLocked ?: 0.0)).coerceIn(0.0, 100.0)

            val achievableIndices = countingBands.indices.filter { bIdx ->
                countingBands[bIdx].minPercent <= maxFinal + EPS &&
                    countingBands[bIdx].maxPercent >= minFinal - EPS
            }.ifEmpty { listOf(countingBands.indices.lastOrNull { countingBands[it].minPercent <= maxFinal + EPS } ?: 0) }

            val whatIfIdx = subj.whatIfFinalPercent?.let { pct ->
                val band = GpaEngine.resolveGrade(pct.coerceIn(minFinal, maxFinal), scale)
                countingBands.indexOfFirst { it.id == band?.id }.takeIf { it >= 0 }
            }

            SubjectBounds(
                index = idx,
                subject = subj,
                validCredits = cr,
                earnedCw = earnedCw,
                gradedCwWeight = gradedCw,
                remainingCwWeight = remainingCw,
                maxPossibleFinal = maxFinal,
                minPossibleFinal = minFinal,
                achievableBandIndices = achievableIndices,
                lockedWhatIfBandIdx = whatIfIdx
            )
        }

        val validSubjects = boundsList.filter { it.validCredits != null }
        val plannedCredits = validSubjects.sumOf { it.validCredits ?: 0.0 }
        val totalCredits = completedCredits.coerceAtLeast(0.0) + plannedCredits

        // Position inside each subject's achievableBandIndices list
        val pos = IntArray(boundsList.size) { i ->
            val b = boundsList[i]
            if (b.lockedWhatIfBandIdx != null) {
                b.achievableBandIndices.indexOf(b.lockedWhatIfBandIdx).takeIf { it >= 0 } ?: 0
            } else {
                0
            }
        }

        fun bandAt(i: Int): GradeBand = countingBands[boundsList[i].achievableBandIndices[pos[i]]]

        fun projectedFor(positions: IntArray): Double {
            if (totalCredits <= 0.0) return 0.0
            val qp = completedQualityPoints.coerceAtLeast(0.0) + validSubjects.sumOf { b ->
                val band = countingBands[b.achievableBandIndices[positions[b.index]]]
                (band.gradePoint ?: 0.0) * (b.validCredits ?: 0.0)
            }
            return GpaEngine.applyRounding(qp / totalCredits, scale.truncationMode, scale.maxGradePoint)
        }

        // Max achievable GPA honoring locked marks & what-if overrides
        val maxPos = IntArray(boundsList.size) { i ->
            val b = boundsList[i]
            if (b.lockedWhatIfBandIdx != null) {
                b.achievableBandIndices.indexOf(b.lockedWhatIfBandIdx).takeIf { it >= 0 } ?: b.achievableBandIndices.lastIndex
            } else b.achievableBandIndices.lastIndex
        }
        val maxPossibleGpa = projectedFor(maxPos)

        // Start from lowest passing band (GP >= 2.0 if achievable) unless locked by what-if
        for (b in boundsList) {
            if (b.lockedWhatIfBandIdx != null) continue
            val passIdx = b.achievableBandIndices.indexOfFirst { (countingBands[it].gradePoint ?: 0.0) >= 2.0 }
            if (passIdx >= 0) pos[b.index] = passIdx
        }

        var currentGpa = projectedFor(pos)

        fun canUpgrade(b: SubjectBounds): Boolean =
            b.validCredits != null && b.lockedWhatIfBandIdx == null && pos[b.index] < b.achievableBandIndices.lastIndex

        when (strategy) {
            PlanningStrategy.MINIMUM, PlanningStrategy.HIGH_PERFORMANCE -> {
                // Tier-by-tier: EASY -> MEDIUM -> HARD, tie-broken by list order
                val tiers = listOf(CourseDifficulty.EASY, CourseDifficulty.MEDIUM, CourseDifficulty.HARD)
                for (tier in tiers) {
                    if (currentGpa + EPS >= effectiveGoal) break
                    val members = boundsList.filter { it.subject.difficulty == tier && canUpgrade(it) }
                    var stepped = true
                    while (currentGpa + EPS < effectiveGoal && stepped) {
                        stepped = false
                        val next = members
                            .filter { canUpgrade(it) }
                            .minByOrNull { pos[it.index] }
                        if (next != null) {
                            pos[next.index]++
                            currentGpa = projectedFor(pos)
                            stepped = true
                        }
                    }
                }
            }
            PlanningStrategy.BALANCED -> {
                // Raise the globally lowest grade-point subject first (tie-break: easier difficulty, then list order)
                var stepped = true
                while (currentGpa + EPS < effectiveGoal && stepped) {
                    stepped = false
                    val next = boundsList
                        .filter { canUpgrade(it) }
                        .minWithOrNull(
                            compareBy(
                                { bandAt(it.index).gradePoint ?: 0.0 },
                                { it.subject.difficulty.priority },
                                { it.index }
                            )
                        )
                    if (next != null) {
                        pos[next.index]++
                        currentGpa = projectedFor(pos)
                        stepped = true
                    }
                }
            }
        }

        val achievable = totalCredits > 0.0 && currentGpa + EPS >= cleanTarget

        val subjectPlans = boundsList.map { b ->
            val targetBand = bandAt(b.index)
            val subj = b.subject
            val desiredFinal = (subj.whatIfFinalPercent ?: targetBand.minPercent)
                .coerceIn(b.minPossibleFinal, b.maxPossibleFinal)
            val ueLocked = subj.ueObtainedMarks?.takeIf { it.isFinite() && it >= 0.0 && it <= subj.maxUeMarks + EPS }
            val minUeFloor = enforceMinUePassPercent
                ?.takeIf { it > 0.0 }
                ?.let { subj.maxUeMarks * (it.coerceIn(0.0, 100.0) / 100.0) }
                ?: 0.0

            val requiredRemainingTotal = (desiredFinal - b.earnedCw - (ueLocked ?: 0.0)).coerceAtLeast(0.0)

            // Balanced baseline CW/UE split for the target final mark
            val targetRate = (desiredFinal / 100.0).coerceIn(0.0, 1.0)
            val recRemainingCw = if (b.remainingCwWeight > 0.0) {
                (b.remainingCwWeight * (targetRate + 0.04).coerceAtMost(0.95)).coerceIn(0.0, b.remainingCwWeight)
            } else 0.0
            val recCwTotal = (b.earnedCw + recRemainingCw).coerceIn(0.0, subj.maxCwMarks)
            val recUe = ueLocked ?: maxOf(desiredFinal - recCwTotal, minUeFloor).coerceIn(0.0, subj.maxUeMarks)
            val recUePct = if (subj.maxUeMarks > 0.0) (recUe / subj.maxUeMarks) * 100.0 else 0.0
            val subjectAchievable = desiredFinal <= b.maxPossibleFinal + EPS &&
                recUe <= subj.maxUeMarks + EPS &&
                (b.earnedCw + b.remainingCwWeight + recUe) >= desiredFinal - 0.05

            val combos = buildPracticalCombos(
                desiredFinal = desiredFinal,
                earnedCw = b.earnedCw,
                remainingCw = b.remainingCwWeight,
                maxCw = subj.maxCwMarks,
                maxUe = subj.maxUeMarks,
                ueLocked = ueLocked,
                minUeFloor = minUeFloor
            )

            val recommendation = buildStudyNote(subj.difficulty, targetBand.label, recUePct, subjectAchievable, b.validCredits != null)

            SubjectTargetPlan(
                subject = subj,
                hasValidCredits = b.validCredits != null,
                requiredGradeLabel = targetBand.label,
                requiredGradePoint = targetBand.gradePoint ?: 0.0,
                requiredFinalMarks = desiredFinal,
                currentEarnedCw = b.earnedCw,
                remainingCwWeight = b.remainingCwWeight,
                requiredCwTotal = recCwTotal,
                requiredUeMarks = recUe,
                requiredUePercent = recUePct,
                remainingMarksNeeded = requiredRemainingTotal,
                maxPossibleFinalMark = b.maxPossibleFinal,
                achievable = subjectAchievable,
                studyRecommendation = recommendation,
                practicalCombos = combos
            )
        }

        val summaryMsg = when {
            validSubjects.isEmpty() -> "Enter credit units for your subjects to calculate a valid GPA plan."
            !achievable -> "Impossible with current limits: maximum achievable GPA is ${GpaEngine.formatGpa(maxPossibleGpa, scale.truncationMode)} (below ${GpaEngine.formatGpa(cleanTarget, scale.truncationMode)})."
            strategy == PlanningStrategy.HIGH_PERFORMANCE && currentGpa > cleanTarget + EPS ->
                "High-performance buffer: ${GpaEngine.formatGpa(currentGpa, scale.truncationMode)} GPA (exceeds ${GpaEngine.formatGpa(cleanTarget, scale.truncationMode)} goal)."
            else -> "Target ${GpaEngine.formatGpa(cleanTarget, scale.truncationMode)} achievable → projected ${GpaEngine.formatGpa(currentGpa, scale.truncationMode)} GPA (${strategy.labelEn} plan)."
        }

        return EstimatorStrategyResult(
            strategy = strategy,
            targetGpa = cleanTarget,
            effectiveGoalGpa = effectiveGoal,
            projectedGpa = currentGpa,
            maxPossibleGpa = maxPossibleGpa,
            achievable = achievable,
            missingCreditsCount = missingCreditsCount,
            subjectPlans = subjectPlans,
            assumptions = assumptions,
            summaryMessage = summaryMsg
        )
    }

    private fun buildPracticalCombos(
        desiredFinal: Double,
        earnedCw: Double,
        remainingCw: Double,
        maxCw: Double,
        maxUe: Double,
        ueLocked: Double?,
        minUeFloor: Double
    ): List<PracticalCombo> {
        if (ueLocked != null) {
            val neededCw = (desiredFinal - ueLocked).coerceAtLeast(earnedCw).coerceAtMost(maxCw)
            return listOf(
                PracticalCombo(
                    label = "Locked UE",
                    cwMarks = neededCw,
                    ueMarks = ueLocked,
                    uePercent = if (maxUe > 0.0) (ueLocked / maxUe) * 100.0 else 0.0,
                    tradeOff = "Exam is locked; remaining coursework must reach ${CourseworkEngine.fmtNum(neededCw)}/${CourseworkEngine.fmtNum(maxCw)}."
                )
            )
        }
        if (remainingCw <= 0.01) {
            val neededUe = maxOf(desiredFinal - earnedCw, minUeFloor).coerceIn(0.0, maxUe)
            return listOf(
                PracticalCombo(
                    label = "CW Complete",
                    cwMarks = earnedCw,
                    ueMarks = neededUe,
                    uePercent = if (maxUe > 0.0) (neededUe / maxUe) * 100.0 else 0.0,
                    tradeOff = "All coursework is done — aim for ${CourseworkEngine.fmtNum(neededUe)}/${CourseworkEngine.fmtNum(maxUe)} in UE."
                )
            )
        }

        val combos = mutableListOf<PracticalCombo>()
        val candidates = listOf(
            Triple("Balanced", 0.75, "Steady prep across remaining CW & final exam."),
            Triple("CW-Strong", 0.92, "Push coursework higher to ease final exam pressure."),
            Triple("UE-Recovery", 0.55, "Moderate coursework paired with a strong final exam.")
        )
        for ((name, cwRate, note) in candidates) {
            val cwTotal = (earnedCw + remainingCw * cwRate).coerceIn(earnedCw, maxCw)
            val ueNeed = maxOf(desiredFinal - cwTotal, minUeFloor)
            if (ueNeed <= maxUe + EPS) {
                val cleanUe = ueNeed.coerceAtLeast(0.0)
                val uePct = if (maxUe > 0.0) (cleanUe / maxUe) * 100.0 else 0.0
                if (combos.none { abs(it.cwMarks - cwTotal) < 0.8 && abs(it.ueMarks - cleanUe) < 0.8 }) {
                    combos.add(PracticalCombo(name, cwTotal, cleanUe, uePct, note))
                }
            }
        }
        return combos
    }

    private fun buildStudyNote(
        difficulty: CourseDifficulty,
        gradeLabel: String,
        uePct: Double,
        achievable: Boolean,
        hasValidCredits: Boolean
    ): String = when {
        !hasValidCredits -> "Enter this subject's credit units to include it in your GPA plan."
        !achievable -> "Target grade $gradeLabel exceeds maximum possible marks remaining."
        difficulty == CourseDifficulty.EASY -> "Quick win: secure $gradeLabel early (~${CourseworkEngine.fmtNum(uePct)}% UE) to anchor your GPA."
        difficulty == CourseDifficulty.MEDIUM -> "Keep steady weekly practice for $gradeLabel (~${CourseworkEngine.fmtNum(uePct)}% UE)."
        else -> "High-priority revision: protect passing floor and target $gradeLabel (~${CourseworkEngine.fmtNum(uePct)}% UE)."
    }
}
