package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Square
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppThemeCatalog
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.ThemeGroup

/**
 * Unlocked Theme Gallery with Liquid Glass vs. Solid Minimal finish toggle
 * and 10 curated themes across Subtle, Gradient, and Premium collections.
 */
@Composable
fun ThemeGalleryContent(
    selectedThemeId: String,
    isGlassMode: Boolean,
    isSw: Boolean,
    onToggleGlassMode: (Boolean) -> Unit,
    onSelectTheme: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val effectiveSelected = selectedThemeId.ifBlank { AppThemeCatalog.KEY_CLASSIC }.uppercase()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Surface Finish Toggle: Liquid Glass vs Solid Minimal
        PremiumSurfaceCard(contentPadding = 16.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = if (isSw) "Muonekano wa Kadi" else "Surface Finish",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (isSw) {
                            "Chagua kioo cha kisasa au kadi thabiti za kawaida"
                        } else {
                            "Switch globally between Liquid Glass and clean Solid cards"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FinishTogglePill(
                    label = if (isSw) "Liquid Glass" else "Liquid Glass",
                    icon = Icons.Rounded.Layers,
                    selected = isGlassMode,
                    onClick = { onToggleGlassMode(true) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("surface_finish_glass_button")
                )
                FinishTogglePill(
                    label = if (isSw) "Thabiti" else "Solid Minimal",
                    icon = Icons.Rounded.Square,
                    selected = !isGlassMode,
                    onClick = { onToggleGlassMode(false) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("surface_finish_solid_button")
                )
            }
        }

        // 2. Theme Groups: Subtle / Gradient / Premium
        ThemeGroup.entries.forEach { group ->
            val groupPresets = AppThemeCatalog.presetsForGroup(group)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp)
                ) {
                    Text(
                        text = if (isSw) group.labelSw else group.labelEn,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                    if (group == ThemeGroup.PREMIUM) {
                        StatusPill(
                            text = if (isSw) "Zote Wazi" else "All Unlocked",
                            accentColor = palette.accentText
                        )
                    }
                }

                // Responsive 2-column grid of miniature glass theme preview cards
                groupPresets.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { preset ->
                            ThemePreviewCard(
                                preset = preset,
                                isSelected = effectiveSelected == preset.id,
                                isGlassMode = isGlassMode,
                                isSw = isSw,
                                onClick = { onSelectTheme(preset.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_preset_${preset.id.lowercase()}")
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinishTogglePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(AppRadii.md),
        color = if (selected) palette.primary else palette.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) palette.glassHighlight.copy(alpha = 0.50f) else palette.cardBorder
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.onPrimary else palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) palette.onPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemePreviewCard(
    preset: AppThemePreset,
    isSelected: Boolean,
    isGlassMode: Boolean,
    isSw: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val previewCardBg = if (isGlassMode) {
        preset.previewCard.copy(alpha = 0.78f)
    } else {
        preset.previewCard
    }
    val borderBrush = if (isSelected) {
        Brush.linearGradient(listOf(preset.previewGlow, preset.previewAccent))
    } else if (isGlassMode) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.28f), preset.previewAccent.copy(alpha = 0.14f)))
    } else {
        Brush.linearGradient(listOf(palette.cardBorder, palette.cardBorder))
    }

    Surface(
        shape = RoundedCornerShape(AppRadii.lg),
        color = palette.cardBackground,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderBrush),
        modifier = modifier
            .clip(RoundedCornerShape(AppRadii.lg))
            .clickable(onClick = onClick)
    ) {
        Column {
            // Miniature live atmospheric preview window
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(preset.previewBgTop, preset.previewBgBottom)
                        )
                    )
                    .padding(10.dp)
            ) {
                // Soft spotlight glow dot in top-center
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .align(Alignment.TopCenter)
                        .offset(y = (-18).dp)
                        .background(
                            Brush.radialGradient(
                                listOf(preset.previewGlow.copy(alpha = 0.45f), Color.Transparent)
                            ),
                            CircleShape
                        )
                )

                // Mini frosted glass card inside preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.BottomCenter)
                        .clip(RoundedCornerShape(10.dp))
                        .background(previewCardBg)
                        .border(
                            width = 0.8.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isGlassMode) 0.36f else 0.10f),
                                    preset.previewAccent.copy(alpha = 0.16f)
                                )
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(preset.previewAccent.copy(alpha = 0.90f))
                        )
                        // Mini glowing pill progress bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.68f)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(preset.previewAccent, preset.previewGlow)
                                        )
                                    )
                            )
                        }
                    }
                }

                // Active checkmark badge
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = preset.previewGlow,
                        modifier = Modifier
                            .size(20.dp)
                            .align(Alignment.TopEnd)
                    )
                }
            }

            // Theme title & tagline
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(preset.previewAccent)
                    )
                    Text(
                        text = if (isSw) preset.nameSw else preset.nameEn,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (isSw) preset.taglineSw else preset.taglineEn,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
