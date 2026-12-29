package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLayout
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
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
private object ChinchonPace {
    /** La pantalla termina de aparecer antes de repartir. */
    const val BEFORE_DEAL = 350L

    /** Se reparte una carta cada 70 ms y la última tarda en llegar y darse vuelta. */
    const val DEAL_CARD = 70L
    const val DEAL_LAST = 450L

    /** Se nota quién juega antes de que robe. */
    const val BEFORE_DRAW = 600L

    /** La carta robada llega a la mano y se nota cuál tira. */
    const val BEFORE_THROW = 800L
    const val AFTER_HAND = 1_600L

    /** Un toque apurado, pensado para lo que había antes, no juega lo que acaba de aparecer. */
    const val HASTY_TAP = 500L
}

/** Alcanza con las dos de arriba de cada montón: las de abajo no se ven. */
private const val SHOWN_IN_STACK = 2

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
                selectedCard()?.let { play(ChinchonMove.Discard(it)) }
            }

            ChinchonAction.OnCutClick -> {
                selectedCard()?.let { play(ChinchonMove.Cut(it)) }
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

    private fun selectedCard(): Card.Numbered? = _state.value.selected as? Card.Numbered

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
        _state.update { it.selecting(card.takeIf { card != state.selected }, match) }
    }

    /** Cambia el orden de la mano, sin la recién robada, que espera aparte hasta tirar. */
    private fun arrange(change: (List<Card>) -> List<Card>) {
        val match = savedChinchon.match.value ?: return
        // Antes de repartir no hay nada para ordenar.
        if (_state.value.table == ChinchonTableUi()) return
        val arranged = match.copy(myCards = change(match.myCards.take(HAND_SIZE)) + match.myCards.drop(HAND_SIZE))
        savedChinchon.set(arranged)
        _state.update { it.copy(seats = listOf(it.seats.first().copy(cards = arranged.myCards)) + it.seats.drop(1)) }
    }

    /** «Siguiente mano» o, si el partido terminó, cómo salió. */
    private fun goOn() {
        val match = savedChinchon.match.value ?: return
        if (!acceptsMove) return
        acceptsMove = false
        if (match.isOver) {
            _state.update { it.copy(handOver = null, end = match.game.toEndUi()) }
            return
        }
        val deck = match.game.rules.deck
        match.game
            .deal(deck.shuffled(Random.Default), deck.shuffled(Random.Default))
            .onSuccess { game ->
                val next = ChinchonMatch(match.level, game)
                _state.value = next.emptyTable()
                savedChinchon.set(next)
            }
    }

    /** Muestra cómo está [game] y espera a quien usa la app, o deja ver lo que pasó y sigue. */
    private suspend fun follow(game: ChinchonGame) {
        acceptsMove = false
        when (val player = game.turn) {
            null -> followHandOver()
            Me -> followMyTurn(game)
            else -> followMachine(game, player)
        }
    }

    private suspend fun followHandOver() {
        val match = savedChinchon.match.value ?: return
        val result = match.game.hand.result ?: return
        if (_state.value.handOver == null && _state.value.end == null) {
            _state.update {
                val table = it.playing(match)
                table.copy(
                    // Los puntos cambian recién en la cuenta de la mano.
                    seats = table.seats.zip(it.seats) { new, old -> new.copy(points = old.points, isOut = old.isOut) },
                    table = table.table.copy(cutCard = cutCard),
                    sign = match.game.handOverSign(),
                    text = null,
                )
            }
            delay(ChinchonPace.AFTER_HAND)
            _state.update { it.copy(handOver = match.toHandOverUi(result)) }
        }
        delay(ChinchonPace.HASTY_TAP)
        acceptsMove = true
    }

    private suspend fun followMyTurn(game: ChinchonGame) {
        showTable(game)
        delay(ChinchonPace.HASTY_TAP)
        acceptsMove = true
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
        play(player, chooseMove(game, player, level, pause))
    }

    private suspend fun chooseMove(
        game: ChinchonGame,
        player: ChinchonPlayer,
        level: ChinchonLevel,
        pause: Long,
    ): ChinchonMove =
        coroutineScope {
            val choice = async(thinkingDispatcher) { game.viewFor(player).chooseMove(level, game.hand.pileMoves) }
            delay(pause)
            choice.await()
        }

    /** Con la mesa vacía, primero reparte: a quién le toca y los juegos se ven con las cartas en su lugar. */
    private suspend fun showTable(game: ChinchonGame) {
        if (_state.value.table == ChinchonTableUi()) {
            delay(ChinchonPace.BEFORE_DEAL)
            _state.update { state -> savedChinchon.match.value?.let { state.playing(it).dealing() } ?: state }
            delay(game.dealTime)
        }
        _state.update { state -> savedChinchon.match.value?.let(state::playing) ?: state }
    }
}

private val ChinchonGame.dealTime: Long
    get() {
        val dealt = hand.players.size * HAND_SIZE + SHOWN_IN_STACK + 1
        return ChinchonPace.DEAL_CARD * dealt + ChinchonPace.DEAL_LAST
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
        result != null -> state.copy(handOver = toHandOverUi(result))
        isUntouched && game.scores.values.all { it == 0 } -> emptyTable()
        else -> state
    }
}

/** Antes de repartir: quiénes juegan y cuántos puntos tienen. */
private fun ChinchonMatch.emptyTable(): ChinchonState {
    val state = ChinchonState().playing(this)
    val seats = state.seats.map { it.copy(cards = emptyList(), isPlaying = false) }
    return ChinchonState(target = state.target, seats = seats)
}

private fun ChinchonState.dealing(): ChinchonState =
    copy(
        seats = seats.map { it.copy(isPlaying = false) },
        table = table.copy(melds = emptyList(), blocked = emptySet(), isFresh = true),
        step = ChinchonStep.WAITING,
        sign = null,
        text = null,
    )

/** La mesa como está en [match]. */
private fun ChinchonState.playing(match: ChinchonMatch): ChinchonState {
    val game = match.game
    val hand = game.hand
    val moves = game.legalMoves(Me)
    val throwable = moves.filterIsInstance<ChinchonMove.Discard>().map { it.card }.toSet()
    val step =
        when {
            moves.isEmpty() -> ChinchonStep.WAITING
            throwable.isEmpty() -> ChinchonStep.DRAWING
            else -> ChinchonStep.THROWING
        }
    return copy(
        target = game.rules.target,
        seats =
            game.scores.map { (player, points) ->
                ChinchonSeatUi(
                    name = game.rules.nameOf(player),
                    points = points,
                    cards = if (player == Me) match.myCards else hand.cards[player].orEmpty(),
                    isOut = player !in hand.players,
                    isPlaying = player == game.turn,
                )
            },
        table =
            ChinchonTableUi(
                stock = hand.stock.take(SHOWN_IN_STACK),
                pile = hand.pile.takeLast(SHOWN_IN_STACK),
                pileCount = hand.pile.size,
                blocked = if (step == ChinchonStep.THROWING) match.myCards.toSet() - throwable else emptySet(),
            ),
        step = step,
        sign = game.turnSign(),
        handOver = null,
    ).selecting(selected?.takeIf { it in throwable }, match)
}

/** Con [card] elegida para tirar: qué queda ligado, qué queda suelto y si alcanza para cortar. */
private fun ChinchonState.selecting(
    card: Card?,
    match: ChinchonMatch,
): ChinchonState =
    copy(
        selected = card,
        canCut = match.game.legalMoves(Me).any { it is ChinchonMove.Cut && it.card == card },
        table = table.copy(melds = ChinchonLayout.bestOf(match.myCards - setOfNotNull(card)).melds),
        text = match.turnText(card),
    )
