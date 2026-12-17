package app.baniforall.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first

/* Bottom sheets shared by Bookmarks and Track: long-press menus and their buttons. */

/** One action in a long-press menu. */
class SheetAction(val icon: ImageVector, val label: String, val destructive: Boolean = false, val onClick: () -> Unit)

/** A long-press menu: what you pressed as the title, then its actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionsSheet(
    title: String,
    actions: List<SheetAction>,
    onDismiss: () -> Unit,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 16.dp)) {
            Text(
                title,
                style = titleStyle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            )
            actions.forEach { action ->
                SheetRow(
                    icon = action.icon,
                    label = action.label,
                    tint = if (action.destructive) MaterialTheme.colorScheme.error else null,
                    onClick = action.onClick,
                )
            }
        }
    }
}

@Composable
internal fun SheetRow(
    icon: ImageVector,
    label: String,
    detail: String? = null,
    tint: Color? = null,
    iconTint: Color? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint ?: tint ?: MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = tint ?: MaterialTheme.colorScheme.onSurface)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Cancel and the main button, at the end of a sheet. */
@Composable
fun SheetButtons(saveLabel: String, enabled: Boolean, onCancel: () -> Unit, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        TextButton(onClick = onCancel) { Text("Cancel") }
        Button(onClick = onSave, enabled = enabled) { Text(saveLabel) }
    }
}

/**
 * Focuses a sheet's text box, which opens the keyboard, once the sheet has
 * finished opening. A settled Material sheet rises with the keyboard by
 * itself; one still opening restarts its animation each time the keyboard
 * moves, so it fell behind, got covered and jumped up late.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusWhenOpen(sheetState: SheetState, focus: FocusRequester) {
    LaunchedEffect(sheetState, focus) {
        snapshotFlow { sheetState.currentValue == SheetValue.Expanded && !sheetState.isAnimationRunning }.first { it }
        focus.requestFocus()
    }
}
