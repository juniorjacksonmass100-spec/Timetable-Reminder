package com.example.domain

import com.example.data.model.AnnouncementEntity
import java.util.Calendar

enum class CuratedEventKind {
    LIVE_ANNOUNCEMENT,
    SEASONAL,
    STUDY_PULSE,
    FOCUS_SPRINT,
    PLANNING
}

data class CuratedEventItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val kind: CuratedEventKind,
    val actionLabel: String = "",
    val actionRoute: String = ""
)

/**
 * Generates lively, context-aware curated campus & seasonal moments blended with
 * admin-published Supabase announcements so Home feels alive every day.
 */
object CuratedEventsHelper {

    fun buildFeed(
        cal: Calendar = Calendar.getInstance(),
        announcements: List<AnnouncementEntity> = emptyList(),
        isIfmUser: Boolean = false,
        isSw: Boolean = false,
        upcomingClassCount: Int = 0
    ): List<CuratedEventItem> {
        val items = mutableListOf<CuratedEventItem>()

        // 1. Prioritize up to 2 active admin-pushed live events / announcements
        announcements
            .filter { it.title.isNotBlank() }
            .take(2)
            .forEach { ann ->
                items.add(
                    CuratedEventItem(
                        id = "live_${ann.id}",
                        title = ann.title.trim(),
                        subtitle = ann.message.trim().take(90),
                        badge = if (isSw) "MOJA KWA MOJA" else "LIVE",
                        kind = CuratedEventKind.LIVE_ANNOUNCEMENT,
                        actionLabel = if (isSw) "Soma" else "View",
                        actionRoute = "NEWS"
                    )
                )
            }

        val month = cal.get(Calendar.MONTH) + 1 // 1..12
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7

        // 2. Seasonal / Holiday moments
        when {
            month == 12 && day in 20..31 -> {
                items.add(
                    CuratedEventItem(
                        id = "season_holiday_dec",
                        title = if (isSw) "Mapumziko ya Sikukuu" else "Holiday Break Mode",
                        subtitle = if (isIfmUser) {
                            if (isSw) "Vipimo vimekamilika — pumzika vizuri, ratiba itarudi baada ya likizo."
                            else "Tests wrapped up — recharge well! Your lectures return after the break."
                        } else {
                            if (isSw) "Pumzika kwa amani na panga malengo ya mwaka mpya."
                            else "Take a breather, review light notes, or map out next year's goals."
                        },
                        badge = if (isSw) "MSIMU" else "SEASON",
                        kind = CuratedEventKind.SEASONAL,
                        actionLabel = if (isSw) "Malengo" else "Goals",
                        actionRoute = "GOALS"
                    )
                )
            }
            month == 1 && day in 1..14 -> {
                items.add(
                    CuratedEventItem(
                        id = "season_new_year",
                        title = if (isSw) "Mwanzo Mpya wa Mwaka" else "Fresh Year Kickoff",
                        subtitle = if (isSw) "Weka lengo lako la GPA na panga mwendo wa muhula huu."
                        else "Set your target GPA and map out your coursework plan early.",
                        badge = if (isSw) "MWAKA MPYA" else "NEW YEAR",
                        kind = CuratedEventKind.SEASONAL,
                        actionLabel = if (isSw) "GPA" else "GPA Plan",
                        actionRoute = "GPA_TRACKER"
                    )
                )
            }
            month in listOf(1, 2, 5, 6) -> {
                items.add(
                    CuratedEventItem(
                        id = "season_exam_sprint",
                        title = if (isSw) "Msimu wa Mitihani" else "Exam Readiness Check",
                        subtitle = if (isSw) "Tumia kikadirio cha GPA kujua alama za UE unazohitaji."
                        else "Use the CW/UE GPA Estimator to see exact final exam targets.",
                        badge = if (isSw) "MITIHANI" else "EXAM PREP",
                        kind = CuratedEventKind.SEASONAL,
                        actionLabel = if (isSw) "Kadiria" else "Estimate",
                        actionRoute = "GPA_TRACKER"
                    )
                )
            }
        }

        // 3. Weekday / Weekend study pulse
        if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) {
            items.add(
                CuratedEventItem(
                    id = "pulse_weekend_reset",
                    title = if (isSw) "Mpangilio wa Wikiendi" else "Weekend Reset Sprint",
                    subtitle = if (isSw) "Tumia dakika 25 kupanga kazi zako za wiki ijayo bila presha."
                    else "Spend 25 calm minutes organizing next week's tasks & PDFs.",
                    badge = if (isSw) "WIKIENDI" else "PULSE",
                    kind = CuratedEventKind.PLANNING,
                    actionLabel = if (isSw) "Focus" else "Start 25m",
                    actionRoute = "FOCUS"
                )
            )
        } else if (upcomingClassCount > 0) {
            items.add(
                CuratedEventItem(
                    id = "pulse_focus_warmup",
                    title = if (isSw) "Kikao cha Umakini cha Haraka" else "Quick 25-Min Study Sprint",
                    subtitle = if (isSw) "Pitia muhtasari wa somo kabla au baada ya kipindi chako."
                    else "Lock in one calm review block around today's $upcomingClassCount classes.",
                    badge = if (isSw) "LENGO" else "SPRINT",
                    kind = CuratedEventKind.FOCUS_SPRINT,
                    actionLabel = if (isSw) "Anza" else "Focus",
                    actionRoute = "FOCUS"
                )
            )
        } else {
            items.add(
                CuratedEventItem(
                    id = "pulse_open_day",
                    title = if (isSw) "Siku Tulivu ya Kujisomea" else "Open Study Day",
                    subtitle = if (isSw) "Pitia maktaba yako au andika tafakari fupi katika shajara."
                    else "Catch up on saved PDFs in your Library or plan a goal ahead.",
                    badge = if (isSw) "MAKTABA" else "CURATED",
                    kind = CuratedEventKind.STUDY_PULSE,
                    actionLabel = if (isSw) "Maktaba" else "Library",
                    actionRoute = "LIBRARY"
                )
            )
        }

        // 4. Smart GPA / Planning tip
        items.add(
            CuratedEventItem(
                id = "pulse_gpa_estimator",
                title = if (isSw) "Kikadirio cha CW na UE" else "Check Your UE Targets",
                subtitle = if (isSw) "Ingiza alama zako za CW uone unachohitaji kufikia GPA yako."
                else "Enter coursework marks to see exact exam scores for your target GPA.",
                badge = if (isSw) "TIP" else "ESTIMATOR",
                kind = CuratedEventKind.PLANNING,
                actionLabel = if (isSw) "Fungua" else "Plan",
                actionRoute = "GPA_TRACKER"
            )
        )

        return items.take(5)
    }
}
