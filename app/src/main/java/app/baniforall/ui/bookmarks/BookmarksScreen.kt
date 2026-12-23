package app.baniforall.ui.bookmarks

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.BookmarksRepository
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.SharedFolder
import app.baniforall.data.db.SearchHit
import app.baniforall.data.user.FolderSummary
import app.baniforall.ui.components.ActionsSheet
import app.baniforall.ui.components.HitText
import app.baniforall.ui.components.PageScaffold
import app.baniforall.ui.components.SheetAction
import app.baniforall.ui.components.SquircleShape
import app.baniforall.ui.components.TintedIcon
import app.baniforall.ui.components.backupRepository
import app.baniforall.ui.components.bookmarksRepository
import app.baniforall.ui.components.fileImporter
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

/*
 * Bookmarks (from the home page's Bookmarks tile): folders, then each
 * folder's shabads. Long-press a folder to edit (name and color), share or delete it
 * (a shared one is added by opening its file, or with the import icon at the top); long-press a
 * shabad to move it to another folder or remove its bookmark. Shabads are
 * bookmarked from the reader (the bookmark button beside Aa), only for
 * shabads, never banis or Angs.
 */

/**
 * The folder list. [openedFile]: a shared folder tapped in another app (a chat),
 * imported straight away; [onOpenedFileDone] is called once that's over.
 */
@Composable
fun BookmarksScreen(
    onOpenFolder: (FolderSummary) -> Unit,
    onOpenSearch: () -> Unit,
    onBack: () -> Unit,
    openedFile: Uri? = null,
    onOpenedFileDone: () -> Unit = {},
) {
    val bookmarks = bookmarksRepository()
    val folders by bookmarks.folders.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Long-press menu, and the dialogs it leads to.
    var menuFor by remember { mutableStateOf<FolderSummary?>(null) }
    var editing by remember { mutableStateOf<FolderSummary?>(null) }
    var deleting by remember { mutableStateOf<FolderSummary?>(null) }
    var creatingColor by remember { mutableStateOf<Int?>(null) } // set: the New folder sheet is open

    // Sharing a folder, and adding one that someone shared.
    val backup = backupRepository()
    var importing by remember { mutableStateOf<SharedFolder?>(null) } // checked, awaiting confirmation
    val importer = fileImporter { text -> importing = backup.parseFolder(text) }
    val import = importer.pick
    suspend fun add(shared: SharedFolder) {
        val added = runCatching { backup.importFolder(shared) }
        toast(context, if (added.isSuccess) shared.importedMessage() else "Couldn’t import the folder")
    }
    // Opening the file with our app is the go-ahead, so no confirmation: it only
    // ever adds a folder. With nothing to add, the usual dialog says so.
    LaunchedEffect(openedFile) {
        if (openedFile == null) return@LaunchedEffect
        importer.open(openedFile) { text ->
            val shared = backup.parseFolder(text)
            if (shared.newShabads == 0) importing = shared else add(shared)
        }
        onOpenedFileDone()
    }

    PageScaffold(
        "Bookmarks",
        onBack,
        actions = {
            IconButton(onClick = import) { Icon(Icons.Outlined.FileDownload, contentDescription = "Import a folder") }
        },
    ) {
        val list = folders ?: return@PageScaffold // still loading: just the title
        if (list.isEmpty()) {
            EmptyCard(
                icon = Icons.Outlined.BookmarkBorder,
                title = "No bookmarks yet",
                body = "Open a shabad from search, then tap the bookmark at the top of the page to save it into a folder.",
                buttonLabel = "Search",
                onButton = onOpenSearch,
                secondLabel = "Import a folder",
                onSecond = import,
            )
        }
        // Like a file manager's grid: 3 folders per row, "New folder" last.
        FolderGrid(
            folders = list,
            onOpen = onOpenFolder,
            // The long-press click comes with combinedClickable.
            onLongPress = { folder -> menuFor = folder },
            onNewFolder = { scope.launch { creatingColor = bookmarks.nextFolderColor() } },
        )
        if (list.isNotEmpty()) Hint("Long-press a folder to edit, share or delete it.")
    }

    menuFor?.let { folder ->
        ActionsSheet(
            title = folder.name,
            actions = listOfNotNull(
                SheetAction(Icons.Outlined.Edit, "Edit name and color") { menuFor = null; editing = folder },
                // Nothing to share in an empty folder.
                if (folder.count == 0) null else SheetAction(Icons.Outlined.Share, "Share") {
                    menuFor = null
                    scope.launch {
                        val shared = runCatching { backup.exportFolder(folder.id)?.let { shareFolder(context, folder.name, it) } }
                        if (shared.isFailure) toast(context, "Couldn’t share the folder")
                    }
                },
                SheetAction(Icons.Outlined.Delete, "Delete folder", destructive = true) { menuFor = null; deleting = folder },
            ),
            onDismiss = { menuFor = null },
        )
    }
    editing?.let { folder ->
        FolderSheet(
            title = "Edit folder",
            initialName = folder.name,
            initialColor = folder.color,
            saveLabel = "Save",
            onSave = { name, color ->
                editing = null
                scope.launch { bookmarks.editFolder(folder.id, name, color) }
            },
            onDismiss = { editing = null },
        )
    }
    deleting?.let { folder ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete “${folder.name}”?") },
            text = {
                Text(
                    if (folder.count == 0) "The folder is empty."
                    else "Its ${shabadCount(folder.count)} will be removed from your bookmarks. This can’t be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        bookmarks.deleteFolder(folder.id)
                        toast(context, "Folder deleted")
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
    importing?.let { shared ->
        val nothingNew = shared.newShabads == 0
        AlertDialog(
            onDismissRequest = { importing = null },
            icon = { FolderIcon(shared.color) },
            title = { Text(shared.name, textAlign = TextAlign.Center) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { shared.summary().forEach { Text(it) } }
            },
            confirmButton = {
                TextButton(onClick = {
                    importing = null
                    if (!nothingNew) scope.launch { add(shared) }
                }) { Text(if (nothingNew) "OK" else "Import") }
            },
            dismissButton = if (nothingNew) null else {
                { TextButton(onClick = { importing = null }) { Text("Cancel") } }
            },
        )
    }
    creatingColor?.let { offered ->
        FolderSheet(
            title = "New folder",
            initialColor = offered,
            saveLabel = "Create",
            onSave = { name, color ->
                creatingColor = null
                scope.launch { bookmarks.createFolder(name, color) }
            },
            onDismiss = { creatingColor = null },
        )
    }
}

private const val FOLDER_COLUMNS = 3

/**
 * Folders as a file manager shows them (our mockup): a big colored
 * folder with its name (up to 2 lines) and count under it, no card behind,
 * 3 per row, then "New folder" as a dashed outline.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderGrid(
    folders: List<FolderSummary>,
    onOpen: (FolderSummary) -> Unit,
    onLongPress: (FolderSummary) -> Unit,
    onNewFolder: () -> Unit,
) {
    val cells: List<FolderSummary?> = folders + null // null = New folder
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        cells.chunked(FOLDER_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { folder ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = { if (folder != null) onOpen(folder) else onNewFolder() },
                                onLongClick = folder?.let { { onLongPress(it) } },
                            )
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (folder != null) FolderIcon(folder.color) else NewFolderIcon(MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            folder?.name ?: "New folder",
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        if (folder != null) {
                            Text(
                                shabadCount(folder.count),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                repeat(FOLDER_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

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

/** One folder's shabads, each its saved line, source and Ang, just as in search results. [initialName] shows on the first frame, before the folder loads. */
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
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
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

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/** For an empty page: an icon, what's missing, how to fill it, and up to two optional buttons. */
@Composable
private fun EmptyCard(
    icon: ImageVector,
    title: String,
    body: String,
    buttonLabel: String? = null,
    onButton: () -> Unit = {},
    secondLabel: String? = null,
    onSecond: () -> Unit = {},
) {
    Surface(shape = SquircleShape(38.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TintedIcon(icon, 56.dp)
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (buttonLabel != null) {
                FilledTonalButton(onClick = onButton) { Text(buttonLabel) }
            }
            if (secondLabel != null) {
                TextButton(onClick = onSecond) { Text(secondLabel) }
            }
        }
    }
}
