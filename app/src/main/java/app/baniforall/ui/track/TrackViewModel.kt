package app.baniforall.ui.track

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.TrackRepository
import app.baniforall.data.TrackRepository.Companion.DAYS_KEPT
import app.baniforall.data.user.DailyPaathEntity
import app.baniforall.data.user.PaathCounterEntity
import app.baniforall.data.user.SehajPaathEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A sehaj paath with its line's text (null if the line is gone after a data update). */
data class SehajRow(val paath: SehajPaathEntity, val line: String?)

data class TrackState(
    val today: Long,
    val daily: List<DailyPaathEntity>,
    /** (paath ID, day) for every tick in the days shown. */
    val ticks: Set<Pair<Long, Long>>,
    val sehaj: List<SehajRow>,
    val counters: List<PaathCounterEntity>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TrackViewModel(private val track: TrackRepository, gurbani: GurbaniRepository) : ViewModel() {
    private val today = MutableStateFlow(TrackRepository.today())

    /** Checks the date again (on returning to the page, and at midnight). */
    fun refreshToday() {
        today.value = TrackRepository.today()
    }

    init {
        // Only 7 days are ever kept.
        viewModelScope.launch { today.collect { track.pruneTicks(it) } }
    }

    private val ticks = today.flatMapLatest { day ->
        track.ticksSince(day - (DAYS_KEPT - 1)).map { list -> day to list.map { it.paathId to it.day }.toSet() }
    }

    private val sehaj = track.sehajPaaths.mapLatest { list ->
        val lines = gurbani.linesAsHits(list.mapNotNull { it.lineId }).associateBy { it.id }
        list.map { SehajRow(it, it.lineId?.let { id -> lines[id]?.gurmukhi }) }
    }

    /** Null while loading. */
    val state: StateFlow<TrackState?> =
        combine(track.dailyPaaths, ticks, sehaj, track.counters) { daily, (day, tickSet), sehaj, counters ->
            TrackState(day, daily, tickSet, sehaj, counters)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setTick(paathId: Long, day: Long, done: Boolean) {
        viewModelScope.launch { track.setTick(paathId, day, done) }
    }

    fun changeCount(id: Long, delta: Int) {
        viewModelScope.launch { track.changeCount(id, delta) }
    }
}
