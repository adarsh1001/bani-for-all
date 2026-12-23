package app.baniforall.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import app.baniforall.data.ReaderSettings
import app.baniforall.data.db.SearchHit
import app.baniforall.ui.theme.GurmukhiSmallStyle
import kotlin.math.roundToInt

/**
 * Gurmukhi text size of search results and a bookmark folder's shabads, as a
 * fraction of the reader's default size (38): 24.7sp. They are lists to scan,
 * so smaller than the reader.
 */
const val RESULT_SIZE = 0.65f

/**
 * A shabad in a list: its line, left-aligned, then (if [showSource]) its
 * source and Ang. Search results and bookmark folders share it, so they
 * always look the same. Never follows the reader's settings: those belong to
 * the reader alone, so this is always [GurbaniLine]'s defaults, at [sizeFactor]
 * of the default size and, for search's Recent, its own [fontWeight]. Has
 * 16dp on each side.
 */
@Composable
fun HitText(
    hit: SearchHit,
    modifier: Modifier = Modifier,
    sizeFactor: Float = RESULT_SIZE,
    showSource: Boolean = true,
    fontWeight: Int = ReaderSettings.DEFAULT_WEIGHT,
) {
    Layout(
        content = {
            GurbaniLine(
                gurmukhi = hit.gurmukhi,
                translit = hit.translit,
                size = ReaderSettings.DEFAULT_SIZE * sizeFactor,
                fontWeight = fontWeight,
                centered = false,
            )
            if (showSource) {
                Text(
                    text = hit.sourceAndAng,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val line = measurables[0].measure(loose)
        val source = measurables.getOrNull(1)?.measure(loose)
        val baseline = line.lastBaseline()
        val sourceTop = baseline + sourceGap().roundToInt()
        val height = if (source == null) line.height else maxOf(line.height, sourceTop + source.height)
        layout(
            constraints.constrainWidth(maxOf(line.width, source?.width ?: 0)),
            constraints.constrainHeight(height),
        ) {
            // The line last, so a vowel sign below it is never covered.
            source?.place(0, sourceTop)
            line.place(0, 0)
        }
    }
}

/**
 * From a shabad's last baseline to its source's text box, in pixels: as in
 * home's Recent searches, where the space is the font's own descent at
 * [GurmukhiSmallStyle]'s size. Measured from the baseline because a line's own
 * space ([evenLines]) left too little, and less still at larger app text
 * sizes: Android enlarges the line height less than the small English text.
 */
private fun Density.sourceGap(): Float = GurmukhiSmallStyle.fontSize.toPx() * FONT_DESCENT
