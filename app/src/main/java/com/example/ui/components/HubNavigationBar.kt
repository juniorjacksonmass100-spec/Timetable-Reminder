package com.example.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import com.example.ui.AppScreen

data class HubTabItem(
    val screen: AppScreen,
    val labelEn: String,
    val labelSw: String,
    val icon: ImageVector,
    val isPrivate: Boolean = false
)

/**
 * Defines the condensed hub groups rendered directly inside the scrollable bottom floating pill.
 */
object GroupedHubCatalog {
    val plannerTabs = listOf(
        HubTabItem(AppScreen.REMINDERS, "Reminders", "Vikumbusho", Icons.Rounded.Alarm),
        HubTabItem(AppScreen.CALENDAR, "Calendar", "Kalenda", Icons.Rounded.DateRange),
        HubTabItem(AppScreen.ROUTINE, "Routine", "Ratiba", Icons.Rounded.Repeat),
        HubTabItem(AppScreen.HABITS, "Habits", "Tabia", Icons.Rounded.TrackChanges),
        HubTabItem(AppScreen.GOALS, "Goals", "Malengo", Icons.Rounded.Flag),
        HubTabItem(AppScreen.SMART_PLAN, "Smart Plan", "Mpango", Icons.Rounded.AutoAwesome)
    )

    val progressTabs = listOf(
        HubTabItem(AppScreen.PROGRESS, "Progress", "Maendeleo", Icons.AutoMirrored.Rounded.TrendingUp),
        HubTabItem(AppScreen.ACHIEVEMENTS, "Achievements", "Mafanikio", Icons.Rounded.EmojiEvents)
    )

    val notesTabs = listOf(
        HubTabItem(AppScreen.NOTES, "Notes", "Maelezo", Icons.Rounded.EditNote),
        HubTabItem(AppScreen.DIARY, "Diary", "Shajara", Icons.Rounded.AutoStories, isPrivate = true)
    )

    val plannerScreens = plannerTabs.map { it.screen }.toSet()
    val progressScreens = progressTabs.map { it.screen }.toSet()
    val notesScreens = notesTabs.map { it.screen }.toSet()

    fun tabsForScreen(screen: AppScreen): List<HubTabItem>? = when (screen) {
        in plannerScreens -> plannerTabs
        in progressScreens -> progressTabs
        in notesScreens -> notesTabs
        else -> null
    }

    fun groupKeyForScreen(screen: AppScreen): String? = when (screen) {
        in plannerScreens -> "planner"
        in progressScreens -> "progress"
        in notesScreens -> "notes"
        else -> null
    }
}
