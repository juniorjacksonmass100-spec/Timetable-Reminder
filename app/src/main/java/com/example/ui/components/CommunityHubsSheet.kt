package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CommunityHubItem
import com.example.cloud.CommunityHubsRepository
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette

private val WhatsAppBrandGreen = Color(0xFF25D366)
private val TelegramBrandBlue = Color(0xFF229ED9)

private fun openExternalCommunityLink(context: Context, url: String, isSw: Boolean) {
    if (!CommunityHubsRepository.isSafeCommunityUrl(url)) {
        Toast.makeText(
            context,
            if (isSw) "Kiungo cha kikundi bado hakijathibitishwa." else "This group link is not verified yet.",
            Toast.LENGTH_SHORT
        ).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (_: Exception) {
        Toast.makeText(
            context,
            if (isSw) "Imeshindwa kufungua kiungo hiki." else "Could not open this link on your device.",
            Toast.LENGTH_SHORT
        ).show()
    }
}

/**
 * Borderless modal sheet connecting students to their university's verified WhatsApp
 * announcement channel and Telegram study group, plus an active community playbook.
 * Zero fake URLs: unconfigured campuses cleanly offer an Admin WhatsApp request button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityHubsSheet(
    currentUniversity: String,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current

    var hubs by remember { mutableStateOf(CommunityHubsRepository.loadCached(context)) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isLoading = true
        CommunityHubsRepository.fetchHubs(context).onSuccess { fetched ->
            hubs = fetched
        }
        isLoading = false
    }

    val userUniKey = currentUniversity.trim().uppercase()
    val matchingHub = remember(hubs, userUniKey) {
        if (userUniKey.isBlank()) null
        else hubs.firstOrNull {
            it.universityKey.equals(userUniKey, ignoreCase = true) ||
                userUniKey.contains(it.universityKey, ignoreCase = true) ||
                it.displayName.contains(currentUniversity, ignoreCase = true)
        }
    }
    val otherHubs = remember(hubs, matchingHub) {
        hubs.filter { it.universityKey != matchingHub?.universityKey && it.hasAnyVerifiedLink }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textSecondary.copy(alpha = 0.4f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.primary.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSw) "Jumuiya za Vyuo" else "Campus Community Hubs",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (isSw) {
                            "Masasisho ya ratiba, mijadala ya mitihani na marafiki wa kusoma"
                        } else {
                            "Timetable alerts, exam study sprints & peer support"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = palette.primary
                    )
                }
            }

            // Primary campus section
            Surface(
                color = palette.cardBackground,
                shape = RoundedCornerShape(AppRadii.lg),
                tonalElevation = 0.dp,
                shadowElevation = if (palette.isDark) 0.dp else 1.5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val campusTitle = matchingHub?.displayName
                        ?: currentUniversity.ifBlank { if (isSw) "Chuo Chako" else "Your Campus" }
                    Text(
                        text = campusTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    if (matchingHub != null && matchingHub.channelNote.isNotBlank()) {
                        Text(
                            text = matchingHub.channelNote,
                            fontSize = 12.sp,
                            color = palette.textSecondary
                        )
                    }

                    val waUrl = matchingHub?.whatsappUrl
                    val tgUrl = matchingHub?.telegramUrl

                    if (!waUrl.isNullOrBlank()) {
                        CommunityLinkRow(
                            icon = Icons.Default.Campaign,
                            title = if (isSw) "Kituo cha WhatsApp" else "WhatsApp Announcement Channel",
                            subtitle = if (isSw) "Taarifa rasmi za ratiba na masasisho" else "High-signal timetable & app updates",
                            accent = WhatsAppBrandGreen,
                            testTag = "community_join_whatsapp_primary",
                            onClick = { openExternalCommunityLink(context, waUrl, isSw) }
                        )
                    }
                    if (!tgUrl.isNullOrBlank()) {
                        CommunityLinkRow(
                            icon = Icons.Default.Forum,
                            title = if (isSw) "Kikundi cha Telegram" else "Telegram Study Group",
                            subtitle = if (isSw) "Maswali, past papers na mijadala ya kozi" else "Peer Q&A, past papers & focus sprints",
                            accent = TelegramBrandBlue,
                            testTag = "community_join_telegram_primary",
                            onClick = { openExternalCommunityLink(context, tgUrl, isSw) }
                        )
                    }

                    if (waUrl.isNullOrBlank() && tgUrl.isNullOrBlank()) {
                        Text(
                            text = if (isSw) {
                                "Viungo rasmi vya $campusTitle vinakaribia kuwekwa. Mtumie Admin ujumbe WhatsApp kupata kiungo cha sasa au kuwa balozi (CR) wa chuo chako."
                            } else {
                                "Official links for $campusTitle are being published soon. Message Admin on WhatsApp to get added early or volunteer as a campus ambassador."
                            },
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = palette.textSecondary
                        )
                        Button(
                            onClick = {
                                val msg = "Hello Admin, please share the WhatsApp/Telegram community link for $campusTitle (or info on becoming a Campus Ambassador)."
                                openDeveloperWhatsApp(context, msg)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppBrandGreen),
                            shape = RoundedCornerShape(AppRadii.md),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("community_request_link_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChatBubble,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSw) "Omba Kiungo / Kuwa Balozi" else "Request Link / Become Ambassador",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            if (otherHubs.isNotEmpty()) {
                Text(
                    text = if (isSw) "Vyuo Vingine Vilivyo Hewani" else "Other Active Campuses",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                otherHubs.forEach { hub ->
                    Surface(
                        color = palette.cardBackground,
                        shape = RoundedCornerShape(AppRadii.md),
                        shadowElevation = if (palette.isDark) 0.dp else 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = hub.displayName,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = palette.textPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                hub.whatsappUrl?.let { url ->
                                    OutlinedButton(
                                        onClick = { openExternalCommunityLink(context, url, isSw) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("WhatsApp", color = WhatsAppBrandGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                                hub.telegramUrl?.let { url ->
                                    OutlinedButton(
                                        onClick = { openExternalCommunityLink(context, url, isSw) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Telegram", color = TelegramBrandBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Concise Student Community Strategy card
            Surface(
                color = palette.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(AppRadii.lg),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isSw) "Jinsi Jumuiya Yetu Inavyofanya Kazi" else "How Our Community Stays Active",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    val points = if (isSw) {
                        listOf(
                            "Jumatatu: Malengo 3 ya wiki ya masomo",
                            "Jumatano: Hongera kwa wenye streak bora",
                            "Ijumaa: Majaribio mafupi na past papers",
                            "Jumapili jioni: Ukumbusho wa ratiba ya wiki",
                            "Mabalozi (CR) wa kozi na changamoto za mitihani"
                        )
                    } else {
                        listOf(
                            "Monday: 3 weekly study goal check-in",
                            "Wednesday: Mid-week focus streak spotlight",
                            "Friday: Quick quiz & past-paper drop",
                            "Sunday evening: Week-ahead timetable reminder",
                            "CR ambassadors & 3-week exam focus sprints"
                        )
                    }
                    points.forEach { line ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp)
                            )
                            Text(
                                text = line,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val uni = currentUniversity.ifBlank { "my university" }
                    openDeveloperWhatsApp(
                        context,
                        "Hello Admin, I'd like to become a Campus Ambassador / CR leader for $uni on Timetable Reminder."
                    )
                },
                shape = RoundedCornerShape(AppRadii.md),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("community_volunteer_ambassador_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isSw) "Jiunge Kama Balozi wa Chuo (CR)" else "Volunteer as a Campus Ambassador",
                    color = palette.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun CommunityLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(AppRadii.md),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.md))
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = palette.textSecondary
                )
            }
            Icon(
                imageVector = Icons.Default.OpenInNew,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
