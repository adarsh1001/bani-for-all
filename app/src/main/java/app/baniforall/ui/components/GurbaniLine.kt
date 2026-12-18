package app.baniforall.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import app.baniforall.ui.theme.isLightTheme
import app.baniforall.ui.theme.gurmukhiFont

/**
 * Gurmukhi text size of search results and a bookmark folder's shabads, as a
 * fraction of the reader's default size (36): 23.4sp. They are lists to scan,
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

    Column(
        modifier
            .fillMaxWidth()
            .then(if (highlighted) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier)
            // No vertical padding: the space between lines comes only from line
            // height (see below), so the gap after a line ending in ॥ is exactly
            // the same as the gap inside a wrapped line.
            .padding(horizontal = 16.dp),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Text(
            text = text,
            style = GurbaniTextStyle.copy(
                fontFamily = gurmukhiFont(fontWeight),
                fontWeight = FontWeight(fontWeight),
                fontSize = size.sp,
                // Line height is plain text layout: works the same for any font.
                lineHeight = (size * lineSpacing).sp,
                // By default Compose trims the extra line-height space above the
                // first line and below the last line of a text block, so spacing
                // would only change *inside* wrapped lines. Keeping it (Trim.None)
                // and centering each line in its line height means the gap between
                // separate gurbani lines grows just as much.
                // With a translation under it, the space below the last line is
                // trimmed instead, so the translation sits close to its own line
                // and clearly apart from the next one (our spec, Dec 2026).
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = if (translation.isNullOrBlank()) LineHeightStyle.Trim.None else LineHeightStyle.Trim.LastLineBottom,
                ),
            ),
            color = textColor.color(),
            textAlign = align,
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
            Text(
                text = remember(translation) { translationText(translation) },
                style = TextStyle(
                    fontFamily = gurmukhiFont(TRANSLATION_WEIGHT),
                    fontWeight = FontWeight(TRANSLATION_WEIGHT),
                    fontSize = translationSize.sp,
                    lineHeight = (translationSize * TRANSLATION_LINE_HEIGHT).sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = TRANSLATION_ALPHA),
                textAlign = align,
                // Close under its own line; the usual gap before the next one.
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            )
        }
    }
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
 * of the default size. Has 16dp on each side.
 */
@Composable
fun HitText(hit: SearchHit, modifier: Modifier = Modifier, sizeFactor: Float = RESULT_SIZE, showSource: Boolean = true) {
    Column(modifier) {
        GurbaniLine(
            gurmukhi = hit.gurmukhi,
            translit = hit.translit,
            size = ReaderSettings.DEFAULT_SIZE * sizeFactor,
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
    }
}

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
