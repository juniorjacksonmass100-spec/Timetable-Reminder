package com.example.ui.components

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
import com.example.R
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.ThemeStyle
import com.example.ui.theme.resolveDefaultAvatarRes

/**
 * Layered obsidian/light surface card with hairline specular border and zero heavy shadow overdraw.
 */
@Composable
fun PremiumSurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AppRadii.lg),
    containerColor: Color? = null,
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val resolvedContainer = containerColor ?: palette.cardBackground
    val resolvedBorder = border ?: BorderStroke(1.dp, palette.cardStrokeBrush)

    val cardModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = resolvedContainer),
        shape = shape,
        border = resolvedBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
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
 * Hero feature panel using multi-stop GPU-safe gradient fill and rounded 28dp silhouette.
 */
@Composable
fun PremiumHeroPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AppRadii.xl),
    brush: Brush? = null,
    borderColor: Color? = null,
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val resolvedBrush = brush ?: palette.heroBrush
    val resolvedBorder = borderColor ?: palette.primary.copy(alpha = 0.34f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(resolvedBrush)
            .border(1.dp, resolvedBorder, shape)
            .padding(contentPadding)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

/**
 * Primary action button with subtle gradient fill, GPU-only press feedback, and accessible 48dp+ height.
 */
@Composable
fun GradientPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(AppRadii.md),
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !perf.reducedMotion) 0.975f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "cta_press"
    )

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = palette.surfaceVariant.copy(alpha = 0.6f),
            disabledContentColor = palette.textSecondary
        ),
        contentPadding = PaddingValues(0.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(
                    if (enabled) palette.ctaBrush
                    else Brush.horizontalGradient(
                        listOf(
                            palette.surfaceVariant.copy(alpha = 0.7f),
                            palette.surfaceVariant.copy(alpha = 0.7f)
                        )
                    )
                )
                .padding(contentPadding)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content
            )
        }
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
    filled: Boolean = false
) {
    Surface(
        color = if (filled) accentColor else accentColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(AppRadii.sm),
        border = if (filled) null else BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (filled) Color.White else accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

/**
 * Editorial section header combining Space Grotesk display title with optional trailing CTA.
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
                    color = palette.primary,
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
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(palette.primary.copy(alpha = 0.14f))
                    .border(1.dp, palette.primary.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(28.dp)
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
                            if (ctaTestTag != null) base.then(androidx.compose.ui.Modifier.testTag(ctaTestTag))
                            else base
                        }
                ) {
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun premiumOutlinedFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalTimeThemePalette.current.primary,
    unfocusedBorderColor = LocalTimeThemePalette.current.cardBorder,
    focusedLabelColor = LocalTimeThemePalette.current.primary,
    unfocusedLabelColor = LocalTimeThemePalette.current.textSecondary,
    focusedTextColor = LocalTimeThemePalette.current.textPrimary,
    unfocusedTextColor = LocalTimeThemePalette.current.textPrimary,
    cursorColor = LocalTimeThemePalette.current.primary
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
        add(Triple(ThemeStyle.GENTS, gentsLabel, Color(0xFF2563EB)))
        add(Triple(ThemeStyle.LADIES, ladiesLabel, Color(0xFFDB2777)))
        if (classicLabel != null) {
            add(Triple(ThemeStyle.CLASSIC, classicLabel, Color(0xFF7B61FF)))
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
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) palette.primary else palette.cardBorder.copy(alpha = 0.55f)
                ),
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
                                    color = if (isSelected) palette.primary else accentSwatch.copy(alpha = 0.6f),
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

