package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.designsystem.CallStyle
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall
import ar.com.cfbc.cantina.feature.games.domain.FlorCall
import ar.com.cfbc.cantina.feature.games.domain.LastMove
import ar.com.cfbc.cantina.feature.games.domain.MoveKind
import ar.com.cfbc.cantina.feature.games.domain.SeatStatus
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableConnection
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TantoResult
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoView
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheet
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival_inside
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival_short
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_for
import ar.com.cfbc.cantina.feature.games.presentation.truco.Me
import ar.com.cfbc.cantina.feature.games.presentation.truco.Rival
import ar.com.cfbc.cantina.feature.games.presentation.truco.Said
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoAction
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoButtonUi
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoCardsUi
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoPace
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoPanelUi
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoStage
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoState
import ar.com.cfbc.cantina.feature.games.presentation.truco.handOver
import ar.com.cfbc.cantina.feature.games.presentation.truco.isUntouched
import ar.com.cfbc.cantina.feature.games.presentation.truco.myTurnPanel
import ar.com.cfbc.cantina.feature.games.presentation.truco.pendingCall
import ar.com.cfbc.cantina.feature.games.presentation.truco.playing
import ar.com.cfbc.cantina.feature.games.presentation.truco.rivalTantoSaid
import ar.com.cfbc.cantina.feature.games.presentation.truco.saidWith
import ar.com.cfbc.cantina.feature.games.presentation.truco.saying
import ar.com.cfbc.cantina.feature.games.presentation.truco.tantoPanel
import ar.com.cfbc.cantina.feature.games.presentation.truco.toUiText
import ar.com.cfbc.cantina.feature.games.presentation.truco.waitingPanel
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Un partido contra alguien del club. Juega el servidor: acá se muestra cada cambio, con tiempo para leerlo. */
@Suppress("TooManyFunctions") // Una por acción y por momento de la mano.
class ClubTrucoViewModel(
    currentTable: CurrentTable,
    seenTable: SeenTable,
) : ViewModel() {
    private val club = ClubMatch(currentTable, seenTable, viewModelScope)

    /** El partido, sin contar los avisos que tapan los botones ni el reloj. */
    private val match = MutableStateFlow(currentTable.value.table.firstState())

    val state: StateFlow<TrucoState> =
        combine(match, club.overlay) { match, overlay -> match.noticing(overlay.notice).copy(clock = overlay.clock) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), match.value)

    /** Lo último que se dijo en voz alta; `null` después de jugar una carta. */
    private var lastSaid: Said? = null

    /** Si en esta mano ya se contó cómo terminó el envido o la flor. */
    private var isTantoSeen = false

    init {
        viewModelScope.launch { club.tables.collect { table -> table.truco?.let { show(table, it) } } }
    }

    fun onAction(action: TrucoAction) {
        when (action) {
            is TrucoAction.OnCardClick -> play(TrucoMove.PlayCard(action.card))
            is TrucoAction.OnCallClick -> play(action.move)
            TrucoAction.OnContinueClick -> club.onContinue(::goOn)
            TrucoAction.OnMenuClick -> match.update { it.copy(sheet = MatchSheet.MENU) }
            TrucoAction.OnLeaveClick -> match.update { it.copy(sheet = MatchSheet.LEAVE) }
            TrucoAction.OnSheetDismiss -> match.update { it.copy(sheet = null) }
            TrucoAction.OnLeaveConfirm -> leave()
        }
    }

    private fun leave() {
        match.update { it.copy(sheet = null) }
        // Si ya terminó, no queda nada que dejar.
        if (club.shown?.truco?.winner == null) club.leave() else goOn()
    }

    private fun play(move: TrucoMove) {
        val view = club.shown?.truco ?: return
        if (!club.canPlay) return
        // No hace falta contarle a quien usa la app lo que no quiso, ni otra vez lo que leyó antes de jugar.
        if (move == TrucoMove.Decline || view.tanto != null) isTantoSeen = true
        send(TableAction.PlayTruco(move))
    }

    /** Los botones y las cartas se apagan hasta que conteste el servidor. */
    private fun send(action: TableAction) {
        match.update {
            it.copy(cards = it.cards.copy(isPlayable = false), panel = it.panel.copy(isEnabled = false))
        }
        club.send(action)
    }

    /** «Seguir la mano», «Siguiente mano» o, si el partido terminó, cómo salió. */
    private fun goOn() {
        val view = club.shown?.truco ?: return
        when {
            match.value.stage == TrucoStage.PLAYING -> {
                isTantoSeen = true
                lastSaid = null
                club.redraw()
            }

            view.winner != null -> {
                match.update { it.copy(stage = TrucoStage.MATCH_OVER) }
            }

            else -> {
                send(TableAction.NextHand)
            }
        }
    }

    private suspend fun show(
        table: ClubTable,
        view: TrucoView,
    ) {
        if (match.value.stage == TrucoStage.MATCH_OVER || table.isLeft) return
        val before = club.show(table)
        if (before == null) {
            // Lo que pasó antes de abrir la mesa ya no se cuenta.
            isTantoSeen = view.tanto != null
        } else if (before.version != table.version) {
            lastSaid = table.lastMove?.said(before.truco ?: view)
            if (before.truco?.isSameHandAs(view) != true) gather()
        }
        val tanto = view.tanto?.takeUnless { isTantoSeen }
        when {
            view.turn == null -> showHandOver(table, view)
            tanto != null -> showTanto(view, tanto)
            view.turn == Rival -> showRivalTurn(view)
            else -> showMyTurn(view)
        }
    }

    private suspend fun gather() {
        isTantoSeen = false
        club.forgetRivalNotice()
        match.update { it.copy(cards = TrucoCardsUi(), stage = TrucoStage.PLAYING, panel = TrucoPanelUi()) }
        delay(TrucoPace.GATHER)
    }

    private suspend fun showHandOver(
        table: ClubTable,
        view: TrucoView,
    ) {
        if (match.value.stage == TrucoStage.PLAYING) {
            showWaiting(view, keepsScore = true)
            delay(if (lastSaid == null) TrucoPace.AFTER_HAND else TrucoPace.SPEECH)
            club.settle()
        }
        match.update { old ->
            val new = old.handOver(view)
            if (!table.isReady || view.winner != null) return@update new
            val waiting = UiText.Resource(Res.string.club_waiting_for, listOf(old.rival.nameInside))
            new.copy(panel = new.panel.copy(text = waiting, rows = emptyList()))
        }
        club.acceptsMove = true
    }

    private suspend fun showTanto(
        view: TrucoView,
        tanto: TantoResult,
    ) {
        // Un truco sin contestar se dice recién al seguir la mano, con los botones para contestarlo.
        if (lastSaid == view.pendingCall()) lastSaid = null
        val rivalTanto = view.rivalTantoSaid(tanto)
        val isShown = match.value.panel.title != null
        if (!isShown && (rivalTanto != null || lastSaid?.player == Me)) {
            showWaiting(view, keepsScore = true, pendingCall = null)
            delay(TrucoPace.SPEECH)
        }
        if (!isShown) club.settle()
        match.update {
            val rivalSays = rivalTanto ?: lastSaid?.takeIf { said -> said.player == Rival }?.toUiText()
            it.playing(view).copy(rivalSays = rivalSays, iSay = null, panel = view.tantoPanel(tanto, it.rival))
        }
        club.acceptsMove = true
    }

    private suspend fun showRivalTurn(view: TrucoView) {
        waitForDeal()
        showWaiting(view)
        delay(view.pauseToSee())
    }

    private suspend fun showMyTurn(view: TrucoView) {
        waitForDeal()
        club.settle(if (view.isUntouched) TrucoPace.DEAL else TrucoPace.HASTY_TAP)
        match.update { it.playing(view).saying(view.pendingCall(), lastSaid).copy(panel = view.myTurnPanel(it.rival)) }
        club.acceptsMove = true
        // Lo que dijo el rival queda hasta que se juegue; lo propio taparía las cartas.
        if (lastSaid?.player == Me) {
            lastSaid = null
            viewModelScope.launch {
                delay(TrucoPace.SPEECH)
                match.update { if (club.shown?.truco === view) it.copy(iSay = null) else it }
            }
        }
    }

    private suspend fun waitForDeal() {
        if (match.value.cards == TrucoCardsUi()) delay(TrucoPace.BEFORE_DEAL)
    }

    /** Con [keepsScore], los puntos cambian recién al contar de dónde salieron. */
    private fun showWaiting(
        view: TrucoView,
        keepsScore: Boolean = false,
        pendingCall: Said? = view.pendingCall(),
    ) = match.update { old ->
        val new = old.playing(view).saying(pendingCall, lastSaid).copy(panel = view.waitingPanel(old.rival))
        if (keepsScore) new.copy(myScore = old.myScore, rivalScore = old.rivalScore) else new
    }

    /** Si el rival contesta enseguida, igual se llega a ver lo de antes. */
    private fun TrucoView.pauseToSee(): Long =
        when {
            lastSaid != null -> TrucoPace.SPEECH
            isUntouched -> TrucoPace.DEAL
            plays.size % 2 == 0 -> TrucoPace.AFTER_TRICK
            else -> TrucoPace.AFTER_CARD
        }
}

/** Las tres que se repartieron. */
private val TrucoView.dealt: Set<Card> get() = (cards + plays.filter { it.player == Me }.map { it.card }).toSet()

/** Pueden repartirse las mismas tres dos veces seguidas, pero la mano va cambiando. */
private fun TrucoView.isSameHandAs(other: TrucoView): Boolean = mano == other.mano && dealt == other.dealt

private fun TrucoState.noticing(notice: ClubNotice?): TrucoState {
    if (notice == null || stage == TrucoStage.MATCH_OVER) return this
    val button = notice.button?.let { TrucoButtonUi(it, TrucoAction.OnContinueClick, CallStyle.Primary) }
    return copy(
        cards = cards.copy(isPlayable = false),
        panel = TrucoPanelUi(notice.title, notice.text, rows = listOfNotNull(button?.let(::listOf))),
    )
}

private fun LastMove.said(before: TrucoView): Said? {
    val text = kind.toMove()?.let(before::saidWith) ?: return null
    return Said(if (seat == 0) Me else Rival, text)
}

/** Lo que se dice en voz alta; `null` si es una carta o no es del truco. */
private fun MoveKind.toMove(): TrucoMove? =
    when (this) {
        MoveKind.TRUCO -> TrucoMove.CallTruco(TrucoCall.TRUCO)

        MoveKind.RETRUCO -> TrucoMove.CallTruco(TrucoCall.RETRUCO)

        MoveKind.VALE_CUATRO -> TrucoMove.CallTruco(TrucoCall.VALE_CUATRO)

        MoveKind.ENVIDO -> TrucoMove.CallEnvido(EnvidoCall.ENVIDO)

        MoveKind.REAL_ENVIDO -> TrucoMove.CallEnvido(EnvidoCall.REAL_ENVIDO)

        MoveKind.FALTA_ENVIDO -> TrucoMove.CallEnvido(EnvidoCall.FALTA_ENVIDO)

        MoveKind.FLOR -> TrucoMove.CallFlor(FlorCall.FLOR)

        MoveKind.CONTRAFLOR -> TrucoMove.CallFlor(FlorCall.CONTRAFLOR)

        MoveKind.CONTRAFLOR_AL_RESTO -> TrucoMove.CallFlor(FlorCall.CONTRAFLOR_AL_RESTO)

        MoveKind.ACCEPT -> TrucoMove.Accept

        MoveKind.DECLINE -> TrucoMove.Decline

        MoveKind.FOLD -> TrucoMove.Fold

        MoveKind.PLAY_CARD,
        MoveKind.DRAW_FROM_STOCK,
        MoveKind.DRAW_FROM_PILE,
        MoveKind.DISCARD,
        MoveKind.CUT,
        MoveKind.BOCHIN,
        MoveKind.ARRIME,
        MoveKind.BOCHAZO,
        MoveKind.WITHDRAWN,
        MoveKind.TIMED_OUT,
        -> null
    }

/** Un partido que recién empieza abre sin cartas, para que se las vea repartir; uno retomado, como estaba. */
private fun ClubTable?.firstState(): TrucoState {
    val view = this?.truco ?: return TrucoState(isTimed = true)
    val state =
        TrucoState(
            target = settings.target,
            rival = seats[1].toRivalUi(isOnly = true),
            isTimed = true,
        ).playing(view)
    val isNew = view.isUntouched && view.scores.values.all { it == 0 }
    return when {
        view.turn == null -> state.handOver(view)
        isNew -> state.copy(cards = TrucoCardsUi())
        else -> state.copy(panel = view.waitingPanel(state.rival))
    }
}
