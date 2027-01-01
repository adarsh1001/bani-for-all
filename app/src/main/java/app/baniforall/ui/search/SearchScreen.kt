package app.baniforall.ui.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.ReaderSettings
import app.baniforall.data.db.AngHit
import app.baniforall.data.db.SearchHit
import app.baniforall.data.db.SourceEntity
import app.baniforall.ui.components.GurbaniLine
import app.baniforall.ui.components.HitText
import app.baniforall.ui.components.PillShape
import app.baniforall.ui.components.RESULT_SIZE
import app.baniforall.ui.components.TopBarInsets
import app.baniforall.ui.components.WithoutAppTextScale
import app.baniforall.ui.components.appTextGrowth
import app.baniforall.ui.components.drawnDensity
import app.baniforall.ui.components.historyRepository
import app.baniforall.ui.components.repository
import app.baniforall.ui.components.settingsRepository
import app.baniforall.ui.components.sharpGurmukhi
import app.baniforall.ui.navigation.pageSettled
import app.baniforall.ui.theme.DEFAULT_GURMUKHI_WEIGHT
import app.baniforall.ui.theme.GurmukhiSmallStyle
import kotlinx.coroutines.delay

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
    // (or taps the keypad's hide key), and stays closed, even after a trip to a
    // shabad and back, until the search field is tapped, the input mode is
    // switched or the query is cleared.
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

    // Design B (keypad canvas, "Search: a rounder search bar"): the back
    // arrow, the search box and the ੳਅੲ / ABC switch share one pill at the
    // top, in place of a title bar.
    Scaffold(
        topBar = {
            SearchBar(
                mode = mode,
                query = query,
                showKeyboard = showKeyboard,
                pageSettled = pageSettled(),
                onBack = onBack,
                onTap = { showKeyboard = true },
                onChange = vm::setQuery,
                onClear = { vm.clear(); showKeyboard = true },
                onMode = { m ->
                    if (m != mode) showKeyboard = true
                    vm.setMode(m)
                },
            )
        },
    ) { innerPadding ->
        // Until the last-used mode has been read (a few milliseconds), show only
        // the back arrow, rather than one input that then flips to the other.
        val currentMode = mode ?: return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .imePadding(), // leave room for the system keyboard
        ) {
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
                    recent?.let { RecentList(it, open, vm::clearHistory) }
                } else {
                    val filterName = sources.firstOrNull { it.id == sourceFilter }?.nameLatn
                    ResultsList(results, filterName, open, onOpenAng)
                }
            }

            if (currentMode == InputMode.Gurmukhi && showKeyboard) {
                // The keypad never follows the app text size: its keys are sized
                // to match the phone's own keyboard, which doesn't change either.
                WithoutAppTextScale {
                    GurmukhiKeypad(
                        onLetter = vm::type,
                        onBackspace = vm::backspace,
                        onClear = vm::clear,
                        onHide = { showKeyboard = false },
                        modifier = Modifier.fillMaxWidth(), // it pads for the navigation bar itself
                    )
                }
            }
        }
    }
}

/**
 * The search pill: back, the search box, Clear (once something's typed) and
 * the input switch. One line at every text size: it grows taller with the
 * text, never to two lines, and the hint shrinks to fit (see [CyclingHint]).
 */
@Composable
private fun SearchBar(
    mode: InputMode?,
    query: String,
    showKeyboard: Boolean,
    pageSettled: Boolean,
    onBack: () -> Unit,
    onTap: () -> Unit,
    onChange: (String) -> Unit,
    onClear: () -> Unit,
    onMode: (InputMode) -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(TopBarInsets)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Surface(shape = PillShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp + appTextGrowth(MaterialTheme.typography.bodyLarge))
                    .padding(start = 4.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Box(Modifier.weight(1f).padding(start = 4.dp)) {
                    when (mode) {
                        InputMode.Gurmukhi -> QueryField(
                            query,
                            InputMode.Gurmukhi,
                            readOnly = true, // typed on the keypad; keeps the system keyboard away
                            showKeyboard = false,
                            pageSettled = pageSettled,
                            onTap = onTap,
                            onChange = {},
                        )
                        InputMode.Latin -> QueryField(query, InputMode.Latin, readOnly = false, showKeyboard, pageSettled, onTap, onChange)
                        null -> {}
                    }
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = onClear) { Icon(Icons.Default.Clear, contentDescription = "Clear") }
                }
                if (mode != null) ModeSwitch(mode, onMode)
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

/**
 * The search box itself: Gurmukhi (read-only, typed on our keypad) or English
 * (the system keyboard, opened with the screen and again when the field is
 * tapped or cleared after a scroll closed it).
 */
@Composable
internal fun QueryField(
    query: String,
    mode: InputMode,
    readOnly: Boolean,
    showKeyboard: Boolean,
    pageSettled: Boolean,
    onTap: () -> Unit,
    onChange: (String) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    if (!readOnly) {
        // Only once the page has stopped sliding (opening, or coming back
        // from a shabad): see pageSettled.
        LaunchedEffect(showKeyboard, pageSettled) {
            if (showKeyboard && pageSettled) {
                focus.requestFocus()
                keyboard?.show()
            }
        }
    }
    val textStyle = when (mode) {
        // A text field, unlike Text, is drawn with LocalDensity itself.
        InputMode.Gurmukhi -> sharpGurmukhi(GurmukhiSmallStyle, density = LocalDensity.current)
        InputMode.Latin -> MaterialTheme.typography.bodyLarge
    }
    // The field keeps its own text and cursor, so the cursor starts after
    // the last letter (coming back from a shabad it used to sit at the
    // start). Changes from outside (Clear, the Gurmukhi keypad) also put it
    // at the end. [pending] holds what we've typed that the query hasn't
    // caught up with yet (it arrives a frame later), so typing fast never
    // gets undone by a query that's one letter behind.
    var value by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    val pending = remember { ArrayDeque<String>() }
    LaunchedEffect(query) {
        val i = pending.indexOf(query)
        if (i >= 0) repeat(i + 1) { pending.removeFirst() }
        else if (query != value.text) value = TextFieldValue(query, TextRange(query.length))
    }
    BasicTextField(
        value = value,
        onValueChange = { new ->
            val changed = new.text != value.text
            value = new
            if (changed) {
                pending.addLast(new.text)
                onChange(new.text)
            }
        },
        readOnly = readOnly,
        singleLine = true,
        textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        interactionSource = rememberTapSource(onTap), // a tap brings the keyboard back
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Search,
        ),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        decorationBox = { field ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) CyclingHint(mode)
                field()
            }
        },
    )
}

/**
 * The empty box's hint, cycling every 2 s: first letters, an example, Ang, an
 * example. Short steps, so each fits beside the switch at the default text
 * size (2 longer hints barely did). Always one line: it shrinks to fit, down
 * to [HINT_MIN_SIZE], and only then ends in "…". Gurmukhi mode shows its
 * examples in Gurmukhi, as typed on the keypad. The English example `ncr` is
 * the same as the home page's tip and README.md.
 */
@Composable
private fun CyclingHint(mode: InputMode) {
    val hints = when (mode) {
        InputMode.Latin -> listOf("First letters", "E.g. ncr", "Or Ang", "E.g. 123")
        InputMode.Gurmukhi -> listOf("First letters", "E.g. ਨਛਰ", "Or Ang", "E.g. ੧੨੩")
    }
    var index by remember(mode) { mutableIntStateOf(0) }
    LaunchedEffect(mode) {
        while (true) {
            delay(HINT_INTERVAL_MS)
            index = (index + 1) % hints.size
        }
    }
    // Every hint gets the same height, so the text doesn't shift up or down
    // between the ones with Gurmukhi and the ones without.
    val style = MaterialTheme.typography.bodyLarge.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = HINT_LINE_HEIGHT,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
    // Gurmukhi just under the size it's typed in (21sp). Relative to the
    // English beside it (em), so both shrink together. The ratio is of drawn
    // sizes: at larger text sizes Android enlarges the two differently.
    val gurmukhi = sharpGurmukhi(GurmukhiSmallStyle.copy(fontSize = 20.sp))
    val gurmukhiSpan = SpanStyle(
        fontFamily = gurmukhi.fontFamily,
        fontWeight = gurmukhi.fontWeight,
        fontSize = with(drawnDensity()) { gurmukhi.fontSize.toPx() / style.fontSize.toPx() }.em,
    )
    AnimatedContent(
        targetState = index,
        transitionSpec = {
            (fadeIn(tween(250)) + slideInVertically(tween(250)) { it / 3 }) togetherWith
                (fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it / 3 })
        },
        label = "search hint",
    ) { i ->
        BasicText(
            buildAnnotatedString {
                append(hints[i])
                val start = hints[i].indexOfFirst { it in '\u0A00'..'\u0A7F' }
                if (start >= 0) addStyle(gurmukhiSpan, start, hints[i].length)
            },
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(
                minFontSize = HINT_MIN_SIZE,
                maxFontSize = style.fontSize,
                // Steps (about 0.25sp) that end at the full size itself, not just
                // below it, so Gurmukhi is drawn at the size [sharpGurmukhi] gave it.
                stepSize = ((style.fontSize.value - HINT_MIN_SIZE.value) / 16.001f).sp,
            ),
        )
    }
}

private const val HINT_INTERVAL_MS = 2_000L
private val HINT_MIN_SIZE = 12.sp

// Room for Sant Lipi at 20sp (it asks for 1.66x its size).
private val HINT_LINE_HEIGHT = 36.sp

/**
 * ੳਅੲ / ABC, a small two-way switch at the end of the search pill: the first
 * three letters of each alphabet (ਗੁਰਮੁਖੀ until 1.9.6). TalkBack says the
 * languages' names.
 */
@Composable
internal fun ModeSwitch(mode: InputMode, onSelect: (InputMode) -> Unit) {
    // A tick you feel when the mode changes; none for tapping the one already on.
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .clip(PillShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        InputMode.entries.forEach { m ->
            val selected = mode == m
            Box(
                Modifier
                    .heightIn(min = 32.dp)
                    .clip(PillShape)
                    .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .selectable(
                        selected = selected,
                        onClick = {
                            // The same click as ticking a daily paath (VirtualKey).
                            if (!selected) haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            onSelect(m)
                        },
                        role = Role.RadioButton,
                    )
                    .semantics { contentDescription = if (m == InputMode.Gurmukhi) "Gurmukhi" else "English" }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (m == InputMode.Gurmukhi) "ੳਅੲ" else "ABC",
                    style = if (m == InputMode.Gurmukhi) {
                        sharpGurmukhi(MaterialTheme.typography.labelLarge.copy(fontSize = MODE_GURMUKHI_SIZE))
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

// Sant Lipi's letters are 0.587x their size tall, Roboto's capitals 0.711x: at
// 17sp ੳਅੲ is as tall as ABC at labelLarge's 14sp (at 14sp it looked smaller).
private val MODE_GURMUKHI_SIZE = 17.sp

/** A row of pills, "All" then each scripture, that limits results to one scripture. */
@Composable
private fun SourceFilter(sources: List<SourceEntity>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        item(key = "all") {
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("All") }, shape = PillShape)
        }
        items(sources, key = { it.id }) { src ->
            FilterChip(
                selected = selected == src.id,
                onClick = { onSelect(src.id) },
                label = { Text(src.nameLatn) },
                shape = PillShape,
            )
        }
    }
}

@Composable
private fun ResultsList(
    result: SearchResult,
    filterName: String?, // the scripture letter results are limited to, if any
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
                HitRow(hit, onOpen, sizeFactor = RESULT_SIZE, verticalPadding = RESULT_ROW_PADDING)
                HorizontalDivider()
            }
            is SearchResult.Angs -> items(result.hits, key = { it.sourceId }) { hit ->
                AngRow(hit) { onOpenAng(hit.sourceId, hit.ang) }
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
private fun AngRow(hit: AngHit, onOpen: () -> Unit) {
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
                size = ReaderSettings.DEFAULT_SIZE * RECENT_SIZE,
                centered = false,
            )
        }
    }
}

/** Shabads opened from search recently, most recent first. */
@Composable
private fun RecentList(
    recent: List<SearchHit>,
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
                onOpen,
                sizeFactor = RECENT_SIZE,
                showSource = false,
                leadingIcon = Icons.Outlined.History,
                verticalPadding = RECENT_ROW_PADDING,
                // As thick as home's Recent searches.
                fontWeight = DEFAULT_GURMUKHI_WEIGHT,
            )
            HorizontalDivider()
        }
    }
}

// Search never follows the reader's settings (size, thickness, spacing, vishraam
// colors, text color): those belong to the reader alone. It always uses
// GurbaniLine's defaults, at its own sizes.

// The Gurmukhi text size of Recent and of an Ang result's first line, as a
// fraction of the reader's default size: 21sp, as in the app's other lists
// (GurmukhiSmallStyle), smaller than results (RESULT_SIZE).
private const val RECENT_SIZE = 21f / ReaderSettings.DEFAULT_SIZE

// Space above and below the text in each Recent row (4dp, then 8dp, looked cramped).
private val RECENT_ROW_PADDING = 12.dp

// The same for result rows (4dp was cramped, 0.1.24).
private val RESULT_ROW_PADDING = 8.dp

/**
 * One search result: the matched line, left-aligned, then (if [showSource]) its
 * source and Ang. History rows drop the source and add a clock icon on the left.
 * [verticalPadding] is the space above and below the row's content.
 */
@Composable
private fun HitRow(
    hit: SearchHit,
    onOpen: (SearchHit) -> Unit,
    sizeFactor: Float,
    showSource: Boolean = true,
    leadingIcon: ImageVector? = null,
    verticalPadding: Dp = 4.dp,
    fontWeight: Int = ReaderSettings.DEFAULT_WEIGHT,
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
                // As in home's Recent searches: 20dp, 12dp from the text. The text
                // brings 16dp of its own, so the icon takes up 4dp less than it draws.
                modifier = Modifier
                    .width(16.dp)
                    .wrapContentWidth(Alignment.Start, unbounded = true)
                    .size(20.dp),
            )
        }
        HitText(hit, Modifier.weight(1f), sizeFactor, showSource, fontWeight)
    }
}
