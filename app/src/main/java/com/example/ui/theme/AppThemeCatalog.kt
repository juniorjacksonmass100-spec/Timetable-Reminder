package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

enum class ThemeGroup(val labelEn: String, val labelSw: String) {
    SUBTLE("Subtle", "Tulivu"),
    GRADIENT("Gradient", "Mchanganyiko"),
    PREMIUM("Premium", "Bora Zaidi")
}

@Immutable
data class AppThemePreset(
    val id: String,
    val nameEn: String,
    val nameSw: String,
    val taglineEn: String,
    val taglineSw: String,
    val group: ThemeGroup,
    val previewBgTop: Color,
    val previewBgBottom: Color,
    val previewCard: Color,
    val previewAccent: Color,
    val previewGlow: Color,
    val baseStyle: ThemeStyle,
    val previewMidColor: Color? = null
)

/**
 * Curated 10-theme gallery inspired by Subtle frosted minimalism, Gradient atmospheres,
 * and Premium obsidian luxury (Black & Gold, Obsidian Purple, Midnight Cyan, Rose Velvet).
 * All themes are unlocked and provide calibrated Light + Dark palettes with WCAG-safe ink.
 */
object AppThemeCatalog {
    const val KEY_CLASSIC = "CLASSIC"
    const val KEY_CLOUD_MIST = "CLOUD_MIST"
    const val KEY_WARM_SAND = "WARM_SAND"
    const val KEY_OCEAN_AURORA = "OCEAN_AURORA"
    const val KEY_TWILIGHT_BERRY = "TWILIGHT_BERRY"
    const val KEY_FOREST_GLASS = "FOREST_GLASS"
    const val KEY_BLACK_GOLD = "BLACK_GOLD"
    const val KEY_OBSIDIAN_PURPLE = "OBSIDIAN_PURPLE"
    const val KEY_MIDNIGHT_CYAN = "MIDNIGHT_CYAN"
    const val KEY_ROSE_VELVET = "ROSE_VELVET"
    const val KEY_LIQUID_GLASS = "LIQUID_GLASS"
    const val KEY_TRANSLUCENT_AURORA = "TRANSLUCENT_AURORA"
    const val KEY_IPHONE_OBSIDIAN = "IPHONE_OBSIDIAN"

    val AUTO_GLASS_THEME_IDS: Set<String> = setOf(
        KEY_LIQUID_GLASS,
        KEY_TRANSLUCENT_AURORA,
        KEY_IPHONE_OBSIDIAN
    )

    fun requiresAutoGlass(themeId: String?): Boolean =
        themeId?.trim()?.uppercase() in AUTO_GLASS_THEME_IDS

    val allPresets: List<AppThemePreset> = listOf(
        // SUBTLE
        AppThemePreset(
            id = KEY_CLASSIC,
            nameEn = "Classic Auto",
            nameSw = "Asili",
            taglineEn = "Follows the time of day",
            taglineSw = "Hubadilika na muda",
            group = ThemeGroup.SUBTLE,
            previewBgTop = Color(0xFF1D2C4F),
            previewBgBottom = Color(0xFF0A0D16),
            previewCard = Color(0xFF162038),
            previewAccent = Color(0xFF4F82D6),
            previewGlow = Color(0xFFE5B93C),
            baseStyle = ThemeStyle.CLASSIC
        ),
        AppThemePreset(
            id = KEY_CLOUD_MIST,
            nameEn = "Cloud Mist",
            nameSw = "Ukungu Safi",
            taglineEn = "Airy slate & calm sky",
            taglineSw = "Anga tulivu",
            group = ThemeGroup.SUBTLE,
            previewBgTop = Color(0xFF9BB8CE),
            previewBgBottom = Color(0xFFEBF2F7),
            previewCard = Color(0xFFFFFFFF),
            previewAccent = Color(0xFF285C84),
            previewGlow = Color(0xFF60A5FA),
            baseStyle = ThemeStyle.CLASSIC
        ),
        AppThemePreset(
            id = KEY_WARM_SAND,
            nameEn = "Warm Sand",
            nameSw = "Mchanga Joto",
            taglineEn = "Soft linen & bronze",
            taglineSw = "Laini & shaba",
            group = ThemeGroup.SUBTLE,
            previewBgTop = Color(0xFFE9DBC6),
            previewBgBottom = Color(0xFFF9F4EC),
            previewCard = Color(0xFFFFFDF9),
            previewAccent = Color(0xFF8C5B2E),
            previewGlow = Color(0xFFD99A5B),
            baseStyle = ThemeStyle.CLASSIC
        ),
        AppThemePreset(
            id = KEY_LIQUID_GLASS,
            nameEn = "Liquid Glass",
            nameSw = "Kioo Laini",
            taglineEn = "Borderless iOS frost & sky",
            taglineSw = "Kioo safi bila mipaka",
            group = ThemeGroup.SUBTLE,
            previewBgTop = Color(0xFF192B42),
            previewBgBottom = Color(0xFF0A111A),
            previewCard = Color(0xFF162436),
            previewAccent = Color(0xFF60A5FA),
            previewGlow = Color(0xFFBAE6FD),
            baseStyle = ThemeStyle.CLASSIC,
            previewMidColor = Color(0xFF111D2D)
        ),

        // GRADIENT
        AppThemePreset(
            id = KEY_OCEAN_AURORA,
            nameEn = "Ocean Aurora",
            nameSw = "Bahari Aurora",
            taglineEn = "Deep blue & frosted cyan",
            taglineSw = "Bluu & barafu",
            group = ThemeGroup.GRADIENT,
            previewBgTop = Color(0xFF0D5C8A),
            previewBgBottom = Color(0xFF07162A),
            previewCard = Color(0xFF102A45),
            previewAccent = Color(0xFF38BDF8),
            previewGlow = Color(0xFF22D3EE),
            baseStyle = ThemeStyle.GENTS
        ),
        AppThemePreset(
            id = KEY_TWILIGHT_BERRY,
            nameEn = "Twilight Berry",
            nameSw = "Jioni ya Zambarau",
            taglineEn = "Indigo melting to plum",
            taglineSw = "Indigo & plum",
            group = ThemeGroup.GRADIENT,
            previewBgTop = Color(0xFF4C1D95),
            previewBgBottom = Color(0xFF140D26),
            previewCard = Color(0xFF21163A),
            previewAccent = Color(0xFFC084FC),
            previewGlow = Color(0xFFF472B6),
            baseStyle = ThemeStyle.LADIES
        ),
        AppThemePreset(
            id = KEY_FOREST_GLASS,
            nameEn = "Forest Glass",
            nameSw = "Kioo cha Msitu",
            taglineEn = "Emerald mist & jade",
            taglineSw = "Zumaridi tulivu",
            group = ThemeGroup.GRADIENT,
            previewBgTop = Color(0xFF0D5446),
            previewBgBottom = Color(0xFF071A17),
            previewCard = Color(0xFF102A25),
            previewAccent = Color(0xFF34D399),
            previewGlow = Color(0xFF6EE7B7),
            baseStyle = ThemeStyle.GENTS
        ),
        AppThemePreset(
            id = KEY_TRANSLUCENT_AURORA,
            nameEn = "Translucent Aurora",
            nameSw = "Aurora Angavu",
            taglineEn = "Cyan, emerald & violet glow",
            taglineSw = "Mwanga wa bluu, kijani & zambarau",
            group = ThemeGroup.GRADIENT,
            previewBgTop = Color(0xFF0A4D4A),
            previewBgBottom = Color(0xFF281547),
            previewCard = Color(0xFF122638),
            previewAccent = Color(0xFF22D3EE),
            previewGlow = Color(0xFF34D399),
            baseStyle = ThemeStyle.CLASSIC,
            previewMidColor = Color(0xFF0B3252)
        ),

        // PREMIUM
        AppThemePreset(
            id = KEY_BLACK_GOLD,
            nameEn = "Black & Gold",
            nameSw = "Nyeusi & Dhahabu",
            taglineEn = "Obsidian & champagne gold",
            taglineSw = "Anasa ya dhahabu",
            group = ThemeGroup.PREMIUM,
            previewBgTop = Color(0xFF2B2212),
            previewBgBottom = Color(0xFF080808),
            previewCard = Color(0xFF14120E),
            previewAccent = Color(0xFFE5B93C),
            previewGlow = Color(0xFFF5D77F),
            baseStyle = ThemeStyle.GENTS
        ),
        AppThemePreset(
            id = KEY_OBSIDIAN_PURPLE,
            nameEn = "Obsidian Purple",
            nameSw = "Zambarau Nyeusi",
            taglineEn = "Space black & royal violet",
            taglineSw = "Nyeusi & kifalme",
            group = ThemeGroup.PREMIUM,
            previewBgTop = Color(0xFF3A1A78),
            previewBgBottom = Color(0xFF08060F),
            previewCard = Color(0xFF161024),
            previewAccent = Color(0xFFA855F7),
            previewGlow = Color(0xFFD8B4FE),
            baseStyle = ThemeStyle.CLASSIC
        ),
        AppThemePreset(
            id = KEY_MIDNIGHT_CYAN,
            nameEn = "Midnight Cyan",
            nameSw = "Usiku wa Bluu",
            taglineEn = "Carbon black & electric beam",
            taglineSw = "Nyeusi & mwanga bluu",
            group = ThemeGroup.PREMIUM,
            previewBgTop = Color(0xFF0A496B),
            previewBgBottom = Color(0xFF05080D),
            previewCard = Color(0xFF0E1621),
            previewAccent = Color(0xFF38BDF8),
            previewGlow = Color(0xFF7DD3FC),
            baseStyle = ThemeStyle.GENTS
        ),
        AppThemePreset(
            id = KEY_ROSE_VELVET,
            nameEn = "Rose Velvet",
            nameSw = "Waridi Velvet",
            taglineEn = "Velvet wine & rose gold",
            taglineSw = "Waridi & dhahabu",
            group = ThemeGroup.PREMIUM,
            previewBgTop = Color(0xFF5E1D43),
            previewBgBottom = Color(0xFF10070E),
            previewCard = Color(0xFF1F101B),
            previewAccent = Color(0xFFF472B6),
            previewGlow = Color(0xFFF0C29F),
            baseStyle = ThemeStyle.LADIES
        ),
        AppThemePreset(
            id = KEY_IPHONE_OBSIDIAN,
            nameEn = "iPhone Obsidian",
            nameSw = "Obsidian ya Titanium",
            taglineEn = "Space black titanium & frost",
            taglineSw = "Nyeusi ya titanium & kioo",
            group = ThemeGroup.PREMIUM,
            previewBgTop = Color(0xFF1F232C),
            previewBgBottom = Color(0xFF050507),
            previewCard = Color(0xFF12141A),
            previewAccent = Color(0xFFCBD5E1),
            previewGlow = Color(0xFF94A3B8),
            baseStyle = ThemeStyle.GENTS,
            previewMidColor = Color(0xFF0D0F14)
        )
    )

    fun findPreset(id: String?): AppThemePreset? =
        allPresets.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }

    fun presetsForGroup(group: ThemeGroup): List<AppThemePreset> =
        allPresets.filter { it.group == group }

    /**
     * Picks high-contrast foreground ink (`#0B0E14` dark ink or pure white) against [bg].
     */
    fun pickOnColor(bg: Color): Color =
        if (bg.luminance() > 0.45f) Color(0xFF0F1218) else Color.White

    /**
     * Resolves a full [TimeThemePalette] combining the selected gallery theme ID,
     * current Light/Dark flag, Glass vs Solid surface finish, and legacy Men/Women style.
     */
    fun resolvePalette(
        selectedThemeId: String,
        category: TimeCategory,
        isDark: Boolean,
        isGlassMode: Boolean,
        legacyStyle: ThemeStyle
    ): TimeThemePalette {
        val normalizedId = selectedThemeId.trim().uppercase()
        val presetPalette = when (normalizedId) {
            KEY_CLOUD_MIST -> buildPresetPalette(
                id = KEY_CLOUD_MIST,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.CLASSIC,
                primary = if (isDark) Color(0xFF6BA6D6) else Color(0xFF285C84),
                secondary = if (isDark) Color(0xFF5288B4) else Color(0xFF4C7A9E),
                bgTop = if (isDark) Color(0xFF16212C) else Color(0xFFBFD4E4),
                bgBottom = if (isDark) Color(0xFF0C1219) else Color(0xFFF4F7FA),
                surface = if (isDark) Color(0xFF141D27) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF1E2B39) else Color(0xFFE7EFF5),
                cardBase = if (isDark) Color(0xFF17222E) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFF2F6FA) else Color(0xFF0E1D2B),
                textSecondary = if (isDark) Color(0xFFA7BACB) else Color(0xFF4E657A),
                spotlight = if (isDark) Color(0xFF4D89B8) else Color(0xFF8DB9DA),
                glow = if (isDark) Color(0xFF7CC4FA) else Color(0xFF3A7CB0),
                editorial = if (isDark) Color(0xFF192B3D) else Color(0xFF1F4260),
                editorialDeep = if (isDark) Color(0xFF0D1824) else Color(0xFF132A3E),
                editorialAccent = Color(0xFF7CC4FA)
            )
            KEY_WARM_SAND -> buildPresetPalette(
                id = KEY_WARM_SAND,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.CLASSIC,
                primary = if (isDark) Color(0xFFD99A5B) else Color(0xFF7A4A21),
                secondary = if (isDark) Color(0xFFC2875A) else Color(0xFF9C6639),
                bgTop = if (isDark) Color(0xFF282018) else Color(0xFFEDE0CC),
                bgBottom = if (isDark) Color(0xFF120F0C) else Color(0xFFFAF6F0),
                surface = if (isDark) Color(0xFF1C1712) else Color(0xFFFFFDF9),
                variant = if (isDark) Color(0xFF292119) else Color(0xFFF2E9DC),
                cardBase = if (isDark) Color(0xFF201A14) else Color(0xFFFFFDF9),
                textPrimary = if (isDark) Color(0xFFFAF5EE) else Color(0xFF231910),
                textSecondary = if (isDark) Color(0xFFC7B7A5) else Color(0xFF665341),
                spotlight = if (isDark) Color(0xFFC48647) else Color(0xFFE5C494),
                glow = if (isDark) Color(0xFFE5B87A) else Color(0xFFC88746),
                editorial = if (isDark) Color(0xFF33261A) else Color(0xFF4B3019),
                editorialDeep = if (isDark) Color(0xFF1C140D) else Color(0xFF2E1C0E),
                editorialAccent = Color(0xFFE5B87A)
            )
            KEY_OCEAN_AURORA -> buildPresetPalette(
                id = KEY_OCEAN_AURORA,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.GENTS,
                primary = if (isDark) Color(0xFF38BDF8) else Color(0xFF0369A1),
                secondary = if (isDark) Color(0xFF2DD4BF) else Color(0xFF0F766E),
                bgTop = if (isDark) Color(0xFF0B4068) else Color(0xFFBEE3F8),
                bgBottom = if (isDark) Color(0xFF061322) else Color(0xFFF0F8FF),
                surface = if (isDark) Color(0xFF0C2036) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF14314F) else Color(0xFFE0F2FE),
                cardBase = if (isDark) Color(0xFF0E253D) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFF0F9FF) else Color(0xFF082F49),
                textSecondary = if (isDark) Color(0xFF9AC5E4) else Color(0xFF3B6584),
                spotlight = if (isDark) Color(0xFF0EA5E9) else Color(0xFF7DD3FC),
                glow = Color(0xFF38BDF8),
                editorial = if (isDark) Color(0xFF0C3B5E) else Color(0xFF07426B),
                editorialDeep = if (isDark) Color(0xFF061F36) else Color(0xFF052A47),
                editorialAccent = Color(0xFF7DD3FC)
            )
            KEY_TWILIGHT_BERRY -> buildPresetPalette(
                id = KEY_TWILIGHT_BERRY,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.LADIES,
                primary = if (isDark) Color(0xFFC084FC) else Color(0xFF6D28D9),
                secondary = if (isDark) Color(0xFFF472B6) else Color(0xFFBE185D),
                bgTop = if (isDark) Color(0xFF391C6B) else Color(0xFFE7D8FA),
                bgBottom = if (isDark) Color(0xFF110A21) else Color(0xFFF9F4FF),
                surface = if (isDark) Color(0xFF1B1230) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF281B45) else Color(0xFFF1E8FD),
                cardBase = if (isDark) Color(0xFF1E1436) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFFAF5FF) else Color(0xFF241046),
                textSecondary = if (isDark) Color(0xFFC4B0DF) else Color(0xFF5D4482),
                spotlight = if (isDark) Color(0xFF9333EA) else Color(0xFFD8B4FE),
                glow = Color(0xFFE879F9),
                editorial = if (isDark) Color(0xFF381A63) else Color(0xFF421D73),
                editorialDeep = if (isDark) Color(0xFF1B0C33) else Color(0xFF261047),
                editorialAccent = Color(0xFFF0ABFC)
            )
            KEY_FOREST_GLASS -> buildPresetPalette(
                id = KEY_FOREST_GLASS,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.GENTS,
                primary = if (isDark) Color(0xFF34D399) else Color(0xFF047857),
                secondary = if (isDark) Color(0xFF2DD4BF) else Color(0xFF0F766E),
                bgTop = if (isDark) Color(0xFF0C4236) else Color(0xFFCDEEE2),
                bgBottom = if (isDark) Color(0xFF061512) else Color(0xFFF2FAF7),
                surface = if (isDark) Color(0xFF0D211D) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF15312B) else Color(0xFFE1F5EE),
                cardBase = if (isDark) Color(0xFF102722) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFECFDF5) else Color(0xFF062C22),
                textSecondary = if (isDark) Color(0xFF9CC8B8) else Color(0xFF3C6A5C),
                spotlight = if (isDark) Color(0xFF10B981) else Color(0xFF6EE7B7),
                glow = Color(0xFF34D399),
                editorial = if (isDark) Color(0xFF0C3B31) else Color(0xFF074C3A),
                editorialDeep = if (isDark) Color(0xFF051F1A) else Color(0xFF042F24),
                editorialAccent = Color(0xFF6EE7B7)
            )
            KEY_BLACK_GOLD -> buildPresetPalette(
                id = KEY_BLACK_GOLD,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.GENTS,
                primary = if (isDark) Color(0xFFE5B93C) else Color(0xFF9A7114),
                secondary = if (isDark) Color(0xFFC99D3E) else Color(0xFF7D5A12),
                bgTop = if (isDark) Color(0xFF271F10) else Color(0xFFF4EBD4),
                bgBottom = if (isDark) Color(0xFF060606) else Color(0xFFFAF8F4),
                surface = if (isDark) Color(0xFF12100C) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF1E1A13) else Color(0xFFF4EFE4),
                cardBase = if (isDark) Color(0xFF14120E) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFFAF6EC) else Color(0xFF1A150B),
                textSecondary = if (isDark) Color(0xFFC5B99E) else Color(0xFF665941),
                spotlight = if (isDark) Color(0xFFD4A637) else Color(0xFFEAD08B),
                glow = Color(0xFFF5D77F),
                editorial = if (isDark) Color(0xFF241D0E) else Color(0xFF1A150B),
                editorialDeep = if (isDark) Color(0xFF0D0A05) else Color(0xFF0D0A05),
                editorialAccent = Color(0xFFE5B93C)
            )
            KEY_OBSIDIAN_PURPLE -> buildPresetPalette(
                id = KEY_OBSIDIAN_PURPLE,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.CLASSIC,
                primary = if (isDark) Color(0xFFA855F7) else Color(0xFF6B21A8),
                secondary = if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5),
                bgTop = if (isDark) Color(0xFF2F1563) else Color(0xFFE8DDFF),
                bgBottom = if (isDark) Color(0xFF07050D) else Color(0xFFF7F5FC),
                surface = if (isDark) Color(0xFF120D1F) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF1E1633) else Color(0xFFF0EBFA),
                cardBase = if (isDark) Color(0xFF151024) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFF6F2FF) else Color(0xFF1A0F2E),
                textSecondary = if (isDark) Color(0xFFB5A4D4) else Color(0xFF564477),
                spotlight = if (isDark) Color(0xFF8B5CF6) else Color(0xFFC4B5FD),
                glow = Color(0xFFD8B4FE),
                editorial = if (isDark) Color(0xFF2B1459) else Color(0xFF2F1563),
                editorialDeep = if (isDark) Color(0xFF120829) else Color(0xFF170B33),
                editorialAccent = Color(0xFFC084FC)
            )
            KEY_MIDNIGHT_CYAN -> buildPresetPalette(
                id = KEY_MIDNIGHT_CYAN,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.GENTS,
                primary = if (isDark) Color(0xFF38BDF8) else Color(0xFF026AA2),
                secondary = if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB),
                bgTop = if (isDark) Color(0xFF093B59) else Color(0xFFD2ECFA),
                bgBottom = if (isDark) Color(0xFF04070B) else Color(0xFFF2F8FC),
                surface = if (isDark) Color(0xFF0B1119) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF131D2B) else Color(0xFFE3F0F8),
                cardBase = if (isDark) Color(0xFF0E1621) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFF0F7FC) else Color(0xFF071B2A),
                textSecondary = if (isDark) Color(0xFF93ADC2) else Color(0xFF3E5E76),
                spotlight = if (isDark) Color(0xFF0EA5E9) else Color(0xFF7DD3FC),
                glow = Color(0xFF7DD3FC),
                editorial = if (isDark) Color(0xFF0C2B42) else Color(0xFF0A2E47),
                editorialDeep = if (isDark) Color(0xFF05131F) else Color(0xFF051826),
                editorialAccent = Color(0xFF38BDF8)
            )
            KEY_ROSE_VELVET -> buildPresetPalette(
                id = KEY_ROSE_VELVET,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.LADIES,
                primary = if (isDark) Color(0xFFF472B6) else Color(0xFF9D174D),
                secondary = if (isDark) Color(0xFFE8B093) else Color(0xFF8C4A5E),
                bgTop = if (isDark) Color(0xFF4F1838) else Color(0xFFFCE0EC),
                bgBottom = if (isDark) Color(0xFF0E060C) else Color(0xFFFDF5F8),
                surface = if (isDark) Color(0xFF1A0E17) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF281623) else Color(0xFFF9E6EE),
                cardBase = if (isDark) Color(0xFF1F111B) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFFFF4F8) else Color(0xFF2B0E1D),
                textSecondary = if (isDark) Color(0xFFD1B0C1) else Color(0xFF6B4256),
                spotlight = if (isDark) Color(0xFFEC4899) else Color(0xFFF9A8D4),
                glow = Color(0xFFF0C29F),
                editorial = if (isDark) Color(0xFF4A1634) else Color(0xFF4F1636),
                editorialDeep = if (isDark) Color(0xFF210918) else Color(0xFF290B1C),
                editorialAccent = Color(0xFFF0C29F)
            )
            KEY_LIQUID_GLASS -> buildPresetPalette(
                id = KEY_LIQUID_GLASS,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.CLASSIC,
                primary = if (isDark) Color(0xFF60A5FA) else Color(0xFF0A66C2),
                secondary = if (isDark) Color(0xFF93C5FD) else Color(0xFF3B82F6),
                bgTop = if (isDark) Color(0xFF121D2B) else Color(0xFFDCE9F7),
                bgBottom = if (isDark) Color(0xFF070B11) else Color(0xFFF6FAFD),
                surface = if (isDark) Color(0xFF0E1622) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF182436) else Color(0xFFE9F1F9),
                cardBase = if (isDark) Color(0xFF131D2B) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                textSecondary = if (isDark) Color(0xFF9DB2C9) else Color(0xFF475569),
                spotlight = if (isDark) Color(0xFF60A5FA) else Color(0xFFBAE6FD),
                glow = Color(0xFFBAE6FD),
                editorial = if (isDark) Color(0xFF152940) else Color(0xFF123458),
                editorialDeep = if (isDark) Color(0xFF0A1421) else Color(0xFF091B2E),
                editorialAccent = Color(0xFF93C5FD),
                glassAlphaLight = 0.78f,
                glassAlphaDark = 0.68f,
                bgGradientStops = if (isDark) {
                    listOf(Color(0xFF121D2B), Color(0xFF0B121C), Color(0xFF070B11))
                } else {
                    listOf(Color(0xFFDCE9F7), Color(0xFFEEF5FC), Color(0xFFF7FAFD))
                }
            )
            KEY_TRANSLUCENT_AURORA -> buildPresetPalette(
                id = KEY_TRANSLUCENT_AURORA,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.CLASSIC,
                primary = if (isDark) Color(0xFF22D3EE) else Color(0xFF0E7490),
                secondary = if (isDark) Color(0xFF34D399) else Color(0xFF7C3AED),
                bgTop = if (isDark) Color(0xFF0A3D3B) else Color(0xFFC7F2FA),
                bgBottom = if (isDark) Color(0xFF070B14) else Color(0xFFE9E0FF),
                surface = if (isDark) Color(0xFF0C1724) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF132638) else Color(0xFFE7F5F4),
                cardBase = if (isDark) Color(0xFF102030) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFF1FAFC) else Color(0xFF0D2230),
                textSecondary = if (isDark) Color(0xFFA0C3D1) else Color(0xFF3A5C6E),
                spotlight = if (isDark) Color(0xFF22D3EE) else Color(0xFF34D399),
                glow = Color(0xFF34D399),
                editorial = if (isDark) Color(0xFF0E3A47) else Color(0xFF0E3A47),
                editorialDeep = if (isDark) Color(0xFF1B1238) else Color(0xFF1E1342),
                editorialAccent = Color(0xFF67E8F9),
                glassAlphaLight = 0.76f,
                glassAlphaDark = 0.62f,
                bgGradientStops = if (isDark) {
                    listOf(Color(0xFF0A3D3B), Color(0xFF0B2945), Color(0xFF29164A), Color(0xFF070B14))
                } else {
                    listOf(Color(0xFFC7F2FA), Color(0xFFD6F8EC), Color(0xFFE9E0FF))
                },
                secondaryAuroraGlow = if (isDark) Color(0xFFA78BFA).copy(alpha = 0.24f) else Color(0xFF8B5CF6).copy(alpha = 0.22f)
            )
            KEY_IPHONE_OBSIDIAN -> buildPresetPalette(
                id = KEY_IPHONE_OBSIDIAN,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.GENTS,
                primary = if (isDark) Color(0xFFCBD5E1) else Color(0xFF1F2937),
                secondary = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
                bgTop = if (isDark) Color(0xFF1B1E26) else Color(0xFFDDE1E7),
                bgBottom = if (isDark) Color(0xFF050507) else Color(0xFFF5F6F8),
                surface = if (isDark) Color(0xFF0C0E13) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF171A21) else Color(0xFFE9ECF0),
                cardBase = if (isDark) Color(0xFF12141A) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F1115),
                textSecondary = if (isDark) Color(0xFF98A2B3) else Color(0xFF4B5563),
                spotlight = if (isDark) Color(0xFF94A3B8) else Color(0xFFCBD5E1),
                glow = Color(0xFFCBD5E1),
                editorial = if (isDark) Color(0xFF1D2028) else Color(0xFF1F242D),
                editorialDeep = if (isDark) Color(0xFF090A0D) else Color(0xFF0F1116),
                editorialAccent = Color(0xFFE2E8F0),
                glassAlphaLight = 0.80f,
                glassAlphaDark = 0.68f,
                bgGradientStops = if (isDark) {
                    listOf(Color(0xFF1B1E26), Color(0xFF0B0D12), Color(0xFF050507))
                } else {
                    listOf(Color(0xFFDDE1E7), Color(0xFFECEFF3), Color(0xFFF5F6F8))
                }
            )
            else -> null
        }

        if (presetPalette != null) return presetPalette

        // Fallback seamlessly to existing Classic / Gents / Ladies time-of-day palettes
        val base = getThemePaletteForTime(category = category, isDark = isDark, themeStyle = legacyStyle)
        val glassCard = if (isGlassMode) {
            base.cardBackground.copy(alpha = if (base.isDark) 0.72f else 0.86f)
        } else {
            base.cardBackground
        }
        val specularTop = if (isGlassMode || !base.isDark) {
            Color.Transparent
        } else {
            base.cardBorder
        }
        val specularBottom = if (isGlassMode || !base.isDark) {
            Color.Transparent
        } else {
            base.cardBorder
        }
        return base.copy(
            activeThemeId = KEY_CLASSIC,
            isGlassMode = isGlassMode,
            cardBackground = glassCard,
            cardBorder = if (isGlassMode || !base.isDark) Color.Transparent else base.cardBorder,
            cardStrokeBrush = Brush.linearGradient(listOf(specularTop, specularBottom)),
            spotlightColor = if (base.isDark) base.primary.copy(alpha = 0.26f) else base.primary.copy(alpha = 0.14f),
            glassHighlight = if (base.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.70f),
            progressBrush = Brush.horizontalGradient(listOf(base.primary, base.accentGlow)),
            dockSurfaceColor = if (isGlassMode) {
                if (base.isDark) base.editorialSurfaceDeep.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.94f)
            } else {
                if (base.isDark) base.editorialSurfaceDeep else Color.White
            },
            onPrimary = pickOnColor(base.primary)
        )
    }

    private fun buildPresetPalette(
        id: String,
        category: TimeCategory,
        isDark: Boolean,
        isGlassMode: Boolean,
        style: ThemeStyle,
        primary: Color,
        secondary: Color,
        bgTop: Color,
        bgBottom: Color,
        surface: Color,
        variant: Color,
        cardBase: Color,
        textPrimary: Color,
        textSecondary: Color,
        spotlight: Color,
        glow: Color,
        editorial: Color,
        editorialDeep: Color,
        editorialAccent: Color,
        glassAlphaLight: Float = 0.86f,
        glassAlphaDark: Float = 0.72f,
        bgGradientStops: List<Color>? = null,
        secondaryAuroraGlow: Color? = null
    ): TimeThemePalette {
        val onPrimary = pickOnColor(primary)
        val onEditorialAccent = pickOnColor(editorialAccent)
        val primaryContainer = lerp(surface, primary, if (isDark) 0.20f else 0.09f)
        val onPrimaryContainer = textPrimary
        val accentText = if (isDark) glow else primary

        val cardBackground = if (isGlassMode) {
            cardBase.copy(alpha = if (isDark) glassAlphaDark else glassAlphaLight)
        } else {
            cardBase
        }
        val specularTop = if (isGlassMode || !isDark) {
            Color.Transparent
        } else {
            Color.White.copy(alpha = 0.08f)
        }
        val specularBottom = if (isGlassMode || !isDark) {
            Color.Transparent
        } else {
            Color.White.copy(alpha = 0.08f)
        }
        val flatBorder = if (isGlassMode || !isDark) {
            Color.Transparent
        } else {
            Color.White.copy(alpha = 0.08f)
        }
        val dockBg = if (isGlassMode) {
            if (isDark) surface.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.90f)
        } else {
            if (isDark) editorialDeep else Color.White
        }
        val gradientColors = bgGradientStops ?: listOf(bgTop, bgBottom)

        return TimeThemePalette(
            category = category,
            style = style,
            isDark = isDark,
            primary = primary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            background = bgBottom,
            surface = surface,
            surfaceVariant = variant,
            cardBackground = cardBackground,
            cardBorder = flatBorder,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            accentGlow = glow,
            gradientBrush = Brush.verticalGradient(gradientColors),
            heroBrush = Brush.linearGradient(listOf(editorial, editorialDeep)),
            ctaBrush = Brush.horizontalGradient(listOf(primary, if (isDark) glow else secondary)),
            cardStrokeBrush = Brush.linearGradient(listOf(specularTop, specularBottom)),
            accentText = accentText,
            editorialSurface = editorial,
            editorialSurfaceDeep = editorialDeep,
            editorialAccent = editorialAccent,
            onEditorialAccent = onEditorialAccent,
            onEditorialPrimary = Color(0xFFF8FAFC),
            onEditorialSecondary = Color(0xFFD5DDEA),
            onPrimary = onPrimary,
            spotlightColor = spotlight.copy(alpha = if (isDark) 0.30f else 0.28f),
            glassHighlight = specularTop,
            isGlassMode = isGlassMode,
            progressBrush = Brush.horizontalGradient(listOf(primary, glow)),
            dockSurfaceColor = dockBg,
            activeThemeId = id,
            secondaryAuroraGlow = secondaryAuroraGlow
        )
    }
}
