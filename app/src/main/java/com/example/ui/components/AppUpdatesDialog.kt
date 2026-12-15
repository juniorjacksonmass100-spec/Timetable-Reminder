package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.cloud.CloudVersionInfo
import com.example.data.AppReleaseCatalog
import com.example.data.AppReleaseNote
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette

@Composable
fun AppUpdatesQuickActionCard(
    hasUpdateAvailable: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val perf = LocalDevicePerformance.current
    val pulseScale by if (hasUpdateAvailable && perf.allowDecorativeInfiniteAnim) {
        val infiniteTransition = rememberInfiniteTransition(label = "app_update_badge")
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "update_badge_scale"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val badgeText = if (hasUpdateAvailable) strings.appUpdatesBadgeUpdate else "v${BuildConfig.VERSION_NAME}"
    val accentColor = if (hasUpdateAvailable) AppStatusColors.Success else palette.primary

    Surface(
        color = palette.cardBackground,
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasUpdateAvailable) accentColor.copy(alpha = 0.55f) else palette.cardBorder.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .height(84.dp)
            .clip(RoundedCornerShape(AppRadii.md))
            .clickable(onClick = onClick)
            .testTag("quick_action_app_updates")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = accentColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .scale(pulseScale)
            ) {
                Text(
                    text = badgeText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 10.dp, horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = if (hasUpdateAvailable) Icons.Default.SystemUpdate else Icons.Default.CheckCircle,
                    contentDescription = strings.appUpdatesTileTitle,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.appUpdatesTileTitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun AppUpdatesDialog(
    releases: List<AppReleaseNote>,
    availableUpdate: CloudVersionInfo?,
    isChecking: Boolean,
    onCheckNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current
    val newestCloudRelease = releases.firstOrNull { it.versionCode > BuildConfig.VERSION_CODE }
    val resolvedLatestCode = maxOf(
        availableUpdate?.latestAppVersion ?: 0,
        newestCloudRelease?.versionCode ?: 0
    )
    val resolvedDownloadUrl = AppReleaseCatalog.resolvePlayStoreUpdateUrl(
        availableUpdate?.updateUrl?.takeIf { it.isNotBlank() }
            ?: newestCloudRelease?.downloadUrl?.takeIf { it.isNotBlank() }
    )
    val hasNewerVersion = resolvedLatestCode > BuildConfig.VERSION_CODE
    val latestVersionName = newestCloudRelease?.versionName
        ?: if (hasNewerVersion) "Build $resolvedLatestCode" else BuildConfig.VERSION_NAME

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            border = BorderStroke(1.dp, palette.cardStrokeBrush),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 600.dp)
                .fillMaxHeight(0.84f)
                .testTag("app_updates_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = palette.primary
                            )
                        }
                        Column {
                            Text(
                                text = strings.updatesDialogTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = strings.updatesInstalledLine(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                                fontSize = 11.sp,
                                color = palette.textSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = strings.close, tint = palette.textPrimary)
                    }
                }

                // Current version / update CTA banner
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = if (hasNewerVersion) {
                                        listOf(Color(0xFF00B894).copy(alpha = 0.20f), palette.primaryContainer.copy(alpha = 0.85f))
                                    } else {
                                        listOf(palette.primaryContainer.copy(alpha = 0.85f), palette.surfaceVariant.copy(alpha = 0.55f))
                                    }
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (hasNewerVersion) Icons.Default.NewReleases else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (hasNewerVersion) Color(0xFF00B894) else palette.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (hasNewerVersion) {
                                                if (isSw) "Toleo Jipya Linapatikana: v$latestVersionName" else "New Version Available: v$latestVersionName"
                                            } else {
                                                strings.updatesUpToDateTitle
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = palette.onPrimaryContainer
                                        )
                                        Text(
                                            text = if (hasNewerVersion) {
                                                val sanitizedStreamSummary = availableUpdate?.changeSummary?.takeIf {
                                                    it.isNotBlank() &&
                                                        !it.contains("DraftTHREE", ignoreCase = true) &&
                                                        !it.contains("Draft 3", ignoreCase = true) &&
                                                        !it.contains("Timetable (", ignoreCase = true)
                                                }
                                                newestCloudRelease?.changesSummary?.takeIf { it.isNotBlank() }
                                                    ?: sanitizedStreamSummary
                                                    ?: if (isSw) {
                                                        "Gusa Fungua Google Play ili kusasisha Kumbusho la Ratiba."
                                                    } else {
                                                        "Tap Open on Google Play to update to the latest version."
                                                    }
                                            } else {
                                                if (isSw) {
                                                    "v${BuildConfig.VERSION_NAME} (Toleo ${BuildConfig.VERSION_CODE}) • Usawazishaji wa ratiba mtandaoni uko hai."
                                                } else {
                                                    "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Live cloud timetable sync stays automatic."
                                                }
                                            },
                                            fontSize = 11.sp,
                                            color = palette.onPrimaryContainer.copy(alpha = 0.82f),
                                            lineHeight = 15.sp
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onCheckNow,
                                    enabled = !isChecking,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_check_app_updates")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isChecking) strings.updatesChecking else strings.updatesCheckNow,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }

                                if (hasNewerVersion) {
                                    Button(
                                        onClick = {
                                            val targetUri = if (resolvedDownloadUrl == AppReleaseCatalog.PLAY_STORE_URL) {
                                                Uri.parse(AppReleaseCatalog.PLAY_MARKET_URI)
                                            } else {
                                                Uri.parse(resolvedDownloadUrl)
                                            }
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, targetUri))
                                            } catch (_: Exception) {
                                                try {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(resolvedDownloadUrl)))
                                                } catch (_: Exception) {
                                                    Toast.makeText(
                                                        context,
                                                        if (isSw) {
                                                            "Imeshindikana kufungua Google Play."
                                                        } else {
                                                            "Could not open Google Play Store."
                                                        },
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B894)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_install_new_version")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.updatesDownloadLatest,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = strings.updatesHistoryCount(releases.size),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = palette.textPrimary
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    itemsIndexed(releases, key = { _, rel -> rel.versionCode }) { index, rel ->
                        val isInstalled = rel.versionCode == BuildConfig.VERSION_CODE
                        val isNewer = rel.versionCode > BuildConfig.VERSION_CODE
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isInstalled) {
                                    palette.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    palette.cardBackground
                                }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = when {
                                    isNewer -> Color(0xFF00B894).copy(alpha = 0.5f)
                                    isInstalled -> palette.primary.copy(alpha = 0.45f)
                                    else -> palette.cardBorder.copy(alpha = 0.25f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isNewer -> Color(0xFF00B894)
                                                        isInstalled -> palette.primary
                                                        else -> palette.textSecondary.copy(alpha = 0.45f)
                                                    }
                                                )
                                        )
                                        Text(
                                            text = if (isSw) {
                                                "v${rel.versionName} (Toleo ${rel.versionCode})"
                                            } else {
                                                "v${rel.versionName} (Build ${rel.versionCode})"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = palette.textPrimary
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (rel.releasedAt.isNotBlank()) {
                                            Text(
                                                text = rel.releasedAt,
                                                fontSize = 10.sp,
                                                color = palette.textSecondary
                                            )
                                        }
                                        if (isInstalled || isNewer || index == 0) {
                                            val tagLabel = when {
                                                isNewer -> strings.updatesNewBadge
                                                isInstalled -> strings.updatesCurrentBadge
                                                else -> strings.updatesLatestBadge
                                            }
                                            val tagColor = if (isNewer) Color(0xFF00B894) else palette.primary
                                            Surface(
                                                color = tagColor.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = tagLabel,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = tagColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = rel.title,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = palette.primary
                                )

                                Text(
                                    text = rel.changesSummary,
                                    fontSize = 12.sp,
                                    color = palette.textSecondary,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
