package app.baniforall.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.db.SearchHit
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

enum class InputMode { Gurmukhi, Latin }

class SearchViewModel(private val repository: GurbaniRepository) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _mode = MutableStateFlow(InputMode.Gurmukhi)
    val mode: StateFlow<InputMode> = _mode.asStateFlow()

    /**
     * Results follow the query: wait until typing pauses for 150 ms, then search.
     * mapLatest cancels a search still running when a newer query arrives.
     */
    @OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val results: StateFlow<List<SearchHit>> = _query
        .debounce(150)
        .mapLatest { q -> if (q.length < 2) emptyList() else repository.search(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(q: String) { _query.value = q }
    fun type(letter: Char) { _query.value += letter }
    fun backspace() { _query.value = _query.value.dropLast(1) }
    fun clear() { _query.value = "" }

    fun setMode(mode: InputMode) {
        if (mode != _mode.value) {
            _mode.value = mode
            _query.value = ""
        }
    }
}
