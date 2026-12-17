package com.example.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.UserProfile
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import java.io.File

@Composable
fun StudySyncBackground(
    profile: UserProfile,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current
    val context = LocalContext.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        val customBg = profile.customBackgroundUri
        val usingWallpaper = !customBg.isNullOrEmpty()
        var renderedWallpaper = false

        if (usingWallpaper) {
            val bgFile = remember(customBg) { File(customBg) }
            val colorFilter = remember(profile.backgroundBrightness) {
                ColorFilter.colorMatrix(
                    ColorMatrix().apply {
                        setToScale(
                            profile.backgroundBrightness,
                            profile.backgroundBrightness,
                            profile.backgroundBrightness,
                            1f
                        )
                    }
                )
            }
            // Strictly zero software blur on Android < 12 or low-RAM/reduced-motion devices.
            val blurModifier = if (
                perf.allowHardwareBlur &&
                profile.backgroundBlur > 0.5f &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            ) {
                Modifier.blur(profile.backgroundBlur.coerceAtMost(18f).dp)
            } else {
                Modifier
            }

            when {
                customBg == "bg_twilight_campus" -> {
                    renderedWallpaper = true
                    Image(
                        painter = painterResource(id = R.drawable.bg_twilight_campus),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize().then(blurModifier)
                    )
                }
                customBg == "bg_morning_sunrise" -> {
                    renderedWallpaper = true
                    Image(
                        painter = painterResource(id = R.drawable.bg_morning_sunrise),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize().then(blurModifier)
                    )
                }
                bgFile.exists() -> {
                    renderedWallpaper = true
                    val request = remember(
                        bgFile.absolutePath,
                        perf.maxBackgroundDecodeWidth,
                        perf.maxBackgroundDecodeHeight,
                        perf.isLowEndDevice
                    ) {
                        ImageRequest.Builder(context)
                            .data(bgFile)
                            .crossfade(false)
                            .bitmapConfig(if (perf.isLowEndDevice) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
                            .size(perf.maxBackgroundDecodeWidth, perf.maxBackgroundDecodeHeight)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = "Custom Background",
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize().then(blurModifier)
                    )
                }
            }
        }

        // Apply a legibility scrim only when a custom wallpaper is active; default canvas stays crisp and flat.
        if (renderedWallpaper) {
            val scrimColor = remember(palette.isDark, perf.allowHardwareBlur, profile.backgroundBlur) {
                val blurBoost = if (!perf.allowHardwareBlur && profile.backgroundBlur > 2f) 0.10f else 0f
                val alpha = ((if (palette.isDark) 0.62f else 0.44f) + blurBoost).coerceIn(0f, 0.85f)
                if (palette.isDark) Color(0xFF080A10).copy(alpha = alpha)
                else Color(0xFFF6F8FC).copy(alpha = alpha)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor)
            )
        }

        content()
    }
}
