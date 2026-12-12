package app.baniforall.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Sizes (owner-approved mockup "3a", without the bubble). The handle is a pill
// at the right edge: slim while the page scrolls, wider and in the accent color
// while held. The touch area is much wider than the pill, so it's easy to grab.
private val THUMB_SLOT_HEIGHT = 64.dp // the touch area's height; the pill is centered in it
private val TOUCH_WIDTH = 32.dp
private val SCROLL_WIDTH = 6.dp
private val SCROLL_HEIGHT = 56.dp
private val DRAG_WIDTH = 10.dp
private val DRAG_HEIGHT = 64.dp
private val EDGE_GAP = 4.dp // between the pill and the screen edge (while scrolling)
private val TRACK_INSET = 8.dp // the handle stops this far from the top and bottom

/** How long the handle stays after scrolling stops. Never hides while held. */
private const val HIDE_DELAY_MS = 1500L

/**
 * A draggable scroll handle for the reader's [listState], drawn over the list.
 * Place it to fill the list's area minus the bars, e.g. with the Scaffold's
 * padding. It appears only when the person scrolls (not when the page jumps to a
 * line by itself), and can only be grabbed while it shows, so edge swipes and
 * Back work as usual when it's hidden. Dragging it maps the whole text onto its
 * track: the bottom of the track is the last line, however long the bani.
 */
@Composable
fun ReaderScrollbar(listState: LazyListState, modifier: Modifier = Modifier) {
    val canScroll by remember { derivedStateOf { listState.canScrollForward || listState.canScrollBackward } }
    if (!canScroll) return // fits on one screen: nothing to scroll

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val listDragged by listState.interactionSource.collectIsDraggedAsState()
    val scrolling = listState.isScrollInProgress

    // Shown by the person's own scrolling (a finger drag on the text, the fling
    // after it, or holding the handle); hidden HIDE_DELAY_MS after it stops.
    // A scroll the app makes by itself (opening at a search result) doesn't show it.
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(listDragged, scrolling, dragging) {
        when {
            dragging || listDragged -> visible = true
            scrolling -> Unit // a fling: stay as we are
            else -> {
                delay(HIDE_DELAY_MS)
                visible = false
            }
        }
    }

    val scrollFraction by remember { derivedStateOf { listState.scrollFraction() } }
    val scope = rememberCoroutineScope()
    var scrollJob by remember { mutableStateOf<Job?>(null) }

    BoxWithConstraints(modifier.padding(vertical = TRACK_INSET)) {
        val density = LocalDensity.current
        val slotPx = with(density) { THUMB_SLOT_HEIGHT.toPx() }
        val travelPx = (constraints.maxHeight - slotPx).coerceAtLeast(1f)
        // While held, the handle follows the finger exactly; otherwise the list.
        val fraction = if (dragging) dragFraction else scrollFraction

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, (fraction * travelPx).roundToInt()) },
        ) {
            Box(
                Modifier
                    .size(TOUCH_WIDTH, THUMB_SLOT_HEIGHT)
                    // Keep Android's back gesture off the handle while it shows.
                    .systemGestureExclusion()
                    .pointerInput(listState, travelPx) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragFraction = listState.scrollFraction()
                                dragging = true
                            },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                        ) { change, dragAmount ->
                            change.consume()
                            dragFraction = (dragFraction + dragAmount / travelPx).coerceIn(0f, 1f)
                            val target = dragFraction
                            // Only the latest position matters: drop a jump still running.
                            scrollJob?.cancel()
                            scrollJob = scope.launch { listState.scrollToFraction(target) }
                        }
                    },
            ) {
                Thumb(dragging, Modifier.align(Alignment.CenterEnd))
            }
        }
    }
}

/** The visible pill: slim and quiet while scrolling, wider and accent-colored while held. */
@Composable
private fun Thumb(dragging: Boolean, modifier: Modifier) {
    val width by animateDpAsState(if (dragging) DRAG_WIDTH else SCROLL_WIDTH, label = "thumb width")
    val height by animateDpAsState(if (dragging) DRAG_HEIGHT else SCROLL_HEIGHT, label = "thumb height")
    val color by animateColorAsState(
        if (dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
        label = "thumb color",
    )
    // The wider pill grows toward the text, keeping its right side near the edge.
    val gap = EDGE_GAP - (width - SCROLL_WIDTH) / 4
    Box(
        modifier
            .padding(end = gap)
            .size(width, height)
            .background(color, CircleShape),
    )
}

/**
 * How far through the list the reader is, 0 (top) to 1 (end). Lines differ in
 * height and only the ones on screen are measured, so the total height is
 * estimated from their average. The ends are exact.
 */
private fun LazyListState.scrollFraction(): Float {
    if (!canScrollBackward) return 0f
    if (!canScrollForward) return 1f
    val info = layoutInfo
    val visible = info.visibleItemsInfo
    if (visible.isEmpty()) return 0f
    val average = visible.sumOf { it.size }.toFloat() / visible.size
    val viewport = info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding
    val scrollable = info.totalItemsCount * average - viewport
    if (scrollable <= 0f) return 0f
    val scrolled = firstVisibleItemIndex * average + firstVisibleItemScrollOffset
    return (scrolled / scrollable).coerceIn(0f, 1f)
}

/** Jumps to [fraction] of the way through the list, the inverse of [scrollFraction]. */
private suspend fun LazyListState.scrollToFraction(fraction: Float) {
    val info = layoutInfo
    val total = info.totalItemsCount
    if (total == 0) return
    when {
        fraction <= 0f -> scrollToItem(0)
        // The list stops at its end, so asking for the last line shows the end.
        fraction >= 1f -> scrollToItem(total - 1)
        else -> {
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) return
            val average = visible.sumOf { it.size }.toFloat() / visible.size
            val viewport = info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding
            val target = (fraction * (total * average - viewport)).coerceAtLeast(0f)
            val index = (target / average).toInt().coerceIn(0, total - 1)
            scrollToItem(index, (target - index * average).roundToInt())
        }
    }
}
