package app.baniforall.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import app.baniforall.ui.theme.DEFAULT_GURMUKHI_WEIGHT
import app.baniforall.ui.theme.gurmukhiFont
import kotlin.math.roundToInt

/**
 * [style] in Sant Lipi, with its size and [weight] nudged by [sharpText] so
 * the letters join cleanly. Use it for every Gurmukhi text of more than one
 * letter (names, titles, lists); [GurbaniLine] does the same for gurbani.
 *
 * Call it where the text is drawn: a sheet has its own density, so a style
 * made outside one isn't sharp inside it. [density] is the one the text will
 * be drawn with; only a text field needs another than [drawnDensity].
 */
@Composable
fun sharpGurmukhi(
    style: TextStyle,
    weight: Int = DEFAULT_GURMUKHI_WEIGHT,
    density: Density = drawnDensity(),
): TextStyle {
    return remember(style, weight, density) {
        with(density) {
            val sharp = sharpText(style.fontSize.toPx(), weight)
            style.copy(
                fontFamily = gurmukhiFont(sharp.weight),
                fontWeight = FontWeight(sharp.weight),
                fontSize = sharp.sizePx.toSp(),
            )
        }
    }
}

/**
 * The density Text really turns sp into pixels with. Layout keeps only the
 * two numbers of [LocalDensity], not [AppTextScale]'s own conversion, and
 * converts with Android's font scaling, which enlarges big text less. Whole
 * pixels must be worked out with this one, or at Medium and Large they're
 * right for a size that's never drawn. (Text fields do use [LocalDensity].)
 */
@Composable
internal fun drawnDensity(): Density {
    val current = LocalDensity.current
    return remember(current) { Density(current.density, current.fontScale) }
}

/** A text size in pixels and a font weight, as [sharpText] adjusts them. */
internal data class SharpText(val sizePx: Float, val weight: Int)

/**
 * Nudges a Sant Lipi size and weight so the line along the top of the letters
 * (the shirorekha) starts and ends on whole pixels.
 *
 * The letters overlap where that line joins. If its edge falls partway through
 * a row of pixels, each letter paints that row half-transparent, and where two
 * overlap it's painted twice: a brighter bump at every join, along the edge
 * (seen in 1.8.2). With the edges on whole pixels there's nothing to paint
 * twice. The font has no hinting, which would otherwise do this for us.
 *
 * The line's top moves by half a pixel at most (the size changes by about 1%)
 * and so does its thickness, through the font's own weight.
 */
internal fun sharpText(sizePx: Float, weight: Int): SharpText {
    if (sizePx <= 0f) return SharpText(sizePx, weight)
    val topPx = (sizePx * lineTop(weight)).roundToInt().coerceAtLeast(1)
    val thicknessPx = (sizePx * (lineTop(weight) - lineBottom(weight))).roundToInt().coerceAtLeast(1)
    // Where the font has no weight that thick (or thin), the pixel next to it.
    val sharpWeight = listOf(thicknessPx, thicknessPx - 1, thicknessPx + 1)
        .filter { it in 1 until topPx }
        .map { weightFor(topPx, it) }
        .firstOrNull { it in MIN_FONT_WEIGHT..MAX_FONT_WEIGHT }
        ?: weight
    return SharpText(topPx / lineTop(sharpWeight), sharpWeight)
}

/**
 * The weight whose line is [thicknessPx] thick when its top is at [topPx]:
 * lineBottom(w) / lineTop(w) = ratio, solved for w.
 */
private fun weightFor(topPx: Int, thicknessPx: Int): Int {
    val ratio = (topPx - thicknessPx).toFloat() / topPx
    return ((BOTTOM_AT_0 - ratio * TOP_AT_0) / (ratio * TOP_PER_WEIGHT - BOTTOM_PER_WEIGHT)).roundToInt()
}

/** Height of the shirorekha's top edge above the baseline, as a fraction of the text size. */
internal fun lineTop(weight: Int): Float = TOP_AT_0 + TOP_PER_WEIGHT * weight

/** Height of its bottom edge. */
internal fun lineBottom(weight: Int): Float = BOTTOM_AT_0 + BOTTOM_PER_WEIGHT * weight

// Measured from sant_lipi.ttf's outlines: the top edge is at 577 units of 1000
// at weight 100 and 597 at 900, the bottom edge at 539 and 494, straight lines
// in between. Measure again if the font changes.
private const val TOP_PER_WEIGHT = 0.020f / 800
private const val TOP_AT_0 = 0.577f - 100 * TOP_PER_WEIGHT
private const val BOTTOM_PER_WEIGHT = -0.045f / 800
private const val BOTTOM_AT_0 = 0.539f - 100 * BOTTOM_PER_WEIGHT
private const val MIN_FONT_WEIGHT = 100
private const val MAX_FONT_WEIGHT = 900
