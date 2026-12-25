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
        // Verify legacy saved IDs map cleanly to surviving themes
        assertEquals(AppThemeCatalog.KEY_CLASSIC, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_FOREST_GLASS))
        assertEquals(AppThemeCatalog.KEY_CLOUD_MIST, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_LIQUID_GLASS))
        assertEquals(AppThemeCatalog.KEY_CLOUD_MIST, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_WARM_SAND))
        assertEquals(AppThemeCatalog.KEY_CLOUD_MIST, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_OCEAN_AURORA))
        assertEquals(AppThemeCatalog.KEY_TWILIGHT_BERRY, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_ROSE_VELVET))
        assertEquals(AppThemeCatalog.KEY_TWILIGHT_BERRY, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_OBSIDIAN_PURPLE))
        assertEquals(AppThemeCatalog.KEY_IPHONE_OBSIDIAN, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_MIDNIGHT_CYAN))
        assertEquals(AppThemeCatalog.KEY_IPHONE_OBSIDIAN, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_TRANSLUCENT_AURORA))
        assertEquals(AppThemeCatalog.KEY_BLACK_GOLD, AppThemeCatalog.normalizeThemeId(AppThemeCatalog.KEY_BLACK_GOLD))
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
