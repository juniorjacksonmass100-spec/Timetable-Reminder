package com.example.ui.theme

import android.content.Context
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.example.data.UserExperiencePrefs.HapticStrength

/**
 * Haptics are intentionally silenced across all app UI interactions.
 * Public signatures are preserved so screen call sites remain clean and stable.
 */
object AppHaptics {
    internal const val IS_SILENCED: Boolean = true

    fun noteTyping(nowMs: Long = 0L) = Unit

    internal fun canTriggerForTest(
        enabled: Boolean,
        lastMs: Long,
        nowMs: Long,
        lastTypingMs: Long = 0L
    ): Boolean = false

    fun light(context: Context, view: View? = null) = Unit
    fun confirm(context: Context, view: View? = null) = Unit
    fun mediumSave(context: Context, view: View? = null) = Unit
    fun success(context: Context, view: View? = null) = Unit
    fun warning(context: Context, view: View? = null) = Unit
    fun tick(context: Context, view: View? = null) = Unit
    fun click(context: Context, view: View? = null) = Unit
    fun reject(context: Context, view: View? = null) = Unit
    fun back(context: Context, view: View? = null) = Unit
    fun soft(context: Context, view: View? = null) = Unit

    fun testFeel(
        context: Context,
        view: View? = null,
        strength: HapticStrength = HapticStrength.NORMAL
    ) = Unit
}

class HapticController(
    private val context: Context,
    private val view: View
) {
    fun light() = Unit
    fun tick() = Unit
    fun click() = Unit
    fun mediumSave() = Unit
    fun back() = Unit
    fun confirm() = Unit
    fun success() = Unit
    fun warning() = Unit
    fun reject() = Unit
    fun soft() = Unit
    fun noteTyping() = Unit
}

@Composable
fun rememberAppHaptics(): HapticController {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) { HapticController(context, view) }
}
