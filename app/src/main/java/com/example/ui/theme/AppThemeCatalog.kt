package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

enum class ThemeGroup(val labelEn: String, val labelSw: String) {
    SUBTLE("Simple", "Rahisi"),
    GRADIENT("Color", "Rangi"),
    PREMIUM("Dark & Gold", "Giza & Dhahabu")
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
 * Condensed 5-theme gallery with Teal Light on plain solid cards as the default.
 * Legacy saved theme IDs automatically map to their closest surviving preset.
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

    val allPresets: List<AppThemePreset> = listOf(
        // Dark & Gold (Black & Gold is the default)
        AppThemePreset(
            id = KEY_BLACK_GOLD,
            nameEn = "Black & Gold",
            nameSw = "Nyeusi & Dhahabu",
            taglineEn = "Default obsidian & gold",
            taglineSw = "Chaguo-msingi • nyeusi & dhahabu",
            group = ThemeGroup.PREMIUM,
            previewBgTop = Color(0xFF2B2212),
            previewBgBottom = Color(0xFF080808),
            previewCard = Color(0xFF15120D),
            previewAccent = Color(0xFFE5B93C),
            previewGlow = Color(0xFFF5D77F),
            baseStyle = ThemeStyle.GENTS
        ),
        AppThemePreset(
            id = KEY_IPHONE_OBSIDIAN,
            nameEn = "Obsidian",
            nameSw = "Obsidian",
            taglineEn = "Black, grey & white mix",
            taglineSw = "Nyeusi, kijivu & nyeupe",
            group = ThemeGroup.PREMIUM,
            previewBgTop = Color(0xFF262629),
            previewBgBottom = Color(0xFF0A0A0B),
            previewCard = Color(0xFF171719),
            previewAccent = Color(0xFFE5E5EA),
            previewGlow = Color(0xFFA1A1AA),
            baseStyle = ThemeStyle.CLASSIC,
            previewMidColor = Color(0xFF141416)
        ),

        // Simple
        AppThemePreset(
            id = KEY_CLASSIC,
            nameEn = "Teal Light",
            nameSw = "Teal Safi",
            taglineEn = "Clean teal on solid cards",
            taglineSw = "Rangi ya teal kwenye kadi thabiti",
            group = ThemeGroup.SUBTLE,
            previewBgTop = Color(0xFFD9F0EC),
            previewBgBottom = Color(0xFFF4F8F7),
            previewCard = Color(0xFFFFFFFF),
            previewAccent = Color(0xFF0F766E),
            previewGlow = Color(0xFF2DD4BF),
            baseStyle = ThemeStyle.CLASSIC
        ),
        AppThemePreset(
            id = KEY_CLOUD_MIST,
            nameEn = "Cloud Mist",
            nameSw = "Ukungu Safi",
            taglineEn = "Cool slate & calm sky",
            taglineSw = "Anga tulivu",
            group = ThemeGroup.SUBTLE,
            previewBgTop = Color(0xFFD0DFEB),
            previewBgBottom = Color(0xFFF2F6FA),
            previewCard = Color(0xFFFFFFFF),
            previewAccent = Color(0xFF1E577F),
            previewGlow = Color(0xFF60A5FA),
            baseStyle = ThemeStyle.CLASSIC
        ),

        // Color
        AppThemePreset(
            id = KEY_TWILIGHT_BERRY,
            nameEn = "Deep Berry",
            nameSw = "Zambarau",
            taglineEn = "Plum, indigo & soft rose",
            taglineSw = "Zambarau & waridi",
            group = ThemeGroup.GRADIENT,
            previewBgTop = Color(0xFF4C1D95),
            previewBgBottom = Color(0xFF140D26),
            previewCard = Color(0xFF21163A),
            previewAccent = Color(0xFFC084FC),
            previewGlow = Color(0xFFF472B6),
            baseStyle = ThemeStyle.LADIES
        )
    )

    /**
     * Maps legacy saved theme IDs from the old 13-theme catalog to the closest surviving preset.
     * Blank or unknown values default to Black & Gold.
     */
    fun normalizeThemeId(id: String?): String = when (id?.trim()?.uppercase().orEmpty()) {
        KEY_BLACK_GOLD, "" -> KEY_BLACK_GOLD
        KEY_IPHONE_OBSIDIAN, KEY_MIDNIGHT_CYAN, KEY_TRANSLUCENT_AURORA -> KEY_IPHONE_OBSIDIAN
        KEY_CLASSIC, KEY_FOREST_GLASS -> KEY_CLASSIC
        KEY_CLOUD_MIST, KEY_LIQUID_GLASS, KEY_WARM_SAND, KEY_OCEAN_AURORA -> KEY_CLOUD_MIST
        KEY_TWILIGHT_BERRY, KEY_ROSE_VELVET, KEY_OBSIDIAN_PURPLE -> KEY_TWILIGHT_BERRY
        else -> KEY_BLACK_GOLD
    }

    fun findPreset(id: String?): AppThemePreset? {
        val raw = id?.trim()?.uppercase().orEmpty()
        if (raw.isEmpty()) return allPresets.firstOrNull { it.id == KEY_BLACK_GOLD }
        val normalized = normalizeThemeId(raw)
        return allPresets.firstOrNull { it.id == normalized }
    }

    fun presetsForGroup(group: ThemeGroup): List<AppThemePreset> =
        allPresets.filter { it.group == group }

    /**
     * Picks high-contrast foreground ink (`#0F1218` dark ink or pure white) against [bg].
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
        val normalizedId = normalizeThemeId(selectedThemeId)
        return when (normalizedId) {
            KEY_CLOUD_MIST -> buildPresetPalette(
                id = KEY_CLOUD_MIST,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.CLASSIC,
                primary = if (isDark) Color(0xFF6BA6D6) else Color(0xFF1E577F),
                secondary = if (isDark) Color(0xFF5288B4) else Color(0xFF336B91),
                bgTop = if (isDark) Color(0xFF16212C) else Color(0xFFE6EEF5),
                bgBottom = if (isDark) Color(0xFF0C1219) else Color(0xFFF3F7FA),
                surface = if (isDark) Color(0xFF141D27) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF1E2B39) else Color(0xFFE4ECF3),
                cardBase = if (isDark) Color(0xFF17222E) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFF2F6FA) else Color(0xFF0E1D2B),
                textSecondary = if (isDark) Color(0xFFBACBDD) else Color(0xFF354A5E),
                spotlight = if (isDark) Color(0xFF4D89B8) else Color(0xFF8DB9DA),
                glow = if (isDark) Color(0xFF7CC4FA) else Color(0xFF28699B),
                editorial = if (isDark) Color(0xFF192B3D) else Color(0xFF1B3A54),
                editorialDeep = if (isDark) Color(0xFF0D1824) else Color(0xFF112638),
                editorialAccent = Color(0xFF7CC4FA)
            )
            KEY_TWILIGHT_BERRY -> buildPresetPalette(
                id = KEY_TWILIGHT_BERRY,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.LADIES,
                primary = if (isDark) Color(0xFFC084FC) else Color(0xFF6D28D9),
                secondary = if (isDark) Color(0xFFF472B6) else Color(0xFFBE185D),
                bgTop = if (isDark) Color(0xFF341A63) else Color(0xFFEFE6FC),
                bgBottom = if (isDark) Color(0xFF110A21) else Color(0xFFF9F6FF),
                surface = if (isDark) Color(0xFF1B1230) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF281B45) else Color(0xFFEDE4FA),
                cardBase = if (isDark) Color(0xFF1E1436) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFFAF5FF) else Color(0xFF200E3D),
                textSecondary = if (isDark) Color(0xFFD2C0EC) else Color(0xFF463069),
                spotlight = if (isDark) Color(0xFF9333EA) else Color(0xFFD8B4FE),
                glow = Color(0xFFE879F9),
                editorial = if (isDark) Color(0xFF381A63) else Color(0xFF3B1966),
                editorialDeep = if (isDark) Color(0xFF1B0C33) else Color(0xFF230E40),
                editorialAccent = Color(0xFFF0ABFC)
            )
            KEY_IPHONE_OBSIDIAN -> buildPresetPalette(
                id = KEY_IPHONE_OBSIDIAN,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.CLASSIC,
                // Adaptive monochrome Obsidian: black/charcoal/white at night, white/soft grey/obsidian black in daytime
                primary = if (isDark) Color(0xFFE4E4E7) else Color(0xFF18181B),
                secondary = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                bgTop = if (isDark) Color(0xFF18181B) else Color(0xFFEBEBED),
                bgBottom = if (isDark) Color(0xFF09090B) else Color(0xFFF6F6F7),
                surface = if (isDark) Color(0xFF121214) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF222225) else Color(0xFFE8E8EA),
                cardBase = if (isDark) Color(0xFF161618) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFFAFAFA) else Color(0xFF09090B),
                textSecondary = if (isDark) Color(0xFFB4B4BC) else Color(0xFF3F3F46),
                spotlight = if (isDark) Color(0xFFD4D4D8) else Color(0xFF71717A),
                glow = if (isDark) Color(0xFFFFFFFF) else Color(0xFF27272A),
                editorial = if (isDark) Color(0xFF202024) else Color(0xFF18181B),
                editorialDeep = if (isDark) Color(0xFF09090B) else Color(0xFF09090B),
                editorialAccent = Color(0xFFE4E4E7),
                glassAlphaLight = 0.88f,
                glassAlphaDark = 0.78f,
                bgGradientStops = if (isDark) {
                    listOf(Color(0xFF1C1C1F), Color(0xFF101012), Color(0xFF09090B))
                } else {
                    listOf(Color(0xFFE4E4E7), Color(0xFFF2F2F4), Color(0xFFFFFFFF))
                }
            )
            KEY_BLACK_GOLD -> buildPresetPalette(
                id = KEY_BLACK_GOLD,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.GENTS,
                primary = if (isDark) Color(0xFFE5B93C) else Color(0xFF8C650D),
                secondary = if (isDark) Color(0xFFC99D3E) else Color(0xFF70500C),
                bgTop = if (isDark) Color(0xFF241C0E) else Color(0xFFF3EBDA),
                bgBottom = if (isDark) Color(0xFF080807) else Color(0xFFFAF8F3),
                surface = if (isDark) Color(0xFF14110C) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF211C13) else Color(0xFFF1EBDC),
                cardBase = if (isDark) Color(0xFF16130E) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFFAF6EC) else Color(0xFF1A150B),
                textSecondary = if (isDark) Color(0xFFD2C7AE) else Color(0xFF4A3F2B),
                spotlight = if (isDark) Color(0xFFD4A637) else Color(0xFFEAD08B),
                glow = Color(0xFFF5D77F),
                editorial = if (isDark) Color(0xFF241D0E) else Color(0xFF1E170B),
                editorialDeep = if (isDark) Color(0xFF0D0A05) else Color(0xFF0F0B05),
                editorialAccent = Color(0xFFE5B93C)
            )
            else -> buildPresetPalette(
                // KEY_CLASSIC — Teal Light (single main teal accent, plain solid cards by default)
                id = KEY_CLASSIC,
                category = category,
                isDark = isDark,
                isGlassMode = isGlassMode,
                style = ThemeStyle.CLASSIC,
                primary = if (isDark) Color(0xFF2DD4BF) else Color(0xFF0F766E),
                secondary = if (isDark) Color(0xFF14B8A6) else Color(0xFF115E59),
                bgTop = if (isDark) Color(0xFF0D1D1E) else Color(0xFFF2F7F6),
                bgBottom = if (isDark) Color(0xFF0B1214) else Color(0xFFF5F8F7),
                surface = if (isDark) Color(0xFF131D20) else Color(0xFFFFFFFF),
                variant = if (isDark) Color(0xFF1C2B2F) else Color(0xFFE4EFED),
                cardBase = if (isDark) Color(0xFF152124) else Color(0xFFFFFFFF),
                textPrimary = if (isDark) Color(0xFFF1F7F7) else Color(0xFF0D2322),
                textSecondary = if (isDark) Color(0xFFBACED0) else Color(0xFF334948),
                spotlight = if (isDark) Color(0xFF14B8A6) else Color(0xFF99F6E4),
                glow = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E),
                editorial = if (isDark) Color(0xFF0E3A38) else Color(0xFF0F5753),
                editorialDeep = if (isDark) Color(0xFF092423) else Color(0xFF0A3D3A),
                editorialAccent = Color(0xFF5EEAD4),
                bgGradientStops = if (isDark) {
                    listOf(Color(0xFF0D1D1E), Color(0xFF0B1214))
                } else {
                    listOf(Color(0xFFF2F7F6), Color(0xFFF5F8F7))
                }
            )
        }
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
        glassAlphaLight: Float = 0.94f,
        glassAlphaDark: Float = 0.78f,
        bgGradientStops: List<Color>? = null,
        secondaryAuroraGlow: Color? = null
    ): TimeThemePalette {
        val onPrimary = pickOnColor(primary)
        val onEditorialAccent = pickOnColor(editorialAccent)
        val primaryContainer = lerp(surface, primary, if (isDark) 0.20f else 0.10f)
        val onPrimaryContainer = textPrimary
        val accentText = if (isDark) glow else primary

        val cardBackground = if (isGlassMode) {
            cardBase.copy(alpha = if (isDark) glassAlphaDark else glassAlphaLight)
        } else {
            cardBase
        }
        val flatBorder = Color.Transparent
        val dockBg = if (isGlassMode) {
            if (isDark) surface.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.94f)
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
            cardStrokeBrush = Brush.linearGradient(listOf(flatBorder, flatBorder)),
            accentText = accentText,
            editorialSurface = editorial,
            editorialSurfaceDeep = editorialDeep,
            editorialAccent = editorialAccent,
            onEditorialAccent = onEditorialAccent,
            onEditorialPrimary = Color(0xFFF8FAFC),
            onEditorialSecondary = Color(0xFFDCE4EE),
            onPrimary = onPrimary,
            spotlightColor = spotlight.copy(alpha = if (isDark) 0.22f else 0.16f),
            glassHighlight = flatBorder,
            isGlassMode = isGlassMode,
            progressBrush = Brush.horizontalGradient(listOf(primary, glow)),
            dockSurfaceColor = dockBg,
            activeThemeId = id,
            secondaryAuroraGlow = secondaryAuroraGlow
        )
    }
}
