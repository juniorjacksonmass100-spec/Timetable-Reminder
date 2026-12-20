package com.example.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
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
import com.example.data.UserExperiencePrefs
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.ThemeStyle
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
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
 * Personalizes greeting warmth by saved nickname, time of day, and Men/Women style.
 */
@Composable
fun DailyWelcomeOverlay(
    studentName: String,
    streamLabel: String,
    classesTodayCount: Int,
    pendingTasksCount: Int,
    reducedMotion: Boolean,
    nickname: String = "",
    themeStyle: String = ThemeStyle.CLASSIC.key,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val perf = LocalDevicePerformance.current
    val isSw = strings.languageCode == "sw"
    val parsedStyle = remember(themeStyle) { ThemeStyle.parse(themeStyle) }

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val displayName = remember(nickname, studentName, isSw) {
        UserExperiencePrefs.resolveGreetingName(
            nickname = nickname,
            fullName = studentName,
            fallback = if (isSw) "Rafiki" else "Friend"
        )
    }
    val dateLabel = remember(isSw) {
        val loc = if (isSw) Locale.forLanguageTag("sw-TZ") else Locale.getDefault()
        SimpleDateFormat("EEEE, d MMMM", loc).format(Date())
    }

    val greetingLine = remember(hour, displayName, isSw, parsedStyle) {
        when {
            hour in 5..11 -> if (isSw) {
                "Habari za asubuhi, $displayName"
            } else when (parsedStyle) {
                ThemeStyle.LADIES -> "Bright morning, $displayName"
                ThemeStyle.GENTS -> "Good morning, $displayName"
                ThemeStyle.CLASSIC -> "Rise & shine, $displayName"
            }
            hour in 12..16 -> if (isSw) {
                "Habari za mchana, $displayName"
            } else when (parsedStyle) {
                ThemeStyle.LADIES -> "Lovely afternoon, $displayName"
                ThemeStyle.GENTS -> "Strong afternoon, $displayName"
                ThemeStyle.CLASSIC -> "Good afternoon, $displayName"
            }
            hour in 17..20 -> if (isSw) {
                "Habari za jioni, $displayName"
            } else when (parsedStyle) {
                ThemeStyle.LADIES -> "Cozy evening, $displayName"
                ThemeStyle.GENTS -> "Good evening, $displayName"
                ThemeStyle.CLASSIC -> "Warm evening, $displayName"
            }
            else -> if (isSw) {
                "Karibu tena, $displayName"
            } else {
                "Peaceful night, $displayName"
            }
        }
    }

    val subMessage = remember(hour, isSw, parsedStyle) {
        when {
            hour in 5..11 -> if (isSw) {
                "Tunafurahi kukuona tena leo. Chukua pumzi, tabasamu, na uanze kwa utulivu."
            } else when (parsedStyle) {
                ThemeStyle.LADIES -> "So glad you're here today. Breathe deeply, smile, and let your light lead your classes."
                ThemeStyle.GENTS -> "Great to have you back today. Lock in calmly, stay sharp, and own your schedule."
                ThemeStyle.CLASSIC -> "So good to see you today. Take a warm breath and step into your day with calm focus."
            }
            hour in 12..16 -> if (isSw) {
                "Uko kwenye mwendo mzuri. Kila hatua ndogo leo inakusogeza mbele."
            } else when (parsedStyle) {
                ThemeStyle.LADIES -> "You're doing wonderfully today. Take a gentle pause and keep moving forward with grace."
                ThemeStyle.GENTS -> "You're building real momentum. Keep pushing steady through the rest of the day."
                ThemeStyle.CLASSIC -> "Every small step today counts. Keep your pace warm and steady."
            }
            hour in 17..20 -> if (isSw) {
                "Hongera kwa siku ya leo. Malizia machache kwa utulivu kisha upate mapumziko mazuri."
            } else when (parsedStyle) {
                ThemeStyle.LADIES -> "You made it through the day beautifully. Wrap up gently and save space for rest tonight."
                ThemeStyle.GENTS -> "Solid work today. Finish strong on what's left, then recharge well for tomorrow."
                ThemeStyle.CLASSIC -> "Well done today. Take a calm moment to review what's left and prepare for tomorrow."
            }
            else -> if (isSw) {
                "Usiku mwema. Hakikisha ratiba ya kesho iko tayari kisha ulale kwa amani."
            } else {
                "Check tomorrow at a glance if you'd like, then give yourself a restful night."
            }
        }
    }

    val heroIcon = when {
        hour in 5..16 -> Icons.Rounded.WbSunny
        hour in 17..20 -> Icons.Rounded.WbTwilight
        else -> Icons.Rounded.NightsStay
    }

    val warmBgColors = remember(hour, palette.isDark, parsedStyle) {
        if (palette.isDark) {
            when {
                parsedStyle == ThemeStyle.LADIES -> listOf(Color(0xFF2D1C26), Color(0xFF1B141D), Color(0xFF120F15))
                hour in 5..11 -> listOf(Color(0xFF2E2216), Color(0xFF1B1612), Color(0xFF121014))
                hour in 12..16 -> listOf(Color(0xFF1A2639), Color(0xFF131924), Color(0xFF0F121B))
                else -> listOf(Color(0xFF261C2C), Color(0xFF17131D), Color(0xFF100E15))
            }
        } else {
            when {
                parsedStyle == ThemeStyle.LADIES -> listOf(Color(0xFFFFF0F5), Color(0xFFFDE4EC), Color(0xFFF9F1F6))
                hour in 5..11 -> listOf(Color(0xFFFFF5E0), Color(0xFFFFE4C4), Color(0xFFFDF2E4))
                hour in 12..16 -> listOf(Color(0xFFFFF8EE), Color(0xFFE6F2FF), Color(0xFFF5F3EF))
                else -> listOf(Color(0xFFFCEEE8), Color(0xFFECE1F3), Color(0xFFF5EDF2))
            }
        }
    }

    val accentGlow = remember(hour, parsedStyle) {
        when {
            parsedStyle == ThemeStyle.LADIES && hour in 5..16 -> Color(0xFFD66A95)
            hour in 5..11 -> Color(0xFFF09A3E)
            hour in 12..16 -> Color(0xFF4F92E3)
            else -> Color(0xFFD07A9A)
        }
    }

    // Staggered reveal for warm editorial motion
    var showBadgeAndIcon by remember { mutableStateOf(false) }
    var showText by remember { mutableStateOf(false) }
    var showChipsAndCta by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showBadgeAndIcon = true
        if (!reducedMotion) delay(110L)
        showText = true
        if (!reducedMotion) delay(120L)
        showChipsAndCta = true
    }

    val wavePhase: Float
    if (perf.allowDecorativeInfiniteAnim && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "daily_welcome_glow")
        val anim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "welcome_phase"
        )
        wavePhase = anim
    } else {
        wavePhase = 0f
    }

    val breathe = 0.88f + 0.12f * ((sin(wavePhase.toDouble()).toFloat() + 1f) / 2f)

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
        // Ambient radial sun/halo canvas with drifting soft light orbs
        Canvas(modifier = Modifier.fillMaxSize()) {
            val haloCenter = Offset(size.width * 0.5f, size.height * 0.33f)
            val maxR = size.minDimension * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to accentGlow.copy(alpha = (if (palette.isDark) 0.28f else 0.34f) * breathe),
                        0.45f to accentGlow.copy(alpha = (if (palette.isDark) 0.12f else 0.15f) * breathe),
                        1f to Color.Transparent
                    ),
                    center = haloCenter,
                    radius = maxR
                ),
                radius = maxR,
                center = haloCenter
            )

            // Floating gentle ambient sparkles
            val orbs = listOf(
                Triple(0.18f, 0.24f, 18f),
                Triple(0.82f, 0.28f, 14f),
                Triple(0.26f, 0.66f, 22f),
                Triple(0.76f, 0.72f, 16f),
                Triple(0.50f, 0.15f, 10f)
            )
            orbs.forEachIndexed { idx, (bx, by, r) ->
                val driftY = sin(wavePhase.toDouble() + idx * 1.3).toFloat() * 16f
                val driftX = cos(wavePhase.toDouble() + idx * 0.9).toFloat() * 10f
                val c = Offset(size.width * bx + driftX, size.height * by + driftY)
                drawCircle(
                    color = accentGlow.copy(alpha = if (palette.isDark) 0.20f else 0.22f),
                    radius = r.dp.toPx() * (0.85f + 0.15f * breathe),
                    center = c
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .padding(horizontal = 30.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnimatedVisibility(
                visible = showBadgeAndIcon,
                enter = fadeIn(tween(if (reducedMotion) 100 else 380)) +
                    scaleIn(
                        initialScale = if (reducedMotion) 1f else 0.85f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    ),
                exit = fadeOut(tween(180))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = palette.cardBackground.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(AppRadii.full),
                        border = BorderStroke(1.dp, accentGlow.copy(alpha = 0.36f))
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

                    // Breathing concentric glow medallion
                    Box(
                        modifier = Modifier
                            .size(106.dp)
                            .graphicsLayer {
                                val s = if (reducedMotion) 1f else 0.94f + 0.06f * breathe
                                scaleX = s
                                scaleY = s
                            }
                            .clip(CircleShape)
                            .background(accentGlow.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .background(accentGlow.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentGlow.copy(alpha = 0.94f)),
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
                    }
                }
            }

            AnimatedVisibility(
                visible = showText,
                enter = fadeIn(tween(if (reducedMotion) 100 else 420)) +
                    slideInVertically(
                        initialOffsetY = { if (reducedMotion) 0 else 28 },
                        animationSpec = tween(if (reducedMotion) 100 else 420, easing = FastOutSlowInEasing)
                    ),
                exit = fadeOut(tween(180))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                }
            }

            AnimatedVisibility(
                visible = showChipsAndCta,
                enter = fadeIn(tween(if (reducedMotion) 100 else 420)) +
                    slideInVertically(
                        initialOffsetY = { if (reducedMotion) 0 else 36 },
                        animationSpec = tween(if (reducedMotion) 100 else 420, easing = FastOutSlowInEasing)
                    ),
                exit = fadeOut(tween(180))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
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

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentGlow,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(AppRadii.full),
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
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
}

@Composable
private fun WelcomeGlanceChip(
    value: String,
    label: String,
    accent: Color
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = palette.cardBackground.copy(alpha = 0.84f),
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
