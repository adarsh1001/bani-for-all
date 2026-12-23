package app.baniforall.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import kotlin.math.ceil
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.baniforall.data.ReaderSettings
import app.baniforall.data.db.SearchHit
import app.baniforall.data.TextColor
import app.baniforall.ui.theme.BaniTheme
import app.baniforall.ui.theme.GurbaniTextStyle
import app.baniforall.ui.theme.GurmukhiSmallStyle
import app.baniforall.ui.theme.isLightTheme
import app.baniforall.ui.theme.gurmukhiFont

/**
 * Gurmukhi text size of search results and a bookmark folder's shabads, as a
 * fraction of the reader's default size (38): 24.7sp. They are lists to scan,
 * so smaller than the reader.
 */
const val RESULT_SIZE = 0.65f

/**
 * A translation's text size as a fraction of the gurbani's (our spec, Dec
 * 2026): it follows the reader's text size, always smaller. Its weight and
 * line height are fixed: the thickness and spacing settings are for gurbani.
 */
const val TRANSLATION_SIZE = 0.7f

/** Line height of a translation, as a multiple of its size (1.5 until 1.6.1: a little loose). */
private const val TRANSLATION_LINE_HEIGHT = 1.35f

/** Shabad OS's mark where a teeka moves on to introduce what follows; shown as a line break (display only). */
private const val TEEKA_BREAK = '☬'

/**
 * One line of gurbani with its transliteration underneath.
 *
 * Vishraams (pauses) are stored as a mark after a word: ";" heavy, "," medium,
 * "." light. We never show the mark itself. With [vishraamColors] on, the word
 * before it is colored instead: the wallpaper's primary hue for heavy pauses,
 * its tertiary hue for lighter ones (see [vishraamColor]).
 * The rest of the text is in the [textColor] the reader picked.
 *
 * [translation], if any, shows under the line in full, smaller and in a
 * faded color, so the gurbani stands out at a glance.
 */
@Composable
fun GurbaniLine(
    gurmukhi: String,
    translit: String?,
    modifier: Modifier = Modifier,
    size: Float = ReaderSettings.DEFAULT_SIZE,
    vishraamColors: Boolean = ReaderSettings.DEFAULT_VISHRAAM_COLORS,
    fontWeight: Int = ReaderSettings.DEFAULT_WEIGHT,
    lineSpacing: Float = ReaderSettings.DEFAULT_LINE_SPACING,
    textColor: TextColor = TextColor.STANDARD,
    centered: Boolean = true,
    highlighted: Boolean = false,
    translation: String? = null,
) {
    val heavy = vishraamColor(heavy = true)
    val light = vishraamColor(heavy = false)
    val text = remember(gurmukhi, vishraamColors, heavy, light) {
        val display = keepMarkersTogether(gurmukhi)
        if (vishraamColors) withVishraamColors(display, heavy, light) else AnnotatedString(withoutVishraams(display))
    }
    val align = if (centered) TextAlign.Center else TextAlign.Start
    val density = LocalDensity.current
    val sharp = remember(size, fontWeight, density) { sharpText(with(density) { size.sp.toPx() }, fontWeight) }

    Column(
        modifier
            .fillMaxWidth()
            .then(if (highlighted) Modifier.highlight(MaterialTheme.colorScheme.secondaryContainer, sharp.sizePx) else Modifier)
            // No vertical padding: the space between lines comes only from line
            // height (see below), so the gap after a line ending in ॥ is exactly
            // the same as the gap inside a wrapped line.
            .padding(horizontal = 16.dp),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Text(
            text = text,
            style = GurbaniTextStyle.copy(
                // A hair off the size and thickness picked, see [sharpText].
                fontFamily = gurmukhiFont(sharp.weight),
                fontWeight = FontWeight(sharp.weight),
                fontSize = with(density) { sharp.sizePx.toSp() },
                // Line height is plain text layout: works the same for any font.
                lineHeight = (size * lineSpacing).sp,
                // Each line centered in its line height, none trimmed; the block's
                // own edges are set by [evenLines], so the gap between separate
                // gurbani lines is exactly the gap inside a wrapped one.
                lineHeightStyle = EVEN_LINES,
            ),
            color = textColor.color(),
            textAlign = align,
            modifier = Modifier.evenLines(sharp.sizePx, size * lineSpacing),
        )
        if (!translit.isNullOrBlank()) {
            val translitSize = size * 0.6f
            Text(
                text = translit,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = translitSize.sp,
                    lineHeight = (translitSize * 1.4f).sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = align,
            )
        }
        if (!translation.isNullOrBlank()) {
            val translationSize = size * TRANSLATION_SIZE
            val sharpTranslation = remember(translationSize, density) {
                sharpText(with(density) { translationSize.sp.toPx() }, TRANSLATION_WEIGHT)
            }
            Text(
                text = remember(translation) { translationText(translation) },
                style = TextStyle(
                    fontFamily = gurmukhiFont(sharpTranslation.weight),
                    fontWeight = FontWeight(sharpTranslation.weight),
                    fontSize = with(density) { sharpTranslation.sizePx.toSp() },
                    lineHeight = (translationSize * TRANSLATION_LINE_HEIGHT).sp,
                    lineHeightStyle = EVEN_LINES,
                ),
                // Drawn solid, then faded as a whole (an offscreen layer): Sant
                // Lipi's letters overlap where their top lines join, and a
                // see-through color painted letter by letter doubles up there,
                // showing a faint bright seam at every join (seen in 1.8.1).
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = align,
                // Close under its own line; the usual gap before the next one.
                // The layer is inside evenLines, on the text's full height, so
                // tall marks aren't clipped by it.
                modifier = Modifier
                    .padding(top = 2.dp, bottom = 12.dp)
                    .evenLines(sharpTranslation.sizePx, translationSize * TRANSLATION_LINE_HEIGHT)
                    .graphicsLayer { alpha = TRANSLATION_ALPHA },
            )
        }
    }
}

/**
 * Sant Lipi's ascent and descent (its hhea table), as fractions of the font
 * size: 1.13 + 0.532, so the font asks for 1.66x its size per line. Taller
 * than Noto's 1.30x, because its marks reach above and below the letters.
 */
private const val FONT_ASCENT = 1.130f
private const val FONT_DESCENT = 0.532f

private val EVEN_LINES = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None)

/**
 * Sizes a block of Gurmukhi text ([fontSizePx], [lineHeight] in sp) by its
 * baselines: one line height per line, each baseline where Compose puts it
 * when it centers a line in its line height. So separate lines sit exactly as
 * far apart as the lines of a wrapped one (our rule since 0.1.x).
 *
 * Needed because when a line height is shorter than the font asks for (Sant
 * Lipi wants 1.66x; the default spacing is 1.3x), Compose adds padding above
 * the first line and below the last one so tall marks aren't cut off, but not
 * between wrapped lines, which spread separate lines further apart (seen in
 * 1.8.0). Marks may reach a little into the next line's space, exactly as
 * they do inside a wrapped line. Display only.
 */
private fun Modifier.evenLines(fontSizePx: Float, lineHeight: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val first = placeable[FirstBaseline]
    val last = placeable[LastBaseline]
    if (first == AlignmentLine.Unspecified || last == AlignmentLine.Unspecified) {
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    // Compose rounds a line height up to whole pixels.
    val line = ceil(lineHeight.sp.toPx())
    val above = (line - (FONT_ASCENT + FONT_DESCENT) * fontSizePx) / 2 + FONT_ASCENT * fontSizePx
    val top = (first - above).roundToInt()
    val height = constraints.constrainHeight((last - first + line).roundToInt())
    layout(placeable.width, height) { placeable.place(0, -top) }
}

/**
 * How much of a line's own space its highlight leaves out at the bottom, as a
 * fraction of the font size. Centering goes by the font's metrics, but the
 * letters sit a little high in that space: over SGGS's lines, the tallest mark
 * ends on average 0.15x the size from the top edge and the lowest one 0.25x
 * from the bottom. So a highlight filling it hugged the next line. Without
 * the difference, its edges are as far from its own text (0.15x) and from the
 * lines around it (0.25x) above as below. (At spacing 1.4; at any other both
 * change alike, so the difference stays 0.1x.) The top edge was right as it was.
 */
private const val HIGHLIGHT_TRIM = 0.1f

/** [HIGHLIGHT_TRIM] in whole pixels, so the highlight's edge stays sharp. */
internal fun highlightTrimPx(fontSizePx: Float): Int = (fontSizePx * HIGHLIGHT_TRIM).roundToInt()

/** The highlight behind a line. Only the color ends early: the text and the gaps between lines stay put. */
private fun Modifier.highlight(color: Color, fontSizePx: Float): Modifier = drawBehind {
    drawRect(color, size = Size(size.width, size.height - highlightTrimPx(fontSizePx)))
}

/** A translation's font weight: regular, whatever the gurbani's thickness. */
private const val TRANSLATION_WEIGHT = 400

/** How faded a translation is (of onSurfaceVariant): clearly apart from the gurbani. */
private const val TRANSLATION_ALPHA = 0.78f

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
        val baseline = line[LastBaseline].let { if (it == AlignmentLine.Unspecified) line.height else it }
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

/**
 * A vishraam's color: a step of the wallpaper's own tonal palette (Android
 * 12+), primary for heavy pauses, tertiary for lighter ones. Not Material's
 * primary and tertiary roles: in dark mode those are tone 80, close to the
 * text's 90 and washed out, so colored words barely showed, least of all in
 * Tinted text (the primary hue at 90). We take tone 70 in dark mode (darker
 * than the text, more colorful, still bright on the background) and tone 50
 * in light mode (text is 10; the roles are 40). Still follows the wallpaper.
 */
@Composable
internal fun vishraamColor(heavy: Boolean): Color = colorResource(
    if (isLightTheme()) {
        if (heavy) android.R.color.system_accent1_500 else android.R.color.system_accent3_500
    } else {
        if (heavy) android.R.color.system_accent1_300 else android.R.color.system_accent3_300
    }
)

/** Removes vishraam marks and colors the word before each one. */
fun withVishraamColors(line: String, heavy: Color, light: Color): AnnotatedString = buildAnnotatedString {
    line.split(' ').forEachIndexed { index, word ->
        if (index > 0) append(' ')
        when (word.lastOrNull()) {
            ';' -> withStyle(SpanStyle(color = heavy)) { append(word.dropLast(1)) }
            ',', '.' -> withStyle(SpanStyle(color = light)) { append(word.dropLast(1)) }
            else -> append(word)
        }
    }
}

/** U+2060 WORD JOINER: invisible, takes no space, and forbids a line break where it sits. */
private const val WORD_JOINER = '\u2060'
private const val DOUBLE_DANDA = '\u0965' // ॥

private fun isGurmukhiDigit(c: Char) = c in '\u0A66'..'\u0A6F' // ੦-੯

/**
 * Keeps verse-number markers whole when a line wraps: ॥੪॥੨॥ at any depth, and
 * Dasam Granth's chapter endings like ॥੧॥੪੮॥ਅਫਜੂੰ॥. Android may break a line
 * after any ॥, which could leave "॥" at the end of one line and "੨॥" on the
 * next. So an invisible word joiner goes after each ॥ that continues a marker:
 * one followed by a digit, or one that closes a number and is followed directly
 * by letters (no space). A lone ॥ (followed by a space or the end of the line)
 * and a ॥ between plain words are left alone, so they still wrap as before.
 *
 * Display only: the stored gurbani is never changed. A marker wider than the
 * whole line still breaks; Android has no other choice.
 */
fun keepMarkersTogether(line: String): String {
    if (DOUBLE_DANDA !in line) return line
    val out = StringBuilder(line.length + 8)
    for (i in line.indices) {
        val ch = line[i]
        out.append(ch)
        if (ch != DOUBLE_DANDA || i + 1 >= line.length) continue
        val next = line[i + 1]
        val closesNumber = i > 0 && isGurmukhiDigit(line[i - 1])
        if (isGurmukhiDigit(next) || (closesNumber && !next.isWhitespace())) out.append(WORD_JOINER)
    }
    return out.toString()
}

/**
 * A translation as shown (display only, the file is never changed): each
 * [TEEKA_BREAK] a line break, and verse numbers kept whole as in gurbani
 * ([keepMarkersTogether]). In the Faridkot Teeka the number is stuck to the
 * last word ("ਹੈ॥੨੧॥"), so the word moves with it.
 */
internal fun translationText(text: String): String = keepMarkersTogether(text.replace(TEEKA_BREAK, '\n').trim())

/** Removes vishraam marks, leaving plain text. */
fun withoutVishraams(line: String): String =
    line.split(' ').joinToString(" ") { word ->
        if (word.lastOrNull() in setOf(';', ',', '.')) word.dropLast(1) else word
    }

// A @Preview renders in Android Studio's design pane without running the app.
// Open this file in Android Studio and choose the "Split" view to see it.
@Preview(showBackground = true)
@Composable
private fun GurbaniLinePreview() {
    BaniTheme {
        Column {
            GurbaniLine(gurmukhi = "ਆਦਿ ਸਚੁ; ਜੁਗਾਦਿ ਸਚੁ ॥", translit = "ād sach jugād sach ||", vishraamColors = true)
            GurbaniLine(gurmukhi = "ਆਦਿ ਸਚੁ; ਜੁਗਾਦਿ ਸਚੁ ॥", translit = null, vishraamColors = false)
        }
    }
}

/** The Material You role behind each [TextColor] choice, in the current light or dark scheme. */
@Composable
fun TextColor.color(): Color = when (this) {
    TextColor.STANDARD -> MaterialTheme.colorScheme.onSurface
    TextColor.SOFT -> MaterialTheme.colorScheme.onSurfaceVariant
    TextColor.TINTED -> MaterialTheme.colorScheme.onPrimaryContainer
}
