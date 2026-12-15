package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import java.util.Calendar

enum class TimeCategory(val label: String, val icon: String) {
    DAWN("Dawn", "🌅"),
    MORNING("Morning", "☀️"),
    AFTERNOON("Afternoon", "🌤️"),
    EVENING("Evening", "🌇"),
    NIGHT("Night", "🌙")
}

@Immutable
data class TimeThemePalette(
    val category: TimeCategory,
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
    getThemePaletteForTime(TimeCategory.NIGHT, isDark = true)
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
                TimeCategory.DAWN -> "Alfajiri njema, $name! Siku mpya yenye baraka na umakini inakusubiri. ✨"
                TimeCategory.MORNING -> "Habari za asubuhi, $name! Siku mpya, nafasi mpya ya kufanya maendeleo."
                TimeCategory.AFTERNOON -> "Habari za mchana, $name! Endelea na kasi nzuri katika vipindi vyako."
                TimeCategory.EVENING -> "Habari za jioni, $name! Umefanya vyema leo, pumzika na kagua maandalizi."
                TimeCategory.NIGHT -> "Usiku mwema, $name! Pumzika kwa amani na uwe tayari kwa kesho. 🌙"
            }
        }
        val greetings = when (category) {
            TimeCategory.DAWN -> listOf(
                "Rise and shine, $name! A calm new day is ready for deep focus. ✨",
                "Early dawn peace, $name. Quiet hours bring clarity.",
                "Good dawn, $name! Ahead of the schedule and ready to excel."
            )
            TimeCategory.MORNING -> listOf(
                "Good morning, $name! Fresh focus and another chance to make steady progress.",
                "Rise and shine, $name! Let's make today count.",
                "Hey $name! Bright morning energy—check what's lined up next."
            )
            TimeCategory.AFTERNOON -> listOf(
                "Hey $name! Hope your day is flowing smoothly. Here is what comes next.",
                "Good afternoon, $name! Keep the momentum going strong.",
                "Hey $name! Stay sharp and refreshed for your afternoon sessions."
            )
            TimeCategory.EVENING -> listOf(
                "Good evening, $name! Great work getting through today—let's wrap up cleanly.",
                "Sunset review time, $name. Celebrate today's progress!",
                "Hey $name! Take a breath and glance at tomorrow's preparation."
            )
            TimeCategory.NIGHT -> listOf(
                "Hey $name! Getting late—prep lightly for tomorrow and recharge well. 🌙",
                "Good night, $name! Brilliant effort today. Rest well.",
                "Rest peacefully, $name. Tomorrow brings a fresh start."
            )
        }
        return greetings.first()
    }
}

fun getThemePaletteForTime(category: TimeCategory, isDark: Boolean): TimeThemePalette {
    // Layered Obsidian Dark & Crisp Frosted Light base tokens
    val obsidianBase = Color(0xFF0B0E17)
    val obsidianSurface = Color(0xFF131826)
    val obsidianVariant = Color(0xFF1B2236)
    val obsidianCard = Color(0xE8141A29)
    val obsidianTextPrimary = Color(0xFFF3F6FC)
    val obsidianTextSecondary = Color(0xFF9EA8C4)

    val lightBase = Color(0xFFF4F6FB)
    val lightSurface = Color(0xFFFFFFFF)
    val lightVariant = Color(0xFFEAF0FA)
    val lightCard = Color(0xF5FFFFFF)
    val lightTextPrimary = Color(0xFF10172A)
    val lightTextSecondary = Color(0xFF52607D)

    return when (category) {
        TimeCategory.DAWN -> {
            val primary = Color(0xFFE87255)
            val secondary = Color(0xFFF59E0B)
            buildPalette(
                category = TimeCategory.DAWN,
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

private fun buildPalette(
    category: TimeCategory,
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
    val borderBase = if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFF1E293B).copy(alpha = 0.08f)
    val heroColors = if (isDark) {
        listOf(primaryContainer, surface.copy(alpha = 0.96f), primary.copy(alpha = 0.22f))
    } else {
        listOf(primaryContainer, Color.White, primary.copy(alpha = 0.12f))
    }
    return TimeThemePalette(
        category = category,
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
                if (isDark) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.9f),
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
