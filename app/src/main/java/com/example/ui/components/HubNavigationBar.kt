package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.AppScreen
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.rememberAppHaptics

data class HubTabItem(
    val screen: AppScreen,
    val labelEn: String,
    val labelSw: String,
    val isPrivate: Boolean = false
)

object GroupedHubCatalog {
    val plannerTabs = listOf(
        HubTabItem(AppScreen.REMINDERS, "Reminders", "Vikumbusho"),
        HubTabItem(AppScreen.CALENDAR, "Calendar", "Kalenda"),
        HubTabItem(AppScreen.ROUTINE, "Routine", "Ratiba"),
        HubTabItem(AppScreen.HABITS, "Habits", "Tabia"),
        HubTabItem(AppScreen.GOALS, "Goals", "Malengo"),
        HubTabItem(AppScreen.SMART_PLAN, "Smart Plan", "Mpango")
    )

    val progressTabs = listOf(
        HubTabItem(AppScreen.PROGRESS, "Progress", "Maendeleo"),
        HubTabItem(AppScreen.ACHIEVEMENTS, "Achievements", "Mafanikio")
    )

    val notesTabs = listOf(
        HubTabItem(AppScreen.NOTES, "Notes", "Maelezo"),
        HubTabItem(AppScreen.DIARY, "Diary", "Shajara", isPrivate = true)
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

/**
 * Compact horizontal pill switcher shown when browsing a tool inside a condensed hub
 * (Planner, My Progress, or Notes & private Diary).
 */
@Composable
fun HubToolStrip(
    tabs: List<HubTabItem>,
    currentScreen: AppScreen,
    isSw: Boolean,
    onSelect: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val haptics = rememberAppHaptics()
    val useScroll = tabs.size > 2

    Surface(
        color = palette.cardBackground,
        shadowElevation = 0.dp,
        border = null,
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .consumeWindowInsets(WindowInsets.statusBars)
            .testTag("hub_tool_strip")
    ) {
        val rowModifier = if (useScroll) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        }

        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val isSelected = tab.screen == currentScreen
                val label = if (isSw) tab.labelSw else tab.labelEn
                val itemModifier = (if (useScroll) Modifier else Modifier.weight(1f))
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(AppRadii.full))
                    .background(if (isSelected) palette.primary else palette.surfaceVariant)
                    .clickable {
                        if (!isSelected) {
                            haptics.tick()
                            onSelect(tab.screen)
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("hub_tab_${tab.screen.name.lowercase()}")

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = itemModifier
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (tab.isPrivate) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (isSelected) palette.onPrimary else palette.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) palette.onPrimary else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
