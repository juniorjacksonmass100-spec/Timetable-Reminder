package com.example.ui.theme

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.example.data.UserExperiencePrefs

/**
 * Ultra-light, whisper-crisp iOS Taptic Engine-inspired haptics built strictly on
 * native Android tactile primitives (zero extra permissions beyond normal VIBRATE).
 *
 * Avoids heavy/bulky buzz constants (CONTEXT_CLICK, CONFIRM, VIRTUAL_KEY, DOUBLE_CLICK)
 * and instead uses low-amplitude PRIMITIVE_TICK / PRIMITIVE_CLICK compositions on API 30+
 * with gentle CLOCK_TICK / SEGMENT_FREQUENT_TICK fallbacks plus a short debounce guard
 * so nested clickables never double-fire.
 */
object AppHaptics {
    private const val DEBOUNCE_MS = 28L
    @Volatile
    private var lastTriggerAtMs: Long = 0L

    private fun shouldFire(context: Context, nowMs: Long = SystemClock.elapsedRealtime()): Boolean {
        if (!UserExperiencePrefs.isHapticsEnabled(context)) return false
        val previous = lastTriggerAtMs
        if (previous > 0L && nowMs - previous < DEBOUNCE_MS) return false
        lastTriggerAtMs = nowMs
        return true
    }

    /** Exposed for JVM unit tests verifying debounce & toggle guard. */
    internal fun canTriggerForTest(enabled: Boolean, lastMs: Long, nowMs: Long): Boolean =
        enabled && (lastMs <= 0L || nowMs - lastMs >= DEBOUNCE_MS)

    internal fun resetDebounceForTest() {
        lastTriggerAtMs = 0L
    }

    /** Whisper-light detent for tabs, cards, list rows, chips, and switches. */
    fun tick(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        if (playCompositionPrimitive(context, VibrationEffect.Composition.PRIMITIVE_TICK, 0.24f)) return
        performGentleViewTick(view)
    }

    /** Subtle crisp tap for secondary actions and interactive cards. */
    fun click(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        if (playCompositionPrimitive(context, VibrationEffect.Composition.PRIMITIVE_CLICK, 0.28f)) return
        performGentleViewTick(view)
    }

    /** Slightly lighter rewind detent for back buttons and sheet/dialog dismissal. */
    fun back(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        if (playCompositionPrimitive(context, VibrationEffect.Composition.PRIMITIVE_TICK, 0.20f)) return
        performGentleViewTick(view)
    }

    /** Delicate two-step micro-tap for saves, completions, and confirmations. */
    fun confirm(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        if (playConfirmComposition(context)) return
        performGentleViewTick(view)
    }

    /** Calm, restrained warning tap for deletes or validation feedback (never harsh buzz). */
    fun reject(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        if (playRejectComposition(context)) return
        performGentleViewTick(view)
    }

    /** Ultra-soft toggle detent for switches and subtle state changes. */
    fun soft(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        if (playCompositionPrimitive(context, VibrationEffect.Composition.PRIMITIVE_TICK, 0.18f)) return
        performGentleViewTick(view)
    }

    private fun performGentleViewTick(view: View?) {
        if (view == null) return
        val constant = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP ->
                HapticFeedbackConstants.CLOCK_TICK
            else ->
                HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(constant)
    }

    private fun getVibrator(context: Context): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private fun playCompositionPrimitive(context: Context, primitiveId: Int, scale: Float): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = getVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            if (!vibrator.areAllPrimitivesSupported(primitiveId)) return false
            val effect = VibrationEffect.startComposition()
                .addPrimitive(primitiveId, scale.coerceIn(0.1f, 0.45f))
                .compose()
            vibrator.vibrate(effect)
            true
        }.getOrDefault(false)
    }

    private fun playConfirmComposition(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = getVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            val tick = VibrationEffect.Composition.PRIMITIVE_TICK
            if (!vibrator.areAllPrimitivesSupported(tick)) return false
            val effect = VibrationEffect.startComposition()
                .addPrimitive(tick, 0.20f)
                .addPrimitive(tick, 0.34f, 55)
                .compose()
            vibrator.vibrate(effect)
            true
        }.getOrDefault(false)
    }

    private fun playRejectComposition(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = getVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            val tick = VibrationEffect.Composition.PRIMITIVE_TICK
            if (!vibrator.areAllPrimitivesSupported(tick)) return false
            val effect = VibrationEffect.startComposition()
                .addPrimitive(tick, 0.36f)
                .addPrimitive(tick, 0.26f, 65)
                .compose()
            vibrator.vibrate(effect)
            true
        }.getOrDefault(false)
    }
}

class HapticController(
    private val context: Context,
    private val view: View
) {
    fun tick() = AppHaptics.tick(context, view)
    fun click() = AppHaptics.click(context, view)
    fun back() = AppHaptics.back(context, view)
    fun confirm() = AppHaptics.confirm(context, view)
    fun reject() = AppHaptics.reject(context, view)
    fun soft() = AppHaptics.soft(context, view)
}

@Composable
fun rememberAppHaptics(): HapticController {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) { HapticController(context, view) }
}
