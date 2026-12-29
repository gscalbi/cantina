package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.foundation.layout.size
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.designsystem.CallStyle
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall.ENVIDO
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall.FALTA_ENVIDO
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall.REAL_ENVIDO
import ar.com.cfbc.cantina.feature.games.domain.FlorCall
import ar.com.cfbc.cantina.feature.games.domain.FlorCall.CONTRAFLOR
import ar.com.cfbc.cantina.feature.games.domain.FlorCall.CONTRAFLOR_AL_RESTO
import ar.com.cfbc.cantina.feature.games.domain.FlorCall.FLOR
import ar.com.cfbc.cantina.feature.games.domain.LastMove
import ar.com.cfbc.cantina.feature.games.domain.MoveKind
import ar.com.cfbc.cantina.feature.games.domain.SeatStatus
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableConnection
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TantoResult
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall.RETRUCO
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall.VALE_CUATRO
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.Accept
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.CallEnvido
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.CallFlor
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.CallTruco
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.Decline
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.Fold
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.PlayCard
import ar.com.cfbc.cantina.feature.games.domain.TrucoView
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheet
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival_inside
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival_short
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_for
import ar.com.cfbc.cantina.feature.games.presentation.truco.Me
import ar.com.cfbc.cantina.feature.games.presentation.truco.Rival
import ar.com.cfbc.cantina.feature.games.presentation.truco.RivalUi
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
class ClubTrucoViewModel(
    private val currentTable: CurrentTable,
) : ViewModel() {
    /** El partido, sin contar los avisos que tapan los botones ni el reloj. */
    private val match = MutableStateFlow(currentTable.value.table.firstState())
    private val machineNotice = MutableStateFlow<ClubNotice?>(null)
    private val turnEnd = MutableStateFlow<TurnEnd?>(null)
    private val connection = currentTable.state.map { it.connection }.distinctUntilChanged()

    val state: StateFlow<TrucoState> =
        combine(match, connection, machineNotice, turnEnd.toClock()) { match, connection, machine, clock ->
            val offline = connection.toNotice()
            match.noticing(offline ?: machine).copy(clock = clock.takeIf { offline == null })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), match.value)

    /** La última que se mostró. */
    private var shown: ClubTable? = null

    /** Lo último que se dijo en voz alta; `null` después de jugar una carta. */
    private var lastSaid: Said? = null

    /** La mano de la que ya se contó cómo terminó el envido o la flor. */
    private var tantoSeenIn: Set<Card>? = null

    /** La versión de la mesa para la que se mandó la última jugada. */
    private var playedVersion: Long? = null
    private var acceptsMove = false
    private var settling: Job? = null

    /** Si el servidor no aceptó una jugada, la mesa vuelve a mostrarse aunque no haya cambiado. */
    private val redraws = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            combine(currentTable.state.mapNotNull { it.table }, redraws, ::Pair)
                .distinctUntilChanged()
                .buffer(Channel.UNLIMITED)
                .collect { (table) -> table.truco?.let { show(table, it) } }
        }
        // Lo que aparece o se va con la conexión no se toca sin querer.
        viewModelScope.launch { connection.collect { settle() } }
    }

    fun onAction(action: TrucoAction) {
        when (action) {
            is TrucoAction.OnCardClick -> play(TrucoMove.PlayCard(action.card))
            is TrucoAction.OnCallClick -> play(action.move)
            TrucoAction.OnContinueClick -> goOn()
            TrucoAction.OnMenuClick -> match.update { it.copy(sheet = MatchSheet.MENU) }
            TrucoAction.OnLeaveClick -> match.update { it.copy(sheet = MatchSheet.LEAVE) }
            TrucoAction.OnSheetDismiss -> match.update { it.copy(sheet = null) }
            TrucoAction.OnLeaveConfirm -> leave()
        }
    }

    private fun leave() {
        match.update { it.copy(sheet = null) }
        viewModelScope.launch { currentTable.leave() }
    }

    private fun play(move: TrucoMove) {
        val view = shown?.truco ?: return
        val isUpToDate = currentTable.value.table?.version == shown?.version
        if (!acceptsMove || !isSettled || !isUpToDate || machineNotice.value != null) return
        // No hace falta contarle a quien usa la app lo que no quiso.
        if (move == TrucoMove.Decline) tantoSeenIn = view.dealt
        playedVersion = shown?.version
        send(TableAction.PlayTruco(move))
    }

    /** Los botones y las cartas se apagan hasta que conteste el servidor. */
    private fun send(action: TableAction) {
        acceptsMove = false
        match.update {
            it.copy(cards = it.cards.copy(isPlayable = false), panel = it.panel.copy(isEnabled = false))
        }
        viewModelScope.launch { currentTable.act(action).onFailure { redraws.update { it + 1 } } }
    }

    /** El botón de un aviso, «Seguir la mano», «Siguiente mano» o, si el partido terminó, cómo salió. */
    private fun goOn() {
        val table = shown ?: return
        when {
            currentTable.value.connection != TableConnection.CONNECTED -> {
                currentTable.retry()
            }

            !isSettled -> {}

            machineNotice.value != null -> {
                settle()
                machineNotice.value = null
            }

            !acceptsMove -> {}

            match.value.stage == TrucoStage.PLAYING -> {
                tantoSeenIn = table.truco?.dealt
                lastSaid = null
                redraws.update { it + 1 }
            }

            table.truco?.winner != null -> {
                match.update { it.copy(stage = TrucoStage.MATCH_OVER) }
            }

            else -> {
                send(TableAction.NextHand)
            }
        }
    }

    private val isSettled: Boolean get() = settling?.isActive != true

    /** Un toque apurado, pensado para lo que había antes, no cuenta. */
    private fun settle(millis: Long = TrucoPace.HASTY_TAP) {
        settling?.cancel()
        settling = viewModelScope.launch { delay(millis) }
    }

    private suspend fun show(
        table: ClubTable,
        view: TrucoView,
    ) {
        val before = shown?.takeIf { it.id == table.id }
        val isNews = before != null && before.version != table.version
        // Si alguien dejó el partido, lo cuenta otra pantalla.
        if (match.value.stage == TrucoStage.MATCH_OVER || table.seats.any { it.status != SeatStatus.PLAYING }) return
        acceptsMove = false
        shown = table
        turnEnd.value = table.turnEndsAt?.takeIf { view.turn != null }?.let { TurnEnd(it, view.turn == Me) }
        if (before == null) {
            // Lo que pasó antes de abrir la mesa ya no se cuenta.
            if (view.tanto != null) tantoSeenIn = view.dealt
        } else if (isNews) {
            lastSaid = table.lastMove?.said(before.truco ?: view)
            val hasMissedTurn = before.truco?.turn == Me && playedVersion != before.version
            showMachineNotice(table, view, hasMissedTurn)
            if (before.truco?.dealt != view.dealt) gather()
        }
        val tanto = view.tanto?.takeIf { tantoSeenIn != view.dealt }
        when {
            view.turn == null -> showHandOver(table, view)
            tanto != null -> showTanto(view, tanto)
            view.turn == Rival -> showRivalTurn(view)
            else -> showMyTurn(view)
        }
    }

    /** El de la jugada propia queda hasta leerlo; el del rival, hasta que juegue. */
    private fun showMachineNotice(
        table: ClubTable,
        view: TrucoView,
        hasMissedTurn: Boolean,
    ) {
        val notice = table.machineNotice(isMyTurn = view.turn == Me, hasMissedTurn)
        if (notice != null) {
            settle()
            machineNotice.value = notice
        } else if (table.lastMove?.seat != 0 && machineNotice.value?.isAboutMe == false) {
            settle()
            machineNotice.value = null
        }
    }

    private suspend fun gather() {
        machineNotice.update { notice -> notice?.takeIf { it.isAboutMe } }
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
            settle()
        }
        match.update { old ->
            val new = old.handOver(view)
            if (!table.isReady || view.winner != null) return@update new
            val waiting = UiText.Resource(Res.string.club_waiting_for, listOf(old.rival.nameInside))
            new.copy(panel = new.panel.copy(text = waiting, rows = emptyList()))
        }
        acceptsMove = true
    }

    private suspend fun showTanto(
        view: TrucoView,
        tanto: TantoResult,
    ) {
        val rivalTanto = view.rivalTantoSaid(tanto)
        val isShown = match.value.panel.title != null
        if (!isShown && (rivalTanto != null || lastSaid?.player == Me)) {
            showWaiting(view, keepsScore = true, pendingCall = null)
            delay(TrucoPace.SPEECH)
        }
        if (!isShown) settle()
        match.update {
            val rivalSays = rivalTanto ?: lastSaid?.takeIf { said -> said.player == Rival }?.toUiText()
            it.playing(view).copy(rivalSays = rivalSays, iSay = null, panel = view.tantoPanel(tanto, it.rival))
        }
        acceptsMove = true
    }

    private suspend fun showRivalTurn(view: TrucoView) {
        waitForDeal()
        showWaiting(view)
        delay(view.pauseToSee())
    }

    private suspend fun showMyTurn(view: TrucoView) {
        waitForDeal()
        settle(if (view.isUntouched) TrucoPace.DEAL else TrucoPace.HASTY_TAP)
        match.update { it.playing(view).saying(view.pendingCall(), lastSaid).copy(panel = view.myTurnPanel(it.rival)) }
        acceptsMove = true
        // Lo que dijo el rival queda hasta que se juegue; lo propio taparía las cartas.
        if (lastSaid?.player == Me) {
            lastSaid = null
            viewModelScope.launch {
                delay(TrucoPace.SPEECH)
                match.update { if (shown?.truco === view) it.copy(iSay = null) else it }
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

/** Las tres que se repartieron, para saber si sigue la misma mano. */
private val TrucoView.dealt: Set<Card> get() = (cards + plays.filter { it.player == Me }.map { it.card }).toSet()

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
        MoveKind.WITHDRAWN,
        MoveKind.TIMED_OUT,
        -> null
    }

/** Un partido que recién empieza abre sin cartas, para que se las vea repartir; uno retomado, como estaba. */
private fun ClubTable?.firstState(): TrucoState {
    val view = this?.truco ?: return TrucoState(isTimed = true)
    val state = TrucoState(target = settings.target, rival = seats[1].toRivalUi(), isTimed = true).playing(view)
    val isNew = view.isUntouched && view.scores.values.all { it == 0 }
    return when {
        view.turn == null -> state.handOver(view)
        isNew -> state.copy(cards = TrucoCardsUi())
        else -> state.copy(panel = view.waitingPanel(state.rival))
    }
}

private fun TableSeat.toRivalUi(): RivalUi =
    name?.let { RivalUi(UiText.DynamicString(it)) } ?: RivalUi(
        name = UiText.Resource(Res.string.club_rival),
        nameInside = UiText.Resource(Res.string.club_rival_inside),
        shortName = UiText.Resource(Res.string.club_rival_short),
    )
