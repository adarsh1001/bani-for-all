package app.baniforall.ui.bookmarks

import app.baniforall.ui.components.toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The reader's bookmark button, beside Aa, for shabads only. Outlined: tap to
 * pick a folder (or make one) and save the shabad there. Filled: it's
 * bookmarked; tap to remove it, in one step, with a "Bookmark removed" toast.
 * A shabad is in at most one folder.
 */
@Composable
fun BookmarkButton(shabadId: String, lineId: String) {
    val bookmarks = bookmarksRepository()
    // Null until read, so the button never flashes outlined before filling in.
    val saved by remember(shabadId) { bookmarks.bookmark(shabadId).map { it != null } }
        .collectAsStateWithLifecycle(initialValue = null)
    val folders by bookmarks.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    var picking by rememberSaveable { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf<Int?>(null) } // set: the New folder sheet is open, offering this color
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val isSaved = saved ?: return
    IconButton(onClick = {
        if (isSaved) {
            scope.launch {
                bookmarks.remove(shabadId)
                toast(context, "Bookmark removed")
            }
        } else {
            picking = true
        }
    }) {
        Icon(
            if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (isSaved) "Remove bookmark" else "Bookmark",
        )
    }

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
