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
import androidx.compose.ui.draw.drawWithCache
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
import com.example.ui.theme.ThemeStyle
import com.example.ui.theme.TimeCategory
import java.io.File
import kotlin.random.Random

@Composable
fun StudySyncBackground(
    profile: UserProfile,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current
    val context = LocalContext.current

    Box(modifier = modifier.fillMaxSize()) {
        val customBg = profile.customBackgroundUri
        val usingWallpaper = !customBg.isNullOrEmpty()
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
                    Image(
                        painter = painterResource(id = R.drawable.bg_twilight_campus),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize().then(blurModifier)
                    )
                }
                customBg == "bg_morning_sunrise" -> {
                    Image(
                        painter = painterResource(id = R.drawable.bg_morning_sunrise),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize().then(blurModifier)
                    )
                }
                bgFile.exists() -> {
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
                else -> {
                    AtmosphericGradientBackground(
                        gradientBrush = palette.gradientBrush,
                        primaryGlow = palette.primary,
                        secondaryGlow = palette.secondary,
                        category = palette.category,
                        style = palette.style,
                        isDark = palette.isDark,
                        showAmbientDetail = perf.allowDecorativeInfiniteAnim
                    )
                }
            }
        } else {
            AtmosphericGradientBackground(
                gradientBrush = palette.gradientBrush,
                primaryGlow = palette.primary,
                secondaryGlow = palette.secondary,
                category = palette.category,
                style = palette.style,
                isDark = palette.isDark,
                showAmbientDetail = perf.allowDecorativeInfiniteAnim
            )
        }

        // Single-pass legibility scrim: compensates cleanly when live blur is disabled on older/low-RAM devices
        val scrimColor = remember(usingWallpaper, palette.isDark, perf.allowHardwareBlur, profile.backgroundBlur) {
            val blurBoost = if (usingWallpaper && !perf.allowHardwareBlur && profile.backgroundBlur > 2f) {
                0.10f
            } else {
                0f
            }
            val alpha = if (!usingWallpaper) {
                if (palette.isDark) 0.16f else 0.04f
            } else {
                ((if (palette.isDark) 0.62f else 0.44f) + blurBoost).coerceIn(0f, 0.85f)
            }
            if (palette.isDark) Color(0xFF080A10).copy(alpha = alpha)
            else Color(0xFFF6F8FC).copy(alpha = alpha)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
        )

        content()
    }
}

@Composable
private fun AtmosphericGradientBackground(
    gradientBrush: Brush,
    primaryGlow: Color,
    secondaryGlow: Color,
    category: TimeCategory,
    style: ThemeStyle,
    isDark: Boolean,
    showAmbientDetail: Boolean
) {
    val stars = remember {
        val rng = Random(42)
        List(22) {
            Triple(rng.nextFloat(), rng.nextFloat(), rng.nextFloat() * 1.8f + 1.0f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(gradientBrush)
            .drawWithCache {
                val topOrb = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = if (isDark) 0.18f else 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.86f, size.height * 0.09f),
                    radius = size.width * 0.72f
                )
                val bottomOrb = Brush.radialGradient(
                    colors = listOf(
                        secondaryGlow.copy(alpha = if (isDark) 0.10f else 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.82f),
                    radius = size.width * 0.65f
                )
                val isNightOrDawn = category == TimeCategory.NIGHT || category == TimeCategory.DAWN

                onDrawBehind {
                    drawRect(brush = topOrb)
                    if (showAmbientDetail) {
                        drawRect(brush = bottomOrb)
                        if (style == ThemeStyle.CLASSIC && isNightOrDawn && isDark) {
                            val w = size.width
                            val h = size.height * 0.48f
                            stars.forEach { (rx, ry, r) ->
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.45f),
                                    radius = r,
                                    center = Offset(rx * w, ry * h)
                                )
                            }
                        }
                    }
                }
            }
    )
}
