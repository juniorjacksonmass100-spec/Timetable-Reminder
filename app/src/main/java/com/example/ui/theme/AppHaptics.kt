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
import com.example.data.UserExperiencePrefs.HapticStrength

/**
 * Calibrated, crisp iOS Taptic Engine-inspired haptics built on native Android
 * primitives (zero extra permissions beyond normal VIBRATE).
 *
 * Uses user-configurable Light / Normal / Crisp strength (default NORMAL: 0.62–0.70)
 * so feedback is clearly felt across Samsung, Tecno, Infinix, Xiaomi, and Pixel motors,
 * with reliable fallback to standard predefined effects & view haptic constants.
 */
object AppHaptics {
    private const val DEBOUNCE_MS = 28L
    @Volatile
    private var lastTriggerAtMs: Long = 0L

    private fun shouldFire(context: Context, nowMs: Long = SystemClock.elapsedRealtime(), bypassDebounce: Boolean = false): Boolean {
        if (!UserExperiencePrefs.isHapticsEnabled(context)) return false
        if (!bypassDebounce) {
            val previous = lastTriggerAtMs
            if (previous > 0L && nowMs - previous < DEBOUNCE_MS) return false
        }
        lastTriggerAtMs = nowMs
        return true
    }

    /** Exposed for JVM unit tests verifying debounce & toggle guard. */
    internal fun canTriggerForTest(enabled: Boolean, lastMs: Long, nowMs: Long): Boolean =
        enabled && (lastMs <= 0L || nowMs - lastMs >= DEBOUNCE_MS)

    /** Crisp detent for tabs, cards, list rows, chips, and switches. */
    fun tick(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (playCompositionPrimitive(context, VibrationEffect.Composition.PRIMITIVE_TICK, strength.tickScale)) return
        if (playPredefined(context, if (strength == HapticStrength.CRISP) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK)) return
        performViewFallback(view, strength, isBack = false)
    }

    /** Clear tap for buttons, selectors, and featured cards. */
    fun click(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (playCompositionPrimitive(context, VibrationEffect.Composition.PRIMITIVE_CLICK, strength.clickScale)) return
        if (playPredefined(context, VibrationEffect.EFFECT_CLICK)) return
        performViewFallback(view, strength, isBack = false)
    }

    /** Clean rewind detent for back buttons and sheet/dialog dismissal. */
    fun back(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (playCompositionPrimitive(context, VibrationEffect.Composition.PRIMITIVE_TICK, strength.tickScale * 0.9f)) return
        if (playPredefined(context, VibrationEffect.EFFECT_TICK)) return
        performViewFallback(view, strength, isBack = true)
    }

    /** Distinct two-step crisp tap for saves, completions, and confirmations. */
    fun confirm(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (playConfirmComposition(context, strength)) return
        if (playPredefined(context, VibrationEffect.EFFECT_DOUBLE_CLICK)) return
        if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)) return
        }
        performViewFallback(view, strength, isBack = false)
    }

    /** Firm warning pulse for deletes or validation feedback. */
    fun reject(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (playRejectComposition(context, strength)) return
        if (playPredefined(context, VibrationEffect.EFFECT_HEAVY_CLICK)) return
        if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (view.performHapticFeedback(HapticFeedbackConstants.REJECT)) return
        }
        performViewFallback(view, strength, isBack = false)
    }

    /** Soft toggle detent for switches and subtle state flips. */
    fun soft(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (playCompositionPrimitive(context, VibrationEffect.Composition.PRIMITIVE_TICK, strength.tickScale * 0.85f)) return
        if (playPredefined(context, VibrationEffect.EFFECT_TICK)) return
        performViewFallback(view, strength, isBack = false)
    }

    /** Live preview fired from Settings when testing or changing strength. */
    fun testFeel(context: Context, view: View? = null, strength: HapticStrength = UserExperiencePrefs.getHapticStrength(context)) {
        if (!shouldFire(context, bypassDebounce = true)) return
        if (playConfirmComposition(context, strength)) return
        if (playPredefined(context, if (strength == HapticStrength.LIGHT) VibrationEffect.EFFECT_TICK else VibrationEffect.EFFECT_CLICK)) return
        performViewFallback(view, strength, isBack = false)
    }

    private fun performViewFallback(view: View?, strength: HapticStrength, isBack: Boolean) {
        if (view == null) return
        val constant = when {
            strength == HapticStrength.CRISP -> HapticFeedbackConstants.KEYBOARD_TAP
            isBack -> HapticFeedbackConstants.CLOCK_TICK
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> HapticFeedbackConstants.CONTEXT_CLICK
            else -> HapticFeedbackConstants.KEYBOARD_TAP
        }
        if (!view.performHapticFeedback(constant)) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    private fun getVibrator(context: Context): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private fun playPredefined(context: Context, effectId: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val vibrator = getVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            vibrator.vibrate(VibrationEffect.createPredefined(effectId))
            true
        }.getOrDefault(false)
    }

    private fun playCompositionPrimitive(context: Context, primitiveId: Int, scale: Float): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = getVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            if (!vibrator.areAllPrimitivesSupported(primitiveId)) return false
            val effect = VibrationEffect.startComposition()
                .addPrimitive(primitiveId, scale.coerceIn(0.30f, 1.0f))
                .compose()
            vibrator.vibrate(effect)
            true
        }.getOrDefault(false)
    }

    private fun playConfirmComposition(context: Context, strength: HapticStrength): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = getVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            val tick = VibrationEffect.Composition.PRIMITIVE_TICK
            if (!vibrator.areAllPrimitivesSupported(tick)) return false
            val effect = VibrationEffect.startComposition()
                .addPrimitive(tick, strength.confirmPrimaryScale.coerceIn(0.30f, 1.0f))
                .addPrimitive(tick, strength.confirmSecondaryScale.coerceIn(0.35f, 1.0f), 60)
                .compose()
            vibrator.vibrate(effect)
            true
        }.getOrDefault(false)
    }

    private fun playRejectComposition(context: Context, strength: HapticStrength): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = getVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            val tick = VibrationEffect.Composition.PRIMITIVE_TICK
            if (!vibrator.areAllPrimitivesSupported(tick)) return false
            val effect = VibrationEffect.startComposition()
                .addPrimitive(tick, strength.clickScale.coerceIn(0.45f, 1.0f))
                .addPrimitive(tick, (strength.clickScale * 0.78f).coerceIn(0.32f, 0.9f), 68)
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
