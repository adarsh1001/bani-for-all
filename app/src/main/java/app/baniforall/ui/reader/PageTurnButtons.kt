package app.baniforall.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.baniforall.ui.components.PillShape
import kotlinx.coroutines.flow.first

/*
 * The buttons after the last line of a page: to the next bani (morning
 * Nitnem), Ang, ashtpadi or shabad. All are PillShape, as the search bar is.
 */

/**
 * Previous and Next after the last line of a page (Ang pages, Sukhmani
 * Sahib's ashtpadis), each half of the row; a null label leaves its half
 * empty. With [nextArrow] false, Next is a plain button (Sukhmani Sahib's
 * "Ashtpadi 1" on its last page).
 */
@Composable
internal fun PageTurnButtons(
    previous: String?,
    onPrevious: () -> Unit,
    next: String?,
    onNext: () -> Unit,
    nextArrow: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (previous != null) {
            FilledTonalButton(onClick = onPrevious, shape = PillShape, contentPadding = ICON_START_PADDING, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(previous)
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (next != null) {
            FilledTonalButton(
                onClick = onNext,
                shape = PillShape,
                contentPadding = if (nextArrow) ICON_END_PADDING else ButtonDefaults.ContentPadding,
                modifier = Modifier.weight(1f),
            ) {
                Text(next)
                if (nextArrow) {
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

/**
 * Previous and Next after a shabad: arrows only, each at its own end, the
 * same tonal buttons as the Ang pages'. No words of ours under gurbani
 * (Ang pages name the Ang, Nitnem the next bani; a shabad has no short
 * name). The words are for TalkBack only. A null side shows nothing.
 */
@Composable
internal fun ShabadTurnButtons(onPrevious: (() -> Unit)?, onNext: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (onPrevious != null) {
            FilledTonalButton(onClick = onPrevious, shape = PillShape) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous shabad")
            }
        } else {
            Spacer(Modifier) // keeps Next at its own end
        }
        if (onNext != null) {
            FilledTonalButton(onClick = onNext, shape = PillShape) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next shabad")
            }
        }
    }
}

/** After the last line of a morning Nitnem bani: Next, to the following one. */
@Composable
internal fun NextBaniButton(name: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        FilledTonalButton(onClick = onClick, shape = PillShape, contentPadding = ICON_END_PADDING) {
            Text(name)
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

/**
 * Material's padding for a button with an icon ([PageTurnButtons]): 16dp
 * on the icon's side instead of 24, which leaves "Ashtpadi 23" room for one
 * line (with 24dp both sides, the left button, whose arrow comes first,
 * wrapped it to two).
 */
private val ICON_START_PADDING = ButtonDefaults.ButtonWithIconContentPadding
private val ICON_END_PADDING = PaddingValues(start = 24.dp, top = 8.dp, end = 16.dp, bottom = 8.dp)
