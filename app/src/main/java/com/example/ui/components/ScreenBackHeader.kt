package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.rememberAppHaptics

/**
 * Shared top navigation header for secondary screens with a 48dp Back-to-Home action,
 * Space Grotesk display title, Inter subtitle, and optional trailing action slot.
 */
@Composable
fun ScreenBackHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val haptics = rememberAppHaptics()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 12.dp)
    ) {
        Surface(
            color = if (palette.isGlassMode) palette.cardBackground else palette.surface,
            shape = CircleShape,
            border = if (palette.isGlassMode || !palette.isDark) null else BorderStroke(1.dp, palette.cardBorder),
            shadowElevation = if (palette.isDark || palette.isGlassMode) 0.dp else 1.dp,
            modifier = Modifier.size(48.dp)
        ) {
            IconButton(
                onClick = {
                    haptics.back()
                    onBack()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("button_back_home")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.back,
                    tint = palette.textPrimary
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (trailingContent != null) {
            trailingContent()
        }
    }
}
