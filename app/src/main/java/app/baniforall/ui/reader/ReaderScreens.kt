package app.baniforall.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.TextFields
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.ui.components.GurbaniLine
import app.baniforall.ui.components.ReaderSettingsSheet
import app.baniforall.ui.components.readerSettings
import app.baniforall.ui.components.repository
import app.baniforall.ui.theme.GurmukhiSmallStyle

/** Reads a whole bani, e.g. Japji Sahib. */
@Composable
fun BaniReaderScreen(baniId: String, onBack: () -> Unit) {
    val repo = repository()
    val vm = viewModel {
        ReaderViewModel {
            val bani = repo.bani(baniId) ?: return@ReaderViewModel null
            ReaderContent(bani.nameGuru, bani.nameLatn, repo.baniLines(baniId))
        }
    }
    val state by vm.state.collectAsStateWithLifecycle()
    ReaderContentScreen(state, highlightLineId = null, onBack = onBack)
}

/** Reads one shabad, scrolled to (and highlighting) the line that was searched for. */
@Composable
fun ShabadScreen(shabadId: String, highlightLineId: String?, onBack: () -> Unit) {
    val repo = repository()
    val vm = viewModel {
        ReaderViewModel {
            val lines = repo.shabadLines(shabadId)
            ReaderContent(
                titleGuru = null,
                titleLatn = repo.shabadSourceName(shabadId),
                lines = lines,
                subtitle = angLabel(lines.mapNotNull { it.page }),
            )
        }
    }
    val state by vm.state.collectAsStateWithLifecycle()
    ReaderContentScreen(state, highlightLineId, onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderContentScreen(state: ReaderState, highlightLineId: String?, onBack: () -> Unit) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val listState = rememberLazyListState()
    val settings by readerSettings()
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // LaunchedEffect runs a coroutine when its key changes: here, once the lines
    // have loaded, jump to the highlighted line.
    LaunchedEffect(state) {
        if (state is ReaderState.Loaded && highlightLineId != null) {
            val index = state.content.lines.indexOfFirst { it.id == highlightLineId }
            if (index > 0) listState.scrollToItem(index)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    val content = (state as? ReaderState.Loaded)?.content
                    when {
                        // A bani: Gurmukhi name, English name underneath.
                        content?.titleGuru != null -> Column {
                            Text(content.titleGuru, style = GurmukhiSmallStyle)
                            content.titleLatn?.let {
                                Text(it, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        // A shabad: its source, with the Ang underneath (as in search results).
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
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.TextFields, contentDescription = "Text settings")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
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
            state is ReaderState.Loaded -> LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding(),
                ),
            ) {
                // LazyColumn only composes the rows on screen, so even Sukhmani
                // Sahib (2,000+ lines) scrolls smoothly.
                // The key includes the position because a bani can repeat a line.
                itemsIndexed(state.content.lines, key = { index, line -> "$index-${line.id}" }) { _, line ->
                    GurbaniLine(
                        gurmukhi = line.gurmukhi,
                        translit = line.translit,
                        size = current.gurmukhiSize,
                        vishraamColors = current.vishraamColors,
                        fontWeight = current.fontWeight,
                        lineSpacing = current.lineSpacing,
                        highlighted = line.id == highlightLineId,
                    )
                }
            }
        }
    }

    val current = settings
    if (showSettings && current != null) {
        ReaderSettingsSheet(current, onDismiss = { showSettings = false })
    }
}

/** "Ang 37", or "Ang 37–38" for a shabad spanning pages; null if pages are unknown. */
private fun angLabel(pages: List<Int>): String? {
    if (pages.isEmpty()) return null
    val first = pages.min()
    val last = pages.max()
    return if (first == last) "Ang $first" else "Ang $first–$last"
}
