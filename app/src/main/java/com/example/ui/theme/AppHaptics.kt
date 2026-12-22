package com.example.ui.theme

import android.content.Context
import android.os.Build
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
 * Subtle, crisp, iOS Taptic Engine-inspired haptics built strictly on native Android
 * tactile primitives (zero extra permissions beyond normal VIBRATE, no harsh buzzes).
 * Respects both the in-app toggle (on by default) and the device's system haptic setting.
 */
object AppHaptics {

    fun tick(context: Context, view: View? = null) {
        if (!UserExperiencePrefs.isHapticsEnabled(context)) return
        if (view != null) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            if (view.performHapticFeedback(constant)) return
        }
        playPredefined(context, VibrationEffect.EFFECT_TICK)
    }

    fun click(context: Context, view: View? = null) {
        if (!UserExperiencePrefs.isHapticsEnabled(context)) return
        if (view != null) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                HapticFeedbackConstants.CONTEXT_CLICK
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            if (view.performHapticFeedback(constant)) return
        }
        playPredefined(context, VibrationEffect.EFFECT_CLICK)
    }

    fun confirm(context: Context, view: View? = null) {
        if (!UserExperiencePrefs.isHapticsEnabled(context)) return
        if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)) return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            playPredefined(context, VibrationEffect.EFFECT_DOUBLE_CLICK)
        } else {
            click(context, view)
        }
    }

    fun reject(context: Context, view: View? = null) {
        if (!UserExperiencePrefs.isHapticsEnabled(context)) return
        if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (view.performHapticFeedback(HapticFeedbackConstants.REJECT)) return
        }
        playPredefined(context, VibrationEffect.EFFECT_HEAVY_CLICK)
    }

    fun soft(context: Context, view: View? = null) {
        if (!UserExperiencePrefs.isHapticsEnabled(context)) return
        if (view != null) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.TOGGLE_ON
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            if (view.performHapticFeedback(constant)) return
        }
        playPredefined(context, VibrationEffect.EFFECT_TICK)
    }

    private fun playPredefined(context: Context, effectId: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                vibrator.vibrate(VibrationEffect.createPredefined(effectId))
            }
        }
    }
}

class HapticController(
    private val context: Context,
    private val view: View
) {
    fun tick() = AppHaptics.tick(context, view)
    fun click() = AppHaptics.click(context, view)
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
