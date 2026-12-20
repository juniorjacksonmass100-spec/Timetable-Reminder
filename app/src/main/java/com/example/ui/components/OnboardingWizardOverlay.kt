package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.ThemeStyle
import com.example.ui.theme.resolveDefaultAvatarRes

/**
 * Animated 3-step personalization wizard shown immediately after a new user signs up.
 * Collects preferred nickname, Men/Women visual & greeting style, and an optional weekly focus goal.
 */
@Composable
fun OnboardingWizardOverlay(
    initialFullName: String,
    initialNickname: String,
    initialThemeStyle: String,
    reducedMotion: Boolean,
    onPreviewThemeStyle: (String) -> Unit,
    onComplete: (nickname: String, themeStyle: String, focusIntention: String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"

    val defaultNick = remember(initialNickname, initialFullName) {
        initialNickname.ifBlank { initialFullName.trim().substringBefore(" ") }
    }
    var step by remember { mutableIntStateOf(0) }
    var nicknameInput by remember { mutableStateOf(defaultNick) }
    var selectedStyle by remember {
        val parsed = ThemeStyle.parse(initialThemeStyle)
        mutableStateOf(if (parsed == ThemeStyle.CLASSIC) ThemeStyle.GENTS.key else parsed.key)
    }
    var selectedIntention by remember { mutableStateOf("") }

    val intentions = remember(isSw) {
        if (isSw) {
            listOf(
                "Kudumu na ratiba ya mihadhara",
                "Kufaulu mitihani na majaribio",
                "Kujenga tabia nzuri za kusoma",
                "Kuweka uwiano wa maisha"
            )
        } else {
            listOf(
                "Stay on top of lectures",
                "Ace upcoming tests & exams",
                "Build deep focus habits",
                "Keep study & life balanced"
            )
        }
    }

    val accentColor = if (selectedStyle == ThemeStyle.LADIES.key) {
        Color(0xFFC25E8A)
    } else {
        Color(0xFF2D6CC0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = if (palette.isDark) 0.22f else 0.14f),
                        palette.background,
                        palette.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("onboarding_wizard_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: back button + step dots + skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 0) {
                    IconButton(
                        onClick = { step -= 1 },
                        modifier = Modifier.testTag("wizard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.back,
                            tint = palette.textPrimary
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { idx ->
                        val active = idx == step
                        val passed = idx < step
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (active) 28.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        active -> accentColor
                                        passed -> accentColor.copy(alpha = 0.50f)
                                        else -> palette.textSecondary.copy(alpha = 0.24f)
                                    }
                                )
                        )
                    }
                }

                TextButton(
                    onClick = {
                        onComplete(nicknameInput.ifBlank { defaultNick }, selectedStyle, selectedIntention)
                    },
                    modifier = Modifier.testTag("wizard_skip_button")
                ) {
                    Text(
                        text = if (isSw) "Ruka" else "Skip",
                        color = palette.textSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Animated Step Body
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState >= initialState
                    if (reducedMotion) {
                        fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                    } else {
                        (slideInHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            initialOffsetX = { if (forward) it / 2 else -it / 2 }
                        ) + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(200, easing = FastOutSlowInEasing),
                                targetOffsetX = { if (forward) -it / 3 else it / 3 }
                            ) + fadeOut(tween(160)))
                    } using SizeTransform(clip = false)
                },
                label = "onboarding_wizard_step",
                modifier = Modifier.weight(1f)
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (currentStep) {
                        0 -> {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WavingHand,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = if (isSw) "Ungependa nikuite jina gani?" else "What nickname should I call you?",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isSw) {
                                    "Nitalitumia kukusalimia kwa ukarimu kila siku unapofungua app."
                                } else {
                                    "I'll greet you warmly with this name every time you open the app."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(22.dp))
                            OutlinedTextField(
                                value = nicknameInput,
                                onValueChange = { if (it.length <= 24) nicknameInput = it },
                                label = { Text(if (isSw) "Jina la utani" else "Your nickname") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = { step = 1 }),
                                shape = RoundedCornerShape(AppRadii.md),
                                colors = premiumOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wizard_nickname_input")
                            )
                        }

                        1 -> {
                            Text(
                                text = if (isSw) "Chagua mtindo wako" else "Choose your personal style",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isSw) {
                                    "Hii hubadilisha rangi, picha ya msingi, na sauti ya salamu."
                                } else {
                                    "This tailors your theme colors, default avatar, and greeting style."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(22.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StyleChoiceCard(
                                    title = if (isSw) "Kiume" else "Men",
                                    subtitle = if (isSw) "Makini & tulivu" else "Sharp & focused",
                                    accent = Color(0xFF2D6CC0),
                                    avatarRes = resolveDefaultAvatarRes(ThemeStyle.GENTS.key),
                                    selected = selectedStyle == ThemeStyle.GENTS.key,
                                    onClick = {
                                        selectedStyle = ThemeStyle.GENTS.key
                                        onPreviewThemeStyle(ThemeStyle.GENTS.key)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("wizard_style_men_card")
                                )
                                StyleChoiceCard(
                                    title = if (isSw) "Kike" else "Women",
                                    subtitle = if (isSw) "Changamfu & joto" else "Warm & radiant",
                                    accent = Color(0xFFC25E8A),
                                    avatarRes = resolveDefaultAvatarRes(ThemeStyle.LADIES.key),
                                    selected = selectedStyle == ThemeStyle.LADIES.key,
                                    onClick = {
                                        selectedStyle = ThemeStyle.LADIES.key
                                        onPreviewThemeStyle(ThemeStyle.LADIES.key)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("wizard_style_women_card")
                                )
                            }
                        }

                        else -> {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = if (isSw) {
                                    "Ni nini muhimu zaidi wiki hii?"
                                } else {
                                    "What matters most this week?"
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isSw) {
                                    "Hiari — chagua lengo moja la kuanzia."
                                } else {
                                    "Optional — pick one intention to guide your start."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                intentions.forEach { goal ->
                                    val isChosen = selectedIntention == goal
                                    Surface(
                                        onClick = { selectedIntention = if (isChosen) "" else goal },
                                        shape = RoundedCornerShape(AppRadii.md),
                                        color = if (isChosen) accentColor.copy(alpha = 0.14f) else palette.cardBackground,
                                        border = BorderStroke(
                                            width = if (isChosen) 1.5.dp else 1.dp,
                                            color = if (isChosen) accentColor else palette.cardBorder
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = goal,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isChosen) accentColor else palette.textPrimary
                                            )
                                            if (isChosen) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = accentColor,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Primary CTA
            Button(
                onClick = {
                    if (step < 2) {
                        step += 1
                    } else {
                        onComplete(nicknameInput.ifBlank { defaultNick }, selectedStyle, selectedIntention)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(AppRadii.full),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("wizard_next_button")
            ) {
                Text(
                    text = when {
                        step < 2 && isSw -> "Endelea"
                        step < 2 -> "Continue"
                        isSw -> "Anza Safari Yangu"
                        else -> "Let's Go"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun StyleChoiceCard(
    title: String,
    subtitle: String,
    accent: Color,
    avatarRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        shape = RoundedCornerShape(AppRadii.lg),
        color = if (selected) accent.copy(alpha = 0.14f) else palette.cardBackground,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else palette.cardBorder
        ),
        modifier = modifier
            .clip(RoundedCornerShape(AppRadii.lg))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .border(2.5.dp, if (selected) accent else Color.Transparent, CircleShape)
            ) {
                Image(
                    painter = painterResource(id = avatarRes),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) accent else palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
