package app.baniforall.ui.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.baniforall.ui.theme.BaniTheme
import app.baniforall.ui.theme.GurmukhiFont

// Gurmukhi digits, for Ang search: an always-visible row on top.
private const val DIGITS = "੧੨੩੪੫੬੭੮੯੦"

// The Gurmukhi alphabet in its traditional order, in its groups of 5 (vargs),
// two vargs side by side per row. Vowels are searched by their carrier letter
// (ੳ ਅ ੲ). The last varg shares its row with the hide and delete keys.
private val PAIRED_VARGS = listOf(
    "ੳਅੲਸਹ" to "ਕਖਗਘਙ",
    "ਚਛਜਝਞ" to "ਟਠਡਢਣ",
    "ਤਥਦਧਨ" to "ਪਫਬਭਮ",
)
private const val LAST_VARG = "ਯਰਲਵੜ"

private val KeyShape = RoundedCornerShape(10.dp)
private val LetterKeyHeight = 50.dp
private val DigitKeyHeight = 42.dp

/**
 * An on-screen keyboard for typing the first letter of each word, or an Ang
 * number. [onHide] closes it; tapping the search field brings it back. Every
 * key clicks as the finger goes down, like a phone's own keyboard; holding
 * delete clears the whole query ([onClear]) with a heavier click.
 */
@Composable
fun GurmukhiKeypad(
    onLetter: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = modifier,
    ) {
        // The panel's color runs behind the navigation bar; the keys stay above it.
        Column(
            Modifier.navigationBarsPadding().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Digits: quieter than the letters, as letters are the usual search.
            PairedRow(
                left = { CharKeys(DIGITS.take(5), onLetter, colors.surfaceContainerHighest, colors.onSurfaceVariant, DigitKeyHeight, 20.sp) },
                right = { CharKeys(DIGITS.drop(5), onLetter, colors.surfaceContainerHighest, colors.onSurfaceVariant, DigitKeyHeight, 20.sp) },
            )
            for ((left, right) in PAIRED_VARGS) {
                PairedRow(
                    left = { CharKeys(left, onLetter) },
                    right = { CharKeys(right, onLetter) },
                )
            }
            PairedRow(
                left = { CharKeys(LAST_VARG, onLetter) },
                right = {
                    // Hide spans about 2 key widths, delete about 3.
                    Key(onHide, colors.surfaceContainerHighest, colors.onSurface, LetterKeyHeight, weight = 2f) {
                        Icon(Icons.Default.KeyboardHide, contentDescription = "Hide keyboard")
                    }
                    Key(onBackspace, colors.surfaceContainerHighest, colors.onSurface, LetterKeyHeight, weight = 3f, onLongClick = onClear) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete")
                    }
                },
            )
        }
    }
}

/** A row of two halves (two vargs), with a wider gap between them than between keys. */
@Composable
private fun PairedRow(left: @Composable RowScope.() -> Unit, right: @Composable RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), content = left)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), content = right)
    }
}

/** One key per character, each typing it. Letter colors unless given others. */
@Composable
private fun RowScope.CharKeys(
    chars: String,
    onChar: (Char) -> Unit,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    height: Dp = LetterKeyHeight,
    fontSize: TextUnit = 24.sp,
) {
    for (c in chars) {
        Key({ onChar(c) }, container, content, height) {
            Text(c.toString(), fontFamily = GurmukhiFont, fontSize = fontSize)
        }
    }
}

/**
 * A rounded key that fills its share ([weight]) of the row. It clicks (a
 * haptic) as soon as it's pressed, as keyboards do, not on release. With
 * [onLongClick], holding it does that instead, with a heavier click.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.Key(
    onClick: () -> Unit,
    container: Color,
    content: Color,
    height: Dp,
    weight: Float = 1f,
    onLongClick: (() -> Unit)? = null,
    label: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val interactions = remember { MutableInteractionSource() }
    LaunchedEffect(interactions) {
        interactions.interactions.collect {
            if (it is PressInteraction.Press) haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        }
    }
    Surface(
        shape = KeyShape,
        color = container,
        contentColor = content,
        modifier = Modifier
            .weight(weight)
            .height(height)
            .clip(KeyShape)
            .combinedClickable(
                interactionSource = interactions,
                indication = ripple(),
                role = Role.Button,
                // Holding gives the heavier long-press click by itself.
                onLongClick = onLongClick,
                onClick = onClick,
            ),
    ) {
        Box(contentAlignment = Alignment.Center) { label() }
    }
}

@Preview
@Composable
private fun KeypadPreview() {
    BaniTheme { GurmukhiKeypad(onLetter = {}, onBackspace = {}, onClear = {}, onHide = {}, modifier = Modifier.fillMaxWidth()) }
}
