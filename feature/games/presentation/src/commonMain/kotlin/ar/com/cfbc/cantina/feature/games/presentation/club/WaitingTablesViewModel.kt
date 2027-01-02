package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.presentation.isWatched
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlin.time.Duration.Companion.seconds

private val BarPause = 15.seconds

/** Cuántas mesas esperan gente, para la barra de la app. Se consulta mientras está a la vista. */
class WaitingTablesViewModel(
    remote: GameTablesRemoteDataSource,
    sessionStorage: SessionStorage,
) : ViewModel() {
    private val _state = MutableStateFlow(0)
    val state: StateFlow<Int> = _state.asStateFlow()

    init {
        remote
            .watchOpenTables(sessionStorage, _state.isWatched, BarPause)
            .onEach { tables -> _state.value = (tables as? Result.Success)?.data.orEmpty().size }
            .launchIn(viewModelScope)
    }
}
