package app.baniforall.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.baniforall.data.db.LineEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What the reader shows. Banis have a Gurmukhi title with the English name under
 * it; shabads have their source as the title and the Ang as [subtitle].
 * [sourceIds]: the scriptures the lines come from, for which translations
 * cover them (Reader settings > Translation).
 */
data class ReaderContent(
    val titleGuru: String?,
    val titleLatn: String?,
    val lines: List<LineEntity>,
    val subtitle: String? = null,
    val sourceIds: Set<String> = emptySet(),
)

sealed interface ReaderState {
    data object Loading : ReaderState
    data object NotFound : ReaderState
    data class Loaded(val content: ReaderContent) : ReaderState
}

/** Loads a list of lines once. Used for both banis and shabads. */
class ReaderViewModel(load: suspend () -> ReaderContent?) : ViewModel() {
    private val _state = MutableStateFlow<ReaderState>(ReaderState.Loading)
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val content = load()
            _state.value = if (content == null || content.lines.isEmpty()) ReaderState.NotFound
            else ReaderState.Loaded(content)
        }
    }
}
