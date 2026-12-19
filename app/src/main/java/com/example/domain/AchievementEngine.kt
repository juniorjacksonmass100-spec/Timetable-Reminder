package com.example.domain

import com.example.data.AppStreakState
import com.example.data.model.AchievementStateEntity
import com.example.data.model.FocusSessionEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.LibraryDocumentEntity
import com.example.data.model.PersonalGoalEntity
import com.example.data.model.StudyNoteEntity

data class BadgeDefinition(
    val id: String,
    val titleEn: String,
    val titleSw: String,
    val descEn: String,
    val descSw: String,
    val targetValue: Int,
    val xpReward: Int,
    val grantsFreezeBonus: Boolean = false
)

data class BadgeEvaluation(
    val definition: BadgeDefinition,
    val currentValue: Int,
    val isUnlocked: Boolean,
    val unlockedAtMillis: Long
) {
    val progressFraction: Float
        get() = if (definition.targetValue > 0) {
            (currentValue.toFloat() / definition.targetValue.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

data class RankTier(
    val nameEn: String,
    val nameSw: String,
    val minXp: Int,
    val nextTierXp: Int?
)

data class AchievementOverview(
    val totalXp: Int,
    val rank: RankTier,
    val progressToNextRank: Float,
    val badges: List<BadgeEvaluation>,
    val unlockedCount: Int
)

/**
 * Pure domain engine connecting XP, Student Ranks, Milestone Badges, and
 * extra Streak Freeze rewards directly to the existing daily streak system.
 */
object AchievementEngine {

    val RANKS = listOf(
        RankTier("Starter", "Mwanzo", 0, 150),
        RankTier("Focused", "Makini", 150, 400),
        RankTier("Scholar", "Msomi", 400, 800),
        RankTier("Strategist", "Mpangaji", 800, 1400),
        RankTier("Champion", "Bingwa", 1400, null)
    )

    val BADGES = listOf(
        BadgeDefinition(
            id = "STREAK_3",
            titleEn = "3-Day Spark",
            titleSw = "Cheche ya Siku 3",
            descEn = "Keep a 3-day app streak",
            descSw = "Dumisha mfululizo wa siku 3",
            targetValue = 3,
            xpReward = 50
        ),
        BadgeDefinition(
            id = "STREAK_7",
            titleEn = "Weekly Flame",
            titleSw = "Moto wa Wiki",
            descEn = "Reach a 7-day streak (+1 Freeze bonus)",
            descSw = "Fikia siku 7 mfululizo (+1 Freeze)",
            targetValue = 7,
            xpReward = 120,
            grantsFreezeBonus = true
        ),
        BadgeDefinition(
            id = "STREAK_14",
            titleEn = "Fortnight Scholar",
            titleSw = "Msomi wa Wiki 2",
            descEn = "Reach a 14-day streak (+1 Freeze bonus)",
            descSw = "Fikia siku 14 mfululizo (+1 Freeze)",
            targetValue = 14,
            xpReward = 220,
            grantsFreezeBonus = true
        ),
        BadgeDefinition(
            id = "FOCUS_60M",
            titleEn = "Deep Hour",
            titleSw = "Saa ya Umakini",
            descEn = "Log 60 total focus minutes",
            descSw = "Kamilisha dakika 60 za Focus",
            targetValue = 60,
            xpReward = 60
        ),
        BadgeDefinition(
            id = "FOCUS_300M",
            titleEn = "Flow Master",
            titleSw = "Bwana wa Focus",
            descEn = "Log 300 total focus minutes",
            descSw = "Kamilisha dakika 300 za Focus",
            targetValue = 300,
            xpReward = 160
        ),
        BadgeDefinition(
            id = "HABIT_BUILDER",
            titleEn = "Habit Builder",
            titleSw = "Mjenga Tabia",
            descEn = "Complete 10 habit check-ins",
            descSw = "Kamilisha tabia mara 10",
            targetValue = 10,
            xpReward = 80
        ),
        BadgeDefinition(
            id = "GOAL_FINISHER",
            titleEn = "Goal Finisher",
            titleSw = "Mtimiza Malengo",
            descEn = "Complete your first personal goal",
            descSw = "Kamilisha lengo lako la kwanza",
            targetValue = 1,
            xpReward = 100
        ),
        BadgeDefinition(
            id = "NOTE_TAKER",
            titleEn = "Active Note-Taker",
            titleSw = "Mwandishi Makini",
            descEn = "Save 5 study notes",
            descSw = "Hifadhi maelezo 5 ya masomo",
            targetValue = 5,
            xpReward = 60
        ),
        BadgeDefinition(
            id = "LIBRARY_READER",
            titleEn = "Library Explorer",
            titleSw = "Mchunguzi wa Maktaba",
            descEn = "Add 3 PDFs to your Personal Library",
            descSw = "Ongeza PDF 3 kwenye Maktaba yako",
            targetValue = 3,
            xpReward = 60
        ),
        BadgeDefinition(
            id = "FIRST_VISIT",
            titleEn = "First Step",
            titleSw = "Hatua ya Kwanza",
            descEn = "Open and plan your first day",
            descSw = "Fungua na upange siku yako ya kwanza",
            targetValue = 1,
            xpReward = 30
        )
    )

    fun resolveRank(totalXp: Int): RankTier =
        RANKS.lastOrNull { totalXp >= it.minXp } ?: RANKS.first()

    fun evaluate(
        streak: AppStreakState,
        focusSessions: List<FocusSessionEntity>,
        habitLogs: List<HabitLogEntity>,
        goals: List<PersonalGoalEntity>,
        notes: List<StudyNoteEntity>,
        libraryDocs: List<LibraryDocumentEntity>,
        storedStates: Map<String, AchievementStateEntity>,
        bonusXpEventsTotal: Int = 0
    ): AchievementOverview {
        val totalFocusMin = focusSessions.sumOf { it.durationMinutes }
        val habitCheckIns = habitLogs.count { !it.isDeleted }
        val completedGoals = goals.count { !it.isDeleted && it.isCompleted }
        val activeNotes = notes.count { !it.isDeleted }
        val bestStreak = maxOf(streak.bestStreak, streak.currentStreak)

        val evaluations = BADGES.map { def ->
            val current = when (def.id) {
                "FIRST_VISIT" -> maxOf(1, streak.totalVisitDays)
                "STREAK_3", "STREAK_7", "STREAK_14" -> bestStreak
                "FOCUS_60M", "FOCUS_300M" -> totalFocusMin
                "HABIT_BUILDER" -> habitCheckIns
                "GOAL_FINISHER" -> completedGoals
                "NOTE_TAKER" -> activeNotes
                "LIBRARY_READER" -> libraryDocs.size
                else -> 0
            }
            val saved = storedStates[def.id]
            val unlocked = current >= def.targetValue || (saved != null && saved.unlockedAtMillis > 0L)
            BadgeEvaluation(
                definition = def,
                currentValue = current,
                isUnlocked = unlocked,
                unlockedAtMillis = saved?.unlockedAtMillis ?: 0L
            )
        }

        val badgeXp = evaluations.filter { it.isUnlocked }.sumOf { it.definition.xpReward }
        val activityXp = (streak.totalVisitDays * 10) + (habitCheckIns * 5) + (totalFocusMin / 5)
        val totalXp = badgeXp + activityXp + bonusXpEventsTotal
        val rank = resolveRank(totalXp)
        val progressToNext = rank.nextTierXp?.let { nextXp ->
            val span = (nextXp - rank.minXp).coerceAtLeast(1)
            ((totalXp - rank.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        } ?: 1f

        return AchievementOverview(
            totalXp = totalXp,
            rank = rank,
            progressToNextRank = progressToNext,
            badges = evaluations,
            unlockedCount = evaluations.count { it.isUnlocked }
        )
    }
}
