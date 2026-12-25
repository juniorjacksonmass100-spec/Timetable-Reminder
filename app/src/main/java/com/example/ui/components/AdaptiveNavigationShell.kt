package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AnnouncementEntity
import com.example.domain.CuratedEventKind
import com.example.domain.CuratedEventsHelper
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.rememberAppHaptics

/**
 * Extra bottom clearance that screens should add to scroll containers and FABs
 * when the floating bottom navigation capsule is active on phone screens.
 */
val LocalBottomNavPadding = compositionLocalOf<Dp> { 0.dp }

private data class PrimaryNavItem(
    val id: String,
    val screen: AppScreen?,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeText: String? = null,
    val badgeColor: Color = AppStatusColors.Success
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveNavigationShell(
    currentScreen: AppScreen,
    pendingAssignmentsCount: Int,
    unreadStatusCount: Int,
    isFocusActive: Boolean,
    hasAppUpdateAvailable: Boolean,
    isIfmUser: Boolean,
    onNavigate: (AppScreen) -> Unit,
    onOpenStatusUpdates: () -> Unit,
    onOpenFreeVenues: () -> Unit,
    onInviteClassmates: () -> Unit,
    onOpenReportError: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    announcements: List<AnnouncementEntity> = emptyList(),
    isSw: Boolean = false,
    todayClassesCount: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val perf = LocalDevicePerformance.current
    var showMoreSheet by remember { mutableStateOf(false) }

    val primaryScreens = remember {
        setOf(AppScreen.DASHBOARD, AppScreen.TIMETABLE, AppScreen.ASSIGNMENTS, AppScreen.FOCUS)
    }
    val isSecondaryScreenActive = currentScreen !in primaryScreens

    val moreBadgeText = when {
        unreadStatusCount > 0 -> unreadStatusCount.coerceAtMost(99).toString()
        hasAppUpdateAvailable -> "1"
        else -> null
    }

    val navItems = remember(
        strings,
        pendingAssignmentsCount,
        isFocusActive,
        moreBadgeText,
        hasAppUpdateAvailable,
        palette.primary
    ) {
        listOf(
            PrimaryNavItem(
                id = "home",
                screen = AppScreen.DASHBOARD,
                label = strings.navHome,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home
            ),
            PrimaryNavItem(
                id = "timetable",
                screen = AppScreen.TIMETABLE,
                label = strings.navTimetable,
                selectedIcon = Icons.Rounded.CalendarMonth,
                unselectedIcon = Icons.Outlined.CalendarMonth
            ),
            PrimaryNavItem(
                id = "tasks",
                screen = AppScreen.ASSIGNMENTS,
                label = strings.navTasksShort,
                selectedIcon = Icons.Rounded.Assignment,
                unselectedIcon = Icons.Outlined.Assignment,
                badgeText = if (pendingAssignmentsCount > 0) pendingAssignmentsCount.coerceAtMost(99).toString() else null,
                badgeColor = palette.primary
            ),
            PrimaryNavItem(
                id = "focus",
                screen = AppScreen.FOCUS,
                label = strings.navFocus.split(" ").firstOrNull() ?: strings.navFocus,
                selectedIcon = Icons.Rounded.CenterFocusStrong,
                unselectedIcon = Icons.Outlined.CenterFocusStrong,
                badgeText = if (isFocusActive) "•" else null,
                badgeColor = AppStatusColors.Success
            ),
            PrimaryNavItem(
                id = "more",
                screen = null,
                label = strings.navMore,
                selectedIcon = Icons.Rounded.GridView,
                unselectedIcon = Icons.Outlined.GridView,
                badgeText = moreBadgeText,
                badgeColor = if (hasAppUpdateAvailable) AppStatusColors.Warning else AppStatusColors.Success
            )
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val bottomInset = if (useRail) 0.dp else 94.dp

        CompositionLocalProvider(LocalBottomNavPadding provides bottomInset) {
            if (useRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    TabletNavigationRail(
                        items = navItems,
                        currentScreen = currentScreen,
                        isMoreActive = isSecondaryScreenActive || showMoreSheet,
                        onSelectScreen = onNavigate,
                        onOpenMore = { showMoreSheet = true },
                        onOpenSettings = { onNavigate(AppScreen.SETTINGS) }
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        content()
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    content()

                    FloatingBottomNavBar(
                        items = navItems,
                        currentScreen = currentScreen,
                        isMoreActive = isSecondaryScreenActive || showMoreSheet,
                        onSelectScreen = onNavigate,
                        onOpenMore = { showMoreSheet = true },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .widthIn(max = 520.dp)
                    )
                }
            }
        }
    }

    if (showMoreSheet) {
        MoreHubBottomSheet(
            currentScreen = currentScreen,
            unreadStatusCount = unreadStatusCount,
            hasAppUpdateAvailable = hasAppUpdateAvailable,
            isIfmUser = isIfmUser,
            onDismiss = { showMoreSheet = false },
            onNavigate = { target ->
                showMoreSheet = false
                onNavigate(target)
            },
            onOpenStatusUpdates = {
                showMoreSheet = false
                onOpenStatusUpdates()
            },
            onOpenFreeVenues = {
                showMoreSheet = false
                onOpenFreeVenues()
            },
            onInviteClassmates = {
                showMoreSheet = false
                onInviteClassmates()
            },
            onOpenReportError = {
                showMoreSheet = false
                onOpenReportError()
            },
            onOpenAppUpdates = {
                showMoreSheet = false
                onOpenAppUpdates()
            },
            announcements = announcements,
            isSw = isSw,
            todayClassesCount = todayClassesCount
        )
    }
}

@Composable
private fun FloatingBottomNavBar(
    items: List<PrimaryNavItem>,
    currentScreen: AppScreen,
    isMoreActive: Boolean,
    onSelectScreen: (AppScreen) -> Unit,
    onOpenMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current
    val surfaceColor = palette.dockSurfaceColor
    val dockBorder = if (palette.isGlassMode || !palette.isDark) {
        null
    } else {
        BorderStroke(1.dp, palette.cardBorder)
    }
    val activeAccent = if (palette.isDark) palette.accentText else palette.primary
    val activeLensFill = if (palette.isDark) palette.primary else palette.primary
    val activeLensIconTint = palette.onPrimary

    val activeHubKey = GroupedHubCatalog.groupKeyForScreen(currentScreen) ?: "primary"
    val activeHubTabs = GroupedHubCatalog.tabsForScreen(currentScreen)
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val dockHaptics = rememberAppHaptics()

    Box(modifier = modifier.fillMaxWidth()) {
        // Subtle frosted backdrop sheen beneath the dock on glass mode (disabled on low-end devices)
        if (palette.isGlassMode && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && perf.allowHardwareBlur) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 10.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(AppRadii.full))
                    .background(palette.spotlightColor.copy(alpha = if (palette.isDark) 0.20f else 0.14f))
            )
        }

        Surface(
            color = surfaceColor,
            shape = RoundedCornerShape(AppRadii.full),
            border = null,
            shadowElevation = if (perf.isLowEndDevice) 2.dp else if (palette.isGlassMode) 10.dp else 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            androidx.compose.animation.AnimatedContent(
                targetState = activeHubKey,
                transitionSpec = {
                    val dur = perf.transitionDurationMs
                    val easing = androidx.compose.animation.core.FastOutSlowInEasing
                    if (perf.reducedMotion || perf.isLowEndDevice) {
                        androidx.compose.animation.fadeIn(tween(dur, easing = easing)) togetherWith
                            androidx.compose.animation.fadeOut(tween((dur * 0.6f).toInt().coerceAtLeast(60)))
                    } else {
                        (androidx.compose.animation.fadeIn(tween(dur, easing = easing)) +
                            androidx.compose.animation.slideInVertically(tween(dur, easing = easing)) { it / 6 }) togetherWith
                            (androidx.compose.animation.fadeOut(tween((dur * 0.55f).toInt().coerceAtLeast(70))) +
                                androidx.compose.animation.slideOutVertically(tween((dur * 0.55f).toInt().coerceAtLeast(70))) { -it / 6 })
                    }
                },
                label = "floating_pill_mode"
            ) { modeKey ->
                val hubTabs = when (modeKey) {
                    "planner" -> GroupedHubCatalog.plannerTabs
                    "progress" -> GroupedHubCatalog.progressTabs
                    "notes" -> GroupedHubCatalog.notesTabs
                    else -> null
                }

                if (hubTabs != null) {
                    // Contextual Hub Pill: pinned Home icon button + horizontally scrollable tool pills
                    val useScroll = hubTabs.size > 2
                    val scrollState = rememberScrollState()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                    ) {
                        Surface(
                            onClick = {
                                dockHaptics.tick()
                                onSelectScreen(AppScreen.DASHBOARD)
                            },
                            shape = CircleShape,
                            color = palette.surfaceVariant,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("nav_hub_home_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Home,
                                    contentDescription = strings.navHome,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(palette.textSecondary.copy(alpha = 0.24f))
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        val rowModifier = if (useScroll) {
                            Modifier
                                .weight(1f)
                                .horizontalScroll(scrollState)
                        } else {
                            Modifier.weight(1f)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = rowModifier
                        ) {
                            hubTabs.forEach { tab ->
                                val isSelected = currentScreen == tab.screen
                                val label = if (isSw) tab.labelSw else tab.labelEn
                                val bgColor by animateColorAsState(
                                    targetValue = if (isSelected) palette.primary else Color.Transparent,
                                    animationSpec = tween(durationMillis = perf.transitionDurationMs),
                                    label = "hub_pill_bg_${tab.screen.name}"
                                )
                                val contentColor by animateColorAsState(
                                    targetValue = if (isSelected) palette.onPrimary else palette.textPrimary,
                                    animationSpec = tween(durationMillis = perf.transitionDurationMs),
                                    label = "hub_pill_fg_${tab.screen.name}"
                                )
                                val pillScale by androidx.compose.animation.core.animateFloatAsState(
                                    targetValue = if (isSelected && !perf.reducedMotion) 1f else 0.96f,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = 0.78f,
                                        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                    ),
                                    label = "hub_pill_scale_${tab.screen.name}"
                                )
                                val itemModifier = (if (useScroll) Modifier else Modifier.weight(1f))
                                    .heightIn(min = 48.dp)
                                    .graphicsLayer {
                                        scaleX = pillScale
                                        scaleY = pillScale
                                    }
                                    .clip(RoundedCornerShape(AppRadii.full))
                                    .background(bgColor)
                                    .clickable {
                                        if (!isSelected) {
                                            dockHaptics.tick()
                                            onSelectScreen(tab.screen)
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("nav_hub_pill_${tab.screen.name.lowercase()}")

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = itemModifier
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = if (tab.isPrivate) Icons.Rounded.Lock else tab.icon,
                                            contentDescription = null,
                                            tint = contentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = contentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Standard 5-item floating pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                    ) {
                        items.forEach { item ->
                            val isSelected = if (item.screen != null) {
                                currentScreen == item.screen
                            } else {
                                isMoreActive
                            }

                            val lensScale by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = if (isSelected) 1f else if (perf.reducedMotion) 1f else 0.9f,
                                animationSpec = androidx.compose.animation.core.spring(
                                    dampingRatio = 0.78f,
                                    stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                ),
                                label = "dock_lens_scale_${item.id}"
                            )
                            val tintColor by animateColorAsState(
                                targetValue = if (isSelected) {
                                    if (palette.isGlassMode) activeLensIconTint else activeAccent
                                } else {
                                    palette.textSecondary
                                },
                                animationSpec = tween(durationMillis = perf.transitionDurationMs),
                                label = "nav_tint_${item.id}"
                            )
                            val labelColor by animateColorAsState(
                                targetValue = if (isSelected) activeAccent else palette.textSecondary,
                                animationSpec = tween(durationMillis = perf.transitionDurationMs),
                                label = "nav_label_${item.id}"
                            )

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(AppRadii.full))
                                    .clickable {
                                        dockHaptics.tick()
                                        if (item.screen != null) onSelectScreen(item.screen) else onOpenMore()
                                    }
                                    .padding(horizontal = 2.dp, vertical = 2.dp)
                                    .testTag("nav_bar_${item.id}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(contentAlignment = Alignment.TopEnd) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .graphicsLayer {
                                                    scaleX = lensScale
                                                    scaleY = lensScale
                                                }
                                                .clip(CircleShape)
                                                .then(
                                                    if (isSelected && palette.isGlassMode) {
                                                        Modifier
                                                            .background(
                                                                Brush.verticalGradient(
                                                                    listOf(
                                                                        palette.accentGlow.copy(alpha = 0.85f),
                                                                        activeLensFill
                                                                    )
                                                                )
                                                            )
                                                            .border(
                                                                width = 1.dp,
                                                                color = Color.White.copy(alpha = if (palette.isDark) 0.45f else 0.72f),
                                                                shape = CircleShape
                                                            )
                                                    } else if (isSelected) {
                                                        Modifier.background(activeAccent.copy(alpha = if (palette.isDark) 0.18f else 0.12f))
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label,
                                                tint = tintColor,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        if (item.badgeText != null) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .offset(x = 4.dp, y = (-2).dp)
                                                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                                                    .clip(CircleShape)
                                                    .background(item.badgeColor)
                                                    .padding(horizontal = 4.dp)
                                            ) {
                                                Text(
                                                    text = item.badgeText,
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = labelColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

@Composable
private fun TabletNavigationRail(
    items: List<PrimaryNavItem>,
    currentScreen: AppScreen,
    isMoreActive: Boolean,
    onSelectScreen: (AppScreen) -> Unit,
    onOpenMore: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val surfaceColor = if (palette.isDark) palette.editorialSurfaceDeep else Color.White
    val activeAccent = if (palette.isDark) palette.editorialAccent else palette.primary

    Surface(
        color = surfaceColor,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier
            .width(92.dp)
            .fillMaxHeight()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 16.dp, horizontal = 8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_launcher_mark),
                contentDescription = strings.appName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, palette.editorialAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                items.forEach { item ->
                    val isSelected = if (item.screen != null) currentScreen == item.screen else isMoreActive
                    val railHaptics = rememberAppHaptics()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isSelected) activeAccent.copy(alpha = if (palette.isDark) 0.16f else 0.10f)
                                else Color.Transparent
                            )
                            .clickable {
                                railHaptics.tick()
                                if (item.screen != null) onSelectScreen(item.screen) else onOpenMore()
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("nav_rail_${item.id}")
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = if (isSelected) activeAccent else palette.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            if (item.badgeText != null) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .offset(x = 8.dp, y = (-4).dp)
                                        .defaultMinSize(minWidth = 14.dp, minHeight = 14.dp)
                                        .clip(CircleShape)
                                        .background(item.badgeColor)
                                        .padding(horizontal = 3.dp)
                                ) {
                                    Text(
                                        text = item.badgeText,
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) activeAccent else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val settingsHaptics = rememberAppHaptics()
            IconButton(
                onClick = {
                    settingsHaptics.tick()
                    onOpenSettings()
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (currentScreen == AppScreen.SETTINGS) activeAccent.copy(alpha = if (palette.isDark) 0.16f else 0.10f)
                        else palette.surfaceVariant.copy(alpha = 0.45f)
                    )
                    .testTag("nav_rail_settings_quick")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = strings.navSettings,
                    tint = if (currentScreen == AppScreen.SETTINGS) activeAccent else palette.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreHubBottomSheet(
    currentScreen: AppScreen,
    unreadStatusCount: Int,
    hasAppUpdateAvailable: Boolean,
    isIfmUser: Boolean,
    onDismiss: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onOpenStatusUpdates: () -> Unit,
    onOpenFreeVenues: () -> Unit,
    onInviteClassmates: () -> Unit,
    onOpenReportError: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    announcements: List<AnnouncementEntity> = emptyList(),
    isSw: Boolean = false,
    todayClassesCount: Int = 0
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val haptics = rememberAppHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val curatedEvents = remember(announcements, isIfmUser, isSw, todayClassesCount) {
        CuratedEventsHelper.buildFeed(
            announcements = announcements,
            isIfmUser = isIfmUser,
            isSw = isSw,
            upcomingClassCount = todayClassesCount
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = AppRadii.xl, topEnd = AppRadii.xl),
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.moreHubTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = strings.moreHubSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            // Compact Curated Events strip (moved here from Home to keep Home clean)
            if (curatedEvents.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoreSectionLabel(if (isSw) "Matukio ya Leo" else "Curated For You")
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("more_curated_events_row")
                    ) {
                        items(curatedEvents, key = { it.id }) { event ->
                            val badgeColor = when (event.kind) {
                                CuratedEventKind.LIVE_ANNOUNCEMENT -> AppStatusColors.Danger
                                CuratedEventKind.SEASONAL -> palette.primary
                                CuratedEventKind.FOCUS_SPRINT -> AppStatusColors.Success
                                else -> palette.accentText
                            }
                            Surface(
                                color = palette.surfaceVariant.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(AppRadii.md),
                                border = BorderStroke(0.8.dp, palette.cardBorder),
                                modifier = Modifier
                                    .width(228.dp)
                                    .clip(RoundedCornerShape(AppRadii.md))
                                    .clickable {
                                        haptics.tick()
                                        when (event.actionRoute) {
                                            "NEWS" -> onOpenStatusUpdates()
                                            "FOCUS" -> onNavigate(AppScreen.FOCUS)
                                            "GOALS" -> onNavigate(AppScreen.GOALS)
                                            "GPA_TRACKER" -> onNavigate(AppScreen.GPA_TRACKER)
                                            "LIBRARY" -> onNavigate(AppScreen.LIBRARY)
                                        }
                                    }
                                    .testTag("more_curated_event_${event.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            color = badgeColor.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(AppRadii.full)
                                        ) {
                                            Text(
                                                text = event.badge,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (event.actionLabel.isNotBlank()) {
                                            Text(
                                                text = "${event.actionLabel} →",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.primary
                                            )
                                        }
                                    }
                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = event.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 11.sp,
                                        color = palette.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 1: 5 Condensed Study Hubs (each subtitle lists all tools inside)
            MoreSectionLabel(strings.moreHubToolsSection)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MoreHubTile(
                    title = if (isSw) "Mpangaji" else "Planner",
                    subtitle = if (isSw) {
                        "Vikumbusho, Kalenda, Ratiba, Tabia, Malengo, Mpango"
                    } else {
                        "Reminders, Calendar, Routine, Habits, Goals, Smart Plan"
                    },
                    icon = Icons.Rounded.DateRange,
                    accent = palette.primary,
                    isSelected = currentScreen in GroupedHubCatalog.plannerScreens,
                    testTag = "more_tile_planner",
                    onClick = { onNavigate(AppScreen.REMINDERS) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreHubTile(
                        title = if (isSw) "Maendeleo" else "My Progress",
                        subtitle = if (isSw) "Maendeleo, Mafanikio" else "Progress, Achievements",
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        accent = palette.primary,
                        isSelected = currentScreen in GroupedHubCatalog.progressScreens,
                        testTag = "more_tile_my_progress",
                        onClick = { onNavigate(AppScreen.PROGRESS) },
                        modifier = Modifier.weight(1f)
                    )
                    MoreHubTile(
                        title = if (isSw) "Maelezo" else "Notes",
                        subtitle = if (isSw) "Maelezo, Shajara (Binafsi)" else "Notes, Diary (Private)",
                        icon = Icons.Rounded.EditNote,
                        accent = palette.primary,
                        isSelected = currentScreen in GroupedHubCatalog.notesScreens,
                        testTag = "more_tile_notes_hub",
                        onClick = { onNavigate(AppScreen.NOTES) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreHubTile(
                        title = if (isSw) "Faili za Masomo" else "Study Files",
                        subtitle = if (isSw) "Maktaba" else "Library",
                        icon = Icons.Rounded.LibraryBooks,
                        accent = palette.primary,
                        isSelected = currentScreen == AppScreen.LIBRARY,
                        testTag = "more_tile_study_files",
                        onClick = { onNavigate(AppScreen.LIBRARY) },
                        modifier = Modifier.weight(1f)
                    )
                    MoreHubTile(
                        title = if (isSw) "Alama" else "Marks",
                        subtitle = "GPA Tracker",
                        icon = Icons.Rounded.Calculate,
                        accent = palette.primary,
                        isSelected = currentScreen == AppScreen.GPA_TRACKER,
                        testTag = "more_tile_marks",
                        onClick = { onNavigate(AppScreen.GPA_TRACKER) },
                        modifier = Modifier.weight(1f)
                    )
                }
                MoreHubTile(
                    title = strings.navStatusUpdates,
                    subtitle = strings.quickActionStatusSub,
                    icon = Icons.Rounded.Campaign,
                    accent = palette.primary,
                    badge = if (unreadStatusCount > 0) strings.statusUpdatesUnreadBadge(unreadStatusCount) else null,
                    isSelected = false,
                    testTag = "more_tile_status_updates",
                    onClick = onOpenStatusUpdates,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Section 2: Campus & Support
            MoreSectionLabel(strings.moreHubCampusSection)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isIfmUser) {
                    MoreHubTile(
                        title = strings.freeVenuesTitle,
                        subtitle = strings.freeVenuesDialogBody,
                        icon = Icons.Rounded.MeetingRoom,
                        accent = palette.primary,
                        badge = strings.comingSoonBadge,
                        isSelected = false,
                        testTag = "more_tile_free_venues",
                        onClick = onOpenFreeVenues,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreHubTile(
                        title = strings.inviteClassmatesTitle,
                        subtitle = strings.inviteClassmatesSub,
                        icon = Icons.Rounded.Share,
                        accent = palette.primary,
                        isSelected = false,
                        testTag = "more_tile_invite",
                        onClick = onInviteClassmates,
                        modifier = Modifier.weight(1f)
                    )
                    MoreHubTile(
                        title = strings.reportErrorCardLabel,
                        subtitle = strings.reportErrorTitle,
                        icon = Icons.Rounded.Build,
                        accent = palette.primary,
                        isSelected = false,
                        testTag = "more_tile_report_error",
                        onClick = onOpenReportError,
                        modifier = Modifier.weight(1f)
                    )
                }
                MoreHubTile(
                    title = strings.navAppUpdates,
                    subtitle = strings.appUpdatesBannerTap,
                    icon = Icons.Rounded.SystemUpdate,
                    accent = palette.primary,
                    badge = if (hasAppUpdateAvailable) strings.appUpdatesBadgeUpdate else null,
                    isSelected = false,
                    testTag = "more_tile_app_updates",
                    onClick = onOpenAppUpdates,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Section 3: Appearance & System
            MoreSectionLabel(strings.moreHubSystemSection)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MoreHubTile(
                    title = if (isSw) "Muonekano" else "Themes",
                    subtitle = if (isSw) "Rangi na picha" else "Colors & photo",
                    icon = Icons.Rounded.Palette,
                    accent = palette.primary,
                    isSelected = currentScreen == AppScreen.PERSONALISATION,
                    testTag = "more_tile_personalise",
                    onClick = { onNavigate(AppScreen.PERSONALISATION) },
                    modifier = Modifier.weight(1f)
                )
                MoreHubTile(
                    title = strings.navSettings,
                    subtitle = strings.quickActionSettingsSub,
                    icon = Icons.Rounded.Settings,
                    accent = palette.primary,
                    isSelected = currentScreen == AppScreen.SETTINGS,
                    testTag = "more_tile_settings",
                    onClick = { onNavigate(AppScreen.SETTINGS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MoreEditorialPhotoTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    @DrawableRes imageRes: Int,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    EditorialPhotoCard(
        backgroundImageRes = imageRes,
        scrimMode = EditorialScrimMode.BOTTOM_HEAVY,
        imageAlignment = Alignment.TopEnd,
        shape = RoundedCornerShape(AppRadii.md),
        borderColor = if (isSelected) palette.editorialAccent else Color.White.copy(alpha = 0.14f),
        onClick = onClick,
        contentPadding = 14.dp,
        modifier = modifier
            .heightIn(min = 112.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.editorialSurfaceDeep.copy(alpha = 0.62f))
                .border(1.dp, palette.editorialAccent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.editorialAccent,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = palette.onEditorialPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = palette.editorialAccent.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MoreSectionLabel(text: String) {
    val palette = LocalTimeThemePalette.current
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = palette.textSecondary
    )
}

@Composable
private fun MoreHubTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null
) {
    val palette = LocalTimeThemePalette.current
    val tileHaptics = rememberAppHaptics()
    Surface(
        color = if (isSelected) accent.copy(alpha = 0.14f) else palette.surfaceVariant,
        shape = RoundedCornerShape(AppRadii.md),
        border = if (isSelected) BorderStroke(1.dp, accent.copy(alpha = 0.45f)) else null,
        shadowElevation = 0.dp,
        modifier = modifier
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(AppRadii.md))
            .clickable {
                tileHaptics.tick()
                onClick()
            }
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (badge != null) {
                        StatusPill(text = badge, accentColor = accent)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
