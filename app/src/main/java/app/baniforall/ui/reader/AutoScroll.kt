package app.baniforall.ui.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalView
import app.baniforall.data.db.LineEntity
import kotlinx.coroutines.isActive

/*
 * Auto-scroll for banis (owner's spec, mockups "Banis: auto-scroll" on the
 * keypad canvas): a Play button left of Aa scrolls the page at the reading
 * speed set in the Aa sheet, and turns to Pause while it runs. Banis only
 * (Nitnem, More banis, Sukhmani Sahib), never shabads or Angs.
 *
 * - The page still works as usual: while a finger is on it (or a fling it
 *   started is running) auto-scroll waits, then carries on from there.
 * - Speed is in words a minute, turned into pixels from the lines on screen,
 *   so it holds at any text size, thickness or line spacing.
 * - It stops at the end (Sukhmani Sahib: the end of the ashtpadi; it never
 *   turns the page by itself, owner) and the button goes back to Play.
 * - The screen stays on while it runs, so the phone doesn't lock mid-paath.
 */

/** Play, or Pause in a tinted circle while scrolling. */
@Composable
internal fun AutoScrollButton(playing: Boolean, onToggle: () -> Unit) {
    if (playing) {
        FilledTonalIconButton(onClick = onToggle) {
            Icon(Icons.Default.Pause, contentDescription = "Pause scrolling")
        }
    } else {
        IconButton(onClick = onToggle) {
            Icon(Icons.Default.PlayArrow, contentDescription = "Scroll automatically")
        }
    }
}

/**
 * Scrolls [listState] while [playing], at [wordsPerMinute]. [lines] are the
 * list's first items (a footer may follow them). Calls [onFinished] at the end.
 */
@Composable
internal fun AutoScrollEffect(
    listState: LazyListState,
    lines: List<LineEntity>,
    playing: Boolean,
    wordsPerMinute: Float,
    onFinished: () -> Unit,
) {
    // Keep the screen on only while scrolling.
    val view = LocalView.current
    DisposableEffect(playing) {
        view.keepScreenOn = playing
        onDispose { view.keepScreenOn = false }
    }

    val words = remember(lines) { lines.map { wordCount(it.gurmukhi) } }
    val speed by rememberUpdatedState(wordsPerMinute)
    val finished by rememberUpdatedState(onFinished)
    LaunchedEffect(playing, listState, words) {
        if (!playing) return@LaunchedEffect
        var last = 0L
        while (isActive) {
            val now = withFrameNanos { it }
            val seconds = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.1f)
            last = now
            // The person is scrolling (a drag, or the fling after it): wait.
            if (listState.isScrollInProgress) continue
            if (!listState.canScrollForward) {
                finished()
                return@LaunchedEffect
            }
            val pxPerWord = pixelsPerWord(listState, words) ?: continue
            // dispatchRawDelta moves the list without taking its scroll lock, so a
            // touch always wins at once, and it doesn't count as the person's own
            // scrolling: the scroll handle stays hidden and the title bar stays.
            listState.dispatchRawDelta(speed / 60f * pxPerWord * seconds)
        }
    }
}

/** Height per word of the gurbani lines on screen, or null if none are. */
private fun pixelsPerWord(listState: LazyListState, words: List<Int>): Float? {
    var px = 0
    var count = 0
    for (item in listState.layoutInfo.visibleItemsInfo) {
        if (item.index >= words.size) continue // the footer
        px += item.size
        count += words[item.index]
    }
    return if (count == 0) null else px.toFloat() / count
}

/** Words in a line: runs of text with a Gurmukhi letter (not ॥, numbers or vishraam marks). */
internal fun wordCount(gurmukhi: String): Int =
    gurmukhi.split(' ').count { word -> word.any { it in 'ਅ'..'ਹ' || it in 'ਖ਼'..'ਫ਼' || it in 'ੲ'..'ੴ' } }
