package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.R
import java.util.Calendar

enum class TimeCategory(val label: String) {
    DAWN("Dawn"),
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    EVENING("Evening"),
    NIGHT("Night")
}

enum class ThemeStyle(val key: String) {
    GENTS("GENTS"),
    LADIES("LADIES"),
    CLASSIC("CLASSIC");

    companion object {
        fun parse(raw: String?): ThemeStyle {
            return entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: CLASSIC
        }
    }
}

@DrawableRes
fun resolveDefaultAvatarRes(themeStyle: String?): Int {
    return when (ThemeStyle.parse(themeStyle)) {
        ThemeStyle.GENTS -> R.drawable.img_avatar_male_anime
        ThemeStyle.LADIES -> R.drawable.img_avatar_female_anime
        ThemeStyle.CLASSIC -> R.drawable.avatar_student
    }
}

@Immutable
data class TimeThemePalette(
    val category: TimeCategory,
    val style: ThemeStyle = ThemeStyle.CLASSIC,
    val isDark: Boolean,
    val primary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val cardBackground: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentGlow: Color,
    val gradientBrush: Brush,
    val heroBrush: Brush,
    val ctaBrush: Brush,
    val cardStrokeBrush: Brush,
    // Editorial card & high-contrast accent tokens
    val accentText: Color = primary,
    val editorialSurface: Color = Color(0xFF0D2448),
    val editorialSurfaceDeep: Color = Color(0xFF081830),
    val editorialAccent: Color = Color(0xFFE5B93C),
    val onEditorialAccent: Color = Color(0xFF0B1F3A),
    val onEditorialPrimary: Color = Color(0xFFF8FAFC),
    val onEditorialSecondary: Color = Color(0xFFCBD5E1),
    // Liquid Glass & Theme Gallery tokens
    val onPrimary: Color = Color.White,
    val spotlightColor: Color = primary.copy(alpha = if (isDark) 0.24f else 0.14f),
    val glassHighlight: Color = if (isDark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.85f),
    val isGlassMode: Boolean = false,
    val progressBrush: Brush = Brush.horizontalGradient(listOf(primary, accentGlow)),
    val dockSurfaceColor: Color = if (isDark) editorialSurfaceDeep.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.82f),
    val activeThemeId: String = "CLASSIC",
    val secondaryAuroraGlow: Color? = null
)

val LocalTimeThemePalette = staticCompositionLocalOf {
    getThemePaletteForTime(TimeCategory.NIGHT, isDark = true, themeStyle = ThemeStyle.GENTS)
}

object TimeThemeEngine {

    fun getCurrentCategory(calendar: Calendar = Calendar.getInstance()): TimeCategory {
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..6 -> TimeCategory.DAWN
            in 7..11 -> TimeCategory.MORNING
            in 12..16 -> TimeCategory.AFTERNOON
            in 17..20 -> TimeCategory.EVENING
            else -> TimeCategory.NIGHT
        }
    }

    fun getCategoryLabel(category: TimeCategory, lang: String): String {
        val s = com.example.i18n.stringsFor(lang)
        return when (category) {
            TimeCategory.DAWN -> s.timeDawn
            TimeCategory.MORNING -> s.timeMorning
            TimeCategory.AFTERNOON -> s.timeAfternoon
            TimeCategory.EVENING -> s.timeEvening
            TimeCategory.NIGHT -> s.timeNight
        }
    }

    fun getRandomGreeting(category: TimeCategory, name: String, lang: String = "en"): String {
        if (lang.equals("sw", ignoreCase = true)) {
            return when (category) {
                TimeCategory.DAWN -> "Alfajiri njema, $name. Ratiba ya leo iko tayari."
                TimeCategory.MORNING -> "Habari za asubuhi, $name. Angalia vipindi vyako vya leo."
                TimeCategory.AFTERNOON -> "Habari za mchana, $name. Endelea na ratiba yako ya mchana."
                TimeCategory.EVENING -> "Habari za jioni, $name. Kagua maandalizi ya kesho."
                TimeCategory.NIGHT -> "Usiku mwema, $name. Kagua ratiba ya kesho kabla ya kupumzika."
            }
        }
        return when (category) {
            TimeCategory.DAWN -> "Good early morning, $name. Your schedule for today is ready."
            TimeCategory.MORNING -> "Good morning, $name. Here is what is lined up today."
            TimeCategory.AFTERNOON -> "Good afternoon, $name. Stay on track with your remaining sessions."
            TimeCategory.EVENING -> "Good evening, $name. Review tomorrow's schedule and deadlines."
            TimeCategory.NIGHT -> "Good evening, $name. Check tomorrow's classes before winding down."
        }
    }
}

fun getThemePaletteForTime(
    category: TimeCategory,
    isDark: Boolean,
    themeStyle: ThemeStyle = ThemeStyle.CLASSIC
): TimeThemePalette {
    if (themeStyle == ThemeStyle.GENTS) {
        return buildGentsPalette(category = category, isDark = isDark)
    }
    if (themeStyle == ThemeStyle.LADIES) {
        return buildLadiesPalette(category = category, isDark = isDark)
    }

    // Classic Time-of-Day Single-Hue Editorial palettes on a calm neutral canvas
    val darkBase = Color(0xFF0A0D16)
    val darkSurface = Color(0xFF131826)
    val darkVariant = Color(0xFF1C2338)
    val darkCard = Color(0xFF141A29)
    val darkTextPrimary = Color(0xFFF4F6FB)
    val darkTextSecondary = Color(0xFFAEB9D1)

    val lightBase = Color(0xFFF5F7FA)
    val lightSurface = Color(0xFFFFFFFF)
    val lightVariant = Color(0xFFEAEEF5)
    val lightCard = Color(0xFFFFFFFF)
    val lightTextPrimary = Color(0xFF0F172A)
    val lightTextSecondary = Color(0xFF475569)

    return when (category) {
        TimeCategory.DAWN -> buildPalette(
            category = TimeCategory.DAWN,
            style = ThemeStyle.CLASSIC,
            isDark = isDark,
            primary = if (isDark) Color(0xFFA84E3E) else Color(0xFF6E3228),
            accentText = if (isDark) Color(0xFFF0A28E) else Color(0xFF6E3228),
            primaryContainer = if (isDark) Color(0xFF331C19) else Color(0xFFF7E8E4),
            onPrimaryContainer = if (isDark) Color(0xFFFBE3DC) else Color(0xFF3F1812),
            secondary = if (isDark) Color(0xFFB8743B) else Color(0xFF8C5327),
            base = if (isDark) darkBase else lightBase,
            surface = if (isDark) darkSurface else lightSurface,
            variant = if (isDark) darkVariant else Color(0xFFF4ECE9),
            card = if (isDark) darkCard else lightCard,
            textPrimary = if (isDark) darkTextPrimary else lightTextPrimary,
            textSecondary = if (isDark) darkTextSecondary else lightTextSecondary,
            glow = Color(0xFFF0B95B),
            editorialSurface = Color(0xFF3D1E1A),
            editorialSurfaceDeep = Color(0xFF26110F),
            editorialAccent = Color(0xFFF0B95B),
            onEditorialAccent = Color(0xFF26110F)
        )
        TimeCategory.MORNING -> buildPalette(
            category = TimeCategory.MORNING,
            style = ThemeStyle.CLASSIC,
            isDark = isDark,
            primary = if (isDark) Color(0xFF4353AD) else Color(0xFF243070),
            accentText = if (isDark) Color(0xFF9EA9F5) else Color(0xFF243070),
            primaryContainer = if (isDark) Color(0xFF1C2347) else Color(0xFFE7EAF7),
            onPrimaryContainer = if (isDark) Color(0xFFE4E8FC) else Color(0xFF161E4A),
            secondary = if (isDark) Color(0xFF2E6B6B) else Color(0xFF23575A),
            base = if (isDark) darkBase else lightBase,
            surface = if (isDark) darkSurface else lightSurface,
            variant = if (isDark) darkVariant else lightVariant,
            card = if (isDark) darkCard else lightCard,
            textPrimary = if (isDark) darkTextPrimary else lightTextPrimary,
            textSecondary = if (isDark) darkTextSecondary else lightTextSecondary,
            glow = Color(0xFFE5B93C),
            editorialSurface = Color(0xFF1A2456),
            editorialSurfaceDeep = Color(0xFF101638),
            editorialAccent = Color(0xFFE5B93C),
            onEditorialAccent = Color(0xFF101638)
        )
        TimeCategory.AFTERNOON -> buildPalette(
            category = TimeCategory.AFTERNOON,
            style = ThemeStyle.CLASSIC,
            isDark = isDark,
            primary = if (isDark) Color(0xFF246A85) else Color(0xFF12485E),
            accentText = if (isDark) Color(0xFF74C7E5) else Color(0xFF12485E),
            primaryContainer = if (isDark) Color(0xFF122C38) else Color(0xFFE2F0F5),
            onPrimaryContainer = if (isDark) Color(0xFFDDF1F8) else Color(0xFF0A2C3B),
            secondary = if (isDark) Color(0xFF2A7370) else Color(0xFF1B5B58),
            base = if (isDark) darkBase else lightBase,
            surface = if (isDark) darkSurface else lightSurface,
            variant = if (isDark) darkVariant else lightVariant,
            card = if (isDark) darkCard else lightCard,
            textPrimary = if (isDark) darkTextPrimary else lightTextPrimary,
            textSecondary = if (isDark) darkTextSecondary else lightTextSecondary,
            glow = Color(0xFFE6C26E),
            editorialSurface = Color(0xFF0E3242),
            editorialSurfaceDeep = Color(0xFF081F2A),
            editorialAccent = Color(0xFFE6C26E),
            onEditorialAccent = Color(0xFF081F2A)
        )
        TimeCategory.EVENING -> buildPalette(
            category = TimeCategory.EVENING,
            style = ThemeStyle.CLASSIC,
            isDark = isDark,
            primary = if (isDark) Color(0xFF7B4691) else Color(0xFF4B285C),
            accentText = if (isDark) Color(0xFFCCA2E3) else Color(0xFF4B285C),
            primaryContainer = if (isDark) Color(0xFF2A1936) else Color(0xFFF0E8F5),
            onPrimaryContainer = if (isDark) Color(0xFFF1E6F7) else Color(0xFF2F163B),
            secondary = if (isDark) Color(0xFF6B4C8C) else Color(0xFF533970),
            base = if (isDark) darkBase else lightBase,
            surface = if (isDark) darkSurface else lightSurface,
            variant = if (isDark) darkVariant else Color(0xFFF1ECF4),
            card = if (isDark) darkCard else lightCard,
            textPrimary = if (isDark) darkTextPrimary else lightTextPrimary,
            textSecondary = if (isDark) darkTextSecondary else lightTextSecondary,
            glow = Color(0xFFE2B87D),
            editorialSurface = Color(0xFF2B183B),
            editorialSurfaceDeep = Color(0xFF1A0E24),
            editorialAccent = Color(0xFFE2B87D),
            onEditorialAccent = Color(0xFF1A0E24)
        )
        TimeCategory.NIGHT -> buildPalette(
            category = TimeCategory.NIGHT,
            style = ThemeStyle.CLASSIC,
            isDark = true,
            primary = Color(0xFF2B5EA8),
            accentText = Color(0xFF7EB0F5),
            primaryContainer = Color(0xFF152847),
            onPrimaryContainer = Color(0xFFDCE8FA),
            secondary = Color(0xFF396BB0),
            base = darkBase,
            surface = darkSurface,
            variant = darkVariant,
            card = darkCard,
            textPrimary = darkTextPrimary,
            textSecondary = darkTextSecondary,
            glow = Color(0xFFE5B93C),
            editorialSurface = Color(0xFF0E264A),
            editorialSurfaceDeep = Color(0xFF08172E),
            editorialAccent = Color(0xFFE5B93C),
            onEditorialAccent = Color(0xFF08172E)
        )
    }
}

private fun buildGentsPalette(
    category: TimeCategory,
    isDark: Boolean
): TimeThemePalette {
    // Midnight Navy & Warm Gold
    return if (isDark) {
        buildPalette(
            category = category,
            style = ThemeStyle.GENTS,
            isDark = true,
            primary = Color(0xFF2B5EA8),
            accentText = Color(0xFF7EB0F5),
            primaryContainer = Color(0xFF152847),
            onPrimaryContainer = Color(0xFFDCE8FA),
            secondary = Color(0xFF1F4B82),
            base = Color(0xFF090E18),
            surface = Color(0xFF111927),
            variant = Color(0xFF192438),
            card = Color(0xFF121B2B),
            textPrimary = Color(0xFFF4F7FC),
            textSecondary = Color(0xFFA8B8D0),
            glow = Color(0xFFE5B93C),
            editorialSurface = Color(0xFF0E264A),
            editorialSurfaceDeep = Color(0xFF08172E),
            editorialAccent = Color(0xFFE5B93C),
            onEditorialAccent = Color(0xFF0B1F3A)
        )
    } else {
        buildPalette(
            category = category,
            style = ThemeStyle.GENTS,
            isDark = false,
            primary = Color(0xFF0D2448),
            accentText = Color(0xFF0D2448),
            primaryContainer = Color(0xFFE4ECF7),
            onPrimaryContainer = Color(0xFF0B1F3A),
            secondary = Color(0xFF1F4B82),
            base = Color(0xFFF5F7FA),
            surface = Color(0xFFFFFFFF),
            variant = Color(0xFFEAEFF6),
            card = Color(0xFFFFFFFF),
            textPrimary = Color(0xFF0D1B2E),
            textSecondary = Color(0xFF475569),
            glow = Color(0xFFE5B93C),
            editorialSurface = Color(0xFF0D2448),
            editorialSurfaceDeep = Color(0xFF081830),
            editorialAccent = Color(0xFFE5B93C),
            onEditorialAccent = Color(0xFF0B1F3A)
        )
    }
}

private fun buildLadiesPalette(
    category: TimeCategory,
    isDark: Boolean
): TimeThemePalette {
    // Velvet Plum & Champagne Gold
    return if (isDark) {
        buildPalette(
            category = category,
            style = ThemeStyle.LADIES,
            isDark = true,
            primary = Color(0xFF9C356C),
            accentText = Color(0xFFE89AC2),
            primaryContainer = Color(0xFF3A182D),
            onPrimaryContainer = Color(0xFFFBE6F1),
            secondary = Color(0xFF94644A),
            base = Color(0xFF110A15),
            surface = Color(0xFF1B1120),
            variant = Color(0xFF27192E),
            card = Color(0xFF1C1222),
            textPrimary = Color(0xFFFAF4F8),
            textSecondary = Color(0xFFC7B4C4),
            glow = Color(0xFFE2B87D),
            editorialSurface = Color(0xFF3C152F),
            editorialSurfaceDeep = Color(0xFF250B1C),
            editorialAccent = Color(0xFFE2B87D),
            onEditorialAccent = Color(0xFF260C1D)
        )
    } else {
        buildPalette(
            category = category,
            style = ThemeStyle.LADIES,
            isDark = false,
            primary = Color(0xFF6D1D4E),
            accentText = Color(0xFF6D1D4E),
            primaryContainer = Color(0xFFF7E4EE),
            onPrimaryContainer = Color(0xFF3F0E2C),
            secondary = Color(0xFF8C3B68),
            base = Color(0xFFFAF6F8),
            surface = Color(0xFFFFFFFF),
            variant = Color(0xFFF2E8EE),
            card = Color(0xFFFFFFFF),
            textPrimary = Color(0xFF20121C),
            textSecondary = Color(0xFF5C4656),
            glow = Color(0xFFE2B87D),
            editorialSurface = Color(0xFF3A142D),
            editorialSurfaceDeep = Color(0xFF260B1D),
            editorialAccent = Color(0xFFE2B87D),
            onEditorialAccent = Color(0xFF260C1D)
        )
    }
}

private fun buildPalette(
    category: TimeCategory,
    style: ThemeStyle,
    isDark: Boolean,
    primary: Color,
    accentText: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    base: Color,
    surface: Color,
    variant: Color,
    card: Color,
    textPrimary: Color,
    textSecondary: Color,
    glow: Color,
    editorialSurface: Color,
    editorialSurfaceDeep: Color,
    editorialAccent: Color,
    onEditorialAccent: Color
): TimeThemePalette {
    val borderBase = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Transparent
    return TimeThemePalette(
        category = category,
        style = style,
        isDark = isDark,
        primary = primary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        background = base,
        surface = surface,
        surfaceVariant = variant,
        cardBackground = card,
        cardBorder = borderBase,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        accentGlow = glow,
        // Flat, restrained brushes replacing multi-stop decorative gradients
        gradientBrush = Brush.verticalGradient(listOf(base, base)),
        heroBrush = Brush.verticalGradient(listOf(editorialSurface, editorialSurfaceDeep)),
        ctaBrush = Brush.horizontalGradient(listOf(primary, primary)),
        cardStrokeBrush = Brush.verticalGradient(listOf(borderBase, borderBase)),
        accentText = accentText,
        editorialSurface = editorialSurface,
        editorialSurfaceDeep = editorialSurfaceDeep,
        editorialAccent = editorialAccent,
        onEditorialAccent = onEditorialAccent,
        onEditorialPrimary = Color(0xFFF8FAFC),
        onEditorialSecondary = Color(0xFFD0D9E8)
    )
}
