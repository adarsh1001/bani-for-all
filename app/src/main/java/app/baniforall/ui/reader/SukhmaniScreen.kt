package app.baniforall.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.db.LineEntity
import app.baniforall.ui.components.HideStatusBar
import app.baniforall.ui.components.repository
import app.baniforall.ui.components.settingsRepository
import app.baniforall.ui.components.withoutVishraams
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/*
 * Sukhmani Sahib, one page per ashtpadi. It takes about an hour, so many read
 * it in parts through the day: it opens at the ashtpadi last opened, from its
 * top (only the number is saved, in settings; never the scroll position, and
 * never in the gurbani database). Previous/Next at the end of each page, as on
 * Ang pages, and a Go to grid in the top bar. Reading the end of the last
 * ashtpadi counts as finishing: next time starts again at 1. Just opening the
 * last one, or passing through it, doesn't.
 *
 * The pages come from the bani's own lines, so the database is unchanged: each
 * of the 24 ashtpadis begins with its "ਸਲੋਕੁ ॥" line, and the first page also
 * has the opening "ਗਉੜੀ ਸੁਖਮਨੀ ਮਃ ੫ ॥".
 */

const val SUKHMANI_ID = "SKMI"

/** The line every ashtpadi starts with (its salok's heading). */
private const val SALOK = "ਸਲੋਕੁ ॥"

/**
 * Where each ashtpadi starts in [lines]: at its salok heading, except the
 * first, which starts at the top. A single page if the headings aren't found.
 */
internal fun ashtpadiStarts(lines: List<LineEntity>): List<Int> {
    val saloks = lines.indices.filter { withoutVishraams(lines[it].gurmukhi).trim() == SALOK }
    return if (saloks.size < 2) listOf(0) else listOf(0) + saloks.drop(1)
}

@Composable
fun SukhmaniScreen(onBack: () -> Unit) {
    val repo = repository()
    val settings = settingsRepository()
    val scope = rememberCoroutineScope()
    val vm = viewModel {
        ReaderViewModel {
            val bani = repo.bani(SUKHMANI_ID) ?: return@ReaderViewModel null
            ReaderContent(bani.nameGuru, bani.nameLatn, repo.baniLines(SUKHMANI_ID))
        }
    }
    val state by vm.state.collectAsStateWithLifecycle()

    // Outside key(page), so turning the page doesn't flash the status bar.
    HideStatusBar()

    // The ashtpadi on screen (1-based); null until the saved one has been read.
    // Saveable, so rotating the phone keeps it without reading or writing again.
    var ashtpadi by rememberSaveable { mutableStateOf<Int?>(null) }
    // The saved ashtpadi we reopened at, if past the first: shown in a notice.
    var resumedAt by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        if (ashtpadi == null) {
            val saved = settings.sukhmaniAshtpadi.first()
            ashtpadi = saved
            if (saved > 1) resumedAt = saved
        }
    }

    // Opening, Previous/Next, Go to and Start from 1 all come through here: the
    // ashtpadi opened is the one to come back to.
    val goTo = { n: Int ->
        ashtpadi = n
        scope.launch { settings.setSukhmaniAshtpadi(n) }
        Unit
    }

    val loaded = state as? ReaderState.Loaded
    val current = ashtpadi
    if (loaded == null || current == null) {
        // Loading (or, if the bani is missing, "Not found").
        ReaderContentScreen(if (loaded != null) ReaderState.Loading else state, highlightLineId = null, onBack = onBack)
        return
    }

    val all = loaded.content.lines
    val starts = remember(all) { ashtpadiStarts(all) }
    val count = starts.size
    if (count == 1) {
        // The headings weren't found (data changed): the whole bani, as before.
        ReaderContentScreen(loaded, highlightLineId = null, onBack = onBack)
        return
    }
    val page = current.coerceIn(1, count)
    val name = loaded.content.titleLatn ?: "Sukhmani Sahib"
    val pageState = remember(loaded, page) {
        val from = starts[page - 1]
        val to = if (page < count) starts[page] else all.size
        ReaderState.Loaded(
            // "Sukhmani Sahib · Ashtpadi 9" (owner): no "of 24", which made it wrap
            // beside the Go to and Aa buttons.
            loaded.content.copy(lines = all.subList(from, to), titleLatn = "$name · Ashtpadi $page")
        )
    }

    // "Continuing from ashtpadi 9", once per opening, with a way back to the start.
    val snackbar = remember { SnackbarHostState() }
    var noticeShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(resumedAt) {
        val at = resumedAt ?: return@LaunchedEffect
        if (noticeShown) return@LaunchedEffect
        noticeShown = true
        val result = snackbar.showSnackbar(
            "Continuing from ashtpadi $at",
            actionLabel = "Start from 1",
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) goTo(1)
    }

    var showJump by rememberSaveable { mutableStateOf(false) }

    // key(page): a new ashtpadi starts fresh, at its top with the title bar showing.
    key(page) {
        ReaderContentScreen(
            pageState,
            highlightLineId = null,
            onBack = onBack,
            footer = {
                AshtpadiPager(
                    page = page,
                    count = count,
                    baniName = name,
                    onPrevious = { goTo(page - 1) },
                    onNext = { goTo(page + 1) },
                    onStartOver = { goTo(1) },
                )
            },
            actions = {
                IconButton(onClick = { showJump = true }) {
                    Icon(Icons.Default.FormatListNumbered, contentDescription = "Go to ashtpadi")
                }
            },
            progress = page / count.toFloat(),
            snackbarHostState = snackbar,
            // Finished: reading the end of the last ashtpadi, never just opening it.
            onReachedEnd = if (page == count) {
                { scope.launch { settings.setSukhmaniAshtpadi(1) } }
            } else null,
        )
    }

    if (showJump) {
        AshtpadiJumpSheet(
            current = page,
            count = count,
            onPick = { n ->
                showJump = false
                if (n != page) goTo(n)
            },
            onDismiss = { showJump = false },
        )
    }
}

/**
 * After the last line: Previous and Next ashtpadi. On the last one, a note
 * that the bani is complete and a way back to the first.
 */
@Composable
private fun AshtpadiPager(
    page: Int,
    count: Int,
    baniName: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onStartOver: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (page == count) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("$baniName complete", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    "Next time it opens at ashtpadi 1.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (page > 1) {
                FilledTonalButton(onClick = onPrevious, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text("Ashtpadi ${page - 1}")
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (page < count) {
                FilledTonalButton(onClick = onNext, modifier = Modifier.weight(1f)) {
                    Text("Ashtpadi ${page + 1}")
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            } else {
                FilledTonalButton(onClick = onStartOver, modifier = Modifier.weight(1f)) {
                    Text("Start from 1")
                }
            }
        }
    }
}

/** Go to any ashtpadi: all of them in a grid, six to a row, the current one filled. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AshtpadiJumpSheet(
    current: Int,
    count: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text("Go to ashtpadi", style = MaterialTheme.typography.titleLarge)
            Text(
                "You’re on ashtpadi $current",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..count).chunked(COLUMNS).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { n ->
                            AshtpadiTile(n, selected = n == current, onClick = { onPick(n) }, modifier = Modifier.weight(1f))
                        }
                        // Keep a short last row's tiles the same width.
                        repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

private const val COLUMNS = 6

@Composable
private fun AshtpadiTile(n: Int, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = modifier.height(52.dp).semantics { contentDescription = "Ashtpadi $n" },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                "$n",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}
