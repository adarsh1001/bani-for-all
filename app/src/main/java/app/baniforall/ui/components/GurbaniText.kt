package app.baniforall.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

/*
 * Gurbani text as we show it: vishraam marks hidden or turned into colors,
 * verse numbers kept whole, bindi before bihari in the form Android can draw.
 * Display only: the stored text is never changed.
 */

/** Shabad OS's mark where a teeka moves on to introduce what follows; shown as a line break (display only). */
private const val TEEKA_BREAK = '☬'

/** Bindi before bihari as Shabad OS stores it: ਂ, a joiner (U+200D), ੀ. */
private const val BINDI_BIHARI_STORED = "\u0A02\u200D\u0A40"

/** The same as Sant Lipi draws it on Android: ੀ, ਂ, VS1 (U+FE00), which moves the bindi first. */
private const val BINDI_BIHARI_DRAWN = "\u0A40\u0A02\uFE00"

/**
 * Writes bindi before bihari (ਤੁਹਂ‍ੀ, Ang 695) the way Android can draw it.
 * Its text engine, HarfBuzz, ends the syllable at the joiner, so the bihari has
 * no letter to sit on and gets a dotted circle (seen in 1.9.9). Sant Lipi's
 * README gives this second form for HarfBuzz, and shabados.com uses it too:
 * the bindi still shows before the bihari. 67 lines, all in SGGS.
 */
private fun drawableBindi(line: String): String = line.replace(BINDI_BIHARI_STORED, BINDI_BIHARI_DRAWN)

/** Removes vishraam marks and colors the word before each one. */
fun withVishraamColors(line: String, heavy: Color, light: Color): AnnotatedString = buildAnnotatedString {
    drawableBindi(line).split(' ').forEachIndexed { index, word ->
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
    drawableBindi(line).split(' ').joinToString(" ") { word ->
        if (word.lastOrNull() in setOf(';', ',', '.')) word.dropLast(1) else word
    }
