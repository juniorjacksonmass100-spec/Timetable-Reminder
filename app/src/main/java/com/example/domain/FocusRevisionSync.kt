package com.example.domain

import com.example.data.model.FocusSessionEntity
import java.util.Locale

data class SubjectFocusProgress(
    val subjectKey: String,
    val displayTitle: String,
    val courseCode: String,
    val courseName: String,
    val focusedMinutes: Int,
    val targetMinutes: Int,
    val status: SubjectStatus,
    val isFromPriorityPlan: Boolean
) {
    val hasExplicitTarget: Boolean
        get() = isFromPriorityPlan && targetMinutes > 0

    val progressFraction: Float
        get() = when {
            isFromPriorityPlan && targetMinutes > 0 ->
                (focusedMinutes.toFloat() / targetMinutes.toFloat()).coerceIn(0f, 1f)
            focusedMinutes > 0 -> 1f
            else -> 0f
        }

    val isTargetMet: Boolean
        get() = if (isFromPriorityPlan) {
            targetMinutes > 0 && focusedMinutes >= targetMinutes
        } else {
            focusedMinutes > 0
        }
}

data class ResolvedDailyObjective(
    val objective: SmartDailyObjective,
    val isSyncedFromFocus: Boolean,
    val effectiveCompleted: Boolean,
    val focusedMinutes: Int,
    val targetMinutes: Int?,
    val courseCode: String,
    val courseName: String
)

data class DailyRevisionProgressSnapshot(
    val totalFocusedMinutes: Int,
    val totalTargetMinutes: Int,
    val generalStudyMinutes: Int,
    val subjectProgress: List<SubjectFocusProgress>,
    val progressBySubjectKey: Map<String, SubjectFocusProgress>,
    val resolvedObjectives: List<ResolvedDailyObjective>
) {
    val overallProgressFraction: Float
        get() = (totalFocusedMinutes.toFloat() / totalTargetMinutes.coerceAtLeast(30).toFloat())
            .coerceIn(0f, 1f)

    val isDailyTargetMet: Boolean
        get() = totalFocusedMinutes >= totalTargetMinutes.coerceAtLeast(30)

    val completedObjectivesCount: Int
        get() = resolvedObjectives.count { it.effectiveCompleted }
}

/**
 * Pure aggregation engine syncing Smart Plan Revision Progress directly with
 * completed Focus Mode sessions for today.
 *
 * Rules:
 * - Sessions with blank courseCode and blank courseName count as General Study.
 * - Named sessions match priority subjects by normalized courseCode first, then
 *   normalized courseName (plus cross-fallback if a user stored a code in name).
 * - Unmatched named sessions appear as extra studied subject bars so the sum of
 *   all bars always reconciles with totalFocusedMinutes.
 * - Auto-generated subject objectives derive completion strictly from real Focus
 *   minutes (focused >= target). Custom/task objectives remain manually toggleable.
 */
object FocusRevisionSync {

    private fun normalize(value: String): String =
        value.trim().replace(Regex("\\s+"), " ").lowercase(Locale.US)

    private class ExtraBucket(
        val key: String,
        var courseCode: String,
        var courseName: String,
        var minutes: Int = 0
    )

    fun buildSnapshot(
        focusSessions: List<FocusSessionEntity>,
        analysis: SubjectAnalysisSummary,
        objectives: List<SmartDailyObjective>,
        todayDateKey: String = HabitStatsHelper.todayDateKey(),
        minimumDailyTargetMinutes: Int = 60
    ): DailyRevisionProgressSnapshot {
        val profiles = analysis.profiles
        val profilesByKey = profiles.associateBy { it.subjectKey }

        val codeToKey = mutableMapOf<String, String>()
        val nameToKey = mutableMapOf<String, String>()
        for (p in profiles) {
            val c = normalize(p.courseCode)
            val n = normalize(p.courseName)
            if (c.isNotBlank() && !codeToKey.containsKey(c)) codeToKey[c] = p.subjectKey
            if (n.isNotBlank() && !nameToKey.containsKey(n)) nameToKey[n] = p.subjectKey
        }

        var generalStudyMinutes = 0
        val matchedMinutes = mutableMapOf<String, Int>()
        val extraBuckets = linkedMapOf<String, ExtraBucket>()

        val todaySessions = focusSessions.filter {
            it.durationMinutes > 0 && HabitStatsHelper.todayDateKey(it.completedAtMillis) == todayDateKey
        }

        for (session in todaySessions) {
            val rawCode = session.courseCode.trim()
            val rawName = session.courseName.trim()
            val normCode = normalize(rawCode)
            val normName = normalize(rawName)

            if (normCode.isBlank() && normName.isBlank()) {
                generalStudyMinutes += session.durationMinutes
                continue
            }

            val matchedKey = when {
                normCode.isNotBlank() && codeToKey.containsKey(normCode) -> codeToKey[normCode]
                normName.isNotBlank() && nameToKey.containsKey(normName) -> nameToKey[normName]
                normName.isNotBlank() && codeToKey.containsKey(normName) -> codeToKey[normName]
                normCode.isNotBlank() && nameToKey.containsKey(normCode) -> nameToKey[normCode]
                else -> null
            }

            if (matchedKey != null) {
                matchedMinutes[matchedKey] = (matchedMinutes[matchedKey] ?: 0) + session.durationMinutes
            } else {
                val extraKey = "extra_${SubjectPerformanceEngine.normalizeSubjectKey(rawCode, rawName)}"
                val bucket = extraBuckets.getOrPut(extraKey) {
                    ExtraBucket(
                        key = extraKey,
                        courseCode = rawCode,
                        courseName = rawName
                    )
                }
                if (bucket.courseCode.isBlank() && rawCode.isNotBlank()) bucket.courseCode = rawCode
                if (bucket.courseName.isBlank() && rawName.isNotBlank()) bucket.courseName = rawName
                bucket.minutes += session.durationMinutes
            }
        }

        val priorityProgress = profiles.map { p ->
            SubjectFocusProgress(
                subjectKey = p.subjectKey,
                displayTitle = p.displayTitle,
                courseCode = p.courseCode,
                courseName = p.courseName,
                focusedMinutes = matchedMinutes[p.subjectKey] ?: 0,
                targetMinutes = p.recommendedMinutes.coerceAtLeast(15),
                status = p.status,
                isFromPriorityPlan = true
            )
        }

        val extraProgress = extraBuckets.values.map { b ->
            SubjectFocusProgress(
                subjectKey = b.key,
                displayTitle = b.courseName.ifBlank { b.courseCode },
                courseCode = b.courseCode,
                courseName = b.courseName,
                focusedMinutes = b.minutes,
                targetMinutes = 0,
                status = SubjectStatus.ON_TRACK,
                isFromPriorityPlan = false
            )
        }

        val allProgress = priorityProgress + extraProgress
        val progressByKey = allProgress.associateBy { it.subjectKey }

        val totalFocusedMinutes = generalStudyMinutes +
            matchedMinutes.values.sum() +
            extraBuckets.values.sumOf { it.minutes }

        val totalTargetMinutes = analysis.totalRecommendedMinutes
            .coerceAtLeast(minimumDailyTargetMinutes)

        val resolvedObjectives = objectives.map { obj ->
            val key = obj.subjectKey
            if (key != null) {
                val profile = profilesByKey[key]
                val progress = progressByKey[key]
                if (profile != null || progress != null) {
                    val focused = progress?.focusedMinutes ?: 0
                    val target = profile?.recommendedMinutes?.coerceAtLeast(15)
                        ?: progress?.targetMinutes?.takeIf { it > 0 }
                    val met = target != null && target > 0 && focused >= target
                    ResolvedDailyObjective(
                        objective = obj,
                        isSyncedFromFocus = true,
                        effectiveCompleted = met,
                        focusedMinutes = focused,
                        targetMinutes = target,
                        courseCode = profile?.courseCode ?: progress?.courseCode.orEmpty(),
                        courseName = profile?.courseName ?: progress?.courseName.orEmpty()
                    )
                } else {
                    ResolvedDailyObjective(
                        objective = obj,
                        isSyncedFromFocus = false,
                        effectiveCompleted = obj.isCompleted,
                        focusedMinutes = 0,
                        targetMinutes = null,
                        courseCode = "",
                        courseName = ""
                    )
                }
            } else {
                ResolvedDailyObjective(
                    objective = obj,
                    isSyncedFromFocus = false,
                    effectiveCompleted = obj.isCompleted,
                    focusedMinutes = 0,
                    targetMinutes = null,
                    courseCode = "",
                    courseName = ""
                )
            }
        }

        return DailyRevisionProgressSnapshot(
            totalFocusedMinutes = totalFocusedMinutes,
            totalTargetMinutes = totalTargetMinutes,
            generalStudyMinutes = generalStudyMinutes,
            subjectProgress = allProgress,
            progressBySubjectKey = progressByKey,
            resolvedObjectives = resolvedObjectives
        )
    }
}
