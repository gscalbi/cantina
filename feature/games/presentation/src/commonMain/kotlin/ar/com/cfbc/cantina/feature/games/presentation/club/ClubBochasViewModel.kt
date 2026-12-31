package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheet
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasAction
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasPace
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasState
import ar.com.cfbc.cantina.feature.games.presentation.bochas.Rival
import ar.com.cfbc.cantina.feature.games.presentation.bochas.finishThrow
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Un partido contra alguien del club. El tiro propio rueda apenas sale, porque acá y en el servidor da lo mismo, pero
 * vale la mesa del servidor: si no lo acepta, la bocha vuelve a la mano.
 */
class ClubBochasViewModel(
    currentTable: CurrentTable,
    seenTable: SeenTable,
    private val thinkingDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val club = ClubMatch(currentTable, seenTable, viewModelScope)

    /** El partido, sin contar los avisos ni el reloj. */
    private val match = MutableStateFlow(currentTable.value.table.firstState())

    val state: StateFlow<BochasState> =
        combine(match, club.overlay) { match, overlay -> match.showing(overlay) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), match.value)

    init {
        viewModelScope.launch { club.tables.collect { table -> table.bochas?.let { show(table, it) } } }
    }

    fun onAction(action: BochasAction) {
        when (action) {
            is BochasAction.OnKindSelect -> match.update { it.copy(kind = action.kind) }
            is BochasAction.OnThrow -> throwMine(action)
            BochasAction.OnThrowSeen -> match.update { it.copy(isThrowSeen = true) }
            BochasAction.OnContinueClick -> club.onContinue(::goOn)
            BochasAction.OnMenuClick -> match.update { it.copy(sheet = MatchSheet.MENU) }
            BochasAction.OnLeaveClick -> match.update { it.copy(sheet = MatchSheet.LEAVE) }
            BochasAction.OnSheetDismiss -> match.update { it.copy(sheet = null) }
            BochasAction.OnLeaveConfirm -> leave()
        }
    }

    private fun throwMine(action: BochasAction.OnThrow) {
        // El reloj de la pantalla va de a un segundo: puede haberse vencido recién.
        val isLate = club.shown?.turnEndsAt?.hasPassedNow() == true
        val canThrow = match.value.isMyTurn && state.value.canThrow
        if (isLate || !canThrow || !club.canPlay) return
        val move = match.value.moveOf(action)
        match.update { it.throwing(move) }
        club.send(TableAction.PlayBochas(move))
    }

    private fun leave() {
        match.update { it.copy(sheet = null) }
        // Si ya terminó, no queda nada que dejar.
        if (club.shown?.bochas?.winner == null) club.leave() else goOn()
    }

    /** «Seguir»: la mano siguiente, cuando también siga el otro, o cómo salió el partido. */
    private fun goOn() {
        val game = club.shown?.bochas ?: return
        when {
            game.winner != null -> {
                // Se puede llegar desde «Retirarme» con la última bocha en movimiento.
                match.update { it.copy(game = game, rolling = null, isMatchOver = true) }
            }

            game.hand.result != null && !match.value.isWaitingRival -> {
                match.update { it.copy(isWaitingRival = true) }
                club.send(TableAction.NextHand)
            }
        }
    }

    private suspend fun show(
        table: ClubTable,
        game: BochasGame,
    ) {
        if (match.value.isMatchOver || table.isLeft || isStillRolling(table)) return
        val isByMachine = table.lastMove?.byMachine == true
        val move = table.moveSince(club.shown)
        if (move == null || move != match.value.rolling) {
            // El propio ya se vio rodar.
            val next = move.takeUnless { table.lastMove?.seat == 0 && !isByMachine }
            returnBocha(table, next)
            club.show(table)
            if (next != null) match.update { it.throwing(next, isByMachine) }
        } else {
            club.show(table)
        }
        match.finishThrow(game, thinkingDispatcher)
        match.update { it.copy(isWaitingRival = table.isReady) }
        // El aviso o el final de la mano aparecen recién ahora.
        if (game.turn == null || isByMachine) club.settle()
        if (game.turn == Rival) {
            delay(BochasPace.MACHINE)
        } else {
            club.acceptsMove = true
            forgetNote(game)
        }
    }

    /** Llegó otra vez la mesa de antes del tiro propio, sin que el servidor haya contestado por él. */
    private fun isStillRolling(table: ClubTable): Boolean =
        club.isSending && match.value.rolling != null && table.version == club.shown?.version

    /**
     * El tiro propio que estaba rodando, si había, no valió: la bocha vuelve a la mano. Se la ve ahí antes de que ruede
     * [next], y recién después se cuenta lo que hizo la máquina.
     */
    private suspend fun returnBocha(
        table: ClubTable,
        next: BochasMove?,
    ) {
        val wasRolling = match.value.rolling != null
        match.update { it.copy(rolling = null, note = it.note.takeIf { club.shown?.version == table.version }) }
        if (wasRolling && next != null) delay(BochasPace.MACHINE)
    }

    private fun forgetNote(game: BochasGame) {
        viewModelScope.launch {
            delay(BochasPace.NOTE)
            match.update { if (it.game === game) it.copy(note = null) else it }
        }
    }
}

/**
 * El tiro que llevó de [before] a esta mesa, si es lo único que pasó. En cualquier otro caso no rueda nada: se muestra
 * la mesa como quedó.
 */
private fun ClubTable.moveSince(before: ClubTable?): BochasMove? =
    lastMove?.bochasMove?.takeIf { before?.id == id && version == before.version + 1 }

/**
 * Mientras rueda una bocha solo se mira la cancha: el aviso y el reloj esperan a que termine el tiro. El de la
 * conexión, solo a que frene: sin ella el tiro no termina.
 */
private fun BochasState.showing(overlay: ClubOverlay): BochasState =
    copy(
        notice = overlay.notice.takeIf { rolling == null || (isThrowSeen && overlay.isOffline) },
        clock = overlay.clock.takeIf { rolling == null },
    )

/** El partido como estaba: lo que pasó antes de abrir la mesa no se vuelve a ver. */
private fun ClubTable?.firstState(): BochasState {
    val game = this?.bochas ?: return BochasState(isTimed = true)
    return BochasState(rival = seats[1].toRivalUi(isOnly = true), game = game, isTimed = true)
}
