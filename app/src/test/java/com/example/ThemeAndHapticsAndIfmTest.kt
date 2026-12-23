package com.example

import android.os.VibrationEffect
import androidx.compose.ui.graphics.Color
import com.example.data.Repository
import com.example.data.UserExperiencePrefs.HapticStrength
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
    fun newThemePresetsExistAndRequireAutoGlass() {
        val ids = listOf(
            AppThemeCatalog.KEY_LIQUID_GLASS,
            AppThemeCatalog.KEY_TRANSLUCENT_AURORA,
            AppThemeCatalog.KEY_IPHONE_OBSIDIAN
        )
        assertEquals(13, AppThemeCatalog.allPresets.size)
        ids.forEach { id ->
            assertNotNull("Missing preset $id", AppThemeCatalog.findPreset(id))
            assertTrue("Expected auto glass for $id", AppThemeCatalog.requiresAutoGlass(id))
        }
        assertFalse(AppThemeCatalog.requiresAutoGlass(AppThemeCatalog.KEY_CLASSIC))
        assertFalse(AppThemeCatalog.requiresAutoGlass(AppThemeCatalog.KEY_CLOUD_MIST))

        val auroraPreset = AppThemeCatalog.findPreset(AppThemeCatalog.KEY_TRANSLUCENT_AURORA)!!
        assertNotNull(auroraPreset.previewMidColor)
    }

    @Test
    fun glassPalettesAreBorderlessInLightAndDarkModes() {
        val ids = listOf(
            AppThemeCatalog.KEY_LIQUID_GLASS,
            AppThemeCatalog.KEY_TRANSLUCENT_AURORA,
            AppThemeCatalog.KEY_IPHONE_OBSIDIAN,
            AppThemeCatalog.KEY_CLASSIC
        )
        ids.forEach { id ->
            listOf(false, true).forEach { isDark ->
                val palette = AppThemeCatalog.resolvePalette(
                    selectedThemeId = id,
                    category = TimeCategory.MORNING,
                    isDark = isDark,
                    isGlassMode = true,
                    legacyStyle = ThemeStyle.CLASSIC
                )
                assertEquals("Expected transparent cardBorder for $id dark=$isDark", Color.Transparent, palette.cardBorder)
                assertTrue("Expected translucent glass cardBackground for $id dark=$isDark", palette.cardBackground.alpha < 1f)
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
    fun crispHapticsAlwaysRouteToPrimitiveTickAndEffectTick() {
        AppHaptics.HapticRole.entries.forEach { role ->
            assertEquals(
                "CRISP primitive must stay PRIMITIVE_TICK for $role",
                VibrationEffect.Composition.PRIMITIVE_TICK,
                AppHaptics.resolvePrimitiveForRole(HapticStrength.CRISP, role)
            )
            assertEquals(
                "CRISP fallback must stay EFFECT_TICK for $role",
                VibrationEffect.EFFECT_TICK,
                AppHaptics.resolvePredefinedFallbackForRole(HapticStrength.CRISP, role)
            )
        }
        // Normal preset keeps distinct click on save
        assertEquals(
            VibrationEffect.Composition.PRIMITIVE_CLICK,
            AppHaptics.resolvePrimitiveForRole(HapticStrength.NORMAL, AppHaptics.HapticRole.MEDIUM_SAVE)
        )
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
