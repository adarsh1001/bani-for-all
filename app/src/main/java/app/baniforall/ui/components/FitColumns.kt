package app.baniforall.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.unit.dp

/** One line of text a grid cell must fit on one line, in its style. */
data class CellText(val text: String, val style: TextStyle)

/**
 * A grid of [count] equal cells that never lets text overflow: it uses the
 * first of [columnChoices] (most columns first) at which every one of [texts]
 * fits inside a cell, after [cellPadding] on each side, in at most [maxLines]
 * lines without splitting a word. With large text (the app's text size times
 * the phone's font size) it falls back to fewer columns, down to one per row.
 * The whole grid switches together, so cells always line up.
 *
 * Why not "one line or fewer columns": that was too strict. A name a few dp
 * too long (Benti Chaupai Sahib on a 384dp-wide Galaxy S25+, at default size)
 * dropped the whole grid to one per row. Wrapping onto a second line is fine;
 * text spilling out, or a word broken in two, is not.
 *
 * Text is measured at its real size (LocalDensity carries both font sizes),
 * and re-measured whenever either changes.
 *
 * Rows are as tall as their tallest cell; give cells a minimum height, never
 * a fixed one, so taller text makes them grow.
 */
@Composable
fun FitColumnsGrid(
    count: Int,
    texts: List<CellText>,
    columnChoices: List<Int>,
    maxLines: Int,
    cellPadding: Dp,
    spacing: Dp,
    modifier: Modifier = Modifier,
    cell: @Composable (index: Int, modifier: Modifier) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // The widest single word: it must fit on a line of its own.
        val widestWord = texts.maxOfOrNull { t ->
            t.text.split(' ').maxOf { word -> measurer.measure(word, t.style, maxLines = 1, softWrap = false).size.width }
        } ?: 0
        val columns = columnChoices.firstOrNull { c ->
            val cellWidth = with(density) { ((maxWidth - spacing * (c - 1)) / c - cellPadding * 2).roundToPx() }
            cellWidth > 0 && widestWord <= cellWidth && texts.all { t ->
                measurer.measure(t.text, t.style, constraints = Constraints(maxWidth = cellWidth)).lineCount <= maxLines
            }
        } ?: 1
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            (0 until count).chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    row.forEach { i -> cell(i, Modifier.weight(1f).fillMaxHeight()) }
                    // Keep a short last row's cells the same width as the rest.
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
