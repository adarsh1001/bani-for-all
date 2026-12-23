package app.baniforall.ui.bookmarks

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.baniforall.data.BookmarksRepository
import app.baniforall.ui.components.bookmarksRepository
import app.baniforall.ui.components.toast
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Shows [content] with a shabad's bookmark: whether it's saved (null
 * until read), and what tapping Bookmark does. Not saved: pick a folder (or make one) and save it
 * there. Saved: remove it, in one step, with a "Bookmark removed" toast. A
 * shabad is in at most one folder. The folder sheets are shown from here, so
 * the menu that was tapped can close first.
 *
 * @param lineId the line to save with it; null until the shabad has loaded.
 */
@Composable
fun WithBookmark(shabadId: String, lineId: String?, content: @Composable (saved: Boolean?, onToggle: () -> Unit) -> Unit) {
    val bookmarks = bookmarksRepository()
    // Null until read, so the title bar's button never flashes outlined before filling in.
    val saved by remember(shabadId) { bookmarks.bookmark(shabadId).map { it != null } }
        .collectAsStateWithLifecycle(initialValue = null)
    val folders by bookmarks.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    var picking by rememberSaveable { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf<Int?>(null) } // set: the New folder sheet is open, offering this color
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    content(saved) {
        when (saved) {
            null -> Unit
            true -> scope.launch {
                bookmarks.remove(shabadId)
                toast(context, "Bookmark removed")
            }
            false -> picking = true
        }
    }

    if (lineId == null) return
    if (picking) {
        FolderPickerSheet(
            title = "Save to folder",
            folders = folders,
            onPick = { folder ->
                picking = false
                scope.launch {
                    bookmarks.save(shabadId, lineId, folder.id)
                    toast(context, "Saved to ${folder.name}")
                }
            },
            onNewFolder = {
                picking = false
                scope.launch { naming = bookmarks.nextFolderColor() }
            },
            onDismiss = { picking = false },
        )
    }
    naming?.let { offered ->
        FolderSheet(
            title = "New folder",
            initialColor = offered,
            saveLabel = "Save",
            onSave = { name, color ->
                naming = null
                scope.launch {
                    val id = bookmarks.createFolder(name, color)
                    bookmarks.save(shabadId, lineId, id)
                    toast(context, "Saved to ${BookmarksRepository.cleanName(name)}")
                }
            },
            onDismiss = { naming = null },
        )
    }
}
