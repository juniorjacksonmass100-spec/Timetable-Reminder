package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.ThemeStyle
import com.example.ui.theme.resolveDefaultAvatarRes

enum class EditorialScrimMode {
    LEFT_TO_RIGHT,
    BOTTOM_HEAVY,
    CENTER_SOFT
}

/**
 * Clean flat surface card with crisp hairline border and subtle lift in light mode.
 */
@Composable
fun PremiumSurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AppRadii.lg),
    containerColor: Color? = null,
    border: BorderStroke? = null,
    elevationOverride: Dp? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current
    val resolvedContainer = containerColor ?: palette.cardBackground
    val isTranslucentCard = resolvedContainer.alpha < 0.99f
    val resolvedBorder = border
    val elevation = elevationOverride ?: when {
        palette.isDark -> 0.dp
        isTranslucentCard -> 0.dp
        perf.isLowEndDevice -> 0.dp
        else -> 2.dp
    }

    val haptics = com.example.ui.theme.rememberAppHaptics()
    val cardModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable {
                haptics.tick()
                onClick()
            }
    } else {
        modifier.fillMaxWidth()
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = resolvedContainer),
        shape = shape,
        border = resolvedBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = elevation),
        modifier = cardModifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Reusable glowing rounded pill progress bar matching the active theme's Liquid Glass gradient.
 */
@Composable
fun GlowingPillProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp
) {
    val palette = LocalTimeThemePalette.current
    val clamped = progress.coerceIn(0f, 1f)
    val trackColor = if (palette.isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        palette.primary.copy(alpha = 0.12f)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(AppRadii.full))
            .background(trackColor)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(height)
                    .clip(RoundedCornerShape(AppRadii.full))
                    .background(palette.progressBrush)
            )
        }
    }
}

/**
 * Deep single-hue editorial panel supporting an optional monochrome-tinted background photo
 * with a directional legibility scrim (no software blur).
 */
@Composable
fun EditorialPhotoCard(
    @DrawableRes backgroundImageRes: Int? = null,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AppRadii.xl),
    scrimMode: EditorialScrimMode = EditorialScrimMode.LEFT_TO_RIGHT,
    imageAlignment: Alignment = Alignment.CenterEnd,
    imageAlpha: Float = 0.56f,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val resolvedBorder = borderColor ?: Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.10f)
    val desaturateFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    val scrimBrush = remember(palette.editorialSurface, palette.editorialSurfaceDeep, scrimMode) {
        when (scrimMode) {
            EditorialScrimMode.LEFT_TO_RIGHT -> Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to palette.editorialSurfaceDeep.copy(alpha = 0.96f),
                    0.48f to palette.editorialSurface.copy(alpha = 0.80f),
                    0.82f to palette.editorialSurface.copy(alpha = 0.44f),
                    1.0f to palette.editorialSurfaceDeep.copy(alpha = 0.34f)
                )
            )
            EditorialScrimMode.BOTTOM_HEAVY -> Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to palette.editorialSurface.copy(alpha = 0.38f),
                    0.48f to palette.editorialSurface.copy(alpha = 0.68f),
                    1.0f to palette.editorialSurfaceDeep.copy(alpha = 0.96f)
                )
            )
            EditorialScrimMode.CENTER_SOFT -> Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to palette.editorialSurfaceDeep.copy(alpha = 0.82f),
                    0.5f to palette.editorialSurface.copy(alpha = 0.72f),
                    1.0f to palette.editorialSurfaceDeep.copy(alpha = 0.92f)
                )
            )
        }
    }

    val haptics = com.example.ui.theme.rememberAppHaptics()
    val interactiveModifier = if (onClick != null) {
        modifier
            .clip(shape)
            .clickable {
                haptics.tick()
                onClick()
            }
    } else {
        modifier.clip(shape)
    }

    Box(
        modifier = interactiveModifier
            .background(palette.editorialSurface)
            .border(1.dp, resolvedBorder, shape)
    ) {
        if (backgroundImageRes != null) {
            Image(
                painter = painterResource(id = backgroundImageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = imageAlignment,
                colorFilter = desaturateFilter,
                alpha = imageAlpha,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(scrimBrush)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Hero feature panel backed by a deep editorial surface and optional tinted academic photo.
 */
@Composable
fun PremiumHeroPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AppRadii.xl),
    brush: Brush? = null,
    @DrawableRes backgroundImageRes: Int? = null,
    scrimMode: EditorialScrimMode = EditorialScrimMode.LEFT_TO_RIGHT,
    borderColor: Color? = null,
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    if (brush != null && backgroundImageRes == null) {
        val palette = LocalTimeThemePalette.current
        val resolvedBorder = borderColor ?: palette.cardBorder
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(brush)
                .border(1.dp, resolvedBorder, shape)
                .padding(contentPadding)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    } else {
        EditorialPhotoCard(
            backgroundImageRes = backgroundImageRes,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            scrimMode = scrimMode,
            borderColor = borderColor,
            contentPadding = contentPadding,
            content = content
        )
    }
}

/**
 * Primary action button with crisp solid fill, GPU-only press feedback, and accessible 48dp+ height.
 */
@Composable
fun GradientPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(AppRadii.md),
    containerColor: Color? = null,
    contentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !perf.reducedMotion) 0.965f else 1f,
        animationSpec = if (perf.isLowEndDevice || perf.reducedMotion) {
            tween(durationMillis = 80)
        } else {
            androidx.compose.animation.core.spring(
                dampingRatio = 0.72f,
                stiffness = androidx.compose.animation.core.Spring.StiffnessHigh
            )
        },
        label = "cta_press"
    )
    val resolvedContainer = containerColor ?: palette.primary
    val resolvedContent = contentColor ?: palette.onPrimary

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = resolvedContainer,
            contentColor = resolvedContent,
            disabledContainerColor = palette.surfaceVariant.copy(alpha = 0.75f),
            disabledContentColor = palette.textSecondary
        ),
        contentPadding = contentPadding,
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        content()
    }
}

/**
 * Compact status / tag pill following the 12dp corner token.
 */
@Composable
fun StatusPill(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    contentColor: Color? = null
) {
    val palette = LocalTimeThemePalette.current
    val resolvedTextColor = contentColor ?: if (filled) palette.onPrimary else accentColor
    Surface(
        color = if (filled) accentColor else accentColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(AppRadii.sm),
        border = if (filled || !palette.isDark) null else BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = resolvedTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

/**
 * Editorial section header combining clean display title with optional trailing CTA.
 */
@Composable
fun SectionHeaderRow(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val palette = LocalTimeThemePalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentText,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Unified empty-state presentation used across Timetable, Assignments, Reminders, Routine, and Progress.
 */
@Composable
fun PremiumEmptyStateCard(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    ctaLabel: String? = null,
    ctaTestTag: String? = null,
    onCtaClick: (() -> Unit)? = null
) {
    val palette = LocalTimeThemePalette.current
    PremiumSurfaceCard(modifier = modifier, contentPadding = 26.dp) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.primaryContainer)
                    .border(1.dp, palette.accentText.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            if (ctaLabel != null && onCtaClick != null) {
                Spacer(modifier = Modifier.height(18.dp))
                GradientPrimaryButton(
                    onClick = onCtaClick,
                    modifier = Modifier
                        .widthIn(min = 180.dp)
                        .let { base ->
                            if (ctaTestTag != null) base.then(Modifier.testTag(ctaTestTag))
                            else base
                        }
                ) {
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun premiumOutlinedFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalTimeThemePalette.current.accentText,
    unfocusedBorderColor = LocalTimeThemePalette.current.cardBorder,
    focusedLabelColor = LocalTimeThemePalette.current.accentText,
    unfocusedLabelColor = LocalTimeThemePalette.current.textSecondary,
    focusedTextColor = LocalTimeThemePalette.current.textPrimary,
    unfocusedTextColor = LocalTimeThemePalette.current.textPrimary,
    cursorColor = LocalTimeThemePalette.current.accentText
)

/**
 * Compact selector for Gents / Ladies (and optional Classic Dynamic) theme styles with matching avatar thumbnails.
 */
@Composable
fun ThemeStyleSelectorRow(
    selectedStyle: String,
    gentsLabel: String,
    ladiesLabel: String,
    classicLabel: String? = null,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val normalizedSelected = ThemeStyle.parse(selectedStyle)

    val options = buildList {
        add(Triple(ThemeStyle.GENTS, gentsLabel, Color(0xFF0D2448)))
        add(Triple(ThemeStyle.LADIES, ladiesLabel, Color(0xFF6D1D4E)))
        if (classicLabel != null) {
            add(Triple(ThemeStyle.CLASSIC, classicLabel, Color(0xFF243070)))
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (style, label, accentSwatch) ->
            val isSelected = normalizedSelected == style
            val shape = RoundedCornerShape(AppRadii.md)
            Surface(
                color = if (isSelected) palette.primaryContainer else palette.surfaceVariant.copy(alpha = 0.55f),
                shape = shape,
                border = when {
                    isSelected -> BorderStroke(1.5.dp, palette.accentText)
                    palette.isDark -> BorderStroke(1.dp, palette.cardBorder)
                    else -> null
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .clip(shape)
                    .clickable { onSelect(style.key) }
                    .testTag("theme_style_${style.key.lowercase()}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    if (style == ThemeStyle.GENTS || style == ThemeStyle.LADIES) {
                        Image(
                            painter = painterResource(id = resolveDefaultAvatarRes(style.key)),
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) palette.accentText else accentSwatch.copy(alpha = 0.7f),
                                    shape = CircleShape
                                )
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(accentSwatch)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
