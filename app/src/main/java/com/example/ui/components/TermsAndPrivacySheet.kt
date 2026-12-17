package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import com.example.data.AppReleaseCatalog
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsAndPrivacySheet(
    showAcceptButton: Boolean,
    onAcceptAndClose: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = AppRadii.xl, topEnd = AppRadii.xl)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PrivacyTip,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = strings.termsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (isSw) {
                            "${strings.appName} • Yanaanza kutumika Desemba 2026"
                        } else {
                            "${strings.appName} • Effective December 2026"
                        },
                        fontSize = 12.sp,
                        color = palette.textSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                item {
                    PolicySection(
                        title = if (isSw) "1. Angalizo la Ratiba za Masomo" else "1. Academic Timetable Disclaimer",
                        body = if (isSw) {
                            "Ratiba, kumbi na majina ya wahadhiri husawazishwa kutoka nakala zilizochapishwa kwa urahisi wako. Daima kagua matangazo ya chuo na taarifa za ndani ya programu kwa mabadiliko ya dharura."
                        } else {
                            "Schedules, venues, and lecturer assignments are synced from published timetable drafts for your convenience. Always check campus noticeboards and live in-app announcements for sudden venue or time changes."
                        }
                    )
                }
                item {
                    PolicySection(
                        title = if (isSw) "2. Akaunti za Namba ya Simu na Barua Pepe" else "2. Phone Number & Legacy Email Accounts",
                        body = if (isSw) {
                            "Wanafunzi wapya hujisajili kwa namba ya simu na nenosiri ili kutambua akaunti na kusawazisha ratiba na mapendeleo yao. Wanafunzi wa awali wanaweza kuendelea kuingia kwa barua pepe. Msimamizi wa programu anaweza kuwasiliana nawe mara chache kuhusu taarifa za dharura za ratiba au maoni ya hiari ya kuboresha programu (unaweza kujiondoa kwenye ujumbe wa maoni wakati wowote). Namba za simu haziuzwi wala kushirikishwa kibiashara."
                        } else {
                            "New students register using their phone number and password solely to identify their account and sync timetables, preferences, and personal daily routines across devices. Previously registered students may continue signing in with their email address. The app administrator may occasionally reach out regarding urgent schedule notices or voluntary product feedback (you can opt out of feedback messages at any time). Phone numbers are never sold or shared for marketing."
                        }
                    )
                }
                item {
                    PolicySection(
                        title = if (isSw) "3. Hifadhi ya Nje ya Mtandao na Usawazishaji" else "3. Offline Cache & Cloud Synchronization",
                        body = if (isSw) {
                            "Ratiba yako, mazoea ya siku, vikumbusho na matangazo huhifadhiwa ndani ya kifaa chako kwa matumizi bila mtandao na kusawazishwa kwa njia salama unapokuwa mtandaoni."
                        } else {
                            "Your timetable, custom routines, reminders, and campus news banners are stored locally on your device for offline access and synced over encrypted HTTPS connections when you are online."
                        }
                    )
                }
                item {
                    PolicySection(
                        title = if (isSw) "4. Arifa na Kengele za Muda Kamili" else "4. Notifications & Exact Alarms",
                        body = if (isSw) {
                            "Unapowasha arifa, kengele za mfumo hukukumbusha kabla ya mihadhara, vikumbusho maalum na ratiba za siku. Unaweza kubadilisha sauti au ruhusa wakati wowote kwenye Mipangilio."
                        } else {
                            "When enabled, local Android alarms and notifications alert you before lectures, tutorials, and personal routines. You can customize, mute, or adjust battery optimization preferences anytime inside Settings."
                        }
                    )
                }
                item {
                    PolicySection(
                        title = if (isSw) "5. Udhibiti wa Taarifa Zako" else "5. Your Data Control",
                        body = if (isSw) {
                            "Unamiliki kikamilifu vikumbusho, ratiba zako binafsi na maoni yako na unaweza kuhariri au kufuta muda wowote ndani ya programu."
                        } else {
                            "You own your custom routines, reminders, and lecture check-ins and can edit or delete them anytime inside the app. By creating an account, you agree to use the service responsibly and respect campus notice guidelines."
                        }
                    )
                }
                item {
                    PolicySection(
                        title = if (isSw) "6. Programu Huru ya Wanafunzi (Haina Uhusiano Rasmi wa Vyuo)" else "6. Independent Student Companion (No University Affiliation)",
                        body = if (isSw) {
                            "Timetable Reminder ni zana huru iliyotengenezwa kusaidia wanafunzi kupanga ratiba na muda wa masomo. Haimilikiwi, haidhaminiwi, na haina uhusiano wowote rasmi na IFM, UDSM, NIT, CBE, UDOM, Ardhi University, MUST, MoCU, TIA, KIUT, DIT, DMI, SFUCHAS, au Water Institute."
                        } else {
                            "Timetable Reminder is an independent student productivity tool created to organize study schedules. It is NOT officially affiliated with, endorsed by, or sponsored by IFM, UDSM, NIT, CBE, UDOM, Ardhi University, MUST, MoCU, TIA, KIUT, DIT, DMI, SFUCHAS, or Water Institute."
                        }
                    )
                }
                item {
                    PolicySection(
                        title = if (isSw) "7. Udhibiti na Ufutaji wa Akaunti" else "7. Account & Data Deletion",
                        body = if (isSw) {
                            "Unaweza kufuta kabisa akaunti yako na taarifa zote zilizosawazishwa wakati wowote kupitia Mipangilio > Futa Akaunti na Taarifa. Kwa msaada au maombi ya kufuta nje ya programu, tuma barua pepe kwa junior.jacksonmass100@gmail.com."
                        } else {
                            "You may permanently delete your account, profile, synced routines, and local data at any time from Settings > Delete Account & Data. For support or off-app deletion requests, email junior.jacksonmass100@gmail.com."
                        }
                    )
                }
                if (AppReleaseCatalog.PRIVACY_POLICY_URL.isNotBlank()) {
                    item {
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(AppReleaseCatalog.PRIVACY_POLICY_URL))
                                    )
                                } catch (_: Exception) {}
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("terms_open_privacy_web_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = palette.accentText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSw) {
                                    "Fungua Sera ya Faragha na Kufuta Akaunti"
                                } else {
                                    "View Online Privacy Policy & Account Deletion"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accentText
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("terms_close_button")
                ) {
                    Text(strings.close, color = palette.textPrimary)
                }
                if (showAcceptButton) {
                    Button(
                        onClick = onAcceptAndClose,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("terms_accept_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.termsAcceptClose, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun PolicySection(
    title: String,
    body: String
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = palette.cardBackground,
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, palette.cardStrokeBrush),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = palette.accentText
            )
            Text(
                text = body,
                fontSize = 12.sp,
                color = palette.textSecondary,
                lineHeight = 18.sp
            )
        }
    }
}
