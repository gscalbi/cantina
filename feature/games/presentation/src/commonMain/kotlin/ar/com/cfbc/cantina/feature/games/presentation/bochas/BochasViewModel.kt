package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.chooseMove
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * El partido contra la máquina. Cada tiro se juega y se guarda apenas sale: lo que rueda en la pantalla ya pasó, y si
 * se cierra la app no se puede volver a tirar.
 */
class BochasViewModel(
    private val savedBochas: SavedBochas,
    lastGame: LastGame,
    private val thinkingDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val _state =
        MutableStateFlow(savedBochas.match.value?.let { BochasState(game = it.game) } ?: BochasState())
    val state: StateFlow<BochasState> = _state.asStateFlow()

    /** Si la pantalla ya mostró el último tiro entero. */
    private val isThrowSeen = MutableStateFlow(true)

    /** Si vale tirar o tocar «Seguir». Se apaga con la primera vez, antes de volver a dibujar. */
    private var acceptsMove = false

    init {
        lastGame.set(GameKind.BOCHAS)
        // Con la pantalla tapada, por ejemplo por el pedido, la máquina espera.
        val isWatched = _state.subscriptionCount.map { it > 0 }.distinctUntilChanged()
        viewModelScope.launch {
            combine(isWatched, savedBochas.match) { watched, match -> match.takeIf { watched } }
                .collectLatest { match -> if (match != null) follow(match) }
        }
    }

    fun onAction(action: BochasAction) {
        when (action) {
            is BochasAction.OnKindSelect -> _state.update { it.copy(kind = action.kind) }
            is BochasAction.OnThrow -> ifAccepted { throwMine(action.aim, action.power) }
            BochasAction.OnThrowSeen -> isThrowSeen.value = true
            BochasAction.OnContinueClick -> ifAccepted { goOn() }
            BochasAction.OnMenuClick -> _state.update { it.copy(sheet = MatchSheet.MENU) }
            BochasAction.OnLeaveClick -> _state.update { it.copy(sheet = MatchSheet.LEAVE) }
            BochasAction.OnSheetDismiss -> _state.update { it.copy(sheet = null) }
            BochasAction.OnLeaveConfirm -> savedBochas.set(null)
        }
    }

    private fun ifAccepted(block: () -> Unit) {
        if (!acceptsMove) return
        acceptsMove = false
        block()
    }

    private fun throwMine(
        aim: Int,
        power: Int,
    ) {
        val state = _state.value
        val kind = if (state.hand.bochin == null) BochasThrow.BOCHIN else state.kind
        play(Me, BochasMove(kind, aim, power))
    }

    private fun play(
        player: BochasPlayer,
        move: BochasMove,
    ) {
        val match = savedBochas.match.value ?: return
        match.game
            .play(player, move)
            .onSuccess { game ->
                isThrowSeen.value = false
                _state.update { it.copy(rolling = move, kind = BochasThrow.ARRIME, note = null) }
                savedBochas.set(match.copy(game = game))
            }.onFailure { acceptsMove = player == Me }
    }

    /** «Seguir»: la mano siguiente o, si el partido terminó, cómo salió. */
    private fun goOn() {
        val match = savedBochas.match.value ?: return
        if (match.game.winner != null) {
            _state.update { it.copy(isMatchOver = true) }
        } else {
            match.game
                .nextHand()
                .onSuccess { savedBochas.set(match.copy(game = it)) }
                .onFailure { acceptsMove = true }
        }
    }

    /** Termina de mostrar el último tiro y después espera a quien usa la app o a la máquina. */
    private suspend fun follow(match: BochasMatch) {
        acceptsMove = false
        showThrow(match)
        val hand = match.game.hand
        if (hand.bochin == null) _state.update { it.copy(note = hand.starter.startsText(it.rival)) }
        when {
            hand.result != null -> {
                delay(BochasPace.HASTY_TAP)
                acceptsMove = true
            }

            match.game.turn == Rival -> {
                followMachine(match)
            }

            else -> {
                acceptsMove = true
                delay(BochasPace.NOTE)
                _state.update { it.copy(note = null) }
            }
        }
    }

    /** Muestra cómo quedó cuando está todo quieto. Lo que se anuló sigue a la vista mientras se lee por qué. */
    private suspend fun showThrow(match: BochasMatch) {
        val shown = _state.value
        val outcome =
            shown.rolling?.let { move ->
                withContext(thinkingDispatcher) { shown.game.outcomeOf(move, after = match.game, shown.rival) }
            }
        isThrowSeen.first { it }
        if (outcome?.isVoid == true) {
            _state.update { it.copy(note = outcome.note) }
            delay(BochasPace.VOID)
        }
        val note = if (outcome == null) shown.note else outcome.note.takeUnless { outcome.isVoid }
        _state.update { it.copy(game = match.game, rolling = null, note = note) }
    }

    private suspend fun followMachine(match: BochasMatch) {
        val move =
            coroutineScope {
                val choice = async(thinkingDispatcher) { match.game.chooseMove(match.level, Random.Default) }
                delay(BochasPace.MACHINE)
                choice.await()
            }
        play(Rival, move)
    }
}
