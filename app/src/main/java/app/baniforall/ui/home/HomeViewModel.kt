package app.baniforall.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.db.BaniEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BaniGroup(val title: String, val banis: List<BaniEntity>)

sealed interface HomeState {
    data object Loading : HomeState
    data class Loaded(val groups: List<BaniGroup>) : HomeState
}

/**
 * A ViewModel survives screen rotation and outlives the composable, so data is
 * loaded once. The UI observes [state] and redraws whenever it changes.
 */
class HomeViewModel(private val repository: GurbaniRepository) : ViewModel() {
    private val _state = MutableStateFlow<HomeState>(HomeState.Loading)
    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val banis = repository.banis().associateBy { it.id }
            fun pick(vararg ids: String) = ids.mapNotNull { banis[it] }

            // A curated list of the most widely read banis, in display order. Other
            // banis in the database stay reachable through search.
            _state.value = HomeState.Loaded(
                listOf(
                    BaniGroup("Nitnem", pick("JAPJ", "JAAP", "TPSS", "BNCP", "ANND")),
                    BaniGroup("Evening", pick("RHRS")),
                    BaniGroup("Night", pick("SHLA")),
                    BaniGroup(
                        "More banis",
                        // Aarti, Asa Ki Vaar, Salok Mehla 9, Shabad Hazare (Guru Arjan
                        // Dev Ji, in Raag Majh), Sukhmani Sahib; Ardaas always last.
                        pick("ARTI", "ASKV", "SLK9", "SHZR", "SKMI", "ARDS"),
                    ),
                )
            )
        }
    }
}
