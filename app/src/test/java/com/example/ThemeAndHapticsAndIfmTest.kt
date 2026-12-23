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
    fun allThirteenThemePresetsRemainPresentWithBorderlessCards() {
        assertEquals(13, AppThemeCatalog.allPresets.size)
        val ids = listOf(
            AppThemeCatalog.KEY_LIQUID_GLASS,
            AppThemeCatalog.KEY_TRANSLUCENT_AURORA,
            AppThemeCatalog.KEY_IPHONE_OBSIDIAN,
            AppThemeCatalog.KEY_CLASSIC
        )
        ids.forEach { id ->
            assertNotNull("Missing preset $id", AppThemeCatalog.findPreset(id))
            listOf(false, true).forEach { isDark ->
                val palette = AppThemeCatalog.resolvePalette(
                    selectedThemeId = id,
                    category = TimeCategory.MORNING,
                    isDark = isDark,
                    isGlassMode = true,
                    legacyStyle = ThemeStyle.CLASSIC
                )
                assertEquals("Expected transparent cardBorder for $id dark=$isDark", Color.Transparent, palette.cardBorder)
            }
        }
        val darkAurora = AppThemeCatalog.resolvePalette(
            selectedThemeId = AppThemeCatalog.KEY_TRANSLUCENT_AURORA,
            category = TimeCategory.NIGHT,
            isDark = true,
            isGlassMode = true,
            legacyStyle = ThemeStyle.CLASSIC
        )
        assertNotNull(darkAurora.secondaryAuroraGlow)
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
