package app.baniforall.ui.bookmarks

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.BookmarksRepository
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.db.SearchHit
import app.baniforall.ui.components.ActionsSheet
import app.baniforall.ui.components.HitText
import app.baniforall.ui.components.PageScaffold
import app.baniforall.ui.components.SheetAction
import app.baniforall.ui.components.SquircleShape
import app.baniforall.ui.components.bookmarksRepository
import app.baniforall.ui.components.groupShape
import app.baniforall.ui.components.repository
import app.baniforall.ui.components.sharpGurmukhi
import app.baniforall.ui.components.toast
import app.baniforall.ui.components.withoutVishraams
import app.baniforall.ui.theme.GurmukhiSmallStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A bookmarked shabad as shown in a folder: its saved line, looked up in the gurbani data. */
data class BookmarkRow(val shabadId: String, val lineId: String, val hit: SearchHit)

@OptIn(ExperimentalCoroutinesApi::class)
class FolderViewModel(folderId: Long, bookmarks: BookmarksRepository, gurbani: GurbaniRepository) : ViewModel() {
    val name: StateFlow<String?> = bookmarks.folder(folderId)
        .mapLatest { it?.name }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Newest first. Shabads whose line is missing after a data update are skipped. Null while loading. */
    val rows: StateFlow<List<BookmarkRow>?> = bookmarks.bookmarksIn(folderId)
        .mapLatest { saved ->
            val hits = gurbani.linesAsHits(saved.map { it.lineId }).associateBy { it.id }
            saved.mapNotNull { b -> hits[b.lineId]?.let { BookmarkRow(b.shabadId, b.lineId, it) } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * One folder's shabads, each its saved line, source and Ang, just as in search
 * results. [initialName] shows on the first frame, before the folder loads.
 */
@Composable
fun FolderScreen(
    folderId: Long,
    initialName: String,
    onOpenShabad: (shabadId: String, lineId: String) -> Unit,
    onBack: () -> Unit,
) {
    val bookmarks = bookmarksRepository()
    val gurbani = repository()
    val vm = viewModel(key = "folder-$folderId") { FolderViewModel(folderId, bookmarks, gurbani) }
    val name by vm.name.collectAsStateWithLifecycle()
    val rows by vm.rows.collectAsStateWithLifecycle()
    val folders by bookmarks.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var menuFor by remember { mutableStateOf<BookmarkRow?>(null) }
    var moving by remember { mutableStateOf<BookmarkRow?>(null) }
    var newFolderFor by remember { mutableStateOf<Pair<BookmarkRow, Int>?>(null) } // the row, and the color offered

    val folderName = name ?: initialName
    PageScaffold(folderName, onBack) {
        val list = rows ?: return@PageScaffold
        if (list.isEmpty()) {
            EmptyCard(
                icon = Icons.Outlined.Folder,
                title = "No shabads here",
                body = "Shabads you bookmark into “$folderName” will show here.",
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                list.forEachIndexed { i, row ->
                    GroupRow(
                        shape = groupShape(i, list.size),
                        onClick = { onOpenShabad(row.shabadId, row.lineId) },
                        onLongClick = { menuFor = row },
                    ) {
                        HitText(row.hit, Modifier.weight(1f))
                    }
                }
            }
            Hint("Long-press a shabad to move it or remove the bookmark.")
        }
    }

    menuFor?.let { row ->
        ActionsSheet(
            title = withoutVishraams(row.hit.gurmukhi),
            titleStyle = { sharpGurmukhi(GurmukhiSmallStyle) },
            actions = listOf(
                SheetAction(Icons.AutoMirrored.Outlined.DriveFileMove, "Move to another folder") { menuFor = null; moving = row },
                SheetAction(Icons.Outlined.BookmarkRemove, "Remove bookmark", destructive = true) {
                    menuFor = null
                    scope.launch {
                        bookmarks.remove(row.shabadId)
                        toast(context, "Bookmark removed")
                    }
                },
            ),
            onDismiss = { menuFor = null },
        )
    }
    moving?.let { row ->
        FolderPickerSheet(
            title = "Move to folder",
            folders = folders,
            excludeId = folderId,
            onPick = { target ->
                moving = null
                scope.launch {
                    bookmarks.move(row.shabadId, target.id)
                    toast(context, "Moved to ${target.name}")
                }
            },
            onNewFolder = {
                moving = null
                scope.launch { newFolderFor = row to bookmarks.nextFolderColor() }
            },
            onDismiss = { moving = null },
        )
    }
    newFolderFor?.let { (row, offered) ->
        FolderSheet(
            title = "New folder",
            initialColor = offered,
            saveLabel = "Move",
            onSave = { newName, color ->
                newFolderFor = null
                scope.launch {
                    val id = bookmarks.createFolder(newName, color)
                    bookmarks.move(row.shabadId, id)
                    toast(context, "Moved to ${BookmarksRepository.cleanName(newName)}")
                }
            },
            onDismiss = { newFolderFor = null },
        )
    }
}

/**
 * A row in a group, like the home page's recent searches, that can also be
 * long-pressed (Surface(onClick) can't).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupRow(
    shape: SquircleShape,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            // None at the sides: HitText has its own 16dp.
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
