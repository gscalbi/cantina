package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLayout
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.chooseMove
import ar.com.cfbc.cantina.feature.games.domain.legalMoves
import ar.com.cfbc.cantina.feature.games.domain.viewFor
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Las pausas de la mesa, con las de `design/app/NOTAS.md`. */
internal object ChinchonPace {
    /** La pantalla termina de aparecer antes de repartir. */
    const val BEFORE_DEAL = 350L

    /** Se reparte una carta cada 70 ms y la última tarda en llegar y darse vuelta. */
    private const val DEAL_CARD = 70L
    private const val DEAL_LAST = 450L

    /** Se nota quién juega antes de que robe. */
    const val BEFORE_DRAW = 600L

    /** Además, la carta recién tirada se llega a leer antes de que la levanten. */
    const val BEFORE_PILE = 400L

    /** La carta robada llega a la mano y se nota cuál tira. */
    const val BEFORE_THROW = 800L
    const val AFTER_HAND = 1_600L

    /** Lo que hizo otra persona se llega a ver aunque la siguiente juegue enseguida. */
    const val AFTER_OTHERS = 700L

    /** Un toque apurado, pensado para lo que había antes, no juega lo que acaba de aparecer. */
    const val HASTY_TAP = 500L

    /** En la mesa alcanza con que llegue la última carta: tirar y cortar ya piden elegir una antes. */
    const val CARD_LANDS = 260L

    fun dealing(players: Int): Long = DEAL_CARD * (players * HAND_SIZE + ChinchonStack.SHOWN + 1) + DEAL_LAST
}

internal object ChinchonStack {
    /** Alcanza con las dos de arriba de cada montón: las de abajo no se ven. */
    const val SHOWN = 2
}

class ChinchonViewModel(
    private val savedChinchon: SavedChinchon,
    lastGame: LastGame,
    private val thinkingDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val _state = MutableStateFlow(savedChinchon.match.value.firstState())
    val state: StateFlow<ChinchonState> = _state.asStateFlow()

    /** Si vale robar, tirar, cortar o «Siguiente mano». Se apaga con el primer toque, antes de volver a dibujar. */
    private var acceptsMove = false

    /** La que dejó tapada quien cortó, para verla llegar al pozo. */
    private var cutCard: Card? = null

    init {
        lastGame.set(GameKind.CHINCHON)
        // Con la pantalla tapada, por ejemplo por el pedido, las máquinas esperan.
        val isWatched = _state.subscriptionCount.map { it > 0 }.distinctUntilChanged()
        viewModelScope.launch {
            combine(isWatched, savedChinchon.match) { watched, match -> match?.game?.takeIf { watched } }
                // Acomodar las cartas no es una jugada: la mesa sigue como estaba.
                .distinctUntilChanged()
                .collectLatest { game -> if (game != null) follow(game) }
        }
    }

    fun onAction(action: ChinchonAction) {
        when (action) {
            ChinchonAction.OnStockClick -> {
                play(ChinchonMove.DrawFromStock)
            }

            ChinchonAction.OnPileClick -> {
                play(ChinchonMove.DrawFromPile)
            }

            is ChinchonAction.OnCardClick -> {
                select(action.card)
            }

            is ChinchonAction.OnCardMove -> {
                arrange { hand ->
                    (hand - action.card).inserting(action.index, action.card)
                }
            }

            ChinchonAction.OnSortClick -> {
                arrange { it.sortedByMelds() }
            }

            ChinchonAction.OnThrowClick -> {
                playSelected(ChinchonMove::Discard)
            }

            ChinchonAction.OnCutClick -> {
                playSelected(ChinchonMove::Cut)
            }

            ChinchonAction.OnContinueClick -> {
                goOn()
            }

            ChinchonAction.OnMenuClick -> {
                _state.update { it.copy(sheet = MatchSheet.MENU) }
            }

            ChinchonAction.OnLeaveClick -> {
                _state.update { it.copy(sheet = MatchSheet.LEAVE) }
            }

            ChinchonAction.OnSheetDismiss -> {
                _state.update { it.copy(sheet = null) }
            }

            ChinchonAction.OnLeaveConfirm -> {
                savedChinchon.set(null)
            }
        }
    }

    private fun playSelected(move: (Card.Numbered) -> ChinchonMove) {
        val card = _state.value.selected as? Card.Numbered ?: return
        play(move(card))
    }

    private fun play(move: ChinchonMove) {
        if (!acceptsMove) return
        acceptsMove = false
        play(Me, move)
    }

    private fun play(
        player: ChinchonPlayer,
        move: ChinchonMove,
    ) {
        val match = savedChinchon.match.value ?: return
        match.game
            .play(player, move)
            .onSuccess { game ->
                cutCard = (move as? ChinchonMove.Cut)?.card
                savedChinchon.set(match.next(game))
            }.onFailure { acceptsMove = player == Me }
    }

    private fun select(card: Card) {
        val match = savedChinchon.match.value ?: return
        val state = _state.value
        if (state.step != ChinchonStep.THROWING || card in state.table.blocked) return
        _state.update { it.selecting(card.takeIf { card != state.selected }, match.scene) }
    }

    /** Cambia el orden de la mano, sin la recién robada, que espera aparte hasta tirar. */
    private fun arrange(change: (List<Card>) -> List<Card>) {
        val match = savedChinchon.match.value ?: return
        // Antes de repartir no hay nada para ordenar.
        if (_state.value.table == ChinchonTableUi()) return
        val arranged = match.copy(myCards = change(match.myCards.take(HAND_SIZE)) + match.myCards.drop(HAND_SIZE))
        savedChinchon.set(arranged)
        _state.update { it.arranged(arranged.myCards) }
    }

    /** «Siguiente mano» o, si el partido terminó, cómo salió. */
    private fun goOn() {
        val match = savedChinchon.match.value?.takeIf { acceptsMove } ?: return
        acceptsMove = false
        if (match.isOver) {
            _state.update { it.copy(handOver = null, end = match.scene.toEndUi()) }
            return
        }
        val deck = match.game.rules.deck
        match.game
            .deal(deck.shuffled(Random.Default), deck.shuffled(Random.Default))
            .onSuccess { game ->
                val next = ChinchonMatch(match.level, game)
                _state.value = ChinchonState().playing(next).beforeDeal()
                savedChinchon.set(next)
            }
    }

    /** Muestra cómo está [game] y espera a quien usa la app, o deja ver lo que pasó y sigue. */
    private suspend fun follow(game: ChinchonGame) {
        acceptsMove = false
        val player = game.turn
        when (player) {
            null -> followHandOver()
            Me -> showTable(game)
            else -> followMachine(game, player)
        }
        if (player == null || player == Me) {
            delay(if (player == null) ChinchonPace.HASTY_TAP else ChinchonPace.CARD_LANDS)
            acceptsMove = true
        }
    }

    private suspend fun followHandOver() {
        val match = savedChinchon.match.value ?: return
        val result = match.game.hand.result ?: return
        if (_state.value.handOver == null && _state.value.end == null) {
            _state.update { it.handEnding(it.playing(match), cutCard, match.scene) }
            delay(ChinchonPace.AFTER_HAND)
            _state.update { it.copy(handOver = match.scene.toHandOverUi(result)) }
        }
    }

    private suspend fun followMachine(
        game: ChinchonGame,
        player: ChinchonPlayer,
    ) {
        showTable(game)
        val level = savedChinchon.match.value?.level ?: return
        val hasDrawn =
            game.hand.cards
                .getValue(player)
                .size > HAND_SIZE
        val pause = if (hasDrawn) ChinchonPace.BEFORE_THROW else ChinchonPace.BEFORE_DRAW
        val move =
            coroutineScope {
                val choice = async(thinkingDispatcher) { game.viewFor(player).chooseMove(level, game.hand.pileMoves) }
                delay(pause)
                choice.await()
            }
        if (move == ChinchonMove.DrawFromPile) delay(ChinchonPace.BEFORE_PILE)
        play(player, move)
    }

    /** Con la mesa vacía, primero reparte: a quién le toca y los juegos se ven con las cartas en su lugar. */
    private suspend fun showTable(game: ChinchonGame) {
        if (_state.value.table == ChinchonTableUi()) {
            delay(ChinchonPace.BEFORE_DEAL)
            _state.update { state -> savedChinchon.match.value?.let { state.playing(it).dealing() } ?: state }
            delay(ChinchonPace.dealing(game.hand.players.size))
        }
        _state.update { state -> savedChinchon.match.value?.let(state::playing) ?: state }
    }
}

/** Un partido que recién empieza abre sin cartas, para que se las vea repartir; uno retomado, como estaba. */
private fun ChinchonMatch?.firstState(): ChinchonState {
    if (this == null) return ChinchonState()
    val state = ChinchonState().playing(this)
    val result = game.hand.result
    val isUntouched =
        game.hand.pileMoves.isEmpty() &&
            game.hand.cards.values
                .all { it.size == HAND_SIZE }
    return when {
        result != null -> state.copy(handOver = scene.toHandOverUi(result))
        isUntouched && game.scores.values.all { it == 0 } -> state.beforeDeal()
        else -> state
    }
}

/** Las cartas de las máquinas también se saben: se dibujan tapadas. */
private fun ChinchonState.playing(match: ChinchonMatch): ChinchonState {
    val hand = match.game.hand
    val piles =
        ChinchonTableUi(
            stock = hand.stock.take(ChinchonStack.SHOWN),
            pile = hand.pile.takeLast(ChinchonStack.SHOWN),
            pileCount = hand.pile.size,
        )
    return playing(match.scene, piles, hand.cards)
}
