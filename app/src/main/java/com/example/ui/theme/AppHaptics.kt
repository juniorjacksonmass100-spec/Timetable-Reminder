package com.example.ui.theme

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.example.data.UserExperiencePrefs
import com.example.data.UserExperiencePrefs.HapticStrength

/**
 * Standardized haptic feedback engine respecting:
 * - Global app toggle (OFF by default on fresh installs)
 * - Android OS haptic feedback setting & hardware capabilities
 * - Anti-spam debounce (and suppressed during continuous typing)
 *
 * Semantic roles:
 * - light()       : ordinary taps, tabs, cards, chips, list reordering
 * - confirm()     : completed calculations or strategy switches
 * - mediumSave()  : successful saves (courses, semesters, grading scales)
 * - success()     : target GPA achieved
 * - warning()     : invalid entries / validation alerts / deletes
 */
object AppHaptics {
    private const val DEBOUNCE_MS = 40L
    private const val TYPING_SUPPRESS_MS = 180L
    @Volatile
    private var lastTriggerAtMs: Long = 0L
    @Volatile
    private var lastTypingAtMs: Long = 0L

    /** Call from text-field onValueChange when desired so continuous typing never buzzes. */
    fun noteTyping(nowMs: Long = SystemClock.elapsedRealtime()) {
        lastTypingAtMs = nowMs
    }

    private fun isSystemHapticsEnabled(context: Context): Boolean = runCatching {
        Settings.System.getInt(
            context.contentResolver,
            Settings.System.HAPTIC_FEEDBACK_ENABLED,
            1
        ) != 0
    }.getOrDefault(true)

    private fun shouldFire(
        context: Context,
        nowMs: Long = SystemClock.elapsedRealtime(),
        bypassDebounce: Boolean = false
    ): Boolean {
        if (!UserExperiencePrefs.isHapticsEnabled(context)) return false
        if (!bypassDebounce && !isSystemHapticsEnabled(context)) return false
        if (!bypassDebounce) {
            if (lastTypingAtMs > 0L && nowMs - lastTypingAtMs < TYPING_SUPPRESS_MS) return false
            val previous = lastTriggerAtMs
            if (previous > 0L && nowMs - previous < DEBOUNCE_MS) return false
        }
        lastTriggerAtMs = nowMs
        return true
    }

    internal enum class HapticRole {
        LIGHT, CONFIRM, MEDIUM_SAVE, SUCCESS, WARNING, BACK, SOFT, TEST_FEEL
    }

    internal fun resolvePrimitiveForRole(strength: HapticStrength, role: HapticRole): Int =
        if (strength == HapticStrength.CRISP) {
            VibrationEffect.Composition.PRIMITIVE_TICK
        } else {
            when (role) {
                HapticRole.MEDIUM_SAVE -> VibrationEffect.Composition.PRIMITIVE_CLICK
                else -> VibrationEffect.Composition.PRIMITIVE_TICK
            }
        }

    internal fun resolvePredefinedFallbackForRole(strength: HapticStrength, role: HapticRole): Int =
        if (strength == HapticStrength.CRISP) {
            VibrationEffect.EFFECT_TICK
        } else {
            when (role) {
                HapticRole.CONFIRM, HapticRole.MEDIUM_SAVE -> VibrationEffect.EFFECT_CLICK
                HapticRole.SUCCESS -> VibrationEffect.EFFECT_DOUBLE_CLICK
                HapticRole.WARNING -> VibrationEffect.EFFECT_HEAVY_CLICK
                HapticRole.TEST_FEEL -> if (strength == HapticStrength.LIGHT) VibrationEffect.EFFECT_TICK else VibrationEffect.EFFECT_CLICK
                HapticRole.LIGHT, HapticRole.BACK, HapticRole.SOFT -> VibrationEffect.EFFECT_TICK
            }
        }

    internal fun resolveCrispScale(strength: HapticStrength, role: HapticRole): Float =
        when (role) {
            HapticRole.BACK, HapticRole.SOFT -> (strength.tickScale * 0.90f).coerceIn(0.30f, 1.0f)
            else -> strength.tickScale.coerceIn(0.30f, 1.0f)
        }

    private fun playUniformCrispTick(context: Context, view: View?, strength: HapticStrength, role: HapticRole) {
        val scale = resolveCrispScale(strength, role)
        if (playCompositionPrimitive(context, resolvePrimitiveForRole(strength, role), scale)) return
        if (playPredefined(context, resolvePredefinedFallbackForRole(strength, role))) return
        performViewFallback(view, strength, isBack = (role == HapticRole.BACK))
    }

    /** Exposed for JVM unit tests verifying debounce, typing suppression & toggle guard. */
    internal fun canTriggerForTest(
        enabled: Boolean,
        lastMs: Long,
        nowMs: Long,
        lastTypingMs: Long = 0L
    ): Boolean {
        if (!enabled) return false
        if (lastTypingMs > 0L && nowMs - lastTypingMs < TYPING_SUPPRESS_MS) return false
        return lastMs <= 0L || nowMs - lastMs >= DEBOUNCE_MS
    }

    /** Light detent for ordinary interactions (tabs, cards, chips, list rows). */
    fun light(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (strength == HapticStrength.CRISP) {
            playUniformCrispTick(context, view, strength, HapticRole.LIGHT)
            return
        }
        if (playCompositionPrimitive(context, resolvePrimitiveForRole(strength, HapticRole.LIGHT), strength.tickScale)) return
        if (playPredefined(context, resolvePredefinedFallbackForRole(strength, HapticRole.LIGHT))) return
        performViewFallback(view, strength, isBack = false)
    }

    /** Confirmation pulse after calculations complete or strategy switches. */
    fun confirm(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (strength == HapticStrength.CRISP) {
            playUniformCrispTick(context, view, strength, HapticRole.CONFIRM)
            return
        }
        if (playTwoStepComposition(context, strength.confirmPrimaryScale, strength.confirmSecondaryScale, 55)) return
        if (playPredefined(context, resolvePredefinedFallbackForRole(strength, HapticRole.CONFIRM))) return
        if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)) return
        }
        performViewFallback(view, strength, isBack = false)
    }

    /** Medium crisp click for successful saves. */
    fun mediumSave(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (strength == HapticStrength.CRISP) {
            playUniformCrispTick(context, view, strength, HapticRole.MEDIUM_SAVE)
            return
        }
        if (playCompositionPrimitive(context, resolvePrimitiveForRole(strength, HapticRole.MEDIUM_SAVE), strength.clickScale)) return
        if (playPredefined(context, resolvePredefinedFallbackForRole(strength, HapticRole.MEDIUM_SAVE))) return
        performViewFallback(view, strength, isBack = false)
    }

    /** Celebratory double-tick when target GPA or milestone is achieved. */
    fun success(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (strength == HapticStrength.CRISP) {
            playUniformCrispTick(context, view, strength, HapticRole.SUCCESS)
            return
        }
        if (playTwoStepComposition(context, strength.tickScale, strength.confirmSecondaryScale, 75)) return
        if (playPredefined(context, resolvePredefinedFallbackForRole(strength, HapticRole.SUCCESS))) return
        if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)) return
        }
        performViewFallback(view, strength, isBack = false)
    }

    /** Warning pulse for invalid entries (overflow, negative, weight mismatch) or deletes. */
    fun warning(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (strength == HapticStrength.CRISP) {
            playUniformCrispTick(context, view, strength, HapticRole.WARNING)
            return
        }
        if (playTwoStepComposition(context, strength.clickScale.coerceIn(0.45f, 1.0f), (strength.clickScale * 0.78f).coerceIn(0.32f, 0.9f), 68)) return
        if (playPredefined(context, resolvePredefinedFallbackForRole(strength, HapticRole.WARNING))) return
        if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (view.performHapticFeedback(HapticFeedbackConstants.REJECT)) return
        }
        performViewFallback(view, strength, isBack = false)
    }

    // Legacy aliases preserved so all existing screens compile & share the standardized engine
    fun tick(context: Context, view: View? = null) = light(context, view)
    fun click(context: Context, view: View? = null) = mediumSave(context, view)
    fun reject(context: Context, view: View? = null) = warning(context, view)

    /** Clean rewind detent for back buttons and sheet/dialog dismissal. */
    fun back(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (strength == HapticStrength.CRISP) {
            playUniformCrispTick(context, view, strength, HapticRole.BACK)
            return
        }
        if (playCompositionPrimitive(context, resolvePrimitiveForRole(strength, HapticRole.BACK), strength.tickScale * 0.9f)) return
        if (playPredefined(context, resolvePredefinedFallbackForRole(strength, HapticRole.BACK))) return
        performViewFallback(view, strength, isBack = true)
    }

    /** Soft toggle detent for switches and subtle state flips. */
    fun soft(context: Context, view: View? = null) {
        if (!shouldFire(context)) return
        val strength = UserExperiencePrefs.getHapticStrength(context)
        if (strength == HapticStrength.CRISP) {
            playUniformCrispTick(context, view, strength, HapticRole.SOFT)
            return
        }
        if (playCompositionPrimitive(context, resolvePrimitiveForRole(strength, HapticRole.SOFT), strength.tickScale * 0.85f)) return
        if (playPredefined(context, resolvePredefinedFallbackForRole(strength, HapticRole.SOFT))) return
        performViewFallback(view, strength, isBack = false)
    }

    /** Live preview fired from Settings when testing or changing strength. */
    fun testFeel(
        context: Context,
        view: View? = null,
        strength: HapticStrength = UserExperiencePrefs.getHapticStrength(context)
    ) {
        if (!shouldFire(context, bypassDebounce = true)) return
        if (strength == HapticStrength.CRISP) {
            playUniformCrispTick(context, view, strength, HapticRole.TEST_FEEL)
            return
        }
        if (playTwoStepComposition(context, strength.confirmPrimaryScale, strength.confirmSecondaryScale, 60)) return
        if (playPredefined(context, resolvePredefinedFallbackForRole(strength, HapticRole.TEST_FEEL))) return
        performViewFallback(view, strength, isBack = false)
    }

    private fun performViewFallback(view: View?, strength: HapticStrength, isBack: Boolean) {
        if (view == null) return
        val constant = when {
            strength == HapticStrength.CRISP -> HapticFeedbackConstants.CLOCK_TICK
            isBack -> HapticFeedbackConstants.CLOCK_TICK
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> HapticFeedbackConstants.CONTEXT_CLICK
            else -> HapticFeedbackConstants.KEYBOARD_TAP
        }
        if (!view.performHapticFeedback(constant)) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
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

    private fun playTwoStepComposition(
        context: Context,
        firstScale: Float,
        secondScale: Float,
        delayMs: Int
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = getVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            val tick = VibrationEffect.Composition.PRIMITIVE_TICK
            if (!vibrator.areAllPrimitivesSupported(tick)) return false
            val effect = VibrationEffect.startComposition()
                .addPrimitive(tick, firstScale.coerceIn(0.30f, 1.0f))
                .addPrimitive(tick, secondScale.coerceIn(0.35f, 1.0f), delayMs)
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
    fun light() = AppHaptics.light(context, view)
    fun tick() = AppHaptics.light(context, view)
    fun click() = AppHaptics.mediumSave(context, view)
    fun mediumSave() = AppHaptics.mediumSave(context, view)
    fun back() = AppHaptics.back(context, view)
    fun confirm() = AppHaptics.confirm(context, view)
    fun success() = AppHaptics.success(context, view)
    fun warning() = AppHaptics.warning(context, view)
    fun reject() = AppHaptics.warning(context, view)
    fun soft() = AppHaptics.soft(context, view)
    fun noteTyping() = AppHaptics.noteTyping()
}

@Composable
fun rememberAppHaptics(): HapticController {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) { HapticController(context, view) }
}
