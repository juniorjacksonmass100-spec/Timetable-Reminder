package com.example.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object AppRadii {
    val xs: Dp = 10.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 22.dp
    val xl: Dp = 28.dp
    val full: Dp = 999.dp
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(AppRadii.xs),
    small = RoundedCornerShape(AppRadii.sm),
    medium = RoundedCornerShape(AppRadii.md),
    large = RoundedCornerShape(AppRadii.lg),
    extraLarge = RoundedCornerShape(AppRadii.xl)
)

object AppStatusColors {
    val Success = Color(0xFF10B981)
    val SuccessSoft = Color(0x2610B981)
    val Warning = Color(0xFFF59E0B)
    val WarningCoral = Color(0xFFE17055)
    val Danger = Color(0xFFEF4444)
    val Info = Color(0xFF38BDF8)
    val Flame = Color(0xFFFF6B35)
    val Gold = Color(0xFFFFD166)
}

@Immutable
data class DevicePerformanceTier(
    val isLowEndDevice: Boolean,
    val reducedMotion: Boolean
) {
    val allowHardwareBlur: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isLowEndDevice && !reducedMotion

    val allowDecorativeInfiniteAnim: Boolean
        get() = !isLowEndDevice && !reducedMotion

    val transitionDurationMs: Int
        get() = when {
            reducedMotion -> 90
            isLowEndDevice -> 140
            else -> 210
        }

    val maxBackgroundDecodeWidth: Int
        get() = if (isLowEndDevice) 720 else 1080

    val maxBackgroundDecodeHeight: Int
        get() = if (isLowEndDevice) 1280 else 1920
}

val LocalDevicePerformance = staticCompositionLocalOf {
    DevicePerformanceTier(isLowEndDevice = false, reducedMotion = false)
}

@Composable
fun rememberDevicePerformanceTier(reducedMotion: Boolean): DevicePerformanceTier {
    val context = LocalContext.current
    val isLowEnd = remember(context) { detectLowEndDevice(context) }
    return remember(isLowEnd, reducedMotion) {
        DevicePerformanceTier(
            isLowEndDevice = isLowEnd,
            reducedMotion = reducedMotion
        )
    }
}

private fun detectLowEndDevice(context: Context): Boolean {
    return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true
        val memClassMb = am?.memoryClass ?: 256
        val lowCores = Runtime.getRuntime().availableProcessors() <= 4
        val oldAndroid = Build.VERSION.SDK_INT < Build.VERSION_CODES.O
        isLowRam || memClassMb <= 192 || (oldAndroid && lowCores)
    } catch (_: Throwable) {
        false
    }
}
