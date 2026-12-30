package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.presentation.isWatched
import ar.com.cfbc.cantina.feature.games.presentation.truco.text
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ClubTablesViewModel(
    notice: TablesNotice?,
    private val remote: GameTablesRemoteDataSource,
    private val currentTable: CurrentTable,
    sessionStorage: SessionStorage,
) : ViewModel() {
    private val _state = MutableStateFlow(ClubTablesState(notice = notice?.let { UiText.Resource(it.text) }))
    val state: StateFlow<ClubTablesState> = _state.asStateFlow()

    private val eventChannel = Channel<ClubTablesEvent>()
    val events = eventChannel.receiveAsFlow()

    private val refreshes = MutableStateFlow(0)
    private var seating: Job? = null

    init {
        viewModelScope.launch {
            combine(_state.isWatched, sessionStorage.session.map { it?.id }, refreshes, ::Triple)
                .distinctUntilChanged()
                .collectLatest { (isWatched, sessionId) ->
                    if (isWatched && sessionId != null) remote.watchOpenTables(sessionId).collect(::show)
                }
        }
    }

    fun onAction(action: ClubTablesAction) {
        when (action) {
            is ClubTablesAction.OnSitClick -> sit(action.tableId)
            ClubTablesAction.OnRetryClick -> refreshes.update { it + 1 }
        }
    }

    private fun show(result: Result<List<OpenTable>, TableError>) =
        _state.update { state ->
            when (result) {
                is Result.Success -> state.copy(tables = result.data.map { it.toOpenTableUi() }, isOffline = false)
                is Result.Failure -> state.copy(isOffline = true, notice = null)
            }
        }

    private fun sit(tableId: Long) {
        if (_state.value.isSitting) return
        _state.update { it.copy(isSitting = true) }
        seating?.cancel()
        seating =
            viewModelScope.launch {
                val isSeated =
                    currentTable.takeSeat(_state.isWatched, { sit(tableId) }) { error ->
                        _state.update { it.copy(notice = error.toUiText(), isSitting = false) }
                        refreshes.update { it + 1 }
                    }
                if (isSeated) eventChannel.send(ClubTablesEvent.Seated)
                _state.update { it.copy(isSitting = false) }
            }
    }
}
