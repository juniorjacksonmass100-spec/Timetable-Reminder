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
    val cardStrokeBrush: Brush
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
    // Dedicated, consistent Gents & Ladies themes unaffected by time-of-day hue shifts
    if (themeStyle == ThemeStyle.GENTS) {
        return buildGentsPalette(category = category, isDark = isDark)
    }
    if (themeStyle == ThemeStyle.LADIES) {
        return buildLadiesPalette(category = category, isDark = isDark)
    }

    // Classic Time-of-Day Dynamic palettes (higher contrast textSecondary for legibility)
    val obsidianBase = Color(0xFF0A0D16)
    val obsidianSurface = Color(0xFF131826)
    val obsidianVariant = Color(0xFF1C2338)
    val obsidianCard = Color(0xEB141A2A)
    val obsidianTextPrimary = Color(0xFFF5F7FC)
    val obsidianTextSecondary = Color(0xFFB4C0DA)

    val lightBase = Color(0xFFF3F6FB)
    val lightSurface = Color(0xFFFFFFFF)
    val lightVariant = Color(0xFFE7EEF9)
    val lightCard = Color(0xF7FFFFFF)
    val lightTextPrimary = Color(0xFF0F172A)
    val lightTextSecondary = Color(0xFF3E4C67)

    return when (category) {
        TimeCategory.DAWN -> {
            val primary = Color(0xFFE87255)
            val secondary = Color(0xFFF59E0B)
            buildPalette(
                category = TimeCategory.DAWN,
                style = ThemeStyle.CLASSIC,
                isDark = isDark,
                primary = primary,
                primaryContainer = if (isDark) Color(0xFF2D1D24) else Color(0xFFFFEAE3),
                onPrimaryContainer = if (isDark) Color(0xFFFFDED4) else Color(0xFF51190B),
                secondary = secondary,
                base = if (isDark) obsidianBase else lightBase,
                surface = if (isDark) obsidianSurface else lightSurface,
                variant = if (isDark) obsidianVariant else Color(0xFFFCEEE9),
                card = if (isDark) obsidianCard else lightCard,
                textPrimary = if (isDark) obsidianTextPrimary else lightTextPrimary,
                textSecondary = if (isDark) obsidianTextSecondary else lightTextSecondary,
                glow = Color(0xFFFFB4A2),
                bgColors = if (isDark) listOf(Color(0xFF17111E), obsidianBase, Color(0xFF0A0C14))
                else listOf(Color(0xFFFFF3EC), Color(0xFFF8F6FA), lightBase)
            )
        }
        TimeCategory.MORNING -> {
            val primary = Color(0xFF7B61FF)
            val secondary = Color(0xFF10B981)
            buildPalette(
                category = TimeCategory.MORNING,
                style = ThemeStyle.CLASSIC,
                isDark = isDark,
                primary = primary,
                primaryContainer = if (isDark) Color(0xFF1E1D3B) else Color(0xFFECE9FF),
                onPrimaryContainer = if (isDark) Color(0xFFECE8FF) else Color(0xFF241663),
                secondary = secondary,
                base = if (isDark) obsidianBase else lightBase,
                surface = if (isDark) obsidianSurface else lightSurface,
                variant = if (isDark) obsidianVariant else lightVariant,
                card = if (isDark) obsidianCard else lightCard,
                textPrimary = if (isDark) obsidianTextPrimary else lightTextPrimary,
                textSecondary = if (isDark) obsidianTextSecondary else lightTextSecondary,
                glow = Color(0xFF9F8CFF),
                bgColors = if (isDark) listOf(Color(0xFF131428), obsidianBase, Color(0xFF090B12))
                else listOf(Color(0xFFECEBFF), Color(0xFFF4F7FD), lightBase)
            )
        }
        TimeCategory.AFTERNOON -> {
            val primary = Color(0xFF0EA5E9)
            val secondary = Color(0xFF14B8A6)
            buildPalette(
                category = TimeCategory.AFTERNOON,
                style = ThemeStyle.CLASSIC,
                isDark = isDark,
                primary = primary,
                primaryContainer = if (isDark) Color(0xFF14253B) else Color(0xFFE0F2FE),
                onPrimaryContainer = if (isDark) Color(0xFFDFF2FF) else Color(0xFF063759),
                secondary = secondary,
                base = if (isDark) obsidianBase else lightBase,
                surface = if (isDark) obsidianSurface else lightSurface,
                variant = if (isDark) obsidianVariant else lightVariant,
                card = if (isDark) obsidianCard else lightCard,
                textPrimary = if (isDark) obsidianTextPrimary else lightTextPrimary,
                textSecondary = if (isDark) obsidianTextSecondary else lightTextSecondary,
                glow = Color(0xFF60A5FA),
                bgColors = if (isDark) listOf(Color(0xFF0F1B2E), obsidianBase, Color(0xFF090C14))
                else listOf(Color(0xFFE3F2FF), Color(0xFFF3F7FD), lightBase)
            )
        }
        TimeCategory.EVENING -> {
            val primary = Color(0xFFEC4899)
            val secondary = Color(0xFF8B5CF6)
            buildPalette(
                category = TimeCategory.EVENING,
                style = ThemeStyle.CLASSIC,
                isDark = isDark,
                primary = primary,
                primaryContainer = if (isDark) Color(0xFF2B1830) else Color(0xFFFCE7F3),
                onPrimaryContainer = if (isDark) Color(0xFFFCE4F0) else Color(0xFF590D35),
                secondary = secondary,
                base = if (isDark) obsidianBase else lightBase,
                surface = if (isDark) obsidianSurface else lightSurface,
                variant = if (isDark) obsidianVariant else Color(0xFFF6EDF7),
                card = if (isDark) obsidianCard else lightCard,
                textPrimary = if (isDark) obsidianTextPrimary else lightTextPrimary,
                textSecondary = if (isDark) obsidianTextSecondary else lightTextSecondary,
                glow = Color(0xFFF472B6),
                bgColors = if (isDark) listOf(Color(0xFF1B1226), obsidianBase, Color(0xFF090A12))
                else listOf(Color(0xFFFDEBF4), Color(0xFFF3F4FB), lightBase)
            )
        }
        TimeCategory.NIGHT -> {
            val primary = Color(0xFF8B7FFF)
            val secondary = Color(0xFF38BDF8)
            buildPalette(
                category = TimeCategory.NIGHT,
                style = ThemeStyle.CLASSIC,
                isDark = true,
                primary = primary,
                primaryContainer = Color(0xFF1D1D3B),
                onPrimaryContainer = Color(0xFFEDEAFE),
                secondary = secondary,
                base = obsidianBase,
                surface = obsidianSurface,
                variant = obsidianVariant,
                card = obsidianCard,
                textPrimary = obsidianTextPrimary,
                textSecondary = obsidianTextSecondary,
                glow = Color(0xFFA29BFE),
                bgColors = listOf(Color(0xFF13132B), obsidianBase, Color(0xFF070910))
            )
        }
    }
}

private fun buildGentsPalette(
    category: TimeCategory,
    isDark: Boolean
): TimeThemePalette {
    return if (isDark) {
        val base = Color(0xFF090D14)
        val surface = Color(0xFF121926)
        val variant = Color(0xFF1B2538)
        buildPalette(
            category = category,
            style = ThemeStyle.GENTS,
            isDark = true,
            primary = Color(0xFF3B82F6),
            primaryContainer = Color(0xFF162744),
            onPrimaryContainer = Color(0xFFDBEAFE),
            secondary = Color(0xFF0EA5E9),
            base = base,
            surface = surface,
            variant = variant,
            card = Color(0xEB121A28),
            textPrimary = Color(0xFFF4F7FC),
            textSecondary = Color(0xFFB3C2DA),
            glow = Color(0xFF60A5FA),
            bgColors = listOf(Color(0xFF0D1524), base, Color(0xFF070A10))
        )
    } else {
        val base = Color(0xFFF1F5FA)
        val surface = Color(0xFFFFFFFF)
        val variant = Color(0xFFE3EBF6)
        buildPalette(
            category = category,
            style = ThemeStyle.GENTS,
            isDark = false,
            primary = Color(0xFF1D4ED8),
            primaryContainer = Color(0xFFDBEAFE),
            onPrimaryContainer = Color(0xFF0F295C),
            secondary = Color(0xFF0284C7),
            base = base,
            surface = surface,
            variant = variant,
            card = Color(0xF7FFFFFF),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF3B4B66),
            glow = Color(0xFF3B82F6),
            bgColors = listOf(Color(0xFFE6EEF9), Color(0xFFF2F6FC), base)
        )
    }
}

private fun buildLadiesPalette(
    category: TimeCategory,
    isDark: Boolean
): TimeThemePalette {
    return if (isDark) {
        val base = Color(0xFF110A15)
        val surface = Color(0xFF1B1222)
        val variant = Color(0xFF281B33)
        buildPalette(
            category = category,
            style = ThemeStyle.LADIES,
            isDark = true,
            primary = Color(0xFFE11D74),
            primaryContainer = Color(0xFF39172E),
            onPrimaryContainer = Color(0xFFFCE7F3),
            secondary = Color(0xFFD4A373),
            base = base,
            surface = surface,
            variant = variant,
            card = Color(0xEB1B1222),
            textPrimary = Color(0xFFFAF5FA),
            textSecondary = Color(0xFFCCBAD2),
            glow = Color(0xFFF472B6),
            bgColors = listOf(Color(0xFF1C1023), base, Color(0xFF0B070E))
        )
    } else {
        val base = Color(0xFFFAF4F7)
        val surface = Color(0xFFFFFFFF)
        val variant = Color(0xFFF3E7EE)
        buildPalette(
            category = category,
            style = ThemeStyle.LADIES,
            isDark = false,
            primary = Color(0xFFBE185D),
            primaryContainer = Color(0xFFFCE7F3),
            onPrimaryContainer = Color(0xFF590D35),
            secondary = Color(0xFFB47B56),
            base = base,
            surface = surface,
            variant = variant,
            card = Color(0xF8FFFFFF),
            textPrimary = Color(0xFF1E1321),
            textSecondary = Color(0xFF553F5B),
            glow = Color(0xFFEC4899),
            bgColors = listOf(Color(0xFFF9EAF2), Color(0xFFFAF4F7), base)
        )
    }
}

private fun buildPalette(
    category: TimeCategory,
    style: ThemeStyle,
    isDark: Boolean,
    primary: Color,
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
    bgColors: List<Color>
): TimeThemePalette {
    val borderBase = if (isDark) Color.White.copy(alpha = 0.11f) else Color(0xFF1E293B).copy(alpha = 0.10f)
    val heroColors = if (isDark) {
        listOf(primaryContainer, surface.copy(alpha = 0.96f), primary.copy(alpha = 0.22f))
    } else {
        listOf(primaryContainer, Color.White, primary.copy(alpha = 0.12f))
    }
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
        gradientBrush = Brush.verticalGradient(bgColors),
        heroBrush = Brush.linearGradient(heroColors),
        ctaBrush = Brush.horizontalGradient(listOf(primary, primary.copy(alpha = 0.85f).compositeOverSafe(secondary))),
        cardStrokeBrush = Brush.verticalGradient(
            listOf(
                if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.92f),
                borderBase
            )
        )
    )
}

private fun Color.compositeOverSafe(tint: Color): Color {
    return Color(
        red = (this.red * 0.78f + tint.red * 0.22f).coerceIn(0f, 1f),
        green = (this.green * 0.78f + tint.green * 0.22f).coerceIn(0f, 1f),
        blue = (this.blue * 0.78f + tint.blue * 0.22f).coerceIn(0f, 1f),
        alpha = 1f
    )
}
