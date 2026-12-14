package app.baniforall.ui.bookmarks

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.baniforall.data.BookmarksRepository
import app.baniforall.data.user.FolderSummary
import app.baniforall.ui.components.SquircleShape
import app.baniforall.ui.track.ColorChoice
import app.baniforall.ui.track.SheetButtons

/** "5 shabads", "1 shabad". */
fun shabadCount(n: Int): String = if (n == 1) "1 shabad" else "$n shabads"

/** A short message at the bottom of the screen ("Bookmark removed"). */
fun toast(context: Context, message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

/**
 * Shapes for a group of rows, as in the home page's recent searches: round
 * outer corners (38), tight corners where rows meet (10).
 */
fun groupShape(index: Int, size: Int): SquircleShape {
    val outer = 38.dp
    val inner = 10.dp
    return when {
        size == 1 -> SquircleShape(outer)
        index == 0 -> SquircleShape(outer, outer, inner, inner)
        index == size - 1 -> SquircleShape(inner, inner, outer, outer)
        else -> SquircleShape(inner)
    }
}

/**
 * An icon in a lightly tinted circle of its own color: the theme's primary
 * (the page title's) unless [color] says otherwise.
 */
@Composable
fun TintedIcon(icon: ImageVector, size: androidx.compose.ui.unit.Dp = 40.dp, color: Color? = null) {
    val accent = color ?: MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(size).background(accent.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(size * 0.55f))
    }
}

/**
 * Pick a folder: every folder (except [excludeId], e.g. the one a shabad is
 * being moved out of), then "New folder" at the bottom. With no folders, only
 * "New folder".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderPickerSheet(
    title: String,
    folders: List<FolderSummary>,
    excludeId: Long? = null,
    onPick: (FolderSummary) -> Unit,
    onNewFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            )
            Column(Modifier.verticalScroll(rememberScrollState())) {
                folders.filter { it.id != excludeId }.forEach { folder ->
                    SheetRow(
                        icon = Icons.Filled.Folder,
                        iconTint = folderColors(folder.color).second,
                        label = folder.name,
                        detail = shabadCount(folder.count),
                        onClick = { onPick(folder) },
                    )
                }
                SheetRow(icon = Icons.Outlined.Add, label = "New folder", onClick = onNewFolder)
            }
        }
    }
}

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
private fun SheetRow(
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

/** Name a folder (new or renamed), or anything else titled ([label]). The button stays off until there's a name. */
@Composable
fun FolderNameDialog(
    title: String,
    initial: String = "",
    label: String = "Folder name",
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val clean = BookmarksRepository.cleanName(name)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= BookmarksRepository.MAX_NAME_LENGTH) name = it },
                label = { Text(label) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (clean.isNotEmpty()) onConfirm(clean) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(clean) }, enabled = clean.isNotEmpty()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * Make or edit a folder: its name and its color, picked from the rainbow as
 * for daily paaths. A new folder is offered the color after the last one
 * made ([BookmarksRepository.nextFolderColor]); any can be picked. The
 * folder beside the name shows the chosen color.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderSheet(
    title: String,
    initialName: String = "",
    initialColor: Int,
    saveLabel: String,
    onSave: (name: String, color: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var color by rememberSaveable { mutableIntStateOf(initialColor) }
    val clean = BookmarksRepository.cleanName(name)
    val focus = remember { FocusRequester() }
    val isNew = initialName.isEmpty()
    LaunchedEffect(Unit) { if (isNew) focus.requestFocus() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= BookmarksRepository.MAX_NAME_LENGTH) name = it },
                label = { Text("Folder name") },
                leadingIcon = { FolderIcon(color, width = 30.dp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            ColorChoice(color, onPick = { color = it })
            SheetButtons(saveLabel = saveLabel, enabled = clean.isNotEmpty(), onCancel = onDismiss) {
                onSave(clean, color)
            }
        }
    }
}
