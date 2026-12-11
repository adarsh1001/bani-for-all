package app.baniforall.ui.search

import androidx.compose.foundation.clickable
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
    val vm = viewModel { SearchViewModel(repo) }
    val query by vm.query.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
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
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .imePadding(), // leave room for the system keyboard
        ) {
            ModeSelector(mode, vm::setMode)

            when (mode) {
                InputMode.Gurmukhi -> GurmukhiQueryField(query, onClear = vm::clear)
                InputMode.Latin -> LatinQueryField(query, onChange = vm::setQuery, onClear = vm::clear)
            }

            Box(Modifier.weight(1f)) {
                ResultsList(query, results, settings ?: ReaderSettings(), onOpenShabad)
            }

            if (mode == InputMode.Gurmukhi) {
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
        placeholder = { Text("First letters, e.g. sjnmk") },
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
    onOpenShabad: (String, String) -> Unit,
) {
    if (query.length >= 2 && results.isEmpty()) {
        Text(
            "No matches",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
        return
    }
    LazyColumn {
        items(results, key = { it.id }) { hit ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = hit.shabadId != null) { hit.shabadId?.let { onOpenShabad(it, hit.id) } }
                    .padding(vertical = 4.dp)
            ) {
                // Results are a list to scan, so slightly smaller and left-aligned.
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
            HorizontalDivider()
        }
    }
}
