package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.MoveKind
import ar.com.cfbc.cantina.feature.games.domain.MyTable
import ar.com.cfbc.cantina.feature.games.domain.SeatStatus
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableConnection
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_im_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_i_timed_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_i_withdrew
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival_timed_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival_withdrew
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_winner_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_lost_match
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_match
import ar.com.cfbc.cantina.feature.games.presentation.isWatched
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Sigue la mesa propia mientras se la mira: espera a que se complete, abre el juego y cuenta si alguien lo dejó. */
class ClubTableViewModel(
    private val currentTable: CurrentTable,
) : ViewModel() {
    private val _state = MutableStateFlow(ClubTableState())
    val state: StateFlow<ClubTableState> = _state.asStateFlow()

    private val eventChannel = Channel<ClubTableEvent>()
    val events = eventChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            _state.isWatched.collectLatest { isWatched -> if (isWatched) currentTable.follow() }
        }
        viewModelScope.launch { currentTable.state.collect(::show) }
    }

    fun onAction(action: ClubTableAction) {
        when (action) {
            ClubTableAction.OnStartClick -> send { currentTable.act(TableAction.Start) }
            ClubTableAction.OnStandClick -> send { currentTable.leave() }
            ClubTableAction.OnRetryClick -> currentTable.retry()
        }
    }

    private suspend fun show(mine: MyTable) {
        val stage = _state.value.stage
        val table = mine.table
        _state.update { it.copy(isOffline = mine.connection == TableConnection.LOST) }
        when {
            // El final queda hasta que se vuelve a la sala, aunque la mesa ya no esté.
            stage == ClubStage.OVER || !mine.isKnown -> {}

            // En el chinchón los demás siguen: no hay un final para contar.
            table?.winner == null && table?.seats?.first()?.status == SeatStatus.WITHDRAWN -> {
                eventChannel.send(ClubTableEvent.Left)
            }

            table != null -> {
                _state.update { it.showing(table) }
            }

            // Levantarse también deja sin mesa.
            stage == ClubStage.WAITING && !_state.value.isSending -> {
                eventChannel.send(ClubTableEvent.Closed)
            }

            else -> {
                eventChannel.send(ClubTableEvent.Left)
            }
        }
    }

    private fun send(request: suspend () -> EmptyResult<TableError>) {
        if (_state.value.isSending) return
        _state.update { it.copy(isSending = true, error = null) }
        viewModelScope.launch {
            // Si mientras tanto empezó o se cerró, ya se ve en la mesa.
            request().onFailure { error ->
                if (error is TableError.Network) _state.update { it.copy(error = error.toUiText()) }
            }
            _state.update { it.copy(isSending = false) }
        }
    }
}

private fun ClubTableState.showing(table: ClubTable): ClubTableState {
    if (table.status == TableStatus.WAITING) {
        return copy(stage = ClubStage.WAITING, waiting = table.toWaitingTableUi())
    }
    val end = table.earlyEnd()
    val stage =
        when {
            end != null -> ClubStage.OVER
            table.settings.game == ClubGame.TRUCO -> ClubStage.TRUCO
            table.settings.game == ClubGame.BOCHAS -> ClubStage.BOCHAS
            else -> ClubStage.CHINCHON
        }
    return copy(stage = stage, end = end)
}

private fun ClubTable.toWaitingTableUi() =
    WaitingTableUi(
        game = settings.game,
        title = settings.title(),
        code = code,
        others = seats.drop(1).map { it.name.orSomeone() },
        freeSeats = settings.seatCount - seats.size,
        isOpener = isOpener,
    )

/** Cómo terminó si alguien se retiró o dejó pasar su tiempo; `null` si sigue o si terminó jugando. */
private fun ClubTable.earlyEnd(): TableEndUi? {
    val leaver = lastMove?.takeIf { it.kind.isLeaving }
    val winnerName = winner?.let { seats[it].name.orSomeone() }
    val mine = seats.first().status
    return when {
        mine == SeatStatus.WITHDRAWN && winnerName != null -> {
            TableEndUi(
                game = settings.game,
                hasWon = false,
                title = UiText.Resource(Res.string.club_i_withdrew),
                text = UiText.Resource(Res.string.club_winner_text, listOf(winnerName)),
            )
        }

        mine == SeatStatus.TIMED_OUT -> {
            TableEndUi(
                game = settings.game,
                hasWon = false,
                title =
                    winnerName?.let { UiText.Resource(Res.string.truco_lost_match, listOf(it)) }
                        ?: UiText.Resource(Res.string.chinchon_im_out),
                text = UiText.Resource(Res.string.club_i_timed_out),
            )
        }

        winner == 0 && leaver != null -> {
            val isTimedOut = leaver.kind == MoveKind.TIMED_OUT
            TableEndUi(
                game = settings.game,
                hasWon = true,
                title = UiText.Resource(Res.string.truco_won_match),
                text =
                    UiText.Resource(
                        if (isTimedOut) Res.string.club_rival_timed_out else Res.string.club_rival_withdrew,
                        listOf(seats[leaver.seat].name.orSomeone()),
                    ),
            )
        }

        else -> {
            null
        }
    }
}
