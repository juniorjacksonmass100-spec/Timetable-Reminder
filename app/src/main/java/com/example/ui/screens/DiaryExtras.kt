package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DiaryEntryEntity
import com.example.media.LocalAttachmentRef
import com.example.media.LocalMediaStore
import com.example.media.ReminderMediaManager
import com.example.ui.theme.AppRadii
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DiaryTemplateHelper {
    fun label(template: String): String = when (template) {
        DiaryEntryEntity.TEMPLATE_MORNING -> "Morning"
        DiaryEntryEntity.TEMPLATE_EVENING -> "Evening"
        DiaryEntryEntity.TEMPLATE_STUDY -> "Study Review"
        else -> "Free Write"
    }

    fun scaffoldBody(template: String): String = when (template) {
        DiaryEntryEntity.TEMPLATE_MORNING ->
            "# Morning Intention\n- **Today's top focus:** \n- **What I'm looking forward to:** \n- **One kind thing I'll do:** "
        DiaryEntryEntity.TEMPLATE_EVENING ->
            "# Evening Reflection\n- **3 things I'm grateful for:** \n- **Best moment today:** \n- **Lesson learned:** "
        DiaryEntryEntity.TEMPLATE_STUDY ->
            "# Study Review\n- **Topics covered:** \n- **What clicked well:** \n- **Needs more revision:** "
        else -> ""
    }
}

fun diaryMoodAccentColor(mood: String): Color = when (mood) {
    DiaryEntryEntity.MOOD_GREAT -> Color(0xFF2E9E76)
    DiaryEntryEntity.MOOD_GOOD -> Color(0xFF4C8CD9)
    DiaryEntryEntity.MOOD_CALM -> Color(0xFF8B72CF)
    DiaryEntryEntity.MOOD_TIRED -> Color(0xFFD99536)
    DiaryEntryEntity.MOOD_STRESSED -> Color(0xFFD65A5A)
    else -> Color(0xFF8B72CF)
}

/**
 * Reusable compact Markdown-lite formatting toolbar shared between Diary and Notes editors.
 */
@Composable
fun MarkdownToolbarRow(
    tint: Color,
    borderColor: Color,
    chipBg: Color,
    onInsertSnippet: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = remember {
        listOf(
            "B" to "**bold**",
            "I" to "*italic*",
            "U" to "__underline__",
            "H" to "# Heading",
            "•" to "- Item",
            "“" to "> Quote",
            "</>" to "`code`"
        )
    }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(actions) { (label, snippet) ->
            Surface(
                color = chipBg,
                shape = RoundedCornerShape(AppRadii.xs),
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(AppRadii.xs))
                    .clickable { onInsertSnippet(snippet) }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontStyle = if (label == "I") androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                        textDecoration = if (label == "U") androidx.compose.ui.text.style.TextDecoration.Underline else androidx.compose.ui.text.style.TextDecoration.None,
                        color = tint
                    )
                }
            }
        }
    }
}

/**
 * Reusable horizontal photo preview strip showing decoded thumbnails + remove buttons.
 */
@Composable
fun LocalPhotoThumbnailStrip(
    paths: List<String>,
    borderColor: Color,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (paths.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(paths, key = { it }) { path ->
            var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(path) {
                bmp = withContext(Dispatchers.IO) {
                    ReminderMediaManager.loadAlarmPhotoBitmap(path, maxDimension = 360)
                }
            }
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(AppRadii.sm))
                    .background(borderColor.copy(alpha = 0.25f))
            ) {
                val img = bmp
                if (img != null) {
                    Image(
                        bitmap = img.asImageBitmap(),
                        contentDescription = "Attached photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = borderColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { onRemove(path) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove photo",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Reusable list of locally attached files with tap-to-open and remove actions.
 */
@Composable
fun LocalAttachmentsRow(
    attachments: List<LocalAttachmentRef>,
    containerColor: Color,
    borderColor: Color,
    textColor: Color,
    accentColor: Color,
    onRemove: ((LocalAttachmentRef) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (attachments.isEmpty()) return
    val context = LocalContext.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        attachments.forEach { ref ->
            Surface(
                color = containerColor,
                shape = RoundedCornerShape(AppRadii.xs),
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppRadii.xs))
                    .clickable { LocalMediaStore.openAttachmentExternally(context, ref) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = ref.displayName,
                        fontSize = 12.sp,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (onRemove != null) {
                        IconButton(onClick = { onRemove(ref) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove attachment",
                                tint = textColor.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Daylio-style month calendar card showing mood-colored dots for every day with diary entries.
 */
@Composable
fun DiaryMonthCalendarCard(
    entries: List<DiaryEntryEntity>,
    selectedDateKey: String?,
    sheetBg: Color,
    borderColor: Color,
    inkPrimary: Color,
    inkMuted: Color,
    accentColor: Color,
    onSelectDate: (String?) -> Unit,
    onCreateForDate: (String) -> Unit
) {
    var monthOffset by remember { mutableIntStateOf(0) }
    val cal = remember(monthOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val monthTitle = remember(cal.timeInMillis) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }
    val keyFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    // Monday = 0 .. Sunday = 6
    val firstDowOffset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7

    val moodByDay = remember(entries) {
        entries.groupBy { it.dateKey }.mapValues { (_, list) -> list.first().moodTag }
    }

    val cells = remember(year, month, daysInMonth, firstDowOffset) {
        buildList<Int?> {
            repeat(firstDowOffset) { add(null) }
            for (d in 1..daysInMonth) add(d)
            while (size % 7 != 0) add(null)
        }
    }

    Surface(
        color = sheetBg,
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(AppRadii.lg),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = { monthOffset -= 1 }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month", tint = inkPrimary)
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Serif),
                    fontWeight = FontWeight.Bold,
                    color = inkPrimary
                )
                IconButton(onClick = { monthOffset += 1 }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month", tint = inkPrimary)
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                    Text(
                        text = d,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = inkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            cells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        if (day == null) {
                            Spacer(modifier = Modifier.weight(1f).height(44.dp))
                        } else {
                            val dateCal = Calendar.getInstance().apply { set(year, month, day, 0, 0, 0) }
                            val key = keyFmt.format(dateCal.time)
                            val mood = moodByDay[key]
                            val isSelected = selectedDateKey == key
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) accentColor.copy(alpha = 0.2f) else Color.Transparent)
                                    .clickable {
                                        if (isSelected) onSelectDate(null)
                                        else if (mood != null) onSelectDate(key)
                                        else onCreateForDate(key)
                                    }
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = day.toString(),
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected || mood != null) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) accentColor else inkPrimary
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    if (mood != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(diaryMoodAccentColor(mood))
                                        )
                                    } else {
                                        Spacer(Modifier.height(6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (selectedDateKey != null) {
                TextButton(
                    onClick = { onSelectDate(null) },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Show all dates", fontSize = 11.sp, color = accentColor)
                }
            }
        }
    }
}

/**
 * Compact mood distribution & favourites insight card.
 */
@Composable
fun DiaryMoodStatsCard(
    entries: List<DiaryEntryEntity>,
    sheetBg: Color,
    borderColor: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    accentColor: Color
) {
    if (entries.isEmpty()) return
    val counts = remember(entries) {
        DiaryEntryEntity.ALL_MOODS.associateWith { mood -> entries.count { it.moodTag == mood } }
    }
    val total = entries.size.coerceAtLeast(1)
    val favCount = remember(entries) { entries.count { it.isFavorite } }

    Surface(
        color = sheetBg,
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(AppRadii.lg),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Mood Insights",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Serif),
                    fontWeight = FontWeight.Bold,
                    color = inkPrimary
                )
                Text(
                    text = "${entries.size} entries • $favCount ★",
                    fontSize = 11.sp,
                    color = inkSecondary
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(AppRadii.full))
                    .background(borderColor.copy(alpha = 0.4f))
            ) {
                DiaryEntryEntity.ALL_MOODS.forEach { mood ->
                    val c = counts[mood] ?: 0
                    if (c > 0) {
                        Box(
                            modifier = Modifier
                                .weight(c.toFloat() / total.toFloat())
                                .fillMaxHeight()
                                .background(diaryMoodAccentColor(mood))
                        )
                    }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(DiaryEntryEntity.ALL_MOODS) { mood ->
                    val c = counts[mood] ?: 0
                    if (c > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(diaryMoodAccentColor(mood))
                            )
                            Text(
                                text = "${moodEmoji(mood)} $c",
                                fontSize = 11.sp,
                                color = if (c > 0) inkPrimary else accentColor
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Surfaces a past memory ("On This Day" or an older favourite/entry) to encourage rediscovery.
 */
@Composable
fun DiaryOnThisDayCard(
    entries: List<DiaryEntryEntity>,
    todayKey: String,
    sheetBg: Color,
    borderColor: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    accentColor: Color,
    onOpenEntry: (DiaryEntryEntity) -> Unit
) {
    val memory = remember(entries, todayKey) {
        val monthDay = todayKey.drop(5) // MM-dd
        entries.firstOrNull { it.dateKey != todayKey && it.dateKey.endsWith(monthDay) }
            ?: entries.firstOrNull { it.dateKey != todayKey && it.isFavorite }
    } ?: return

    Surface(
        onClick = { onOpenEntry(memory) },
        color = sheetBg,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(AppRadii.lg),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (memory.dateKey.endsWith(todayKey.drop(5))) "On This Day • ${memory.dateKey}" else "Memory to Rediscover • ${memory.dateKey}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = memory.title.ifBlank { memory.body.lineSequence().firstOrNull().orEmpty() }.ifBlank { "Saved memory" },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic
                    ),
                    color = inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (memory.body.isNotBlank() && !memory.isPrivate) {
                    Text(
                        text = memory.body,
                        fontSize = 11.sp,
                        color = inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
