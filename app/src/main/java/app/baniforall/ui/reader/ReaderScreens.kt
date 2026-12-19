package app.baniforall.ui.reader

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.baniforall.ui.components.sharpGurmukhi
import app.baniforall.data.TranslationChoice
import app.baniforall.data.TranslationScope
import app.baniforall.data.translationChoice
import app.baniforall.ui.components.TranslationMenu
import app.baniforall.ui.components.settingsRepository
import app.baniforall.ui.components.translationsRepository
import kotlinx.coroutines.launch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.TextColor
import app.baniforall.ui.components.GurbaniLine
import app.baniforall.ui.components.ReaderSettingsSheet
import app.baniforall.ui.components.color
import app.baniforall.ui.components.readerSettings
import app.baniforall.ui.components.repository
import app.baniforall.ui.theme.GurmukhiSmallStyle
import app.baniforall.ui.components.HideStatusBar
import app.baniforall.ui.components.TopBarInsets
import app.baniforall.ui.bookmarks.WithBookmark
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first

/**
 * Reads a whole bani, e.g. Japji Sahib. Sukhmani Sahib is paged by ashtpadi.
 * The morning Nitnem banis end with a Next button to the following one
 * (they're read in one sitting). It turns the page in place, like Ang
 * pages, so Back still returns to where the first one was opened. Only Next:
 * no Previous, no Go to, nothing remembered.
 */
@Composable
fun BaniReaderScreen(baniId: String, onBack: () -> Unit, onOpenTranslations: () -> Unit = {}) {
    if (baniId == SUKHMANI_ID) {
        SukhmaniScreen(onBack, onOpenTranslations)
        return
    }
    val repo = repository()
    var currentId by rememberSaveable { mutableStateOf(baniId) }
    // A copy, so a page turn can't change which bani this ViewModel loads.
    val id = currentId
    val vm = viewModel(key = "bani-$id") {
        ReaderViewModel {
            val bani = repo.bani(id) ?: return@ReaderViewModel null
            ReaderContent(bani.nameGuru, bani.nameLatn, repo.baniLines(id), sourceIds = repo.baniSourceIds(id))
        }
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val nextId = GurbaniRepository.nextInMorningNitnem(id)
    val nextName by produceState<String?>(null, nextId) { value = nextId?.let { repo.bani(it)?.nameLatn } }
    val name = nextName
    // Outside key(id), so turning the page doesn't flash the status bar.
    HideStatusBar()
    // key(id): the next bani starts fresh, at its top with the title bar showing.
    key(id) {
        ReaderContentScreen(
            state,
            highlightLineId = null,
            onBack = onBack,
            autoScroll = true,
            translationScope = TranslationScope.BANIS,
            onOpenTranslations = onOpenTranslations,
            footer = if (nextId != null && name != null) {
                { NextBaniButton(name) { currentId = nextId } }
            } else null,
        )
    }
}

/** After the last line of a morning Nitnem bani: Next, to the following one. */
@Composable
private fun NextBaniButton(name: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        FilledTonalButton(onClick = onClick, contentPadding = ICON_END_PADDING) {
            Text(name)
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

/**
 * Reads one shabad, scrolled to (and highlighting) the line that was searched
 * for. Previous/Next at the end turn to the neighbouring shabads in place, in
 * Shabad OS's order and across scriptures, so Back still returns to where it
 * was opened from. A shabad reached that way opens at its top with nothing
 * highlighted, and isn't recorded in Recent (Recent is what was searched for).
 */
@Composable
fun ShabadScreen(shabadId: String, highlightLineId: String?, onBack: () -> Unit, onOpenTranslations: () -> Unit = {}) {
    val repo = repository()
    var current by rememberSaveable { mutableStateOf(shabadId) }
    var turned by rememberSaveable { mutableStateOf(false) }
    // One ViewModel per shabad visited (key), each loading its lines once. `id`
    // is a copy, so a later turn can't change which shabad this one loads.
    val id = current
    val vm = viewModel(key = "shabad-$id") {
        ReaderViewModel {
            val lines = repo.shabadLines(id)
            ReaderContent(
                titleGuru = null,
                titleLatn = repo.shabadSourceName(id),
                lines = lines,
                subtitle = angLabel(lines.mapNotNull { it.page }),
                sourceIds = setOfNotNull(repo.shabadSourceId(id)),
            )
        }
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val previousId by produceState<String?>(null, id) { value = repo.previousShabad(id) }
    val nextId by produceState<String?>(null, id) { value = repo.nextShabad(id) }
    val highlight = if (turned) null else highlightLineId
    // Outside key(id), so turning to another shabad doesn't flash the status bar.
    HideStatusBar()
    // Shabads (only shabads: not banis, not Angs) can be bookmarked and shared,
    // from ⋮, which follows the shabad on screen. The line saved is the one
    // searched for, else the first.
    val context = LocalContext.current
    val content = (state as? ReaderState.Loaded)?.content
    val savedLineId = highlight ?: content?.lines?.firstOrNull()?.id
    // key(id): another shabad starts fresh, at its top with the title bar showing.
    key(id) {
        WithBookmark(id, savedLineId) { saved, toggleBookmark ->
            ReaderContentScreen(
                state,
                highlight,
                onBack,
                shabadMenu = ShabadMenu(saved, onBookmark = toggleBookmark, onShare = { shareShabad(context, id, content?.titleLatn, content?.subtitle) }),
                onOpenTranslations = onOpenTranslations,
                footer = {
                    // Each is hidden at the very first or last shabad, and until known.
                    val previous = previousId
                    val next = nextId
                    ShabadTurnButtons(
                        onPrevious = previous?.let { { turned = true; current = it } },
                        onNext = next?.let { { turned = true; current = it } },
                    )
                },
            )
        }
    }
}

/**
 * Reads one Ang (page) of a source, from the top of the page, so it can start
 * partway through a shabad. Previous/Next buttons at the end turn the page in
 * place, so Back still returns straight to search.
 */
@Composable
fun AngScreen(sourceId: String, startAng: Int, onBack: () -> Unit, onOpenTranslations: () -> Unit = {}) {
    val repo = repository()
    var ang by rememberSaveable { mutableIntStateOf(startAng) }
    val lastAng by produceState<Int?>(null, sourceId) { value = repo.lastAng(sourceId) }
    // One ViewModel per Ang visited (key), each loading its page once. `page` is
    // a copy, so a later page turn can't change which page this one loads.
    val page = ang
    val vm = viewModel(key = "ang-$sourceId-$page") {
        ReaderViewModel {
            val lines = repo.angLines(sourceId, page)
            if (lines.isEmpty()) return@ReaderViewModel null
            ReaderContent(
                titleGuru = null,
                titleLatn = repo.sourceName(sourceId),
                lines = lines,
                subtitle = "Ang $page",
                sourceIds = setOf(sourceId),
            )
        }
    }
    val state by vm.state.collectAsStateWithLifecycle()
    // Outside key(ang), so turning the page doesn't flash the status bar.
    HideStatusBar()
    // key(ang): a new page starts fresh, scrolled to the top with the title bar showing.
    key(ang) {
        ReaderContentScreen(state, highlightLineId = null, onBack = onBack, onOpenTranslations = onOpenTranslations, footer = {
            // Next is hidden on the last Ang, and until the last Ang is known.
            val last = lastAng
            PageTurnButtons(
                previous = if (ang > 1) "Ang ${ang - 1}" else null,
                onPrevious = { ang -= 1 },
                next = if (last != null && ang < last) "Ang ${ang + 1}" else null,
                onNext = { ang += 1 },
            )
        })
    }
}

/**
 * Previous and Next after the last line of a page (Ang pages, Sukhmani
 * Sahib's ashtpadis), each half of the row; a null label leaves its half
 * empty. With [nextArrow] false, Next is a plain button (Sukhmani Sahib's
 * "Ashtpadi 1" on its last page).
 */
@Composable
internal fun PageTurnButtons(
    previous: String?,
    onPrevious: () -> Unit,
    next: String?,
    onNext: () -> Unit,
    nextArrow: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (previous != null) {
            FilledTonalButton(onClick = onPrevious, contentPadding = ICON_START_PADDING, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(previous)
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (next != null) {
            FilledTonalButton(
                onClick = onNext,
                contentPadding = if (nextArrow) ICON_END_PADDING else ButtonDefaults.ContentPadding,
                modifier = Modifier.weight(1f),
            ) {
                Text(next)
                if (nextArrow) {
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

/**
 * Previous and Next after a shabad: arrows only, each at its own end, the
 * same tonal buttons as the Ang pages'. No words of ours under gurbani
 * (Ang pages name the Ang, Nitnem the next bani; a shabad has no short
 * name). The words are for TalkBack only. A null side shows nothing.
 */
@Composable
internal fun ShabadTurnButtons(onPrevious: (() -> Unit)?, onNext: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (onPrevious != null) {
            FilledTonalButton(onClick = onPrevious) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous shabad")
            }
        } else {
            Spacer(Modifier.size(1.dp))
        }
        if (onNext != null) {
            FilledTonalButton(onClick = onNext) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next shabad")
            }
        }
    }
}

/**
 * The reader. Each screen that uses it also calls [HideStatusBar], outside any
 * key() that rebuilds this per page, so turning a page doesn't flash the bar.
 *
 * @param footer shows after the last line (Previous/Next on Ang pages,
 *   shabads and Sukhmani Sahib).
 * @param shabadMenu for a shabad: Bookmark and Share, above the settings,
 *   and Bookmark in the top bar too.
 * @param progress if given (0-1), a thin progress line under the top bar.
 * @param snackbarHostState for short notices at the bottom.
 * @param onReachedEnd called once the last line has been fully on screen.
 * @param autoScroll banis only: a Play button left of Aa that scrolls the page
 *   by itself, and a Scroll speed setting in the Aa sheet (see AutoScroll.kt).
 * @param titleAction a button beside a bani's English title (Sukhmani Sahib's
 *   ashtpadi, which opens Go to).
 * @param translationScope which translation choice applies: banis, or
 *   shabads and Angs (see TranslationScope).
 * @param onOpenTranslations opens Settings > Translations (from Reader
 *   settings > Translation).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderContentScreen(
    state: ReaderState,
    highlightLineId: String?,
    onBack: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    shabadMenu: ShabadMenu? = null,
    progress: Float? = null,
    snackbarHostState: SnackbarHostState? = null,
    onReachedEnd: (() -> Unit)? = null,
    autoScroll: Boolean = false,
    titleAction: (@Composable () -> Unit)? = null,
    translationScope: TranslationScope = TranslationScope.SHABADS,
    onOpenTranslations: () -> Unit = {},
) {
    // Not saved across launches: every opening starts still.
    var playing by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    // Hides on scroll as Material's does, but a hidden bar only comes back
    // after a real pull down, not the slip of a finger landing.
    val barScroll = rememberRevealAfterPull(scrollBehavior)
    val listState = rememberLazyListState()
    val settings by readerSettings()
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // The translation for this scope, if one on the phone covers these lines.
    val translations = translationsRepository()
    val settingsRepo = settingsRepository()
    val gurbani = repository()
    val scope = rememberCoroutineScope()
    val installed by translations.installed.collectAsStateWithLifecycle()
    val activeId by remember(translationScope) { settingsRepo.translation(translationScope) }
        .collectAsStateWithLifecycle(initialValue = null)
    val content = (state as? ReaderState.Loaded)?.content
    val sourceIds = content?.sourceIds.orEmpty()
    val choice = remember(sourceIds, installed) { translationChoice(sourceIds, installed.keys, translations.catalog) }
    val active = (choice as? TranslationChoice.Choose)?.options?.firstOrNull { it.id == activeId }
    // Turning a translation on or off mid-paath keeps your place (our spec,
    // Dec 2026): the top-most line showing when it was picked comes back to
    // the top once the text has changed, instead of drifting as the lines
    // grow or shrink around it.
    var keepPlace by remember { mutableStateOf<Int?>(null) }
    val translated by produceState(emptyMap<String, String>(), active, content) {
        value = if (active != null && content != null) translations.lookup(active, content.lines.map { it.id }) else emptyMap()
        keepPlace?.let { line ->
            keepPlace = null
            listState.scrollToItem(line)
        }
    }
    val sourceNames by produceState(emptyMap<String, String>()) { value = gurbani.sourceNames() }

    // LaunchedEffect runs a coroutine when its key changes: here, once the lines
    // have loaded, jump to the highlighted line.
    LaunchedEffect(state) {
        if (state is ReaderState.Loaded && highlightLineId != null) {
            val index = state.content.lines.indexOfFirst { it.id == highlightLineId }
            if (index > 0) listState.scrollToItem(index)
        }
    }

    // Watch for the last line coming fully into view (e.g. finishing Sukhmani Sahib).
    val currentOnReachedEnd by rememberUpdatedState(onReachedEnd)
    if (onReachedEnd != null && state is ReaderState.Loaded) {
        val lastLine = state.content.lines.lastIndex
        LaunchedEffect(listState, lastLine) {
            snapshotFlow {
                val info = listState.layoutInfo
                info.visibleItemsInfo.any {
                    it.index == lastLine && it.offset + it.size <= info.viewportEndOffset - info.afterContentPadding
                }
            }.first { it }
            currentOnReachedEnd?.invoke()
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(barScroll),
        snackbarHost = { snackbarHostState?.let { SnackbarHost(it) } },
        topBar = { Column {
            TopAppBar(
                title = {
                    val content = (state as? ReaderState.Loaded)?.content
                    when {
                        // A bani: Gurmukhi name, English name underneath.
                        content?.titleGuru != null -> Column {
                            Text(content.titleGuru, style = sharpGurmukhi(GurmukhiSmallStyle))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                content.titleLatn?.let {
                                    Text(it, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                                titleAction?.invoke()
                            }
                        }
                        // A shabad or an Ang: its source, with the Ang underneath.
                        content?.titleLatn != null -> Column {
                            Text(content.titleLatn)
                            content.subtitle?.let {
                                Text(it, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        else -> Text("Shabad")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (autoScroll) AutoScrollButton(playing) { playing = !playing }
                    shabadMenu?.let { BookmarkButton(it) }
                    ReaderMenuButton(isShabad = shabadMenu != null) { showSettings = true }
                },
                // The title, back arrow and Aa icon follow the text color setting,
                // so the whole page reads in one color.
                colors = (settings?.textColor ?: TextColor.STANDARD).color().let { c ->
                    val band = readerBarColor(listState)
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = band,
                        scrolledContainerColor = band,
                        titleContentColor = c,
                        navigationIconContentColor = c,
                        actionIconContentColor = c,
                    )
                },
                // Keeps the status bar's space while it's hidden: the title stays
                // where it was, clear of the notch.
                windowInsets = TopBarInsets,
                scrollBehavior = scrollBehavior,
            )
            // How far through (Sukhmani Sahib's ashtpadis): a thin line under the bar.
            if (progress != null) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(MaterialTheme.colorScheme.secondaryContainer)) {
                    Box(Modifier.fillMaxWidth(progress).height(3.dp).background(MaterialTheme.colorScheme.primary))
                }
            }
        } },
    ) { innerPadding ->
        // Settings are null for a moment while they load from disk.
        val current = settings
        when {
            current == null || state == ReaderState.Loading -> Box(Modifier.fillMaxSize().padding(innerPadding), Alignment.Center) {
                CircularProgressIndicator()
            }
            state == ReaderState.NotFound -> Box(Modifier.fillMaxSize().padding(innerPadding), Alignment.Center) {
                Text("Not found")
            }
            state is ReaderState.Loaded -> Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        // A little air below the title; with a progress line
                        // (Sukhmani Sahib) its own gap instead, so the first line
                        // doesn't touch it.
                        top = innerPadding.calculateTopPadding() + if (progress != null) PROGRESS_GAP else TITLE_GAP,
                        bottom = innerPadding.calculateBottomPadding(),
                    ),
                ) {
                    // LazyColumn only composes the rows on screen, so even Sukhmani
                    // Sahib (2,000+ lines) scrolls smoothly.
                    // The key includes the position because a bani can repeat a line.
                    itemsIndexed(state.content.lines, key = { index, line -> "$index-${line.id}" }) { _, line ->
                        val highlighted = line.id == highlightLineId
                        GurbaniLine(
                            gurmukhi = line.gurmukhi,
                            translit = line.translit,
                            // The highlight goes behind its neighbours: a heading's
                            // small numeral (ਪੂਰਬੀ₄) reaches a little into the next
                            // line's space, and the highlight used to cut it off.
                            modifier = if (highlighted) Modifier.zIndex(-1f) else Modifier,
                            size = current.gurmukhiSize,
                            vishraamColors = current.vishraamColors,
                            fontWeight = current.fontWeight,
                            lineSpacing = current.lineSpacing,
                            textColor = current.textColor,
                            highlighted = highlighted,
                            translation = translated[line.id],
                        )
                    }
                    if (footer != null) item(key = "footer") { footer() }
                }
                if (autoScroll) {
                    AutoScrollEffect(listState, state.content.lines, playing, current.wordsPerMinute) {
                        playing = false
                    }
                }
                // Over the list, between the top bar and the navigation bar.
                ReaderScrollbar(
                    listState,
                    Modifier.fillMaxSize().padding(
                        top = innerPadding.calculateTopPadding(),
                        bottom = innerPadding.calculateBottomPadding(),
                    ),
                )
            }
        }
    }

    val current = settings
    if (showSettings && current != null) {
        ReaderSettingsSheet(
            current,
            onDismiss = { showSettings = false },
            showScrollSpeed = autoScroll,
            // Either one closes the sheet: what comes next has its own.
            actions = shabadMenu?.let { menu ->
                {
                    ShabadActions(
                        ShabadMenu(
                            menu.saved,
                            onBookmark = { showSettings = false; menu.onBookmark() },
                            onShare = { showSettings = false; menu.onShare() },
                        )
                    )
                }
            },
            translation = TranslationMenu(
                scope = translationScope,
                choice = choice,
                activeId = activeId,
                sourceNames = sourceNames,
                onSelect = { id ->
                    if (id != active?.id) keepPlace = listState.firstVisibleItemIndex
                    scope.launch { settingsRepo.setTranslation(translationScope, id) }
                },
                onOpenTranslations = {
                    showSettings = false
                    onOpenTranslations()
                },
            ),
        )
    }
}

/** Space between the top bar and the first line of gurbani, except Sukhmani Sahib's (0 looked tight, 0.1.25). */
private val TITLE_GAP = 4.dp

/** Space between the progress line (Sukhmani Sahib) and the first line of gurbani, in place of [TITLE_GAP]. */
private val PROGRESS_GAP = 12.dp

/** "Ang 37", or "Ang 37–38" for a shabad spanning pages; null if pages are unknown. */
private fun angLabel(pages: List<Int>): String? {
    if (pages.isEmpty()) return null
    val first = pages.min()
    val last = pages.max()
    return if (first == last) "Ang $first" else "Ang $first–$last"
}
