package com.example.ui.components

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AnnouncementEntity
import com.example.data.model.TimetableItem
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppStrings
import androidx.compose.ui.graphics.lerp
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.AppThemeCatalog
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.TimeThemePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val STATUS_PREFS_NAME = "notification_status_prefs"
private const val KEY_TODAY_VIEWED_DATE = "today_classes_viewed_date"
private const val STORY_DURATION_MS = 6500L

@Immutable
data class StatusSlide(
    val id: String,
    val announcementId: String?,
    val badgeText: String,
    val title: String,
    val body: String,
    val metaLine: String,
    val secondaryMetaLine: String = "",
    val timestampLabel: String,
    val isViewed: Boolean,
    val isTodaySchedule: Boolean = false,
    val isAppUpdate: Boolean = false
)

@Immutable
data class StatusCategoryGroup(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val ringColors: List<Color>,
    val backdropColors: List<Color>,
    val slides: List<StatusSlide>
) {
    val unreadCount: Int get() = slides.count { !it.isViewed }
    val allViewed: Boolean get() = slides.isNotEmpty() && unreadCount == 0
}

@Stable
class StatusUpdatesState(
    val categories: List<StatusCategoryGroup>,
    val unreadCount: Int,
    val markSlideViewed: (StatusSlide) -> Unit,
    val markTodayViewed: () -> Unit
)

@Composable
fun rememberStatusUpdatesState(
    announcements: List<AnnouncementEntity>,
    todayClasses: List<TimetableItem>,
    currentTimeStr: String,
    universityLabel: String,
    onMarkAnnouncementRead: (String) -> Unit
): StatusUpdatesState {
    val strings = LocalAppStrings.current
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(STATUS_PREFS_NAME, Context.MODE_PRIVATE)
    }
    val todayDateKey = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
    var todayClassesViewed by remember(todayDateKey) {
        mutableStateOf(prefs.getString(KEY_TODAY_VIEWED_DATE, "") == todayDateKey)
    }

    val categories = remember(
        announcements,
        todayClasses,
        currentTimeStr,
        universityLabel,
        todayClassesViewed,
        strings.languageCode,
        palette.activeThemeId,
        palette.isDark,
        palette.primary
    ) {
        buildStatusCategories(
            announcements = announcements,
            todayClasses = todayClasses,
            currentTimeStr = currentTimeStr,
            universityLabel = universityLabel,
            todayClassesViewed = todayClassesViewed,
            strings = strings,
            palette = palette
        )
    }

    val unreadCount = remember(categories) {
        categories.sumOf { it.unreadCount }
    }

    val markToday = {
        if (!todayClassesViewed) {
            todayClassesViewed = true
            prefs.edit().putString(KEY_TODAY_VIEWED_DATE, todayDateKey).apply()
        }
    }

    val markSlide: (StatusSlide) -> Unit = { slide ->
        if (slide.announcementId != null && !slide.isViewed) {
            onMarkAnnouncementRead(slide.announcementId)
        } else if (slide.isTodaySchedule) {
            markToday()
        }
    }

    return remember(categories, unreadCount) {
        StatusUpdatesState(
            categories = categories,
            unreadCount = unreadCount,
            markSlideViewed = markSlide,
            markTodayViewed = markToday
        )
    }
}

@Composable
fun StatusUpdatesQuickActionCard(
    unreadCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val hasUnread = unreadCount > 0
    val accentColor = if (hasUnread) AppStatusColors.Success else palette.primary
    val badgeText = if (hasUnread) {
        strings.statusUpdatesUnreadBadge(unreadCount)
    } else {
        strings.statusUpdatesAllCaughtUp
    }

    Surface(
        color = palette.cardBackground,
        shape = RoundedCornerShape(AppRadii.md),
        shadowElevation = if (palette.isDark || palette.isGlassMode || palette.cardBackground.alpha < 0.99f) 0.dp else 2.dp,
        border = when {
            hasUnread && !palette.isGlassMode -> BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
            palette.isGlassMode || !palette.isDark -> null
            else -> BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.45f))
        },
        modifier = modifier
            .height(84.dp)
            .clip(RoundedCornerShape(AppRadii.md))
            .clickable(onClick = onClick)
            .testTag("quick_action_status_updates")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = accentColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
            ) {
                Text(
                    text = badgeText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 10.dp, horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Campaign,
                    contentDescription = strings.navStatusUpdates,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.navStatusUpdates,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatusUpdatesCategoryDialog(
    state: StatusUpdatesState,
    hasAppUpdateAvailable: Boolean,
    reducedMotion: Boolean,
    onMarkAllAnnouncementsRead: () -> Unit,
    onOpenNewsSheet: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    onOpenTimetable: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    var activeCategoryIndex by remember { mutableIntStateOf(-1) }
    var activeAnchorCenter by remember { mutableStateOf<Offset?>(null) }
    val bubbleCenters = remember { mutableMapOf<String, Offset>() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            shadowElevation = if (palette.isDark || palette.isGlassMode) 0.dp else 6.dp,
            border = if (palette.isDark && !palette.isGlassMode) BorderStroke(1.dp, palette.cardStrokeBrush) else null,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .testTag("status_updates_category_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.statusUpdatesSheetTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = strings.statusUpdatesSheetSubtitle,
                            fontSize = 12.sp,
                            color = palette.textSecondary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.close,
                            tint = palette.textPrimary
                        )
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(
                        items = state.categories,
                        key = { _, item -> item.id }
                    ) { index, category ->
                        StatusCategoryBubble(
                            category = category,
                            mutedRingColor = palette.textSecondary.copy(alpha = 0.28f),
                            cardBg = palette.cardBackground,
                            textColor = palette.textPrimary,
                            badgeBg = palette.primary,
                            onCenterMeasured = { center ->
                                bubbleCenters[category.id] = center
                            },
                            onClick = {
                                activeAnchorCenter = bubbleCenters[category.id]
                                activeCategoryIndex = index
                            }
                        )
                    }
                }

                Surface(
                    color = palette.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.statusTapBubbleHint,
                        fontSize = 11.sp,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onMarkAllAnnouncementsRead()
                            state.markTodayViewed()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.statusMarkAllRead,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.8f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(strings.close, color = palette.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (activeCategoryIndex in state.categories.indices) {
        StatusStoryViewerDialog(
            categories = state.categories,
            initialCategoryIndex = activeCategoryIndex,
            anchorCenter = activeAnchorCenter,
            hasAppUpdateAvailable = hasAppUpdateAvailable,
            reducedMotion = reducedMotion,
            onMarkSlideViewed = state.markSlideViewed,
            onOpenNewsSheet = {
                onDismiss()
                onOpenNewsSheet()
            },
            onOpenAppUpdates = {
                onDismiss()
                onOpenAppUpdates()
            },
            onOpenTimetable = {
                onDismiss()
                onOpenTimetable()
            },
            onDismiss = {
                activeCategoryIndex = -1
            }
        )
    }
}

@Composable
private fun StatusCategoryBubble(
    category: StatusCategoryGroup,
    mutedRingColor: Color,
    cardBg: Color,
    textColor: Color,
    badgeBg: Color,
    onCenterMeasured: (Offset) -> Unit,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bubble_press_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(78.dp)
            .scale(pressScale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("status_bubble_${category.id}")
    ) {
        Box(
            modifier = Modifier
                .size(66.dp)
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInWindow()
                    onCenterMeasured(bounds.center)
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 3.2.dp.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(
                    width = size.width - strokePx,
                    height = size.height - strokePx
                )
                val count = category.slides.size.coerceAtLeast(1)
                if (count == 1) {
                    val isUnviewed = !category.slides.first().isViewed
                    if (isUnviewed) {
                        drawArc(
                            brush = Brush.sweepGradient(category.ringColors),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    } else {
                        drawArc(
                            color = mutedRingColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                } else {
                    val gapDegrees = if (count <= 5) 11f else 8f
                    val step = 360f / count
                    val sweep = (step - gapDegrees).coerceAtLeast(10f)
                    val activeBrush = Brush.linearGradient(category.ringColors)
                    category.slides.forEachIndexed { idx, slide ->
                        val start = -90f + idx * step + gapDegrees / 2f
                        if (!slide.isViewed) {
                            drawArc(
                                brush = activeBrush,
                                startAngle = start,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        } else {
                            drawArc(
                                color = mutedRingColor,
                                startAngle = start,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        if (!category.allViewed) {
                            Brush.linearGradient(category.ringColors)
                        } else {
                            Brush.linearGradient(listOf(cardBg, cardBg))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                val bubbleIconTint = if (!category.allViewed) {
                    AppThemeCatalog.pickOnColor(category.ringColors.first())
                } else {
                    category.ringColors.first()
                }
                Icon(
                    imageVector = category.icon,
                    contentDescription = category.label,
                    tint = bubbleIconTint,
                    modifier = Modifier.size(25.dp)
                )
            }

            if (category.unreadCount > 0) {
                val unreadBg = category.ringColors.first().takeIf { category.id == "urgent" } ?: badgeBg
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(unreadBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = category.unreadCount.coerceAtMost(9).toString(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppThemeCatalog.pickOnColor(unreadBg)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = category.label,
            fontSize = 11.sp,
            fontWeight = if (category.unreadCount > 0) FontWeight.Bold else FontWeight.Medium,
            color = if (category.unreadCount > 0) textColor else textColor.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StatusStoryViewerDialog(
    categories: List<StatusCategoryGroup>,
    initialCategoryIndex: Int,
    anchorCenter: Offset?,
    hasAppUpdateAvailable: Boolean,
    reducedMotion: Boolean,
    onMarkSlideViewed: (StatusSlide) -> Unit,
    onOpenNewsSheet: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    onOpenTimetable: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val scope = rememberCoroutineScope()
        val density = LocalDensity.current
        val dismissThresholdPx = with(density) { 130.dp.toPx() }
        val swipeHorizThresholdPx = with(density) { 75.dp.toPx() }

        var categoryIdx by remember {
            mutableIntStateOf(initialCategoryIndex.coerceIn(0, categories.lastIndex))
        }
        val currentCategory = categories[categoryIdx]

        var slideIdx by remember(categoryIdx) {
            mutableIntStateOf(
                currentCategory.slides.indexOfFirst { !it.isViewed }.let { if (it >= 0) it else 0 }
            )
        }
        val safeSlideIdx = slideIdx.coerceIn(0, currentCategory.slides.lastIndex)
        val currentSlide = currentCategory.slides[safeSlideIdx]

        var isPaused by remember { mutableStateOf(false) }
        var isClosing by remember { mutableStateOf(false) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        var dragOffsetX by remember { mutableFloatStateOf(0f) }

        val openProgress = remember { Animatable(0f) }
        val slideProgress = remember { Animatable(0f) }

        fun animateAndDismiss() {
            if (isClosing) return
            isClosing = true
            scope.launch {
                openProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 130 else 220,
                        easing = FastOutSlowInEasing
                    )
                )
                onDismiss()
            }
        }

        fun goNext() {
            if (safeSlideIdx < currentCategory.slides.lastIndex) {
                slideIdx = safeSlideIdx + 1
            } else if (categoryIdx < categories.lastIndex) {
                categoryIdx += 1
            } else {
                animateAndDismiss()
            }
        }

        fun goPrevious() {
            if (safeSlideIdx > 0) {
                slideIdx = safeSlideIdx - 1
            } else if (categoryIdx > 0) {
                val prevIdx = categoryIdx - 1
                categoryIdx = prevIdx
                slideIdx = categories[prevIdx].slides.lastIndex
            } else {
                scope.launch { slideProgress.snapTo(0f) }
            }
        }

        BackHandler(enabled = !isClosing) {
            animateAndDismiss()
        }

        LaunchedEffect(Unit) {
            openProgress.animateTo(
                targetValue = 1f,
                animationSpec = if (reducedMotion) {
                    tween(durationMillis = 150)
                } else {
                    spring(
                        dampingRatio = 0.84f,
                        stiffness = 380f
                    )
                }
            )
        }

        LaunchedEffect(currentCategory.id, currentSlide.id) {
            onMarkSlideViewed(currentSlide)
        }

        LaunchedEffect(categoryIdx, safeSlideIdx, isPaused, isClosing) {
            if (isClosing) return@LaunchedEffect
            slideProgress.snapTo(0f)
            val tickMs = 40L
            val step = tickMs.toFloat() / STORY_DURATION_MS.toFloat()
            while (isActive && slideProgress.value < 1f && !isClosing) {
                delay(tickMs)
                if (!isPaused && openProgress.value > 0.6f) {
                    val nextVal = (slideProgress.value + step).coerceAtMost(1f)
                    slideProgress.snapTo(nextVal)
                }
            }
            if (isActive && slideProgress.value >= 1f && !isPaused && !isClosing) {
                goNext()
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (0.94f * openProgress.value).coerceIn(0f, 1f)))
                .testTag("status_story_viewer")
        ) {
            val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            val originX = anchorCenter?.x?.let { (it / widthPx).coerceIn(0.08f, 0.92f) } ?: 0.5f
            val originY = anchorCenter?.y?.let { (it / heightPx).coerceIn(0.08f, 0.92f) } ?: 0.2f

            val p = openProgress.value.coerceIn(0f, 1f)
            val dragFactor = (1f - (dragOffsetY / (heightPx * 0.6f))).coerceIn(0.84f, 1f)
            val animatedScale = (0.18f + 0.82f * p) * dragFactor
            val animatedCorner = ((1f - p) * 56f + (dragOffsetY / dismissThresholdPx) * 28f).coerceAtLeast(0f).dp

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, dragOffsetY.roundToInt()) }
                    .graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                        alpha = p
                        transformOrigin = TransformOrigin(originX, originY)
                    }
                    .clip(RoundedCornerShape(animatedCorner))
                    .background(Brush.verticalGradient(currentCategory.backdropColors))
                    .pointerInput(categoryIdx, safeSlideIdx) {
                        detectTapGestures(
                            onPress = {
                                isPaused = true
                                try {
                                    awaitRelease()
                                } finally {
                                    isPaused = false
                                }
                            },
                            onTap = { tapOffset ->
                                if (tapOffset.x < size.width * 0.32f) {
                                    goPrevious()
                                } else {
                                    goNext()
                                }
                            }
                        )
                    }
                    .pointerInput(categoryIdx) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffsetY > dismissThresholdPx) {
                                    animateAndDismiss()
                                } else {
                                    scope.launch {
                                        val resetAnim = Animatable(dragOffsetY)
                                        resetAnim.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        ) {
                                            dragOffsetY = value
                                        }
                                    }
                                }
                            },
                            onDragCancel = { dragOffsetY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                val next = dragOffsetY + dragAmount
                                dragOffsetY = next.coerceAtLeast(0f)
                            }
                        )
                    }
                    .pointerInput(categoryIdx, categories.size) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                when {
                                    dragOffsetX < -swipeHorizThresholdPx && categoryIdx < categories.lastIndex -> {
                                        categoryIdx += 1
                                    }
                                    dragOffsetX > swipeHorizThresholdPx && categoryIdx > 0 -> {
                                        categoryIdx -= 1
                                    }
                                }
                                dragOffsetX = 0f
                            },
                            onDragCancel = { dragOffsetX = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                dragOffsetX += dragAmount
                            }
                        )
                    }
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .align(Alignment.Center)
                ) {
                    AnimatedVisibility(
                        visible = !isPaused,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(150))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                currentCategory.slides.forEachIndexed { idx, _ ->
                                    val barFill = when {
                                        idx < safeSlideIdx -> 1f
                                        idx == safeSlideIdx -> slideProgress.value
                                        else -> 0f
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color.White.copy(alpha = 0.28f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(barFill)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(Color.White)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(currentCategory.ringColors)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = currentCategory.icon,
                                        contentDescription = currentCategory.label,
                                        tint = AppThemeCatalog.pickOnColor(currentCategory.ringColors.first()),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentCategory.label,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${currentSlide.timestampLabel} • ${safeSlideIdx + 1}/${currentCategory.slides.size}",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }

                                IconButton(
                                    onClick = { animateAndDismiss() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("status_viewer_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = strings.close,
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(26.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    color = currentCategory.ringColors.first(),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = currentSlide.badgeText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = AppThemeCatalog.pickOnColor(currentCategory.ringColors.first()),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }

                                Text(
                                    text = currentSlide.title,
                                    fontSize = 23.sp,
                                    lineHeight = 29.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )

                                Text(
                                    text = currentSlide.body,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    color = Color.White.copy(alpha = 0.92f)
                                )

                                if (currentSlide.metaLine.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (currentSlide.isTodaySchedule) {
                                                Icons.Filled.MeetingRoom
                                            } else {
                                                Icons.Filled.Schedule
                                            },
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = currentSlide.metaLine,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }

                                if (currentSlide.secondaryMetaLine.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Person,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = currentSlide.secondaryMetaLine,
                                            fontSize = 13.sp,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = !isPaused,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(150))
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            when {
                                currentSlide.isAppUpdate && hasAppUpdateAvailable -> {
                                    Button(
                                        onClick = {
                                            animateAndDismiss()
                                            onOpenAppUpdates()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = currentCategory.backdropColors.first()
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Text(strings.openAppUpdatesBtn, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null
                                        )
                                    }
                                }
                                currentSlide.isTodaySchedule -> {
                                    Button(
                                        onClick = {
                                            animateAndDismiss()
                                            onOpenTimetable()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = currentCategory.backdropColors.first()
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Text(strings.viewFullTimetableBtn, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null
                                        )
                                    }
                                }
                                else -> {
                                    Button(
                                        onClick = {
                                            animateAndDismiss()
                                            onOpenNewsSheet()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White.copy(alpha = 0.18f),
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(strings.viewAllNewsBtn, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            Text(
                                text = strings.tapHoldSwipeHint,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.65f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun buildStatusCategories(
    announcements: List<AnnouncementEntity>,
    todayClasses: List<TimetableItem>,
    currentTimeStr: String,
    universityLabel: String,
    todayClassesViewed: Boolean,
    strings: AppStrings,
    palette: TimeThemePalette
): List<StatusCategoryGroup> {
    val locale = if (strings.languageCode == "sw") Locale("sw", "TZ") else Locale.getDefault()
    val dateFmt = SimpleDateFormat("EEE, d MMM • HH:mm", locale)
    fun formatTs(millis: Long): String = dateFmt.format(Date(millis))

    fun isUpdateNotice(ann: AnnouncementEntity): Boolean {
        val t = ann.title.lowercase()
        val id = ann.id.lowercase()
        val m = ann.message.lowercase()
        return id.startsWith("update_") ||
            t.contains("update") ||
            t.contains("v1.") ||
            m.contains("app updates")
    }

    val urgent = mutableListOf<AnnouncementEntity>()
    val updates = mutableListOf<AnnouncementEntity>()
    val universityNews = mutableListOf<AnnouncementEntity>()
    val generalNews = mutableListOf<AnnouncementEntity>()

    announcements.forEach { ann ->
        when {
            ann.priority.equals("URGENT", ignoreCase = true) -> urgent.add(ann)
            isUpdateNotice(ann) -> updates.add(ann)
            !ann.targetUniversity.equals("ALL", ignoreCase = true) ||
                !ann.targetStream.equals("ALL", ignoreCase = true) -> universityNews.add(ann)
            else -> generalNews.add(ann)
        }
    }

    fun AnnouncementEntity.toSlide(badge: String, isUpdate: Boolean = false): StatusSlide {
        val targetLabel = when {
            !targetStream.equals("ALL", true) -> strings.audienceStream(targetStream)
            !targetUniversity.equals("ALL", true) -> strings.audienceStream(targetUniversity)
            else -> strings.audienceAllStudents
        }
        return StatusSlide(
            id = "ann_$id",
            announcementId = id,
            badgeText = badge,
            title = title,
            body = message.ifBlank { title },
            metaLine = targetLabel,
            timestampLabel = formatTs(createdAtMillis),
            isViewed = isRead,
            isAppUpdate = isUpdate
        )
    }

    return buildList {
        if (urgent.isNotEmpty()) {
            add(
                StatusCategoryGroup(
                    id = "urgent",
                    label = strings.statusCategoryUrgent,
                    icon = Icons.Filled.Warning,
                    ringColors = listOf(Color(0xFFFF4757), Color(0xFFFF7F50)),
                    backdropColors = listOf(Color(0xFF8B1D24), Color(0xFF280F13)),
                    slides = urgent.map { it.toSlide(strings.urgentBadge) }
                )
            )
        }

        val themeBackdropDeep = lerp(palette.editorialSurfaceDeep, Color.Black, 0.20f)
        val updatesRing = listOf(palette.primary, palette.accentGlow)
        val updatesBackdrop = listOf(lerp(palette.editorialSurface, palette.primary, 0.28f), themeBackdropDeep)
        val universityRing = listOf(palette.secondary, palette.primary)
        val universityBackdrop = listOf(lerp(palette.editorialSurface, palette.secondary, 0.30f), themeBackdropDeep)
        val generalRing = listOf(lerp(palette.accentGlow, palette.primary, 0.35f), palette.secondary)
        val generalBackdrop = listOf(lerp(palette.editorialSurface, palette.accentGlow, 0.16f), themeBackdropDeep)
        val todayRing = listOf(palette.primary, lerp(palette.primary, palette.accentGlow, 0.50f))
        val todayBackdrop = listOf(palette.editorialSurface, palette.editorialSurfaceDeep)

        if (updates.isNotEmpty()) {
            add(
                StatusCategoryGroup(
                    id = "updates",
                    label = strings.statusCategoryAppUpdates,
                    icon = Icons.Filled.SystemUpdate,
                    ringColors = updatesRing,
                    backdropColors = updatesBackdrop,
                    slides = updates.map { it.toSlide(strings.appUpdatesBadgeUpdate, isUpdate = true) }
                )
            )
        }

        if (universityNews.isNotEmpty()) {
            val uniShort = universityLabel.ifBlank { "IFM" }
            add(
                StatusCategoryGroup(
                    id = "university",
                    label = strings.statusCategoryCampusNews(uniShort),
                    icon = Icons.Filled.School,
                    ringColors = universityRing,
                    backdropColors = universityBackdrop,
                    slides = universityNews.map { it.toSlide("$uniShort • ${strings.noticeBadge}") }
                )
            )
        }

        if (generalNews.isNotEmpty()) {
            add(
                StatusCategoryGroup(
                    id = "general",
                    label = strings.campusNewsTitle,
                    icon = Icons.Filled.Campaign,
                    ringColors = generalRing,
                    backdropColors = generalBackdrop,
                    slides = generalNews.map { it.toSlide(strings.noticeBadge) }
                )
            )
        }

        val todaySlides = if (todayClasses.isNotEmpty()) {
            todayClasses.take(8).map { session ->
                val stateLabel = when {
                    session.startTime <= currentTimeStr && currentTimeStr < session.endTime -> strings.statusInProgress
                    session.startTime > currentTimeStr -> strings.statusUpcoming
                    else -> strings.statusCompleted
                }
                val codePrefix = session.courseCode.takeIf {
                    it.isNotBlank() && !it.equals(session.courseName, ignoreCase = true)
                }?.let { "$it • " } ?: ""
                val venueText = session.room.takeIf { it.isNotBlank() }?.let { strings.roomPrefix(it) } ?: "TBA"
                StatusSlide(
                    id = "today_${session.id}_${session.startTime}",
                    announcementId = null,
                    badgeText = "$stateLabel • ${session.type.uppercase()}",
                    title = session.courseName,
                    body = "${codePrefix}${session.startTime} – ${session.endTime}",
                    metaLine = venueText,
                    secondaryMetaLine = if (session.lecturer.isNotBlank()) strings.lecturerPrefix(session.lecturer) else "",
                    timestampLabel = "${strings.today} • ${session.startTime}",
                    isViewed = todayClassesViewed,
                    isTodaySchedule = true
                )
            }
        } else {
            listOf(
                StatusSlide(
                    id = "today_free",
                    announcementId = null,
                    badgeText = strings.statusCategoryToday.uppercase(),
                    title = strings.statusNoClassesTodayTitle,
                    body = strings.statusNoClassesTodayBody,
                    metaLine = strings.offlineMode,
                    timestampLabel = strings.today,
                    isViewed = todayClassesViewed,
                    isTodaySchedule = true
                )
            )
        }

        add(
            StatusCategoryGroup(
                id = "today",
                label = strings.statusCategoryToday,
                icon = Icons.Filled.EventAvailable,
                ringColors = todayRing,
                backdropColors = todayBackdrop,
                slides = todaySlides
            )
        )
    }
}
