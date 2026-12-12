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
import androidx.compose.ui.text.style.TextAlign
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

/*
 * The home page (owner's design "B2"): Nitnem first, as a card with each of
 * its 8 banis one tap away; then tiles for Other banis, Bookmarks and
 * Progress; then the latest shabads opened from search (or, for a new user,
 * a tip on how to search). Text never overflows its button: the grids drop to
 * fewer per row when the text is large (FitColumnsGrid).
 */

/** What the home page can open. */
class HomeActions(
    val openBani: (String) -> Unit,
    val openOtherBanis: () -> Unit,
    val openBookmarks: () -> Unit,
    val openProgress: () -> Unit,
    val openSearch: () -> Unit,
    val openShabad: (shabadId: String, lineId: String) -> Unit,
    val openSettings: () -> Unit,
)

/** Connects the ViewModel to the UI. Everything visual is in [HomeContent]. */
@Composable
fun HomeScreen(actions: HomeActions) {
    val repo = repository()
    val history = historyRepository()
    val vm = viewModel { HomeViewModel(repo, history) }
    val state by vm.state.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    HomeContent(state, recent, actions, onOpenedRecent = vm::opened)
}

// Kept separate from the ViewModel so it can be previewed with fake data.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeState,
    recent: List<SearchHit>?,
    actions: HomeActions,
    onOpenedRecent: (SearchHit) -> Unit = {},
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
                    IconButton(onClick = actions.openSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        // The main action floats bottom-right, within thumb reach. In primary,
        // the page title's color (owner): the default primaryContainer is a
        // vivid periwinkle in newer light palettes that clashed with it.
        floatingActionButton = {
            FloatingActionButton(
                onClick = actions.openSearch,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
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
                item(key = "nitnem") { NitnemCard(state.nitnem, actions.openBani) }
                item(key = "tiles") { SectionTiles(state.otherBaniCount, actions) }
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
            }
        }
    }
}

private val HOME_SPACING = 12.dp

/** Nitnem: its banis as buttons, two per row (one per row if the names don't fit). */
@Composable
private fun NitnemCard(banis: List<BaniEntity>, onOpenBani: (String) -> Unit) {
    val gurmukhiStyle = GurmukhiSmallStyle.copy(fontSize = 17.sp, lineHeight = 26.sp)
    val latinStyle = MaterialTheme.typography.labelMedium
    val colors = nitnemCardColors()
    Surface(
        shape = CARD_SHAPE,
        color = colors.container,
        contentColor = colors.content,
    ) {
        // The card's padding equals the gap between its buttons (8dp): one even
        // gutter, and nested corners that stay parallel (see SquircleShape).
        Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The heading stays left aligned, 16dp in from the card's edge.
            Row(
                Modifier.height(28.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.WbSunny, contentDescription = null, modifier = Modifier.size(24.dp))
                Text("Nitnem", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
            }
            FitColumnsGrid(
                count = banis.size,
                texts = banis.flatMap { listOf(CellText(it.nameGuru, gurmukhiStyle), CellText(it.nameLatn, latinStyle)) },
                columnChoices = listOf(2, 1),
                maxLines = 2,
                cellPadding = NITNEM_CELL_PADDING,
                spacing = 8.dp,
            ) { i, modifier ->
                val bani = banis[i]
                Surface(
                    onClick = { onOpenBani(bani.id) },
                    shape = NITNEM_BUTTON_SHAPE,
                    // A light wash of the card's own text color: a lighter tile in
                    // dark mode, a darker one in light mode.
                    color = colors.content.copy(alpha = 0.12f),
                    modifier = modifier,
                ) {
                    // Names centered, wrapped lines too.
                    Column(
                        Modifier.heightIn(min = 64.dp).padding(horizontal = NITNEM_CELL_PADDING, vertical = 8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(bani.nameGuru, style = gurmukhiStyle, textAlign = TextAlign.Center)
                        // The English name a little quieter than the Gurmukhi.
                        Text(
                            bani.nameLatn,
                            style = latinStyle,
                            color = colors.content.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

private val NITNEM_CELL_PADDING = 12.dp

private data class CardColors(val container: Color, val content: Color)

/**
 * The Nitnem card's colors, all Material You roles (never hardcoded: they
 * follow the wallpaper). Dark mode: the primary color at tone 20 (the dark
 * palette's onPrimary) with near-white text (onSurface). Newer Android
 * palettes make the dark primaryContainer much lighter (a light blue card on
 * the owner's phone, with text that blended in); tone 30
 * (onPrimaryFixedVariant) was still not dark enough for the owner, and tone
 * 10 would vanish on AMOLED black. Light mode: primary, the page title's
 * color, with onPrimary (white) text; the light primaryContainer is a vivid
 * periwinkle in newer palettes, which clashed with the title (owner).
 * Dark or light is read from the theme on screen (its background), which
 * covers the app's own theme setting and AMOLED black.
 */
@Composable
private fun nitnemCardColors(): CardColors {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.background.luminance() < 0.5f) {
        CardColors(container = scheme.onPrimary, content = scheme.onSurface)
    } else {
        CardColors(container = scheme.primary, content = scheme.onPrimary)
    }
}

// Corners (owner-approved design; smooth "squircle" corners, see SquircleShape).
// Top-level surfaces 38; the Nitnem buttons nest inside the card's 8dp
// padding, so 38 - 1.75 x 8 = 24; the corners where recent rows meet, 10.
private val CARD_SHAPE = SquircleShape(38.dp)
private val NITNEM_BUTTON_SHAPE = SquircleShape(24.dp)
private val ROW_OUTER = 38.dp
private val ROW_INNER = 10.dp

/** Other banis, Bookmarks and Progress: three across, stacked if their names don't fit. */
@Composable
private fun SectionTiles(otherBaniCount: Int, actions: HomeActions) {
    val colors = MaterialTheme.colorScheme
    data class Tile(val label: String, val description: String, val icon: ImageVector, val bg: Color, val fg: Color, val onClick: () -> Unit)
    val tiles = listOf(
        Tile("Other banis", "$otherBaniCount banis", Icons.AutoMirrored.Outlined.MenuBook, colors.secondaryContainer, colors.onSecondaryContainer, actions.openOtherBanis),
        Tile("Bookmarks", "Coming soon", Icons.Outlined.BookmarkBorder, colors.tertiaryContainer, colors.onTertiaryContainer, actions.openBookmarks),
        Tile("Progress", "Coming soon", Icons.Outlined.Insights, colors.surfaceVariant, colors.onSurfaceVariant, actions.openProgress),
    )
    val labelStyle = MaterialTheme.typography.labelLarge
    FitColumnsGrid(
        count = tiles.size,
        texts = tiles.map { CellText(it.label, labelStyle) },
        columnChoices = listOf(3, 1),
        maxLines = 2,
        cellPadding = 12.dp,
        spacing = 12.dp,
    ) { i, modifier ->
        val tile = tiles[i]
        Surface(
            onClick = tile.onClick,
            shape = CARD_SHAPE,
            color = tile.bg,
            contentColor = tile.fg,
            // Read out as its name and what's in it ("Other banis, 22 banis").
            modifier = modifier.semantics { contentDescription = "${tile.label}, ${tile.description}" },
        ) {
            // Icon above the name, both centered.
            Column(
                Modifier.heightIn(min = 96.dp).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(tile.icon, contentDescription = null, modifier = Modifier.size(32.dp))
                Text(tile.label, style = labelStyle, textAlign = TextAlign.Center)
            }
        }
    }
}

/** The latest shabads opened from search; "See all" opens search, which lists them all. */
@Composable
private fun RecentSection(recent: List<SearchHit>, onOpen: (SearchHit) -> Unit, onSeeAll: () -> Unit) {
    Column {
        // 24dp above it in all (the list's 12 + 12): a new group. The title lines
        // up with the content inside the cards, 16dp in.
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Recent searches",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onSeeAll) { Text("See all") }
        }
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

/** A bani as a card: Gurmukhi name over English name. Used by Other banis. */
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
            actions = HomeActions({}, {}, {}, {}, {}, { _, _ -> }, {}),
        )
    }
}
