package app.baniforall.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import app.baniforall.ui.maala.MaalaIcon
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.db.BaniEntity
import app.baniforall.data.db.SearchHit
import app.baniforall.ui.components.BigTitle
import app.baniforall.ui.components.CellText
import app.baniforall.ui.components.FitColumnsGrid
import app.baniforall.ui.components.SmallTitle
import app.baniforall.ui.components.SquircleShape
import app.baniforall.ui.components.TopBarInsets
import app.baniforall.ui.components.appTextGrowth
import app.baniforall.ui.components.historyRepository
import app.baniforall.ui.components.rememberBigTitleState
import app.baniforall.ui.components.repository
import app.baniforall.ui.components.withoutVishraams
import app.baniforall.ui.theme.BaniTheme
import app.baniforall.ui.theme.GurmukhiFont
import app.baniforall.ui.theme.GurmukhiSmallStyle
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Folder
import app.baniforall.ui.bookmarks.folderColors
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import app.baniforall.ui.components.bookmarksRepository

/*
 * The home page (owner's design "A"): four tiles, Nitnem, More banis,
 * Bookmarks and Progress, each opening its own page; then the latest shabads
 * opened from search (or, for a new user, a tip on how to search). Text never
 * overflows a tile: the grid drops to one per row when the text is large
 * (FitColumnsGrid). (Design "B2", a Nitnem card with its 8 banis on the home
 * page, was used in 0.1.11-0.1.15.)
 */

/** What the home page can open. */
class HomeActions(
    val openBani: (String) -> Unit,
    val openNitnem: () -> Unit,
    val openOtherBanis: () -> Unit,
    val openBookmarks: () -> Unit,
    val openProgress: () -> Unit,
    val openSearch: () -> Unit,
    val openShabad: (shabadId: String, lineId: String) -> Unit,
    val openSettings: () -> Unit,
    val openMaala: () -> Unit,
)

/** Connects the ViewModel to the UI. Everything visual is in [HomeContent]. */
@Composable
fun HomeScreen(actions: HomeActions) {
    val repo = repository()
    val history = historyRepository()
    val bookmarks = bookmarksRepository()
    val vm = viewModel { HomeViewModel(repo, history, bookmarks) }
    val state by vm.state.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val latestBookmarks by vm.latestBookmarks.collectAsStateWithLifecycle()
    val bookmarkCount by vm.bookmarkCount.collectAsStateWithLifecycle()
    HomeContent(state, recent, actions, onOpenedRecent = vm::opened, bookmarks = latestBookmarks, bookmarkCount = bookmarkCount)
}

// Kept separate from the ViewModel so it can be previewed with fake data.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeState,
    recent: List<SearchHit>?,
    actions: HomeActions,
    onOpenedRecent: (SearchHit) -> Unit = {},
    bookmarks: List<HomeBookmark>? = null,
    bookmarkCount: Int = 0,
) {
    // The page opens with a big centered title (BigTitle, the list's first
    // item); scrolling moves it under the bar and fades in the small title.
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val titleState = rememberBigTitleState()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { SmallTitle("Bani For All", titleState) },
                // Taller when the app text size makes the title taller.
                expandedHeight = TopAppBarDefaults.TopAppBarExpandedHeight + appTextGrowth(MaterialTheme.typography.titleLarge),
                windowInsets = TopBarInsets,
                actions = {
                    // The simran maala (for now; its place on home isn't settled, owner).
                    IconButton(onClick = actions.openMaala) {
                        Icon(MaalaIcon, contentDescription = "Simran maala")
                    }
                    IconButton(onClick = actions.openSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        // The main action floats bottom-right, within thumb reach. Light mode:
        // primary, the page title's color (the default primaryContainer is a
        // vivid periwinkle in newer light palettes). Dark mode: the default
        // primaryContainer, as before the redesign (owner: primary, a pale
        // lavender there, was too light).
        floatingActionButton = {
            val scheme = MaterialTheme.colorScheme
            val light = scheme.background.luminance() >= 0.5f
            FloatingActionButton(
                onClick = actions.openSearch,
                containerColor = if (light) scheme.primary else scheme.primaryContainer,
                contentColor = if (light) scheme.onPrimary else scheme.onPrimaryContainer,
            ) {
                Icon(Icons.Default.Search, contentDescription = "Search shabads")
            }
        },
    ) { innerPadding ->
        when (state) {
            HomeState.Loading -> Box(Modifier.fillMaxSize().padding(innerPadding), Alignment.Center) {
                CircularProgressIndicator()
            }
            is HomeState.Loaded -> LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp,
                    top = innerPadding.calculateTopPadding(),
                    // Room to scroll the last item clear of the search button.
                    bottom = innerPadding.calculateBottomPadding() + 88.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(HOME_SPACING),
            ) {
                item(key = "title") {
                    BigTitle(
                        "Bani For All",
                        titleState,
                        topBarBottom = innerPadding.calculateTopPadding(),
                        spacingAfter = HOME_SPACING,
                    )
                }
                item(key = "tiles") {
                    // Ardaas is a prayer, not a bani (owner): "7 daily banis",
                    // though the Nitnem page lists all 8.
                    HomeTiles(state.nitnem.count { it.id != "ARDS" }, state.otherBaniCount, bookmarkCount, actions)
                }
                // Nothing until history has loaded, so a returning user never sees
                // the new-user tip flash first.
                when {
                    recent == null -> Unit
                    recent.isEmpty() -> item(key = "tip") { SearchTip(actions.openSearch) }
                    else -> item(key = "recent") {
                        RecentSection(
                            recent,
                            onOpen = { hit ->
                                val shabadId = hit.shabadId
                                if (shabadId != null) {
                                    onOpenedRecent(hit)
                                    actions.openShabad(shabadId, hit.id)
                                }
                            },
                            onSeeAll = actions.openSearch,
                        )
                    }
                }
                if (!bookmarks.isNullOrEmpty()) {
                    item(key = "bookmarks") {
                        BookmarksSection(
                            bookmarks,
                            onOpen = { actions.openShabad(it.shabadId, it.lineId) },
                            onSeeAll = actions.openBookmarks,
                        )
                    }
                }
            }
        }
    }
}

private val HOME_SPACING = 12.dp

/**
 * The four sections (owner's design "A"): Nitnem, More banis, Bookmarks and
 * Progress, two per row (one per row if the text doesn't fit). Each tile is
 * the same surface as the recent-search rows, with an icon in a circle tinted
 * with the page title's color, its name, and a short line about it.
 */
@Composable
private fun HomeTiles(nitnemCount: Int, otherBaniCount: Int, bookmarkCount: Int, actions: HomeActions) {
    data class Tile(val label: String, val description: String, val icon: ImageVector, val onClick: () -> Unit)
    val tiles = listOf(
        Tile("Nitnem", "$nitnemCount daily banis", Icons.Outlined.WbSunny, actions.openNitnem),
        Tile("More banis", "$otherBaniCount banis", Icons.AutoMirrored.Outlined.MenuBook, actions.openOtherBanis),
        Tile(
            "Bookmarks",
            when (bookmarkCount) { 0 -> "Saved shabads"; 1 -> "1 saved shabad"; else -> "$bookmarkCount saved shabads" },
            Icons.Outlined.BookmarkBorder,
            actions.openBookmarks,
        ),
        Tile("Track", "Paath/Daswand", Icons.Outlined.Insights, actions.openProgress),
    )
    val labelStyle = MaterialTheme.typography.titleMedium
    val descriptionStyle = MaterialTheme.typography.bodySmall
    val accent = MaterialTheme.colorScheme.primary
    FitColumnsGrid(
        count = tiles.size,
        texts = tiles.flatMap { listOf(CellText(it.label, labelStyle), CellText(it.description, descriptionStyle)) },
        columnChoices = listOf(2, 1),
        maxLines = 2,
        cellPadding = 16.dp,
        spacing = 12.dp,
    ) { i, modifier ->
        val tile = tiles[i]
        Surface(
            onClick = tile.onClick,
            shape = CARD_SHAPE,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            // Read out as its name and what's in it ("Nitnem, 8 daily banis").
            modifier = modifier.semantics { contentDescription = "${tile.label}, ${tile.description}" },
        ) {
            Column(
                Modifier.heightIn(min = 128.dp).padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    Modifier.size(44.dp).background(accent.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(tile.icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.padding(top = 12.dp)) {
                    Text(tile.label, style = labelStyle)
                    Text(tile.description, style = descriptionStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// Corners (smooth "squircle" corners, see SquircleShape): tiles, tip card and
// the recent group's outer corners 38; the corners where recent rows meet, 10.
internal val CARD_SHAPE = SquircleShape(38.dp)
private val ROW_OUTER = 38.dp
private val ROW_INNER = 10.dp

/**
 * A section's title and its "See all". 24dp above it in all (the list's 12 +
 * 12): a new group. The title lines up with the content inside the cards,
 * 16dp in.
 */
@Composable
private fun SectionHeader(title: String, onSeeAll: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onSeeAll) { Text("See all") }
    }
}

/**
 * The latest bookmarks, as cards to swipe sideways (unlike the recent
 * searches' list): each with its folder, its saved line (up to 2 lines) and
 * where it's from. "See all" opens Bookmarks.
 */
@Composable
private fun BookmarksSection(bookmarks: List<HomeBookmark>, onOpen: (HomeBookmark) -> Unit, onSeeAll: () -> Unit) {
    Column {
        SectionHeader("Recent bookmarks", onSeeAll)
        // Edge to edge: the cards scroll out under the page's 16dp margins.
        LazyRow(
            modifier = Modifier.bleedHorizontally(16.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(bookmarks, key = { it.shabadId }) { bookmark ->
                Surface(
                    onClick = { onOpen(bookmark) },
                    shape = CARD_SHAPE,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.width(232.dp),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // The folder's own color, as on the Bookmarks page.
                            Icon(
                                Icons.Filled.Folder,
                                contentDescription = null,
                                tint = folderColors(bookmark.folderColor).second,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                bookmark.folderName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            withoutVishraams(bookmark.hit.gurmukhi),
                            style = GurmukhiSmallStyle.copy(fontSize = 18.sp, lineHeight = 28.sp),
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = listOfNotNull(bookmark.hit.sourceNameLatn, bookmark.hit.page?.let { "Ang $it" }).joinToString(" · ")
                        Text(
                            meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Lays this out [by] wider on each side than its parent allows: for full-width rows. */
private fun Modifier.bleedHorizontally(by: Dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx() * 2
    val placeable = measurable.measure(
        constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra)
    )
    layout(placeable.width - extra, placeable.height) { placeable.place(-by.roundToPx(), 0) }
}

/** The latest shabads opened from search; "See all" opens search, which lists them all. */
@Composable
private fun RecentSection(recent: List<SearchHit>, onOpen: (SearchHit) -> Unit, onSeeAll: () -> Unit) {
    Column {
        SectionHeader("Recent searches", onSeeAll)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            recent.forEachIndexed { i, hit ->
                val shape = when {
                    recent.size == 1 -> SquircleShape(ROW_OUTER)
                    i == 0 -> SquircleShape(ROW_OUTER, ROW_OUTER, ROW_INNER, ROW_INNER)
                    i == recent.lastIndex -> SquircleShape(ROW_INNER, ROW_INNER, ROW_OUTER, ROW_OUTER)
                    else -> SquircleShape(ROW_INNER)
                }
                Surface(
                    onClick = { onOpen(hit) },
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                withoutVishraams(hit.gurmukhi),
                                style = GurmukhiSmallStyle.copy(fontSize = 18.sp, lineHeight = 28.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val meta = listOfNotNull(hit.sourceNameLatn, hit.page?.let { "Ang $it" }).joinToString(" · ")
                            if (meta.isNotEmpty()) {
                                Text(
                                    meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * For a new user (nothing opened from search yet): how to find a shabad.
 * Replaced by Recent searches once they open one. Its example, ncr, matches
 * the search placeholder and the README.
 */
@Composable
private fun SearchTip(onOpenSearch: () -> Unit) {
    Surface(
        shape = CARD_SHAPE,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        // 24dp above it in all (the list's 12 + 12): a new group.
        modifier = Modifier.padding(top = 12.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text("Find any shabad", style = MaterialTheme.typography.titleMedium)
            }
            val strong = MaterialTheme.colorScheme.onSurface
            Text(
                buildAnnotatedString {
                    append("Type the first letter of each word, in Gurmukhi or English, like ")
                    withStyle(SpanStyle(color = strong, fontWeight = FontWeight.Medium)) { append("ncr") }
                    append(" for ")
                    withStyle(SpanStyle(color = strong, fontFamily = GurmukhiFont)) { append("ਨਹੀ ਛੋਡਉ ਰੇ ਬਾਬਾ") }
                    append(". Or type an Ang number. Shabads you open will show up here.")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onClick = onOpenSearch) { Text("Search") }
        }
    }
}

/** A bani as a card: Gurmukhi name over English name. Used by More banis. */
@Composable
internal fun BaniCard(bani: BaniEntity, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(bani.nameGuru, style = GurmukhiSmallStyle)
            Text(
                bani.nameLatn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomePreview() {
    BaniTheme {
        HomeContent(
            state = HomeState.Loaded(
                nitnem = listOf(
                    BaniEntity("JAPJ", "Japji Sahib", "ਜਪੁ ਜੀ ਸਾਹਿਬ", 0),
                    BaniEntity("JAAP", "Jaap Sahib", "ਜਾਪੁ ਸਾਹਿਬ", 1),
                ),
                otherBaniCount = 22,
            ),
            recent = emptyList(),
            actions = HomeActions({}, {}, {}, {}, {}, {}, { _, _ -> }, {}, {}),
        )
    }
}
