package app.baniforall.ui.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/**
 * How far the text must be pulled down before a hidden title bar starts to
 * come back. Material's own behavior brings it back on any downward movement,
 * so the small slip of a finger landing to stop a scroll (or starting one)
 * showed the bottom edges of the back arrow, Play and Aa for a moment, before
 * the bar snapped hidden again.
 */
val REVEAL_PULL: Dp = 24.dp

/**
 * The reader's scroll behavior's connection, with a hidden bar held in place
 * until the text has been pulled down by [REVEAL_PULL] in one go. The text
 * itself scrolls as usual meanwhile. Everything else (hiding, a bar already
 * partly shown, settling at the end) is Material's own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberRevealAfterPull(behavior: TopAppBarScrollBehavior): NestedScrollConnection {
    val threshold = with(LocalDensity.current) { REVEAL_PULL.toPx() }
    return remember(behavior, threshold) {
        RevealAfterPull(behavior.nestedScrollConnection, behavior.state, threshold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
internal class RevealAfterPull(
    private val inner: NestedScrollConnection,
    private val state: TopAppBarState,
    private val threshold: Float,
) : NestedScrollConnection {
    /** How far the text has been pulled down since the bar was hidden or the pull last turned. */
    private var pulled = 0f

    private val hidden get() = state.heightOffsetLimit != 0f && state.heightOffset <= state.heightOffsetLimit

    /** Whether this downward delta should leave the hidden bar alone. */
    private fun holding(y: Float) = y > 0f && hidden && pulled < threshold

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y < 0f) pulled = 0f
        if (holding(available.y)) {
            pulled += available.y
            // Still short: the text scrolls, the bar stays hidden.
            if (pulled < threshold) return Offset.Zero
        }
        return inner.onPreScroll(available, source)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed.y > 0f && hidden && pulled < threshold) {
            // Material would move the bar by what the text scrolled; we only
            // keep its count of how far the text has moved.
            state.contentOffset += consumed.y
            return Offset.Zero
        }
        return inner.onPostScroll(consumed, available, source)
    }

    override suspend fun onPreFling(available: Velocity): Velocity = inner.onPreFling(available)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        // The finger has lifted: the next touch starts a new pull.
        pulled = 0f
        return inner.onPostFling(consumed, available)
    }
}

/**
 * The reader's title bar color: the plain one at the very top of the text,
 * the scrolled one as soon as any text has gone under the bar. Hidden, the
 * bar leaves this color as a band over the notch.
 *
 * Material picks it from its own running count of how far the text has
 * scrolled, and resets that count to 0 when a finger stops a scroll mid-page,
 * so the band sometimes vanished into the page color. We read where the list
 * really is instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun readerBarColor(listState: LazyListState): Color {
    val scrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val defaults = TopAppBarDefaults.topAppBarColors()
    return if (scrolled) defaults.scrolledContainerColor else defaults.containerColor
}
