package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AchievementEngine
import com.example.domain.BadgeEvaluation
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.ScreenBackHeader
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette

@Composable
fun AchievementsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"

    val streak by viewModel.appStreakState.collectAsStateWithLifecycle()
    val focusSessions by viewModel.allFocusSessions.collectAsStateWithLifecycle()
    val habitLogs by viewModel.allHabitLogs.collectAsStateWithLifecycle()
    val goals by viewModel.allGoals.collectAsStateWithLifecycle()
    val notes by viewModel.allStudyNotes.collectAsStateWithLifecycle()
    val libraryDocs by viewModel.allLibraryDocuments.collectAsStateWithLifecycle()
    val storedStates by viewModel.allAchievements.collectAsStateWithLifecycle()
    val xpEvents by viewModel.allXpEvents.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingAchievements.collectAsStateWithLifecycle()

    var syncBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshAchievementProgress()
    }

    val overview = remember(streak, focusSessions, habitLogs, goals, notes, libraryDocs, storedStates, xpEvents) {
        val storedMap = storedStates.associateBy { it.badgeId }
        val bonusXp = xpEvents.filter { it.sourceType != "BADGE" }.sumOf { it.xpAmount }
        AchievementEngine.evaluate(
            streak = streak,
            focusSessions = focusSessions,
            habitLogs = habitLogs,
            goals = goals,
            notes = notes,
            libraryDocs = libraryDocs,
            storedStates = storedMap,
            bonusXpEventsTotal = bonusXp
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 110.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ScreenBackHeader(
                            title = strings.achievementsTitle,
                            subtitle = strings.achievementsSubtitle,
                            onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.syncAchievements { ok ->
                                syncBanner = if (ok) strings.achievementsSyncDone else strings.goalsOfflineNote
                            }
                        },
                        enabled = !isSyncing,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("achievements_sync_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = strings.achievementsSyncDone,
                                tint = palette.primary
                            )
                        }
                    }
                }
            }

            if (syncBanner != null) {
                item(key = "sync_banner") {
                    Surface(
                        color = palette.primaryContainer,
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = syncBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // 1. Hero Rank & XP Progress Card
            item(key = "rank_hero") {
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(AppRadii.lg),
                    border = null,
                    shadowElevation = if (!palette.isDark && palette.surface.alpha >= 0.99f) 1.dp else 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(palette.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = strings.achievementsRankLabel,
                                    tint = palette.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.achievementsRankLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary
                                )
                                Text(
                                    text = if (isSw) overview.rank.nameSw else overview.rank.nameEn,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                            }
                            Surface(
                                color = AppStatusColors.Warning.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${overview.totalXp} XP",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = AppStatusColors.Warning,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { overview.progressToNextRank },
                            color = palette.primary,
                            trackColor = palette.cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.achievementsUnlockedCount(overview.unlockedCount, overview.badges.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Text(
                                text = overview.rank.nextTierXp?.let { nextXp ->
                                    "${overview.totalXp} / $nextXp XP"
                                } ?: strings.achievementsTotalXp,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }

            // 2. Live Streak & Freeze Shield Card
            item(key = "streak_shield") {
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(AppRadii.md),
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = strings.achievementsStreakCardTitle,
                                tint = AppStatusColors.Warning
                            )
                            Text(
                                text = strings.achievementsStreakCardTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StreakMetricChip(
                                label = if (isSw) "Sasa" else "Current",
                                value = "${streak.currentStreak}d",
                                accent = AppStatusColors.Warning,
                                modifier = Modifier.weight(1f)
                            )
                            StreakMetricChip(
                                label = if (isSw) "Bora" else "Best",
                                value = "${streak.bestStreak}d",
                                accent = palette.primary,
                                modifier = Modifier.weight(1f)
                            )
                            StreakMetricChip(
                                label = "Freeze",
                                value = "${streak.freezeCount}/${streak.maxFreezes}",
                                accent = AppStatusColors.Success,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AcUnit,
                                contentDescription = strings.achievementsFreezesLabel(streak.freezeCount, streak.maxFreezes),
                                tint = AppStatusColors.Success,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.achievementsFreezeRewardNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            // 3. Milestone Badges
            item(key = "badges_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.achievementsBadgesTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = strings.achievementsUnlockedCount(overview.unlockedCount, overview.badges.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            items(overview.badges, key = { it.definition.id }) { evaluation ->
                BadgeRowCard(evaluation = evaluation, isSw = isSw)
            }
        }
    }
}

@Composable
private fun StreakMetricChip(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(AppRadii.sm),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun BadgeRowCard(
    evaluation: BadgeEvaluation,
    isSw: Boolean
) {
    val palette = LocalTimeThemePalette.current
    val def = evaluation.definition
    val title = if (isSw) def.titleSw else def.titleEn
    val desc = if (isSw) def.descSw else def.descEn
    val accent = if (evaluation.isUnlocked) AppStatusColors.Success else palette.textSecondary

    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(
            width = 1.dp,
            color = if (evaluation.isUnlocked) AppStatusColors.Success.copy(alpha = 0.5f) else palette.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("badge_card_${def.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (evaluation.isUnlocked) 0.16f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        evaluation.isUnlocked -> Icons.Rounded.Verified
                        def.grantsFreezeBonus -> Icons.Rounded.AcUnit
                        else -> Icons.Rounded.WorkspacePremium
                    },
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "+${def.xpReward} XP",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (evaluation.isUnlocked) AppStatusColors.Success else palette.primary
                    )
                }
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                LinearProgressIndicator(
                    progress = { evaluation.progressFraction },
                    color = if (evaluation.isUnlocked) AppStatusColors.Success else palette.primary,
                    trackColor = palette.cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
                Text(
                    text = "${minOf(evaluation.currentValue, def.targetValue)} / ${def.targetValue}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}
