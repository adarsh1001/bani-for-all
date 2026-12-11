package app.baniforall.ui.search

import androidx.compose.foundation.clickable
import app.baniforall.ui.components.historyRepository
import app.baniforall.ui.components.settingsRepository
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.outlined.History
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.db.SearchHit
import app.baniforall.ui.components.GurbaniLine
import app.baniforall.ui.components.readerSettings
import app.baniforall.ui.components.repository
import app.baniforall.data.ReaderSettings
import app.baniforall.ui.theme.GurmukhiSmallStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(onBack: () -> Unit, onOpenShabad: (shabadId: String, lineId: String) -> Unit) {
    val repo = repository()
    val history = historyRepository()
    val settingsRepo = settingsRepository()
    val vm = viewModel { SearchViewModel(repo, history, settingsRepo) }
    val query by vm.query.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val settings by readerSettings()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        // Until the last-used mode has been read (a few milliseconds), show only
        // the top bar, rather than one input that then flips to the other.
        val currentMode = mode ?: return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .imePadding(), // leave room for the system keyboard
        ) {
            ModeSelector(currentMode, vm::setMode)

            when (currentMode) {
                InputMode.Gurmukhi -> GurmukhiQueryField(query, onClear = vm::clear)
                InputMode.Latin -> LatinQueryField(query, onChange = vm::setQuery, onClear = vm::clear)
            }

            // Opening a shabad, from results or history, also records it in history.
            val open = { hit: SearchHit ->
                hit.shabadId?.let { shabadId ->
                    vm.opened(hit)
                    onOpenShabad(shabadId, hit.id)
                }
                Unit
            }
            Box(Modifier.weight(1f)) {
                // History shows only while the search box is empty; the first
                // letter typed replaces it with results.
                if (query.isEmpty()) {
                    recent?.let { RecentList(it, settings ?: ReaderSettings(), open, vm::clearHistory) }
                } else {
                    ResultsList(query, results, settings ?: ReaderSettings(), open)
                }
            }

            if (currentMode == InputMode.Gurmukhi) {
                GurmukhiKeypad(
                    onLetter = vm::type,
                    onBackspace = vm::backspace,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                )
            }
        }
    }
}

@Composable
private fun ModeSelector(mode: InputMode, onSelect: (InputMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        InputMode.entries.forEachIndexed { index, m ->
            SegmentedButton(
                selected = mode == m,
                onClick = { onSelect(m) },
                shape = SegmentedButtonDefaults.itemShape(index, InputMode.entries.size),
            ) {
                Text(if (m == InputMode.Gurmukhi) "ਗੁਰਮੁਖੀ" else "English")
            }
        }
    }
}

/** Shows the letters typed on the keypad. Read-only, so the system keyboard stays hidden. */
@Composable
private fun GurmukhiQueryField(query: String, onClear: () -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = {},
        readOnly = true,
        textStyle = GurmukhiSmallStyle,
        placeholder = { Text("First letter of each word") },
        trailingIcon = { ClearButton(query, onClear) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    )
}

@Composable
private fun LatinQueryField(query: String, onChange: (String) -> Unit, onClear: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() } // open the keyboard straight away
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text("First letters, e.g. snkp") },
        trailingIcon = { ClearButton(query, onClear) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Search,
        ),
        modifier = Modifier.fillMaxWidth().padding(16.dp).focusRequester(focus),
    )
}

@Composable
private fun ClearButton(query: String, onClear: () -> Unit) {
    if (query.isNotEmpty()) {
        IconButton(onClick = onClear) { Icon(Icons.Default.Clear, contentDescription = "Clear") }
    }
}

@Composable
private fun ResultsList(
    query: String,
    results: List<SearchHit>,
    settings: ReaderSettings,
    onOpen: (SearchHit) -> Unit,
) {
    val message = when {
        query.length < MIN_QUERY_LENGTH -> "Type at least $MIN_QUERY_LENGTH letters"
        results.isEmpty() -> "No matches"
        else -> null
    }
    if (message != null) {
        Text(
            message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
        return
    }
    LazyColumn {
        items(results, key = { it.id }) { hit ->
            HitRow(hit, settings, onOpen)
            HorizontalDivider()
        }
    }
}

/** Shabads opened from search recently, most recent first. */
@Composable
private fun RecentList(
    recent: List<SearchHit>,
    settings: ReaderSettings,
    onOpen: (SearchHit) -> Unit,
    onClear: () -> Unit,
) {
    if (recent.isEmpty()) {
        Text(
            "Shabads you open from search will appear here.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
        return
    }
    LazyColumn {
        item(key = "header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Recent",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClear) { Text("Clear") }
            }
        }
        items(recent, key = { it.id }) { hit ->
            HitRow(hit, settings, onOpen, leadingIcon = Icons.Outlined.History)
            HorizontalDivider()
        }
    }
}

/**
 * One search result: the matched line, then its source and Ang. Results are a
 * list to scan, so the text is slightly smaller than the reader and left-aligned.
 * History rows add a clock icon on the left.
 */
@Composable
private fun HitRow(
    hit: SearchHit,
    settings: ReaderSettings,
    onOpen: (SearchHit) -> Unit,
    leadingIcon: ImageVector? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = hit.shabadId != null) { onOpen(hit) }
            .padding(vertical = 4.dp)
            .padding(start = if (leadingIcon != null) 16.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                leadingIcon,
                contentDescription = "Recently opened",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.weight(1f)) {
            GurbaniLine(
                gurmukhi = hit.gurmukhi,
                translit = hit.translit,
                size = settings.gurmukhiSize * 0.75f,
                vishraamColors = settings.vishraamColors,
                fontWeight = settings.fontWeight,
                lineSpacing = settings.lineSpacing,
                centered = false,
            )
            Text(
                text = listOfNotNull(hit.sourceNameLatn, hit.page?.let { "Ang $it" }).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
