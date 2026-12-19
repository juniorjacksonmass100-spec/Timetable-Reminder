package com.example.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.sin

object DailyWelcomePrefs {
    const val PREFS_NAME = "studysync_daily_welcome_prefs"
    private const val KEY_LAST_SHOWN_DATE = "last_welcome_date_key"

    fun todayKey(cal: Calendar = Calendar.getInstance()): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    /**
     * Pure predicate deciding whether the daily welcome overlay should display.
     */
    fun shouldShowForDate(lastShownDate: String, todayDate: String): Boolean =
        lastShownDate.trim() != todayDate.trim()

    fun shouldShowToday(context: Context, cal: Calendar = Calendar.getInstance()): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val last = prefs.getString(KEY_LAST_SHOWN_DATE, "").orEmpty()
        return shouldShowForDate(last, todayKey(cal))
    }

    fun markShownToday(context: Context, cal: Calendar = Calendar.getInstance()) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LAST_SHOWN_DATE, todayKey(cal)).apply()
    }
}

/**
 * Full-screen warm animated welcome overlay shown once on the first open of each calendar day.
 * Dismissible via tap anywhere or the Continue button. Honors reducedMotion preferences.
 */
@Composable
fun DailyWelcomeOverlay(
    studentName: String,
    streamLabel: String,
    classesTodayCount: Int,
    pendingTasksCount: Int,
    reducedMotion: Boolean,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val perf = LocalDevicePerformance.current
    val isSw = strings.languageCode == "sw"

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val displayName = remember(studentName, isSw) {
        val first = studentName.trim().substringBefore(" ")
        first.ifBlank { if (isSw) "Mwanafunzi" else "Student" }
    }
    val dateLabel = remember(isSw) {
        val loc = if (isSw) Locale.forLanguageTag("sw-TZ") else Locale.getDefault()
        SimpleDateFormat("EEEE, d MMMM", loc).format(Date())
    }

    val greetingLine = remember(hour, displayName, isSw) {
        when {
            hour in 5..11 -> if (isSw) "Habari za asubuhi, $displayName" else "Good morning, $displayName"
            hour in 12..16 -> if (isSw) "Habari za mchana, $displayName" else "Good afternoon, $displayName"
            hour in 17..20 -> if (isSw) "Habari za jioni, $displayName" else "Good evening, $displayName"
            else -> if (isSw) "Usiku mwema, $displayName" else "Welcome back, $displayName"
        }
    }
    val subMessage = remember(hour, isSw) {
        when {
            hour in 5..11 -> if (isSw) "Siku mpya imeanza. Tuipange kwa utulivu na umakini." else "A fresh day awaits. Let's make today calm and focused."
            hour in 12..16 -> if (isSw) "Endelea na mwendo mzuri wa masomo leo." else "Keep your momentum steady through the rest of the day."
            hour in 17..20 -> if (isSw) "Muda mzuri wa kumalizia kazi na kupanga kesho." else "A warm moment to wrap up today and prep for tomorrow."
            else -> if (isSw) "Pumzika vizuri au kagua ratiba yako kwa utulivu." else "Take a quiet look at your schedule and rest well."
        }
    }
    val heroIcon = when {
        hour in 5..16 -> Icons.Rounded.WbSunny
        hour in 17..20 -> Icons.Rounded.WbTwilight
        else -> Icons.Rounded.NightsStay
    }

    val warmBgColors = remember(hour, palette.isDark) {
        if (palette.isDark) {
            when {
                hour in 5..11 -> listOf(Color(0xFF2B2118), Color(0xFF1A1614), Color(0xFF131115))
                hour in 12..16 -> listOf(Color(0xFF1D2636), Color(0xFF151A25), Color(0xFF10131C))
                else -> listOf(Color(0xFF241B29), Color(0xFF18141E), Color(0xFF100E15))
            }
        } else {
            when {
                hour in 5..11 -> listOf(Color(0xFFFFF4DE), Color(0xFFFFE6C8), Color(0xFFFDF0E2))
                hour in 12..16 -> listOf(Color(0xFFFFF8EE), Color(0xFFEAF3FF), Color(0xFFF6F2EC))
                else -> listOf(Color(0xFFFCEEE8), Color(0xFFEDE2F2), Color(0xFFF6EEF2))
            }
        }
    }
    val accentGlow = remember(hour, palette.isDark) {
        when {
            hour in 5..11 -> Color(0xFFF09A3E)
            hour in 12..16 -> Color(0xFF5D9CE6)
            else -> Color(0xFFD07A9A)
        }
    }

    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { contentVisible = true }

    val wavePhase: Float
    if (perf.allowDecorativeInfiniteAnim && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "daily_welcome_glow")
        val anim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "welcome_phase"
        )
        wavePhase = anim
    } else {
        wavePhase = 0f
    }

    val breathe = 0.90f + 0.10f * ((sin(wavePhase.toDouble()).toFloat() + 1f) / 2f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(warmBgColors))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            )
            .testTag("daily_welcome_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Soft ambient radial sun/halo canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val haloCenter = Offset(size.width * 0.5f, size.height * 0.34f)
            val maxR = size.minDimension * 0.58f
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to accentGlow.copy(alpha = (if (palette.isDark) 0.24f else 0.30f) * breathe),
                        0.45f to accentGlow.copy(alpha = (if (palette.isDark) 0.10f else 0.14f) * breathe),
                        1f to Color.Transparent
                    ),
                    center = haloCenter,
                    radius = maxR
                ),
                radius = maxR,
                center = haloCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to palette.primary.copy(alpha = if (palette.isDark) 0.14f else 0.10f),
                        1f to Color.Transparent
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.80f),
                    radius = size.minDimension * 0.45f
                ),
                radius = size.minDimension * 0.45f,
                center = Offset(size.width * 0.18f, size.height * 0.80f)
            )
        }

        AnimatedVisibility(
            visible = contentVisible,
            enter = fadeIn(tween(if (reducedMotion) 120 else 550)) +
                scaleIn(
                    initialScale = if (reducedMotion) 1f else 0.94f,
                    animationSpec = tween(if (reducedMotion) 120 else 550, easing = FastOutSlowInEasing)
                ),
            exit = fadeOut(tween(220))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .padding(horizontal = 32.dp)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Date badge
                Surface(
                    color = palette.cardBackground.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(AppRadii.full),
                    border = BorderStroke(1.dp, accentGlow.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accentGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                    }
                }

                // Glowing greeting icon medallion
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .graphicsLayer {
                            val s = if (reducedMotion) 1f else 0.96f + 0.04f * breathe
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(accentGlow.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(accentGlow.copy(alpha = 0.92f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = heroIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                // Greeting title & warm copy
                Text(
                    text = greetingLine,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = subMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )

                // Compact daily glance chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WelcomeGlanceChip(
                        value = "$classesTodayCount",
                        label = if (isSw) "Vipindi leo" else "Classes today",
                        accent = accentGlow
                    )
                    WelcomeGlanceChip(
                        value = "$pendingTasksCount",
                        label = if (isSw) "Kazi zilizobaki" else "Tasks pending",
                        accent = palette.primary
                    )
                }

                if (streamLabel.isNotBlank()) {
                    Text(
                        text = streamLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.textSecondary.copy(alpha = 0.85f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentGlow,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(AppRadii.full),
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .heightIn(min = 52.dp)
                        .testTag("daily_welcome_continue_button")
                ) {
                    Text(
                        text = if (isSw) "Tuanze Siku" else "Let's Begin",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                Text(
                    text = if (isSw) "Gusa popote kuendelea" else "Tap anywhere to continue",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary.copy(alpha = 0.65f)
                )
            }
        }
    }
}

@Composable
private fun WelcomeGlanceChip(
    value: String,
    label: String,
    accent: Color
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = palette.cardBackground.copy(alpha = 0.82f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}
