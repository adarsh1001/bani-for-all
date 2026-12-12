package app.baniforall.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.FilterChip
import app.baniforall.data.db.AngHit
import app.baniforall.data.db.SourceEntity
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.db.SearchHit
import app.baniforall.ui.components.GurbaniLine
import app.baniforall.ui.components.repository
import app.baniforall.data.ReaderSettings
import app.baniforall.ui.theme.GurmukhiSmallStyle
import androidx.compose.material3.TopAppBarDefaults
import app.baniforall.ui.components.WithoutAppTextScale
import app.baniforall.ui.components.appTextGrowth
import app.baniforall.ui.components.TopBarInsets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenShabad: (shabadId: String, lineId: String) -> Unit,
    onOpenAng: (sourceId: String, ang: Int) -> Unit,
) {
    val repo = repository()
    val history = historyRepository()
    val settingsRepo = settingsRepository()
    val vm = viewModel { SearchViewModel(repo, history, settingsRepo) }
    val query by vm.query.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val sources by vm.sources.collectAsStateWithLifecycle()
    val sourceFilter by vm.sourceFilter.collectAsStateWithLifecycle()

    // Whether the keyboard (the system one in English, the keypad in Gurmukhi)
    // is up. It opens with the screen, closes when the user scrolls the list
    // (or taps the keypad's hide key), and stays closed, even after a trip to a shabad and back, until the search
    // field is tapped, the input mode is switched or the query is cleared.
    var showKeyboard by rememberSaveable { mutableStateOf(true) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(showKeyboard) {
        if (!showKeyboard) focusManager.clearFocus() // closes the system keyboard
    }
    val hideKeyboardOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) showKeyboard = false
                return Offset.Zero // only watching, the list still scrolls
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search") },
                // Taller when the app text size makes the title taller.
                expandedHeight = TopAppBarDefaults.TopAppBarExpandedHeight + appTextGrowth(MaterialTheme.typography.titleLarge),
                windowInsets = TopBarInsets,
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
            ModeSelector(currentMode) { m ->
                if (m != currentMode) showKeyboard = true
                vm.setMode(m)
            }

            val showKeyboardNow = { showKeyboard = true }
            val clear = { vm.clear(); showKeyboard = true }
            when (currentMode) {
                InputMode.Gurmukhi -> GurmukhiQueryField(query, onTap = showKeyboardNow, onClear = clear)
                InputMode.Latin -> LatinQueryField(
                    query,
                    showKeyboard = showKeyboard,
                    onTap = showKeyboardNow,
                    onChange = vm::setQuery,
                    onClear = clear,
                )
            }
            // Filters letter results only: Recent always shows everything, and an
            // Ang search (digits) always shows both scriptures, so it's hidden then.
            if (!hasDigits(query)) SourceFilter(sources, sourceFilter, vm::setSourceFilter)

            // Opening a shabad, from results or history, also records it in history.
            // Opening an Ang doesn't.
            val open = { hit: SearchHit ->
                hit.shabadId?.let { shabadId ->
                    vm.opened(hit)
                    onOpenShabad(shabadId, hit.id)
                }
                Unit
            }
            Box(Modifier.weight(1f).nestedScroll(hideKeyboardOnScroll)) {
                // History shows only while the search box is empty; the first
                // letter typed replaces it with results.
                if (query.isEmpty()) {
                    recent?.let { RecentList(it, SEARCH_TEXT, open, vm::clearHistory) }
                } else {
                    val filterName = sources.firstOrNull { it.id == sourceFilter }?.nameLatn
                    ResultsList(results, filterName, SEARCH_TEXT, open, onOpenAng)
                }
            }

            if (currentMode == InputMode.Gurmukhi && showKeyboard) {
                // The keypad never follows the app text size: its keys are sized
                // to match the phone's own keyboard, which doesn't change either.
                WithoutAppTextScale {
                    GurmukhiKeypad(
                        onLetter = vm::type,
                        onBackspace = vm::backspace,
                        onHide = { showKeyboard = false },
                        modifier = Modifier.fillMaxWidth(), // it pads for the navigation bar itself
                    )
                }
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

/** Calls [onTap] whenever the text field using this interaction source is tapped. */
@Composable
private fun rememberTapSource(onTap: () -> Unit): MutableInteractionSource {
    val source = remember { MutableInteractionSource() }
    val currentOnTap by rememberUpdatedState(onTap)
    LaunchedEffect(source) {
        source.interactions.collect { if (it is PressInteraction.Release) currentOnTap() }
    }
    return source
}

/** Shows the letters typed on the keypad. Read-only, so the system keyboard stays hidden. */
@Composable
private fun GurmukhiQueryField(query: String, onTap: () -> Unit, onClear: () -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = {},
        readOnly = true,
        interactionSource = rememberTapSource(onTap), // a tap brings the keypad back
        textStyle = GurmukhiSmallStyle,
        placeholder = { Text("First letter of each word, or Ang") },
        trailingIcon = { ClearButton(query, onClear) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun LatinQueryField(
    query: String,
    showKeyboard: Boolean,
    onTap: () -> Unit,
    onChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Opens the keyboard when the screen opens, and again when the field is
    // tapped or cleared after a scroll closed it.
    LaunchedEffect(showKeyboard) {
        if (showKeyboard) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        interactionSource = rememberTapSource(onTap),
        placeholder = { Text("First letters, e.g. ncr, or Ang") },
        trailingIcon = { ClearButton(query, onClear) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Search,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
            .focusRequester(focus),
    )
}

/** A row of pills, "All" then each scripture, that limits results to one scripture. */
@Composable
private fun SourceFilter(sources: List<SourceEntity>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        item(key = "all") {
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("All") })
        }
        items(sources, key = { it.id }) { src ->
            FilterChip(
                selected = selected == src.id,
                onClick = { onSelect(src.id) },
                label = { Text(src.nameLatn) },
            )
        }
    }
}

@Composable
private fun ClearButton(query: String, onClear: () -> Unit) {
    if (query.isNotEmpty()) {
        IconButton(onClick = onClear) { Icon(Icons.Default.Clear, contentDescription = "Clear") }
    }
}

@Composable
private fun ResultsList(
    result: SearchResult,
    filterName: String?, // the scripture letter results are limited to, if any
    settings: ReaderSettings,
    onOpen: (SearchHit) -> Unit,
    onOpenAng: (sourceId: String, ang: Int) -> Unit,
) {
    val message = when (result) {
        // Shows for a moment, while the search waits for typing to pause.
        SearchResult.Empty -> return
        SearchResult.TooShort -> "Type at least $MIN_QUERY_LENGTH letters, or an Ang number"
        SearchResult.Mixed -> "Type letters or an Ang number, not both"
        is SearchResult.Lines -> when {
            result.hits.isNotEmpty() -> null
            filterName != null -> "No matches in $filterName"
            else -> "No matches"
        }
        is SearchResult.Angs -> if (result.hits.isEmpty()) "No such Ang" else null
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
        when (result) {
            is SearchResult.Lines -> items(result.hits, key = { it.id }) { hit ->
                HitRow(hit, settings, onOpen, sizeFactor = RESULT_SIZE)
                HorizontalDivider()
            }
            is SearchResult.Angs -> items(result.hits, key = { it.sourceId }) { hit ->
                AngRow(hit, settings) { onOpenAng(hit.sourceId, hit.ang) }
                HorizontalDivider()
            }
            else -> {}
        }
    }
}

/**
 * An Ang search result: the scripture and Ang as the heading, with the Ang's
 * first line under it as a preview. Opens the whole Ang.
 */
@Composable
private fun AngRow(hit: AngHit, settings: ReaderSettings, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.AutoStories,
            contentDescription = null, // the heading says what it is
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(Modifier.weight(1f)) {
            Text(
                "${hit.sourceNameLatn} · Ang ${hit.ang}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            GurbaniLine(
                gurmukhi = hit.firstLine,
                translit = hit.firstLineTranslit,
                size = settings.gurmukhiSize * RECENT_SIZE,
                vishraamColors = settings.vishraamColors,
                fontWeight = settings.fontWeight,
                lineSpacing = settings.lineSpacing,
                centered = false,
            )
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
            HitRow(
                hit,
                settings,
                onOpen,
                sizeFactor = RECENT_SIZE,
                showSource = false,
                leadingIcon = Icons.Outlined.History,
                verticalPadding = RECENT_ROW_PADDING,
            )
            HorizontalDivider()
        }
    }
}

// Search never follows the reader's settings (size, thickness, spacing, vishraam
// colors, text color): those belong to the reader alone. It always uses the
// reader's defaults: size 36, weight 450, spacing 1.4, no vishraam colors.
private val SEARCH_TEXT = ReaderSettings()

// Gurmukhi text size in search, as a fraction of the reader's default size
// (36): results 23.4sp, Recent 18sp. Results are a list to scan, so they are
// smaller than the reader; Recent is smaller still, a compact list of reminders.
private const val RESULT_SIZE = 0.65f
private const val RECENT_SIZE = 0.5f

// Space above and below the text in each Recent row (the owner found 4dp cramped).
private val RECENT_ROW_PADDING = 8.dp

/**
 * One search result: the matched line, left-aligned, then (if [showSource]) its
 * source and Ang. History rows drop the source and add a clock icon on the left.
 * [verticalPadding] is the space above and below the row's content.
 */
@Composable
private fun HitRow(
    hit: SearchHit,
    settings: ReaderSettings,
    onOpen: (SearchHit) -> Unit,
    sizeFactor: Float,
    showSource: Boolean = true,
    leadingIcon: ImageVector? = null,
    verticalPadding: Dp = 4.dp,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = hit.shabadId != null) { onOpen(hit) }
            .padding(vertical = verticalPadding)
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
                size = settings.gurmukhiSize * sizeFactor,
                vishraamColors = settings.vishraamColors,
                fontWeight = settings.fontWeight,
                lineSpacing = settings.lineSpacing,
                centered = false,
            )
            if (showSource) {
                Text(
                    text = listOfNotNull(hit.sourceNameLatn, hit.page?.let { "Ang $it" }).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}
