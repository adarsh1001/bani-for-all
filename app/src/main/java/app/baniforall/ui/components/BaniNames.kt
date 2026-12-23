package app.baniforall.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * A bani's Gurmukhi name over its English one, [NAMES_GAP] apart: from the
 * bottom of the Gurmukhi letters (their baseline) to the top of the English
 * capitals. Measured between the letters themselves, as the fonts' own line
 * boxes leave uneven empty space (a plain Column left about 16dp).
 * [englishSize] is the English text's size, for the height of its capitals.
 */
@Composable
fun BaniNames(
    englishSize: TextUnit,
    modifier: Modifier = Modifier,
    gurmukhi: @Composable () -> Unit,
    english: @Composable () -> Unit,
) {
    Layout(contents = listOf(gurmukhi, english), modifier = modifier) { (top, bottom), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val name = top.first().measure(loose)
        val under = bottom.first().measure(loose)
        val nameBaseline = name.lastBaseline()
        val underBaseline = under[FirstBaseline].let { if (it == AlignmentLine.Unspecified) 0 else it }
        val apart = (NAMES_GAP.toPx() + englishSize.toPx() * CAP_HEIGHT).roundToInt()
        val y = nameBaseline + apart - underBaseline
        layout(
            maxOf(name.width, under.width, constraints.minWidth),
            maxOf(name.height, y + under.height, constraints.minHeight),
        ) {
            // The name last, so a vowel sign below it is never covered.
            under.place(0, y)
            name.place(0, 0)
        }
    }
}

/** Our choice (12dp in 1.9.5 was a little tight): vowel signs below the letters still fit (ਤ੍ਵ, the deepest name, needs 7dp). */
internal val NAMES_GAP = 14.dp

/** Height of Roboto's capitals, as a fraction of the text size. */
internal const val CAP_HEIGHT = 0.711f

/** The last baseline of what was measured, or its bottom if it has none. */
internal fun Placeable.lastBaseline(): Int = this[LastBaseline].let { if (it == AlignmentLine.Unspecified) height else it }
