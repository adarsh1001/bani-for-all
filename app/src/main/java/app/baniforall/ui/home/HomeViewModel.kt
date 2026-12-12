package app.baniforall.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.HistoryRepository
import app.baniforall.data.db.BaniEntity
import app.baniforall.data.db.SearchHit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HomeState {
    data object Loading : HomeState

    /** Nitnem's banis in reading order, and how many banis Other banis lists. */
    data class Loaded(val nitnem: List<BaniEntity>, val otherBaniCount: Int) : HomeState
}

/**
 * A ViewModel survives screen rotation and outlives the composable, so data is
 * loaded once. The UI observes [state] and redraws whenever it changes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: GurbaniRepository,
    private val history: HistoryRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<HomeState>(HomeState.Loading)
    val state: StateFlow<HomeState> = _state.asStateFlow()

    /**
     * The latest shabads opened from search (at most [RECENT_ON_HOME]), looked
     * up in the gurbani data. Null until read, so the page doesn't flash the
     * new-user tip before history loads.
     */
    val recent: StateFlow<List<SearchHit>?> = history.entries
        .mapLatest { entries -> repository.linesAsHits(entries.map { it.lineId }).take(RECENT_ON_HOME) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            val banis = repository.banis().associateBy { it.id }
            _state.value = HomeState.Loaded(
                nitnem = GurbaniRepository.NITNEM.mapNotNull { banis[it] },
                otherBaniCount = repository.otherBanis().size,
            )
        }
    }

    /** Opening a recent shabad moves it to the top of the history, as in search. */
    fun opened(hit: SearchHit) {
        val shabadId = hit.shabadId ?: return
        viewModelScope.launch { history.recordOpened(shabadId, hit.id) }
    }

    companion object {
        const val RECENT_ON_HOME = 3
    }
}
