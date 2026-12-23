package com.example.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
            .background(palette.gradientBrush)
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

        if (renderedWallpaper) {
            // Apply a legibility scrim when a custom wallpaper is active.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (palette.isDark) {
                            Color.Black.copy(alpha = 0.50f)
                        } else {
                            Color.White.copy(alpha = 0.42f)
                        }
                    )
            )
        } else {
            // Atmospheric Liquid Glass top radial spotlight + soft lower depth glow
            Canvas(modifier = Modifier.fillMaxSize()) {
                val topCenter = Offset(size.width * 0.5f, size.height * 0.04f)
                val topRadius = size.maxDimension * 0.54f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to palette.spotlightColor,
                            0.55f to palette.spotlightColor.copy(alpha = palette.spotlightColor.alpha * 0.30f),
                            1f to Color.Transparent
                        ),
                        center = topCenter,
                        radius = topRadius
                    ),
                    radius = topRadius,
                    center = topCenter
                )
                if (palette.isGlassMode) {
                    val accentCenter = Offset(size.width * 0.88f, size.height * 0.62f)
                    val accentRadius = size.minDimension * 0.72f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to palette.accentGlow.copy(alpha = if (palette.isDark) 0.12f else 0.10f),
                                1f to Color.Transparent
                            ),
                            center = accentCenter,
                            radius = accentRadius
                        ),
                        radius = accentRadius,
                        center = accentCenter
                    )
                }
                val secondaryGlow = palette.secondaryAuroraGlow
                if (secondaryGlow != null) {
                    val auroraCenter = Offset(size.width * 0.16f, size.height * 0.78f)
                    val auroraRadius = size.maxDimension * 0.56f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to secondaryGlow,
                                0.6f to secondaryGlow.copy(alpha = secondaryGlow.alpha * 0.32f),
                                1f to Color.Transparent
                            ),
                            center = auroraCenter,
                            radius = auroraRadius
                        ),
                        radius = auroraRadius,
                        center = auroraCenter
                    )
                }
            }
        }

        content()
    }
}
