package app.baniforall.ui.track

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Rows a wheel shows: the chosen one in the middle and 2 either side. */
private const val VISIBLE_ROWS = 5

/**
 * A scroll wheel, like the iPhone's pickers (owner): [count] rows, the one in
 * the middle band is chosen. Flings snap to a row; tapping a row turns the
 * wheel to it. Rows fade and tilt away from the middle. [onSelected] is told
 * once the wheel comes to rest. Each row passing the middle ticks (haptic).
 *
 * Starts at [initial]; to start it again elsewhere (e.g. a new list of
 * lines), wrap it in key(...).
 */
@Composable
fun WheelPicker(
    count: Int,
    initial: Int,
    onSelected: (Int) -> Unit,
    rowHeight: Dp,
    modifier: Modifier = Modifier,
    row: @Composable (index: Int) -> Unit,
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial.coerceIn(0, (count - 1).coerceAtLeast(0)))
    val scope = rememberCoroutineScope()
    val currentOnSelected by rememberUpdatedState(onSelected)
    val centered by remember(state) { derivedStateOf { state.centeredIndex() } }

    // A fine tick each time a new row reaches the middle band, as iPhone
    // pickers do (Android's feedback for scroll wheels). Not for the row it
    // opens on.
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state) {
        snapshotFlow { state.centeredIndex() }
            .filter { it >= 0 }
            .distinctUntilChanged()
            .drop(1)
            .collect { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    }

    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress to state.centeredIndex() }
            .filter { (moving, index) -> !moving && index >= 0 }
            .map { it.second }
            .distinctUntilChanged()
            .collect { currentOnSelected(it) }
    }

    Box(modifier.height(rowHeight * VISIBLE_ROWS)) {
        // The middle band: what's in it is chosen.
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(rowHeight)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp)),
        )
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            // Room for 2 rows above the first row and below the last, so
            // every row can reach the middle.
            contentPadding = PaddingValues(vertical = rowHeight * (VISIBLE_ROWS / 2)),
            // Inside a bottom sheet: the wheel keeps its own scrolling, so
            // reaching its end doesn't drag the sheet down.
            modifier = Modifier.fillMaxWidth().nestedScroll(KeepScroll),
        ) {
            items(count) { index ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .graphicsLayer {
                            val distance = state.distanceFromCenter(index)
                            alpha = (1f - 0.38f * abs(distance)).coerceIn(0.15f, 1f)
                            rotationX = -distance * 18f
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = index != centered,
                        ) { scope.launch { state.animateScrollToItem(index) } },
                    contentAlignment = Alignment.CenterStart,
                ) { row(index) }
            }
        }
    }
}

/** The row whose middle is nearest the wheel's middle, or -1 before layout. */
private fun LazyListState.centeredIndex(): Int {
    val info = layoutInfo
    val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - middle) }?.index ?: -1
}

/** How far row [index] is from the middle, in rows (0 = in the band). */
private fun LazyListState.distanceFromCenter(index: Int): Float {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return VISIBLE_ROWS.toFloat()
    val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    return (item.offset + item.size / 2f - middle) / item.size
}

/** Takes whatever scroll or fling the wheel leaves over, so the sheet around it stays put. */
private val KeepScroll = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        available.copy(x = 0f)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        available.copy(x = 0f)
}
