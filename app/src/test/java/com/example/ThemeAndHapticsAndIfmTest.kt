package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.Repository
import com.example.ui.theme.AppHaptics
import com.example.ui.theme.AppThemeCatalog
import com.example.ui.theme.ThemeStyle
import com.example.ui.theme.TimeCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAndHapticsAndIfmTest {

    @Test
    fun fiveCondensedThemesSupportLegacyMappingAndBorderlessCards() {
        assertEquals(5, AppThemeCatalog.allPresets.size)
        val survivingIds = listOf(
            AppThemeCatalog.KEY_CLASSIC,
            AppThemeCatalog.KEY_CLOUD_MIST,
            AppThemeCatalog.KEY_TWILIGHT_BERRY,
            AppThemeCatalog.KEY_IPHONE_OBSIDIAN,
            AppThemeCatalog.KEY_BLACK_GOLD
        )
        survivingIds.forEach { id ->
            assertNotNull("Missing preset $id", AppThemeCatalog.findPreset(id))
            listOf(false, true).forEach { isDark ->
                val palette = AppThemeCatalog.resolvePalette(
                    selectedThemeId = id,
                    category = TimeCategory.MORNING,
                    isDark = isDark,
                    isGlassMode = false,
                    legacyStyle = ThemeStyle.CLASSIC
                )
                assertEquals("Expected transparent cardBorder for $id dark=$isDark", Color.Transparent, palette.cardBorder)
                assertFalse("Expected solid card default for $id", palette.isGlassMode)
            }
        }
        // Verify blank & unknown map to Black & Gold default, and legacy IDs map cleanly
        assertEquals(AppThemeCatalog.KEY_BLACK_GOLD, AppThemeCatalog.normalizeThemeId(""))
        assertEquals(AppThemeCatalog.KEY_BLACK_GOLD, AppThemeCatalog.normalizeThemeId("UNKNOWN"))
        assertEquals(AppThemeCatalog.KEY_CLASSIC, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_FOREST_GLASS))
        assertEquals(AppThemeCatalog.KEY_CLOUD_MIST, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_LIQUID_GLASS))
        assertEquals(AppThemeCatalog.KEY_CLOUD_MIST, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_WARM_SAND))
        assertEquals(AppThemeCatalog.KEY_CLOUD_MIST, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_OCEAN_AURORA))
        assertEquals(AppThemeCatalog.KEY_TWILIGHT_BERRY, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_ROSE_VELVET))
        assertEquals(AppThemeCatalog.KEY_TWILIGHT_BERRY, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_OBSIDIAN_PURPLE))
        assertEquals(AppThemeCatalog.KEY_IPHONE_OBSIDIAN, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_MIDNIGHT_CYAN))
        assertEquals(AppThemeCatalog.KEY_IPHONE_OBSIDIAN, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_TRANSLUCENT_AURORA))
        assertEquals(AppThemeCatalog.KEY_BLACK_GOLD, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_BLACK_GOLD))

        // Obsidian must be monochrome (neutral black/grey/white) in both dark and light modes
        val obsDark = AppThemeCatalog.resolvePalette(AppThemeCatalog.KEY_IPHONE_OBSIDIAN, TimeCategory.NIGHT, true, false, ThemeStyle.CLASSIC)
        val obsLight = AppThemeCatalog.resolvePalette(AppThemeCatalog.KEY_IPHONE_OBSIDIAN, TimeCategory.MORNING, false, false, ThemeStyle.CLASSIC)
        assertEquals(obsDark.primary.red, obsDark.primary.green, 0.02f)
        assertEquals(obsDark.primary.green, obsDark.primary.blue, 0.02f)
        assertEquals(obsLight.primary.red, obsLight.primary.green, 0.02f)
        assertEquals(obsLight.primary.green, obsLight.primary.blue, 0.02f)
    }

    @Test
    fun widgetNextClassAndFocusFormattingWorkAccurately() {
        val slots = listOf(
            com.example.widget.WidgetClassSlot(1, "08:00", "10:00", "CS101", "Intro CS", "LT1"),
            com.example.widget.WidgetClassSlot(1, "11:00", "13:00", "CS102", "Data Structures", "Lab 2"),
            com.example.widget.WidgetClassSlot(2, "09:00", "11:00", "MT101", "Calculus", "Hall B")
        )
        val ongoing = com.example.widget.NextClassSnapshotStore.resolveNextClass(slots, 1, 9 * 60)
        assertEquals("IN PROGRESS", ongoing.badge)
        assertEquals("CS101", ongoing.title)

        val upcoming = com.example.widget.NextClassSnapshotStore.resolveNextClass(slots, 1, 10 * 60 + 15)
        assertEquals("NEXT TODAY", upcoming.badge)
        assertEquals("CS102", upcoming.title)

        val tomorrow = com.example.widget.NextClassSnapshotStore.resolveNextClass(slots, 1, 15 * 60)
        assertEquals("TOMORROW", tomorrow.badge)
        assertEquals("MT101", tomorrow.title)

        assertEquals("25:00", com.example.widget.NextClassSnapshotStore.formatMmSs(1500))
        assertEquals("04:05", com.example.widget.NextClassSnapshotStore.formatMmSs(245))
        assertEquals("00:00", com.example.widget.NextClassSnapshotStore.formatMmSs(-10))
    }

    @Test
    fun hapticsAreGloballySilenced() {
        assertTrue(AppHaptics.IS_SILENCED)
        assertFalse(AppHaptics.canTriggerForTest(enabled = true, lastMs = 0L, nowMs = 1000L))
    }

    @Test
    fun ifmSuspendedStreamWithCachedRowsForcesPurgeEvenAtSameVersion() {
        assertTrue(
            Repository.shouldForceResyncForVersion(
                lastSyncedVersion = 5,
                localSuspended = true,
                localOfficialTestsEnabled = false,
                localSuspensionMessage = "Holiday",
                remoteVersion = 5,
                remoteSuspended = true,
                remoteOfficialTestsEnabled = false,
                remoteSuspensionMessage = "Holiday",
                hasCachedOfficialRows = true
            )
        )
        assertFalse(
            Repository.shouldForceResyncForVersion(
                lastSyncedVersion = 5,
                localSuspended = false,
                localOfficialTestsEnabled = true,
                localSuspensionMessage = "",
                remoteVersion = 5,
                remoteSuspended = false,
                remoteOfficialTestsEnabled = true,
                remoteSuspensionMessage = "",
                hasCachedOfficialRows = true
            )
        )
    }
}
