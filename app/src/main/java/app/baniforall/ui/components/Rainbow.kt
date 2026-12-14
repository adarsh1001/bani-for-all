package app.baniforall.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.baniforall.data.user.FOLDER_COLOR_COUNT
import app.baniforall.ui.theme.isLightTheme

/*
 * The app's rainbow (VIBGYOR: violet, indigo, blue, green, yellow, orange,
 * red), shared by bookmark folders and daily paaths: muted, fixed tones that
 * don't follow the wallpaper, a little deeper in light mode. Colors are
 * stored as their place, 0-6 (FOLDER_COLOR_COUNT).
 */

private val COLOR_NAMES = listOf("Violet", "Indigo", "Blue", "Green", "Yellow", "Orange", "Red")

/** Back (with the tab) and front, per color: violet, indigo, blue, green, yellow, orange, red. */
private val DARK_FOLDERS = listOf(
    Color(0xFF6E5BA8) to Color(0xFF9C88D6),
    Color(0xFF5560A0) to Color(0xFF8591CF),
    Color(0xFF3F79AA) to Color(0xFF6EA6D6),
    Color(0xFF3F8160) to Color(0xFF6FAE8C),
    Color(0xFFA38A3C) to Color(0xFFD4BA6A),
    Color(0xFFA86A3C) to Color(0xFFD99868),
    Color(0xFFA35454) to Color(0xFFD48585),
)
private val LIGHT_FOLDERS = listOf(
    Color(0xFF5E4AA0) to Color(0xFF8470C4),
    Color(0xFF434F96) to Color(0xFF6A77BD),
    Color(0xFF2E6698) to Color(0xFF5590C4),
    Color(0xFF2F6E4E) to Color(0xFF559A73),
    Color(0xFF8C7428) to Color(0xFFBFA04A),
    Color(0xFF94592C) to Color(0xFFC88350),
    Color(0xFF8E4343) to Color(0xFFBF6B6B),
)

/** A rainbow color's (back, front) for the current theme: a folder's two tones. */
@Composable
fun rainbowColors(color: Int): Pair<Color, Color> {
    val palette = if (isLightTheme()) LIGHT_FOLDERS else DARK_FOLDERS
    return palette[color.mod(palette.size)]
}

/**
 * One color of the rainbow for text, ticks and swatches (a daily paath's
 * title, the color picker): the lighter tone in dark mode, the deeper one in
 * light mode, so it reads on the page.
 */
@Composable
fun rainbowColor(color: Int): Color {
    val (back, front) = rainbowColors(color)
    return if (isLightTheme()) back else front
}

/**
 * "Color" and the rainbow's 7 dots (violet ... red), the chosen one ringed
 * and ticked. Shared by daily paaths and bookmark folders.
 */
@Composable
fun ColorChoice(selected: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Color", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(FOLDER_COLOR_COUNT) { c ->
                Swatch(rainbowColor(c), COLOR_NAMES[c], selected = c == selected, onClick = { onPick(c) })
            }
        }
    }
}

/** One color to pick: a dot, ringed and ticked when chosen. */
@Composable
private fun Swatch(color: Color, name: String, selected: Boolean, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .then(if (selected) Modifier.border(2.dp, ring, CircleShape) else Modifier)
            .padding(4.dp)
            .background(color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(20.dp))
        }
    }
}
