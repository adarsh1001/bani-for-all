package app.baniforall.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.baniforall.data.BookmarksRepository
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.HistoryRepository
import app.baniforall.data.SettingsRepository
import app.baniforall.data.db.BaniEntity
import app.baniforall.data.db.SearchHit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A bookmark as shown on the home page: its folder and its saved line. */
data class HomeBookmark(val shabadId: String, val lineId: String, val folderName: String, val folderColor: Int, val hit: SearchHit)

sealed interface HomeState {
    data object Loading : HomeState

    /** Nitnem's banis in reading order, and how many banis More banis lists. */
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
    bookmarks: BookmarksRepository,
    settings: SettingsRepository,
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

    /**
     * The latest [BOOKMARKS_ON_HOME] bookmarks, newest first, with their
     * folders and saved lines. Shabads whose line is missing after a data
     * update are skipped. Null until read.
     */
    val latestBookmarks: StateFlow<List<HomeBookmark>?> = bookmarks.latest(BOOKMARKS_ON_HOME)
        .mapLatest { saved ->
            val hits = repository.linesAsHits(saved.map { it.lineId }).associateBy { it.id }
            saved.mapNotNull { b -> hits[b.lineId]?.let { HomeBookmark(b.shabadId, b.lineId, b.folderName, b.folderColor, it) } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** How many shabads are bookmarked, for the Bookmarks tile. */
    val bookmarkCount: StateFlow<Int> = bookmarks.count
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    init {
        // Read once here so More banis has its pins on its first frame.
        viewModelScope.launch { settings.pinnedBanis.first() }
        viewModelScope.launch {
            _state.value = HomeState.Loaded(
                nitnem = repository.nitnemBanis(),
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
        const val BOOKMARKS_ON_HOME = 5
    }
}
