package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.CommunityHubsSheet
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.ScreenBackHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.ThemeStyleSelectorRow
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.resolveDefaultAvatarRes
import java.io.File

@Composable
fun PersonalisationScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val perf = LocalDevicePerformance.current
    val bottomNavPadding = LocalBottomNavPadding.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current
    val profile by viewModel.userProfile.collectAsState()
    val savedNickname by viewModel.userNickname.collectAsState()
    val selectedThemeId by viewModel.selectedThemeId.collectAsState()
    val isGlassMode by viewModel.isGlassMode.collectAsState()

    var activeTab by remember { mutableStateOf("Themes") } // "Themes", "Profile", or "Background"
    var editableName by remember(profile.name) { mutableStateOf(profile.name) }
    var editableNickname by remember(savedNickname) { mutableStateOf(savedNickname) }
    var blurValue by remember(profile.backgroundBlur) { mutableFloatStateOf(profile.backgroundBlur) }
    var brightnessValue by remember(profile.backgroundBrightness) { mutableFloatStateOf(profile.backgroundBrightness) }
    var showCommunityHubsSheet by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.setAvatarUri(uri)
        }
    }

    val bgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.setCustomBackground(uri)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp + bottomNavPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ScreenBackHeader(
                    title = strings.personaliseTitle,
                    subtitle = strings.personaliseSubtitle,
                    onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                )
            }

            // Segmented Tabs: Themes vs Profile vs Background
            item {
                Surface(
                    color = palette.cardBackground,
                    shape = RoundedCornerShape(AppRadii.md),
                    border = if (palette.isGlassMode || !palette.isDark) null else BorderStroke(1.dp, palette.cardStrokeBrush),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Themes" to (if (isSw) "Mandhari" else "Themes"),
                            "Profile" to strings.personaliseTabProfile,
                            "Background" to strings.personaliseTabBackground
                        ).forEach { (tabKey, tabLabel) ->
                            val isSelected = activeTab == tabKey
                            Surface(
                                color = if (isSelected) palette.primary else Color.Transparent,
                                shape = RoundedCornerShape(AppRadii.sm),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(AppRadii.sm))
                                    .clickable { activeTab = tabKey }
                                    .testTag("personalise_tab_${tabKey.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Text(
                                        text = tabLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) palette.onPrimary else palette.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeTab == "Themes") {
                item {
                    com.example.ui.components.ThemeGalleryContent(
                        selectedThemeId = selectedThemeId,
                        isGlassMode = isGlassMode,
                        isSw = isSw,
                        onToggleGlassMode = { viewModel.setGlassMode(it) },
                        onSelectTheme = { viewModel.selectThemePreset(it) }
                    )
                }
            } else if (activeTab == "Profile") {
                if (isWide) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            AvatarEditorCard(
                                profile = profile,
                                strings = strings,
                                palette = palette,
                                context = context,
                                onPickPhoto = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onResetAvatar = { viewModel.removeAvatar() },
                                onSelectThemeStyle = { viewModel.setThemeStyle(it) },
                                modifier = Modifier.weight(1f)
                            )
                            DisplayNameEditorCard(
                                editableName = editableName,
                                editableNickname = editableNickname,
                                onNameChange = { editableName = it },
                                onNicknameChange = { if (it.length <= 24) editableNickname = it },
                                onSave = {
                                    viewModel.updateName(editableName.trim())
                                    viewModel.updateNickname(editableNickname.trim())
                                },
                                strings = strings,
                                isSw = isSw,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    item {
                        AvatarEditorCard(
                            profile = profile,
                            strings = strings,
                            palette = palette,
                            context = context,
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onResetAvatar = { viewModel.removeAvatar() },
                            onSelectThemeStyle = { viewModel.setThemeStyle(it) }
                        )
                    }
                    item {
                        DisplayNameEditorCard(
                            editableName = editableName,
                            editableNickname = editableNickname,
                            onNameChange = { editableName = it },
                            onNicknameChange = { if (it.length <= 24) editableNickname = it },
                            onSave = {
                                viewModel.updateName(editableName.trim())
                                viewModel.updateNickname(editableNickname.trim())
                            },
                            strings = strings,
                            isSw = isSw,
                            palette = palette
                        )
                    }
                }
                item(key = "profile_campus_community_hubs") {
                    PremiumSurfaceCard(contentPadding = 18.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isSw) "Jumuiya za Vyuo (WhatsApp & Telegram)" else "Campus Community Hubs",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (isSw) {
                                        "Jiunge na kituo cha matangazo WhatsApp, kikundi cha kusoma Telegram, au kuwa balozi wa chuo."
                                    } else {
                                        "Join your campus WhatsApp channel, Telegram study group, or volunteer as a CR ambassador."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showCommunityHubsSheet = true },
                            shape = RoundedCornerShape(AppRadii.md),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_open_community_hubs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Forum,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSw) "Fungua Jumuiya za Vyuo" else "Open Campus Hubs",
                                color = palette.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                if (isWide) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            WallpaperPickerCard(
                                strings = strings,
                                isSw = isSw,
                                palette = palette,
                                onPickGallery = {
                                    bgPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onSelectBuiltin = { viewModel.setBuiltinBackground(it) },
                                onReset = { viewModel.resetBackgroundToDefault() },
                                modifier = Modifier.weight(1f)
                            )
                            BackgroundEffectsCard(
                                isSw = isSw,
                                strings = strings,
                                palette = palette,
                                blurValue = blurValue,
                                brightnessValue = brightnessValue,
                                allowHardwareBlur = perf.allowHardwareBlur,
                                onBlurChange = {
                                    blurValue = it
                                    viewModel.updateBackgroundEffects(blur = it, brightness = brightnessValue)
                                },
                                onBrightnessChange = {
                                    brightnessValue = it
                                    viewModel.updateBackgroundEffects(blur = blurValue, brightness = it)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    item {
                        WallpaperPickerCard(
                            strings = strings,
                            isSw = isSw,
                            palette = palette,
                            onPickGallery = {
                                bgPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onSelectBuiltin = { viewModel.setBuiltinBackground(it) },
                            onReset = { viewModel.resetBackgroundToDefault() }
                        )
                    }
                    item {
                        BackgroundEffectsCard(
                            isSw = isSw,
                            strings = strings,
                            palette = palette,
                            blurValue = blurValue,
                            brightnessValue = brightnessValue,
                            allowHardwareBlur = perf.allowHardwareBlur,
                            onBlurChange = {
                                blurValue = it
                                viewModel.updateBackgroundEffects(blur = it, brightness = brightnessValue)
                            },
                            onBrightnessChange = {
                                brightnessValue = it
                                viewModel.updateBackgroundEffects(blur = blurValue, brightness = it)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCommunityHubsSheet) {
        CommunityHubsSheet(
            currentUniversity = profile.university,
            onDismiss = { showCommunityHubsSheet = false }
        )
    }
}

@Composable
private fun AvatarEditorCard(
    profile: com.example.data.model.UserProfile,
    strings: com.example.i18n.AppStrings,
    palette: com.example.ui.theme.TimeThemePalette,
    context: android.content.Context,
    onPickPhoto: () -> Unit,
    onResetAvatar: () -> Unit,
    onSelectThemeStyle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    PremiumSurfaceCard(modifier = modifier, contentPadding = 22.dp) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .border(3.dp, palette.primary, CircleShape)
                    .background(palette.surfaceVariant.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                val avatarPath = profile.avatarUri
                val avatarFile = remember(avatarPath) { avatarPath?.let { File(it) } }
                if (avatarFile != null && avatarFile.exists()) {
                    AsyncImage(
                        model = remember(avatarFile.absolutePath, context) {
                            ImageRequest.Builder(context)
                                .data(avatarFile)
                                .size(300, 300)
                                .build()
                        },
                        contentDescription = strings.personaliseTabProfile,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Image(
                        painter = painterResource(id = resolveDefaultAvatarRes(profile.themeStyle)),
                        contentDescription = strings.personaliseTabProfile,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GradientPrimaryButton(
                    onClick = onPickPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("button_change_photo")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.personaliseChangePhoto,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1
                    )
                }

                if (!profile.avatarUri.isNullOrEmpty()) {
                    OutlinedButton(
                        onClick = onResetAvatar,
                        shape = RoundedCornerShape(AppRadii.md),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier
                            .weight(0.75f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(strings.reset, color = palette.textPrimary, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = strings.themeStyleTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            ThemeStyleSelectorRow(
                selectedStyle = profile.themeStyle,
                gentsLabel = strings.themeStyleGents,
                ladiesLabel = strings.themeStyleLadies,
                classicLabel = strings.themeStyleClassic,
                onSelect = onSelectThemeStyle
            )
        }
    }
}

@Composable
private fun DisplayNameEditorCard(
    editableName: String,
    editableNickname: String,
    onNameChange: (String) -> Unit,
    onNicknameChange: (String) -> Unit,
    onSave: () -> Unit,
    strings: com.example.i18n.AppStrings,
    isSw: Boolean,
    palette: com.example.ui.theme.TimeThemePalette,
    modifier: Modifier = Modifier
) {
    PremiumSurfaceCard(modifier = modifier, contentPadding = 20.dp) {
        Text(
            text = strings.personaliseDisplayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        Text(
            text = strings.personaliseDisplayNameSub,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
        )
        OutlinedTextField(
            value = editableName,
            onValueChange = onNameChange,
            label = { Text(if (isSw) "Jina kamili" else "Full name") },
            singleLine = true,
            shape = RoundedCornerShape(AppRadii.md),
            colors = premiumOutlinedFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_edit_name")
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = editableNickname,
            onValueChange = onNicknameChange,
            label = { Text(if (isSw) "Jina la utani (kwa salamu)" else "Nickname (for warm greetings)") },
            singleLine = true,
            shape = RoundedCornerShape(AppRadii.md),
            colors = premiumOutlinedFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_edit_nickname")
        )
        Spacer(modifier = Modifier.height(12.dp))
        GradientPrimaryButton(
            onClick = onSave,
            enabled = editableName.trim().isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("button_save_name")
        ) {
            Text(
                text = strings.save,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun WallpaperPickerCard(
    strings: com.example.i18n.AppStrings,
    isSw: Boolean,
    palette: com.example.ui.theme.TimeThemePalette,
    onPickGallery: () -> Unit,
    onSelectBuiltin: (String) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    PremiumSurfaceCard(modifier = modifier, contentPadding = 20.dp) {
        Text(
            text = strings.personaliseWallpaperTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        Text(
            text = if (isSw) {
                "Chagua picha yoyote kutoka kwenye simu yako au tumia mandhari zilizopo."
            } else {
                "Select any picture from your gallery or choose from built-in wallpapers."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
        )

        GradientPrimaryButton(
            onClick = onPickGallery,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("button_upload_background")
        ) {
            Icon(
                imageVector = Icons.Default.AddPhotoAlternate,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = strings.personaliseChooseGallery,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = strings.personaliseBuiltinWallpapers,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                shape = RoundedCornerShape(AppRadii.md),
                border = if (palette.isGlassMode || !palette.isDark) null else BorderStroke(1.dp, palette.cardStrokeBrush),
                modifier = Modifier
                    .weight(1f)
                    .height(94.dp)
                    .clip(RoundedCornerShape(AppRadii.md))
                    .clickable { onSelectBuiltin("bg_twilight_campus") }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.bg_twilight_campus),
                    contentDescription = if (isSw) "Mandhari ya Jioni" else "Twilight Campus",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Card(
                shape = RoundedCornerShape(AppRadii.md),
                border = if (palette.isGlassMode || !palette.isDark) null else BorderStroke(1.dp, palette.cardStrokeBrush),
                modifier = Modifier
                    .weight(1f)
                    .height(94.dp)
                    .clip(RoundedCornerShape(AppRadii.md))
                    .clickable { onSelectBuiltin("bg_morning_sunrise") }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.bg_morning_sunrise),
                    contentDescription = if (isSw) "Mandhari ya Alfajiri" else "Morning Sunrise",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onReset,
            shape = RoundedCornerShape(AppRadii.md),
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(strings.personaliseResetWallpaper, color = palette.textPrimary)
        }
    }
}

@Composable
private fun BackgroundEffectsCard(
    isSw: Boolean,
    strings: com.example.i18n.AppStrings,
    palette: com.example.ui.theme.TimeThemePalette,
    blurValue: Float,
    brightnessValue: Float,
    allowHardwareBlur: Boolean,
    onBlurChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    PremiumSurfaceCard(modifier = modifier, contentPadding = 20.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (isSw) "Marekebisho ya Mwonekano" else "Background Effects & Legibility",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                text = if (allowHardwareBlur) "GPU" else "ECO",
                accentColor = palette.primary
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "${strings.personaliseBlurLabel}: ${blurValue.toInt()} dp",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
        Slider(
            value = blurValue,
            onValueChange = onBlurChange,
            valueRange = 0f..20f,
            steps = 20
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "${strings.personaliseBrightnessLabel}: ${(brightnessValue * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
        Slider(
            value = brightnessValue,
            onValueChange = onBrightnessChange,
            valueRange = 0.4f..1.3f,
            steps = 18
        )
    }
}
