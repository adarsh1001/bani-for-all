package app.baniforall.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.baniforall.ui.theme.BaniTheme
import app.baniforall.ui.theme.GurmukhiFont

// The Gurmukhi alphabet in its traditional order, 5 letters per row.
// Vowels are searched by their carrier letter (ੳ ਅ ੲ).
private val rows = listOf(
    "ੳਅੲਸਹ", "ਕਖਗਘਙ", "ਚਛਜਝਞ", "ਟਠਡਢਣ", "ਤਥਦਧਨ", "ਪਫਬਭਮ", "ਯਰਲਵੜ",
)

/** An on-screen keyboard for typing the first letter of each word. */
@Composable
fun GurmukhiKeypad(onLetter: (Char) -> Unit, onBackspace: () -> Unit, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Column(
            Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            rows.forEachIndexed { rowIndex, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (letter in row) {
                        FilledTonalButton(
                            onClick = { onLetter(letter) },
                            modifier = Modifier.weight(1f).height(48.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        ) {
                            Text(letter.toString(), fontFamily = GurmukhiFont, fontSize = 22.sp)
                        }
                    }
                    // The backspace key sits at the end of the last row.
                    if (rowIndex == rows.lastIndex) {
                        FilledTonalIconButton(
                            onClick = onBackspace,
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete")
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun KeypadPreview() {
    BaniTheme { GurmukhiKeypad(onLetter = {}, onBackspace = {}, modifier = Modifier.fillMaxWidth()) }
}
