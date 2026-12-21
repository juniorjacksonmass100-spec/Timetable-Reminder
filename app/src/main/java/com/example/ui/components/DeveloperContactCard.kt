package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette

private const val DEVELOPER_PHONE_DISPLAY = "0695 119 136"
private const val DEVELOPER_WHATSAPP_E164 = "255695119136"

fun openDeveloperWhatsApp(context: Context, customMessage: String? = null) {
    val message = customMessage?.takeIf { it.isNotBlank() }
        ?: "Hello CEO Junior Massawe, I'm using Timetable Reminder and wanted to reach out."
    val prefill = Uri.encode(message)
    val waUri = Uri.parse("https://wa.me/$DEVELOPER_WHATSAPP_E164?text=$prefill")
    try {
        val intent = Intent(Intent.ACTION_VIEW, waUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$DEVELOPER_PHONE_DISPLAY")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
        } catch (_: Exception) {
            Toast.makeText(context, "WhatsApp: $DEVELOPER_PHONE_DISPLAY", Toast.LENGTH_SHORT).show()
        }
    }
}

fun openDeveloperCall(context: Context) {
    try {
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$DEVELOPER_PHONE_DISPLAY")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(dialIntent)
    } catch (_: Exception) {
        Toast.makeText(context, "Phone: $DEVELOPER_PHONE_DISPLAY", Toast.LENGTH_SHORT).show()
    }
}

fun openDeveloperSms(context: Context, customMessage: String? = null) {
    val message = customMessage?.takeIf { it.isNotBlank() }
        ?: "Hello Junior Massawe, I'm using Timetable Reminder and wanted to reach out."
    try {
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$DEVELOPER_PHONE_DISPLAY")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(smsIntent)
    } catch (_: Exception) {
        Toast.makeText(context, "SMS: $DEVELOPER_PHONE_DISPLAY", Toast.LENGTH_SHORT).show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageAdminBottomSheet(
    isSw: Boolean,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val rowBorder = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.6f)) else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textSecondary.copy(alpha = 0.4f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isSw) "Mtumie Msimamizi Ujumbe" else "Message Admin",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = if (isSw) {
                    "Junior Massawe • $DEVELOPER_PHONE_DISPLAY"
                } else {
                    "Junior Massawe • $DEVELOPER_PHONE_DISPLAY"
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            Spacer(modifier = Modifier.height(4.dp))

            MessageAdminOptionRow(
                icon = Icons.Default.ChatBubble,
                title = "WhatsApp",
                subtitle = if (isSw) "Tuma ujumbe wa haraka WhatsApp" else "Send a quick WhatsApp message",
                accent = Color(0xFF25D366),
                border = rowBorder,
                testTag = "message_admin_whatsapp",
                onClick = {
                    onDismiss()
                    openDeveloperWhatsApp(context)
                }
            )
            MessageAdminOptionRow(
                icon = Icons.Default.Call,
                title = if (isSw) "Piga Simu" else "Call",
                subtitle = DEVELOPER_PHONE_DISPLAY,
                accent = palette.primary,
                border = rowBorder,
                testTag = "message_admin_call",
                onClick = {
                    onDismiss()
                    openDeveloperCall(context)
                }
            )
            MessageAdminOptionRow(
                icon = Icons.Default.Sms,
                title = "SMS",
                subtitle = if (isSw) "Tuma ujumbe mfupi wa kawaida" else "Send a standard text message",
                accent = palette.accentText,
                border = rowBorder,
                testTag = "message_admin_sms",
                onClick = {
                    onDismiss()
                    openDeveloperSms(context)
                }
            )
        }
    }
}

@Composable
private fun MessageAdminOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    border: BorderStroke?,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        onClick = onClick,
        color = palette.cardBackground,
        shape = RoundedCornerShape(AppRadii.md),
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

/**
 * Developer attribution card with one-tap WhatsApp messaging (0695 119 136).
 * Preserves optional long-press callback on AuthScreen for the hidden Admin Portal.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DeveloperContactCard(
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val whatsAppGreen = Color(0xFF25D366)

    Surface(
        color = palette.cardBackground.copy(alpha = 0.88f),
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, palette.cardStrokeBrush),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(AppRadii.md))
            .combinedClickable(
                onClick = { openDeveloperWhatsApp(context) },
                onLongClick = onLongClick
            )
            .testTag("developer_whatsapp_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                color = whatsAppGreen.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.ChatBubble,
                        contentDescription = strings.developerContactTitle,
                        tint = whatsAppGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = strings.devCardTitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary.copy(alpha = 0.9f),
                    textAlign = TextAlign.Start
                )
                Text(
                    text = strings.devCardSubtitle(DEVELOPER_PHONE_DISPLAY),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = whatsAppGreen,
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

@Composable
fun DeveloperSupportQuickActionCard(
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val whatsAppGreen = Color(0xFF25D366)

    Surface(
        color = palette.cardBackground,
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, whatsAppGreen.copy(alpha = 0.35f)),
        modifier = modifier
            .height(84.dp)
            .clip(RoundedCornerShape(AppRadii.md))
            .clickable { openDeveloperWhatsApp(context) }
            .testTag("quick_action_developer_support")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = whatsAppGreen.copy(alpha = 0.16f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
            ) {
                Text(
                    text = "DEV",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = whatsAppGreen,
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
                    imageVector = Icons.Default.ChatBubble,
                    contentDescription = null,
                    tint = whatsAppGreen,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (strings.languageCode == "sw") "Wasiliana na Dev" else "Dev Support",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1
                )
            }
        }
    }
}
