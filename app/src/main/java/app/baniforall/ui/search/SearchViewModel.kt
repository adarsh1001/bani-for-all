package app.baniforall.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.HistoryRepository
import app.baniforall.data.SettingsRepository
import app.baniforall.data.db.SearchHit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class InputMode { Gurmukhi, Latin }

/** Fewer letters than this match too many lines to be useful, so we don't search. */
const val MIN_QUERY_LENGTH = 3

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val repository: GurbaniRepository,
    private val history: HistoryRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /**
     * Gurmukhi keypad or English letters. Null until the saved choice has been
     * read, so the screen never shows one input and then flips to the other.
     */
    private val _mode = MutableStateFlow<InputMode?>(null)
    val mode: StateFlow<InputMode?> = _mode.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = settings.searchMode.first()
            _mode.value = InputMode.entries.firstOrNull { it.name == saved } ?: InputMode.Gurmukhi
        }
    }

    /**
     * Results follow the query: wait until typing pauses for 150 ms, then search.
     * mapLatest cancels a search still running when a newer query arrives.
     */
    val results: StateFlow<List<SearchHit>> = _query
        .debounce(150)
        .mapLatest { q -> if (q.length < MIN_QUERY_LENGTH) emptyList() else repository.search(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Recently opened shabads, most recent first, looked up in the gurbani data
     * so they show like search results. Null until the history has been read.
     */
    val recent: StateFlow<List<SearchHit>?> = history.entries
        .mapLatest { entries -> repository.linesAsHits(entries.map { it.lineId }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setQuery(q: String) { _query.value = q }
    fun type(letter: Char) { _query.value += letter }
    fun backspace() { _query.value = _query.value.dropLast(1) }
    fun clear() { _query.value = "" }

    /** Switches input mode, and remembers it for the next time search opens. */
    fun setMode(mode: InputMode) {
        if (mode != _mode.value) {
            _mode.value = mode
            _query.value = ""
            viewModelScope.launch { settings.setSearchMode(mode.name) }
        }
    }

    /** Called when the user opens a shabad, from results or from history. */
    fun opened(hit: SearchHit) {
        val shabadId = hit.shabadId ?: return
        viewModelScope.launch { history.recordOpened(shabadId, hit.id) }
    }

    fun clearHistory() {
        viewModelScope.launch { history.clear() }
    }
}
