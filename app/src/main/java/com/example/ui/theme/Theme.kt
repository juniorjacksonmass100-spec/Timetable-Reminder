package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

@Composable
fun StudySyncTheme(
    palette: TimeThemePalette,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val perfTier = rememberDevicePerformanceTier(reducedMotion = reducedMotion)

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.secondary,
            onSecondary = palette.onPrimary,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.textSecondary.copy(alpha = 0.30f),
            outlineVariant = palette.textSecondary.copy(alpha = 0.18f),
            error = AppStatusColors.Danger,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.secondary,
            onSecondary = Color.White,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.textSecondary.copy(alpha = 0.26f),
            outlineVariant = palette.textSecondary.copy(alpha = 0.14f),
            error = AppStatusColors.Danger,
            onError = Color.White
        )
    }

    CompositionLocalProvider(
        LocalTimeThemePalette provides palette,
        LocalDevicePerformance provides perfTier
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
