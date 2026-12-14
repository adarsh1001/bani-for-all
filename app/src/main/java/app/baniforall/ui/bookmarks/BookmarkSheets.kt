package app.baniforall.ui.bookmarks

import app.baniforall.ui.components.ColorChoice
import app.baniforall.ui.components.SheetButtons
import app.baniforall.ui.components.SheetRow
import app.baniforall.ui.components.rainbowColors
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.baniforall.data.BookmarksRepository
import app.baniforall.data.user.FolderSummary

/** "5 shabads", "1 shabad". */
fun shabadCount(n: Int): String = if (n == 1) "1 shabad" else "$n shabads"

/** A short message at the bottom of the screen ("Bookmark removed"). */
fun toast(context: Context, message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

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
                        iconTint = rainbowColors(folder.color).second,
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
