package app.baniforall.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.HistoryRepository
import app.baniforall.data.SettingsRepository
import app.baniforall.data.db.AngHit
import app.baniforall.data.db.SearchHit
import app.baniforall.data.db.SourceEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class InputMode { Gurmukhi, Latin }

/** Fewer letters than this match too many lines to be useful, so we don't search. */
const val MIN_QUERY_LENGTH = 3

/** What the search box holds, and what it finds. */
sealed interface SearchResult {
    /** Nothing typed: the screen shows Recent instead. */
    data object Empty : SearchResult
    /** Fewer than [MIN_QUERY_LENGTH] letters. */
    data object TooShort : SearchResult
    /** Letters and digits together, which can't match anything. */
    data object Mixed : SearchResult
    /** Letters: matching lines. */
    data class Lines(val hits: List<SearchHit>) : SearchResult
    /** Digits only: that Ang of each scripture that has it. */
    data class Angs(val ang: Int?, val hits: List<AngHit>) : SearchResult
}

/** True for 0-9 and the Gurmukhi digits ੦-੯. */
fun isDigit(c: Char) = c in '0'..'9' || c in '੦'..'੯'

/** True if [query] has any digit, i.e. it's (part of) an Ang number. */
fun hasDigits(query: String) = query.any(::isDigit)

/**
 * The Ang number in [query] if it holds only digits (spaces aside), e.g. "੧੨"
 * → 12. Null if it isn't all digits, or is too long to be a number.
 */
internal fun angNumber(query: String): Int? {
    val chars = query.filterNot { it.isWhitespace() }
    if (chars.isEmpty() || !chars.all(::isDigit)) return null
    return chars.map { if (it in '੦'..'੯') '0' + (it - '੦') else it }.joinToString("").toIntOrNull()
}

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

    /**
     * The source (scripture) results are limited to, by ID; null means all.
     * Starts at all each time search opens from home, and isn't saved.
     */
    private val _sourceFilter = MutableStateFlow<String?>(null)
    val sourceFilter: StateFlow<String?> = _sourceFilter.asStateFlow()

    /** The sources to filter by, in scripture order. Empty until read. */
    val sources: StateFlow<List<SourceEntity>> = flow { emit(repository.searchSources()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val saved = settings.searchMode.first()
            _mode.value = InputMode.entries.firstOrNull { it.name == saved } ?: InputMode.Gurmukhi
        }
    }

    /**
     * Results follow the query and the source filter. Typing waits until it
     * pauses for 150 ms; a filter change searches straight away. mapLatest
     * cancels a search still running when a newer one arrives.
     *
     * Digits search Angs instead of letters: any number of digits (no minimum),
     * exact match (1 is Ang 1, not 11), ignoring the source filter. Digits mixed
     * with letters can't match anything, so they aren't searched.
     */
    val results: StateFlow<SearchResult> = combine(_query.debounce(150), _sourceFilter) { q, src -> q to src }
        .mapLatest { (q, src) ->
            when {
                q.isBlank() -> SearchResult.Empty
                hasDigits(q) -> {
                    val ang = angNumber(q)
                    when {
                        ang == null && q.any { !it.isWhitespace() && !isDigit(it) } -> SearchResult.Mixed
                        ang == null -> SearchResult.Angs(null, emptyList()) // too many digits
                        else -> SearchResult.Angs(ang, repository.angHits(ang))
                    }
                }
                q.length < MIN_QUERY_LENGTH -> SearchResult.TooShort
                else -> SearchResult.Lines(repository.search(q, src))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResult.Empty)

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
    fun setSourceFilter(sourceId: String?) { _sourceFilter.value = sourceId }

    /**
     * Switches input mode, and remembers it for the next time search opens.
     * Starts over: clears the query and the source filter.
     */
    fun setMode(mode: InputMode) {
        if (mode != _mode.value) {
            _mode.value = mode
            _query.value = ""
            _sourceFilter.value = null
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
