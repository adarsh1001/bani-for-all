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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.baniforall.data.ReaderSettings
import app.baniforall.ui.theme.BaniTheme
import app.baniforall.ui.theme.GurbaniTextStyle
import app.baniforall.ui.theme.gurmukhiFont

/**
 * One line of gurbani with its transliteration underneath.
 *
 * Vishraams (pauses) are stored as a mark after a word: ";" heavy, "," medium,
 * "." light. We never show the mark itself. With [vishraamColors] on, the word
 * before it is colored instead: primary for heavy, tertiary for lighter pauses.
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
    centered: Boolean = true,
    highlighted: Boolean = false,
) {
    val heavy = MaterialTheme.colorScheme.primary
    val light = MaterialTheme.colorScheme.tertiary
    val text = remember(gurmukhi, vishraamColors, heavy, light) {
        if (vishraamColors) withVishraamColors(gurmukhi, heavy, light) else AnnotatedString(withoutVishraams(gurmukhi))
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
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.None,
                ),
            ),
            color = MaterialTheme.colorScheme.onSurface,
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
    }
}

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
