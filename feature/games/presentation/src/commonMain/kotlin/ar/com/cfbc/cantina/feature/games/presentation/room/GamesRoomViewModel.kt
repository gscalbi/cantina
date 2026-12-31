package ar.com.cfbc.cantina.feature.games.presentation.room

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import ar.com.cfbc.cantina.feature.games.presentation.GamesRoute
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import ar.com.cfbc.cantina.feature.games.presentation.bochas.SavedBochas
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.SavedChinchon
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.pointsText
import ar.com.cfbc.cantina.feature.games.presentation.club.rules
import ar.com.cfbc.cantina.feature.games.presentation.club.takeSeat
import ar.com.cfbc.cantina.feature.games.presentation.club.title
import ar.com.cfbc.cantina.feature.games.presentation.club.toOpenTableUi
import ar.com.cfbc.cantina.feature.games.presentation.club.toUiText
import ar.com.cfbc.cantina.feature.games.presentation.club.watchOpenTables
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_table_closed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco_score
import ar.com.cfbc.cantina.feature.games.presentation.isWatched
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import ar.com.cfbc.cantina.feature.games.presentation.toSavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.truco.Me
import ar.com.cfbc.cantina.feature.games.presentation.truco.Rival
import ar.com.cfbc.cantina.feature.games.presentation.truco.SavedTruco
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.Me as MyChinchonSeat

class GamesRoomViewModel(
    savedState: SavedStateHandle,
    savedSudoku: SavedSudoku,
    savedTruco: SavedTruco,
    savedChinchon: SavedChinchon,
    savedBochas: SavedBochas,
    lastGame: LastGame,
    sessionStorage: SessionStorage,
    private val remote: GameTablesRemoteDataSource,
    private val currentTable: CurrentTable,
) : ViewModel() {
    private val _state = MutableStateFlow(GamesRoomState())
    val state: StateFlow<GamesRoomState> = _state.asStateFlow()

    private val eventChannel = Channel<GamesRoomEvent>()
    val events = eventChannel.receiveAsFlow()

    private val refreshes = MutableStateFlow(0)
    private var seating: Job? = null

    init {
        // Se avisa una sola vez, aunque el sistema recree la pantalla.
        if (savedState.remove<Boolean>(GamesRoute::isTableClosed.name) == true) {
            _state.update { it.copy(isWithPeople = true, notice = UiText.Resource(Res.string.club_table_closed)) }
        }
        combine(
            savedChinchon.match,
            savedTruco.match,
            savedSudoku.game,
            savedBochas.match,
            lastGame.kind,
        ) { chinchon, truco, sudoku, bochas, last ->
            val started =
                listOfNotNull(
                    chinchon?.toSavedGameUi(),
                    truco?.toSavedGameUi(),
                    sudoku?.toSavedGameUi(),
                    bochas?.toSavedGameUi(),
                )
            started.find { it.kind == last } ?: started.firstOrNull()
        }.onEach { game -> _state.update { it.copy(savedGame = game) } }.launchIn(viewModelScope)
        currentTable.state
            .onEach { mine ->
                val myTable = mine.table?.takeIf(ClubTable::isTaken)?.toMyTableUi()
                _state.update { it.copy(myTable = myTable, notice = it.notice.takeIf { myTable == null }) }
            }.launchIn(viewModelScope)
        viewModelScope.launch {
            _state.isWatched.collectLatest { isWatched -> if (isWatched) currentTable.follow() }
        }
        sessionStorage.session
            .onEach { session -> _state.update { it.copy(isSignedIn = session != null) } }
            .launchIn(viewModelScope)
        watchTables(sessionStorage)
    }

    fun onAction(action: GamesRoomAction) {
        when (action) {
            is GamesRoomAction.OnTabSelect -> _state.update { it.copy(isWithPeople = action.isWithPeople) }
            is GamesRoomAction.OnSitClick -> sit(action.tableId)
            GamesRoomAction.OnRetryClick -> refreshes.update { it + 1 }
            GamesRoomAction.OnOpenTableClick -> _state.update { it.copy(isChoosingGame = !it.isSitting) }
            GamesRoomAction.OnGameSheetDismiss -> _state.update { it.copy(isChoosingGame = false) }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun watchTables(sessionStorage: SessionStorage) {
        refreshes
            .flatMapLatest { remote.watchOpenTables(sessionStorage, _state.isWatched) }
            .onEach(::show)
            .launchIn(viewModelScope)
    }

    private fun show(open: Result<List<OpenTable>, TableError>?) =
        _state.update { state ->
            state.copy(
                tables = (open as? Result.Success)?.data?.map { it.toOpenTableUi() },
                isOffline = open is Result.Failure,
                notice = state.notice.takeIf { open is Result.Success },
            )
        }

    private fun sit(tableId: Long) {
        if (_state.value.isSitting) return
        _state.update { it.copy(isSitting = true, notice = null) }
        seating?.cancel()
        seating =
            viewModelScope.launch {
                val isSeated =
                    currentTable.takeSeat(_state.isWatched, { sit(tableId) }) { error ->
                        _state.update { it.copy(notice = error.toUiText(), isSitting = false) }
                        refreshes.update { it + 1 }
                    }
                if (isSeated) eventChannel.send(GamesRoomEvent.Seated)
                _state.update { it.copy(isSitting = false) }
            }
    }
}

private fun ClubTable.toMyTableUi(): MyTableUi {
    val scores =
        truco?.scores?.let { listOf(it.getValue(Me), it.getValue(Rival)) }
            ?: bochas?.scores?.let { listOf(it.getValue(BochasPlayer.ONE), it.getValue(BochasPlayer.TWO)) }
    val points = chinchon?.scores?.getValue(MyChinchonSeat)
    return when {
        status == TableStatus.WAITING -> {
            MyTableUi(UiText.Resource(Res.string.club_waiting_rival), settings.title())
        }

        scores != null -> {
            MyTableUi(settings.title(), UiText.Resource(Res.string.games_truco_score, scores))
        }

        points != null -> {
            MyTableUi(settings.title(), UiText.Resource(Res.string.games_chinchon_score, listOf(pointsText(points))))
        }

        else -> {
            MyTableUi(settings.title(), settings.rules())
        }
    }
}
