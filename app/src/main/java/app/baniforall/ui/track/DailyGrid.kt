package app.baniforall.ui.track

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.baniforall.data.TrackRepository.Companion.DAYS_KEPT
import app.baniforall.data.user.DailyPaathEntity
import app.baniforall.ui.components.rainbowColor
import app.baniforall.ui.theme.isLightTheme
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.Locale
import java.time.format.TextStyle as DateTextStyle

/** Width of one day's column in the daily grid. */
private val DAY_WIDTH = 64.dp

/** Day columns on screen at once (today and the 2 days before); the rest scroll. */
private const val VISIBLE_DAYS = 3

/**
 * The daily paaths as a habit tracker's grid: titles on the left, then a
 * column per day, today first. Every row's days scroll together (one
 * [ScrollState]), the titles stay put.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DailyGrid(
    paaths: List<DailyPaathEntity>,
    ticks: Set<Pair<Long, Long>>,
    today: Long,
    onToggle: (paathId: Long, day: Long, done: Boolean) -> Unit,
    onMenu: (DailyPaathEntity) -> Unit,
) {
    val scroll = rememberScrollState()
    val days = remember(today) { (0 until DAYS_KEPT).map { LocalDate.ofEpochDay(today - it) } }
    val locale = Locale.getDefault()
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Spacer(Modifier.weight(1f))
            Row(Modifier.width(DAY_WIDTH * VISIBLE_DAYS).edgeFade(scroll).horizontalScroll(scroll)) {
                days.forEachIndexed { i, date ->
                    DayHeader(
                        dayOfMonth = date.dayOfMonth,
                        shortName = date.dayOfWeek.getDisplayName(DateTextStyle.SHORT, locale),
                        fullName = if (i == 0) "Today" else dayName(date, locale),
                        isToday = i == 0,
                        done = doneOn(paaths, ticks, date.toEpochDay()),
                        total = paaths.size,
                    )
                }
            }
        }
        paaths.forEach { paath ->
            val color = rainbowColor(paath.color)
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    paath.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, lineHeight = 26.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = color,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(onClick = { onMenu(paath) }, onLongClick = { onMenu(paath) })
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                )
                Row(Modifier.width(DAY_WIDTH * VISIBLE_DAYS).edgeFade(scroll).horizontalScroll(scroll)) {
                    days.forEachIndexed { i, date ->
                        val day = date.toEpochDay()
                        val done = (paath.id to day) in ticks
                        val name = if (i == 0) "today" else dayName(date, locale)
                        TickCell(
                            done = done,
                            color = color,
                            description = "${paath.title}, $name",
                            onToggle = { onToggle(paath.id, day, it) },
                        )
                    }
                }
            }
        }
    }
}

/** "Monday 14", for TalkBack. */
private fun dayName(date: LocalDate, locale: Locale): String =
    date.dayOfWeek.getDisplayName(DateTextStyle.FULL, locale) + " " + date.dayOfMonth

/** How many of [paaths] are ticked on [day]. */
internal fun doneOn(paaths: List<DailyPaathEntity>, ticks: Set<Pair<Long, Long>>, day: Long): Int =
    paaths.count { (it.id to day) in ticks }

/**
 * "Done" green: one fixed tone (like the folder colors, not the
 * wallpaper's), so a finished day always looks the same. Deeper in light
 * mode; the date on it is dark green in dark mode, white in light.
 */
@Composable
private fun doneGreen(): Pair<Color, Color> =
    if (isLightTheme()) Color(0xFF2E8B4E) to Color.White
    else Color(0xFF5CC27D) to Color(0xFF0E2A17)

/**
 * A day's column header (design C of "Daily paath: a day with everything
 * done" on the keypad canvas): its date in a thin ring that fills as the
 * day's paaths are ticked, and once every one is, a solid green circle with
 * the day's name in green, so a finished day shows at a glance.
 */
@Composable
internal fun DayHeader(dayOfMonth: Int, shortName: String, fullName: String, isToday: Boolean, done: Int, total: Int) {
    val complete = total > 0 && done == total
    val fraction by animateFloatAsState(if (total > 0) done.toFloat() / total else 0f, label = "day progress")
    val (green, onGreen) = doneGreen()
    val track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    val dateColor = when {
        complete -> onGreen
        isToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        Modifier
            .width(DAY_WIDTH)
            .padding(bottom = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = if (complete) "$fullName, all done" else "$fullName, $done of $total done"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(DAY_RING)
                .drawBehind {
                    if (complete) {
                        drawCircle(green)
                    } else {
                        val width = 3.dp.toPx()
                        val inset = width / 2
                        val arcSize = Size(size.width - width, size.height - width)
                        drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(width))
                        if (fraction > 0f) {
                            drawArc(
                                green, -90f, 360f * fraction, false, Offset(inset, inset), arcSize,
                                style = Stroke(width, cap = StrokeCap.Round),
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                dayOfMonth.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 22.sp),
                fontWeight = if (complete) FontWeight.Bold else FontWeight.SemiBold,
                color = dateColor,
            )
        }
        Text(
            shortName,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                complete -> green
                isToday -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** The ring around each day's date. */
private val DAY_RING = 40.dp

/** How wide the fade at an edge of the day columns is. */
private val EDGE_FADE = 28.dp

/**
 * Fades the day columns out at an edge that has more days beyond it (left
 * once scrolled from today, right until the oldest day), so it's clear they
 * scroll and which way. The fade grows in over the first [EDGE_FADE] of
 * scrolling. Goes before horizontalScroll, so the fade stays at the edges.
 */
private fun Modifier.edgeFade(scroll: ScrollState): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = EDGE_FADE.toPx()
        val left = (scroll.value / fade).coerceIn(0f, 1f)
        val right = ((scroll.maxValue - scroll.value) / fade).coerceIn(0f, 1f)
        if (left > 0f) {
            drawRect(
                Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 1f - left), Color.Black), startX = 0f, endX = fade),
                size = Size(fade, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
        if (right > 0f) {
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.Black, Color.Black.copy(alpha = 1f - right)),
                    startX = size.width - fade,
                    endX = size.width,
                ),
                topLeft = Offset(size.width - fade, 0f),
                size = Size(fade, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
    }

/**
 * One day of one paath: a tick in its color, or a dash. Tap to switch, with
 * a short tick you feel (no sound).
 */
@Composable
internal fun TickCell(done: Boolean, color: Color, description: String, onToggle: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier
            .width(DAY_WIDTH)
            .height(48.dp)
            .toggleable(
                value = done,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 24.dp),
                role = Role.Checkbox,
                onValueChange = {
                    // The counters' + and - click (VirtualKey), both ways: ticking
                    // and unticking feel like them (Dec 2026; were Segment ticks).
                    haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onToggle(it)
                },
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = color, modifier = Modifier.size(30.dp))
        } else {
            Box(
                Modifier
                    .size(width = 14.dp, height = 2.5.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(2.dp)),
            )
        }
    }
}
