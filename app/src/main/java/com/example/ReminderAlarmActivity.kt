package com.example

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundPlayer
import com.example.data.AppDatabase
import com.example.data.Repository
import com.example.i18n.LanguagePrefs
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.media.ReminderMediaManager
import com.example.ui.theme.StudySyncTheme
import com.example.ui.theme.TimeThemeEngine
import com.example.ui.theme.getThemePaletteForTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

class ReminderAlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenDisplay()

        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val message = intent.getStringExtra(EXTRA_MESSAGE).orEmpty()
        val category = intent.getStringExtra(EXTRA_CATEGORY).orEmpty()
        val priority = intent.getStringExtra(EXTRA_PRIORITY).orEmpty()
        val customPhotoPath = intent.getStringExtra(EXTRA_CUSTOM_PHOTO_PATH).orEmpty()
        val reducedMotion = intent.getBooleanExtra(EXTRA_REDUCED_MOTION, false)

        val lang = LanguagePrefs.getLanguage(this)
        val strings = stringsFor(lang)
        val palette = getThemePaletteForTime(TimeThemeEngine.getCurrentCategory(), isDark = true)

        setContent {
            CompositionLocalProvider(LocalAppStrings provides strings) {
                StudySyncTheme(palette = palette, reducedMotion = reducedMotion) {
                    ReminderAlarmScreen(
                        title = title.ifBlank { strings.remindersTitle },
                        message = message,
                        category = category,
                        priority = priority,
                        customPhotoPath = customPhotoPath,
                        reducedMotion = reducedMotion,
                        onSnooze = { minutes ->
                            stopAlarmAndNotification(notificationId)
                            if (reminderId > 0L) {
                                CoroutineScope(Dispatchers.IO).launch {
                                    val repo = Repository(AppDatabase.getInstance(applicationContext).appDao(), applicationContext)
                                    repo.snoozeReminder(reminderId, minutes)
                                }
                            }
                            Toast.makeText(this, strings.alarmSnoozedToast(minutes), Toast.LENGTH_SHORT).show()
                            finish()
                        },
                        onStop = {
                            stopAlarmAndNotification(notificationId)
                            finish()
                        },
                        onDismissComplete = {
                            stopAlarmAndNotification(notificationId)
                            if (reminderId > 0L) {
                                CoroutineScope(Dispatchers.IO).launch {
                                    val repo = Repository(AppDatabase.getInstance(applicationContext).appDao(), applicationContext)
                                    repo.completeOrAdvanceReminder(reminderId)
                                }
                            }
                            finish()
                        }
                    )
                }
            }
        }
    }

    private fun configureLockScreenDisplay() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
    }

    private fun stopAlarmAndNotification(notificationId: Int) {
        SoundPlayer.stopAlarmLoop(applicationContext)
        if (notificationId != -1) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(notificationId)
        }
    }

    companion object {
        const val EXTRA_REMINDER_ID = "alarm_reminder_id"
        const val EXTRA_NOTIFICATION_ID = "alarm_notification_id"
        const val EXTRA_TITLE = "alarm_title"
        const val EXTRA_MESSAGE = "alarm_message"
        const val EXTRA_CATEGORY = "alarm_category"
        const val EXTRA_PRIORITY = "alarm_priority"
        const val EXTRA_SOUND_KEY = "alarm_sound_key"
        const val EXTRA_CUSTOM_PHOTO_PATH = "alarm_custom_photo_path"
        const val EXTRA_REDUCED_MOTION = "alarm_reduced_motion"
    }
}

@Composable
private fun ReminderAlarmScreen(
    title: String,
    message: String,
    category: String,
    priority: String,
    customPhotoPath: String,
    reducedMotion: Boolean,
    onSnooze: (Int) -> Unit,
    onStop: () -> Unit,
    onDismissComplete: () -> Unit
) {
    val strings = LocalAppStrings.current

    // Safely load optional custom alarm photo off the main thread
    val photoBitmap by produceState<Bitmap?>(initialValue = null, key1 = customPhotoPath) {
        value = if (customPhotoPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                ReminderMediaManager.loadAlarmPhotoBitmap(customPhotoPath)
            }
        } else {
            null
        }
    }

    // Keep current clock time and snooze wake-up times accurate if alarm stays ringing
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000L)
            nowMillis = System.currentTimeMillis()
        }
    }
    val timeText = remember(nowMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
    }

    // Smooth continuous wave phase (paused cleanly when Reduced Motion is enabled)
    val wavePhase = if (reducedMotion) {
        0.25f
    } else {
        val transition = rememberInfiniteTransition(label = "alarm_waves")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        )
        animated
    }

    val waveRibbonPhase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "alarm_ribbon")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ribbon_phase"
        )
        animated
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0E0D1D)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Optional user-selected background photo or editorial dark backdrop
            if (photoBitmap != null) {
                Image(
                    bitmap = photoBitmap!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xB8090B14),
                                    Color(0x9E0B0E1A),
                                    Color(0xDE080912)
                                )
                            )
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF1A2238),
                                    Color(0xFF101526),
                                    Color(0xFF0A0D18)
                                )
                            )
                        )
                )
            }

            // Bold ambient layered liquid waves flowing smoothly across the lower screen
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .align(Alignment.BottomCenter)
            ) {
                val w = size.width
                val h = size.height
                val waveSpecs = listOf(
                    // (baseYFrac, amplitudePx, freq, phaseOffset, fillAlpha, crestColor)
                    Triple(0.30f, 34f, 1.35f) to Triple(0.0f, 0.20f, Color(0xFF3E7BF0)),
                    Triple(0.42f, 28f, 1.85f) to Triple(1.7f, 0.22f, Color(0xFFE55D7A)),
                    Triple(0.56f, 24f, 2.25f) to Triple(3.2f, 0.19f, Color(0xFF8C62F2)),
                    Triple(0.70f, 20f, 1.60f) to Triple(4.6f, 0.17f, Color(0xFFE6B645))
                )
                waveSpecs.forEach { (geom, style) ->
                    val (baseYFrac, amp, freq) = geom
                    val (phaseOff, alpha, color) = style
                    val baseY = h * baseYFrac
                    val fillPath = Path()
                    val crestPath = Path()
                    fillPath.moveTo(0f, h)
                    var x = 0f
                    val step = (w / 56f).coerceAtLeast(6f)
                    var started = false
                    while (x <= w + step) {
                        val norm = x / w
                        val primaryWave = sin((norm * 2f * PI * freq) + waveRibbonPhase + phaseOff).toFloat() * amp
                        val harmonic = sin((norm * 2f * PI * (freq * 1.9f)) - waveRibbonPhase * 1.4f + phaseOff).toFloat() * (amp * 0.28f)
                        val y = baseY + primaryWave + harmonic
                        fillPath.lineTo(x, y)
                        if (!started) {
                            crestPath.moveTo(x, y)
                            started = true
                        } else {
                            crestPath.lineTo(x, y)
                        }
                        x += step
                    }
                    fillPath.lineTo(w, h)
                    fillPath.close()
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.18f)),
                            startY = baseY - amp,
                            endY = h
                        )
                    )
                    drawPath(
                        path = crestPath,
                        color = color.copy(alpha = (alpha * 2.1f).coerceAtMost(0.58f)),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Badge & Live Clock
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                    ) {
                        Text(
                            text = strings.alarmScreenBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFF3E7BD),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = timeText,
                        fontSize = 56.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = 1.sp
                    )
                }

                // Center Pulsing Halo + Bold Wavy Concentric Rings + Alarm Icon & Details
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val haloPulse = if (reducedMotion) 1f else (0.88f + 0.14f * sin(waveRibbonPhase).toFloat())
                    Box(
                        modifier = Modifier.size(232.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val maxRadius = size.minDimension / 2f
                            val minRadius = maxRadius * 0.36f

                            // Luminous pulsing radial center halo
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFF6B81).copy(alpha = 0.42f),
                                        Color(0xFF4F8EF7).copy(alpha = 0.20f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = maxRadius * 0.92f * haloPulse
                                ),
                                radius = maxRadius * 0.92f * haloPulse,
                                center = center
                            )

                            // 4 staggered expanding wave-ripple rings
                            for (ring in 0..3) {
                                val progress = (wavePhase + ring / 4f) % 1f
                                val radius = minRadius + (maxRadius - minRadius) * progress
                                val ringAlpha = (1f - progress) * 0.72f
                                val ringColor = if (ring % 2 == 0) Color(0xFFFF6B81) else Color(0xFF6EA8FF)
                                drawCircle(
                                    color = ringColor.copy(alpha = ringAlpha * 0.22f),
                                    radius = radius,
                                    center = center
                                )
                                drawCircle(
                                    color = ringColor.copy(alpha = ringAlpha),
                                    radius = radius,
                                    center = center,
                                    style = Stroke(width = (3.5f - progress * 1.5f).dp.toPx())
                                )
                            }
                        }

                        // Soft glowing inner aura + alarm icon disc
                        Box(
                            modifier = Modifier
                                .size((98f * haloPulse).dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF6B81).copy(alpha = 0.26f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(86.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xFFFF6B81), Color(0xFFE14E6E))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Alarm,
                                    contentDescription = strings.alarmScreenBadge,
                                    tint = Color.White,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (message.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0xFFE0E4F2),
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (category.isNotBlank() || priority.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (category.isNotBlank()) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = category,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            if (priority.isNotBlank()) {
                                Surface(
                                    color = Color(0xFFFFB84D).copy(alpha = 0.24f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = priority,
                                        color = Color(0xFFFFD68A),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Snooze (showing exact duration + wake time) + Stop + Complete
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 10, 15).forEach { mins ->
                            val wakeTime = remember(nowMillis, mins) {
                                ReminderMediaManager.formatSnoozeWakeTime(nowMillis, mins)
                            }
                            OutlinedButton(
                                onClick = { onSnooze(mins) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.36f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 58.dp)
                                    .testTag("alarm_snooze_${mins}m"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.10f),
                                    contentColor = Color.White
                                )
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Snooze,
                                            contentDescription = strings.alarmSnoozeMinutesLabel(mins),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "+${mins}m",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = wakeTime,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFDDE3F5),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onStop,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("alarm_stop_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF6B81),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.AlarmOff, contentDescription = strings.alarmStop)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.alarmStop, fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        Button(
                            onClick = onDismissComplete,
                            modifier = Modifier
                                .weight(1.15f)
                                .height(56.dp)
                                .testTag("alarm_dismiss_done_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00B894),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = strings.alarmDismissDone)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.alarmDismissDone, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
