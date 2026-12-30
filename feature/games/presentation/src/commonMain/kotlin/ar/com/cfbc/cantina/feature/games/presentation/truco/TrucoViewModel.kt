package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.games.domain.Deck
import ar.com.cfbc.cantina.feature.games.domain.TantoResult
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoView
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

/** Las pausas de la mesa. Las de `design/app/NOTAS.md`, más el tiempo para leer un canto. */
private object TrucoPace {
    /** La pantalla termina de aparecer antes de repartir. */
    const val BEFORE_DEAL = 350L
    const val DEAL = 1_000L
    const val AFTER_CARD = 600L
    const val AFTER_TRICK = 700L
    const val AFTER_HAND = 900L
    const val SPEECH = 1_600L
    const val GATHER = 560L

    /** Un toque apurado, pensado para lo que había antes, no juega lo que acaba de aparecer. */
    const val HASTY_TAP = 500L
}

class TrucoViewModel(
    private val savedTruco: SavedTruco,
    lastGame: LastGame,
    private val thinkingDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val _state = MutableStateFlow(savedTruco.match.value.firstState())
    val state: StateFlow<TrucoState> = _state.asStateFlow()

    /** Lo último que se dijo en voz alta; `null` después de jugar una carta. */
    private var lastSaid: Said? = null

    /** Si vale tocar una carta, un canto o «Seguir». Se apaga con el primer toque, antes de volver a dibujar. */
    private var acceptsMove = false

    init {
        lastGame.set(GameKind.TRUCO)
        // Con la pantalla tapada, por ejemplo por el pedido, la máquina espera.
        val isWatched = _state.subscriptionCount.map { it > 0 }.distinctUntilChanged()
        viewModelScope.launch {
            combine(isWatched, savedTruco.match) { watched, match -> match.takeIf { watched } }
                .collectLatest { match -> if (match != null) follow(match) }
        }
    }

    fun onAction(action: TrucoAction) {
        when (action) {
            is TrucoAction.OnCardClick -> ifAccepted { play(Me, TrucoMove.PlayCard(action.card)) }
            is TrucoAction.OnCallClick -> ifAccepted { play(Me, action.move) }
            TrucoAction.OnContinueClick -> ifAccepted { goOn() }
            TrucoAction.OnMenuClick -> _state.update { it.copy(sheet = MatchSheet.MENU) }
            TrucoAction.OnLeaveClick -> _state.update { it.copy(sheet = MatchSheet.LEAVE) }
            TrucoAction.OnSheetDismiss -> _state.update { it.copy(sheet = null) }
            TrucoAction.OnLeaveConfirm -> savedTruco.set(null)
        }
    }

    private fun ifAccepted(block: () -> Unit) {
        if (!acceptsMove) return
        acceptsMove = false
        block()
    }

    private fun play(
        player: TrucoPlayer,
        move: TrucoMove,
    ) {
        val match = savedTruco.match.value ?: return
        match.game
            .play(player, move)
            .onSuccess { game ->
                lastSaid = match.view.saidWith(move)?.let { Said(player, it) }
                // No hace falta contarle a quien usa la app lo que no quiso, ni otra vez lo que leyó antes de jugar.
                val isKnownByMe = player == Me && (move == TrucoMove.Decline || match.view.tanto != null)
                savedTruco.set(match.copy(game = game, isTantoSeen = match.isTantoSeen || isKnownByMe))
            }.onFailure { acceptsMove = player == Me }
    }

    /** «Seguir la mano», «Siguiente mano» o, si el partido terminó, cómo salió. */
    private fun goOn() {
        val match = savedTruco.match.value ?: return
        when {
            _state.value.stage == TrucoStage.PLAYING -> {
                lastSaid = null
                savedTruco.set(match.copy(isTantoSeen = true))
            }

            match.game.winner != null -> {
                _state.update { it.copy(stage = TrucoStage.MATCH_OVER) }
            }

            else -> {
                _state.update { it.copy(cards = TrucoCardsUi()) }
                viewModelScope.launch {
                    delay(TrucoPace.GATHER)
                    lastSaid = null
                    match.game.deal(Deck.FORTY.shuffled(Random.Default)).onSuccess { game ->
                        savedTruco.set(TrucoMatch(match.level, game))
                    }
                }
            }
        }
    }

    /** Muestra [match] y espera a quien usa la app, o deja leer lo que pasó y sigue. */
    private suspend fun follow(match: TrucoMatch) {
        acceptsMove = false
        val view = match.view
        val tanto = view.tanto?.takeUnless { match.isTantoSeen || view.turn == null }
        when {
            view.turn == null -> followHandOver(view)
            tanto != null -> followTanto(view, tanto)
            view.turn == Machine -> followMachine(match, view)
            else -> followMyTurn(view)
        }
    }

    private suspend fun followHandOver(view: TrucoView) {
        if (_state.value.stage == TrucoStage.PLAYING) {
            showWaiting(view, keepsScore = true)
            delay(if (lastSaid == null) TrucoPace.AFTER_HAND else TrucoPace.SPEECH)
            _state.update { it.handOver(view) }
        }
        delay(TrucoPace.HASTY_TAP)
        acceptsMove = true
    }

    private suspend fun followTanto(
        view: TrucoView,
        tanto: TantoResult,
    ) {
        val rivalTanto = view.rivalTantoSaid(tanto)
        if (rivalTanto != null || lastSaid?.player == Me) {
            // Se lee quién contestó el envido o la flor; un truco sin contestar vuelve a decirse al seguir la mano.
            showWaiting(view, keepsScore = true, pendingCall = null)
            delay(TrucoPace.SPEECH)
        }
        _state.update {
            val rivalSays = rivalTanto ?: lastSaid?.takeIf { said -> said.player == Machine }?.toUiText()
            it.playing(view).copy(rivalSays = rivalSays, iSay = null, panel = view.tantoPanel(tanto))
        }
        delay(TrucoPace.HASTY_TAP)
        acceptsMove = true
    }

    private suspend fun followMachine(
        match: TrucoMatch,
        view: TrucoView,
    ) {
        waitForDeal()
        showWaiting(view)
        val move =
            coroutineScope {
                val machineView = match.game.viewFor(Machine)
                val choice = async(thinkingDispatcher) { machineView.chooseMove(match.level, Random.Default) }
                delay(view.pauseBeforeMachine(lastSaid))
                choice.await()
            }
        play(Machine, move)
    }

    private suspend fun followMyTurn(view: TrucoView) {
        waitForDeal()
        _state.update { it.playing(view).saying(view.pendingCall(), lastSaid).copy(panel = view.myTurnPanel()) }
        delay(if (view.isUntouched) TrucoPace.DEAL else TrucoPace.HASTY_TAP)
        acceptsMove = true
        // Lo que dijo la máquina queda hasta que se juegue; lo propio taparía las cartas.
        if (lastSaid?.player == Me) {
            delay(TrucoPace.SPEECH - TrucoPace.HASTY_TAP)
            lastSaid = null
            _state.update { it.copy(iSay = null) }
        }
    }

    private suspend fun waitForDeal() {
        if (_state.value.cards == TrucoCardsUi() && _state.value.stage == TrucoStage.PLAYING) {
            delay(TrucoPace.BEFORE_DEAL)
        }
    }

    /** Con [keepsScore], los puntos cambian recién al contar de dónde salieron. */
    private fun showWaiting(
        view: TrucoView,
        keepsScore: Boolean = false,
        pendingCall: Said? = view.pendingCall(),
    ) = _state.update { old ->
        val new = old.playing(view).saying(pendingCall, lastSaid).copy(panel = view.waitingPanel())
        if (keepsScore) new.copy(myScore = old.myScore, rivalScore = old.rivalScore) else new
    }
}

private val TrucoMatch.view: TrucoView get() = game.viewFor(Me)

private fun Said.toUiText() = UiText.Resource(text)

/** Recién repartida: nadie jugó ni cantó. */
private val TrucoView.isUntouched: Boolean
    get() = plays.isEmpty() && truco == null && envido == null && flor == null && handResult == null

private fun TrucoView.pauseBeforeMachine(lastSaid: Said?): Long =
    when {
        lastSaid != null -> TrucoPace.SPEECH
        isUntouched -> TrucoPace.DEAL
        plays.size % 2 == 0 -> TrucoPace.AFTER_TRICK
        else -> TrucoPace.AFTER_CARD
    }

/** Un partido que recién empieza abre sin cartas, para que se las vea repartir; uno retomado, como estaba. */
private fun TrucoMatch?.firstState(): TrucoState {
    val view = this?.view ?: return TrucoState()
    val state = TrucoState(target = view.rules.target, level = level).playing(view)
    val isNew = view.isUntouched && view.scores.values.all { it == 0 }
    return when {
        view.turn == null -> state.handOver(view)
        isNew -> state.copy(cards = TrucoCardsUi())
        else -> state.copy(panel = view.waitingPanel())
    }
}

/** La mesa con las cartas y los puntos de [view]. */
private fun TrucoState.playing(view: TrucoView): TrucoState =
    copy(
        myScore = view.scores.getValue(Me),
        rivalScore = view.scores.getValue(Machine),
        cards =
            TrucoCardsUi(
                mine = view.cards,
                rivalCount = view.rivalCardCount,
                tricks = view.tricksUi(),
                isPlayable = view.legalMoves.any { it is TrucoMove.PlayCard },
            ),
        stage = TrucoStage.PLAYING,
    )

/** Los globos: el canto que espera respuesta y lo último que se dijo. */
private fun TrucoState.saying(
    pendingCall: Said?,
    lastSaid: Said?,
): TrucoState {
    val said = listOfNotNull(pendingCall, lastSaid)
    return copy(
        rivalSays = said.find { it.player == Machine }?.toUiText(),
        iSay = said.find { it.player == Me }?.toUiText(),
    )
}

private fun TrucoState.handOver(view: TrucoView): TrucoState {
    val played = view.plays.map { it.card }
    val shown = if (view.tanto?.winner == Machine) view.tantoCards - played.toSet() else emptyList()
    val table = playing(view)
    return table.copy(
        cards = table.cards.copy(rivalShown = shown),
        rivalSays = null,
        iSay = null,
        panel = view.handOverPanel(),
        stage = TrucoStage.HAND_OVER,
    )
}

private fun TrucoView.tricksUi(): List<TrucoTrickUi> =
    plays.chunked(2).mapIndexed { index, trick ->
        TrucoTrickUi(
            rival = trick.find { it.player == Machine }?.card,
            mine = trick.find { it.player == Me }?.card,
            winner = trickWinners.getOrNull(index),
        )
    }
