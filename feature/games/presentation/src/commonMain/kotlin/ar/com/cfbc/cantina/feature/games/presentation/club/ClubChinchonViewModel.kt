package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonHandResult
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonView
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.SeatStatus
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheet
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonAction
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonHandOverUi
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonPace
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonScene
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonState
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonStep
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonTableUi
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.HAND_SIZE
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.Me
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.arranged
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.beforeDeal
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.dealing
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.handEnding
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.inserting
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.keepingPlaceIn
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.playing
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.selecting
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.sortedByMelds
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.toEndUi
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.toHandOverUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_leave_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_for
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_others
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_leave_text
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Un partido de dos a cuatro del club. Juega el servidor: acá se muestra cada cambio, con tiempo para verlo. */
@Suppress("TooManyFunctions") // Una por acción y por momento de la mano.
class ClubChinchonViewModel(
    currentTable: CurrentTable,
    seenTable: SeenTable,
) : ViewModel() {
    private val club = ClubMatch(currentTable, seenTable, viewModelScope)
    private val pieces = ChinchonPieces()

    /** Las cartas propias, como se las fue acomodando. */
    private var cards = emptyList<Card>()

    /** El partido, sin contar los avisos que tapan los botones ni el reloj. */
    private val match = MutableStateFlow(currentTable.value.table.firstState())

    val state: StateFlow<ChinchonState> =
        combine(match, club.overlay) { match, overlay ->
            // Terminado el partido ya no importa la conexión.
            if (match.isLast) match else match.copy(notice = overlay.notice, clock = overlay.clock)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), match.value)

    init {
        viewModelScope.launch { club.tables.collect { table -> table.chinchon?.let { show(table, it) } } }
    }

    fun onAction(action: ChinchonAction) {
        when (action) {
            ChinchonAction.OnStockClick -> play(ChinchonMove.DrawFromStock)
            ChinchonAction.OnPileClick -> play(ChinchonMove.DrawFromPile)
            is ChinchonAction.OnCardClick -> select(action.card)
            is ChinchonAction.OnCardMove -> arrange { (it - action.card).inserting(action.index, action.card) }
            ChinchonAction.OnSortClick -> arrange { it.sortedByMelds() }
            ChinchonAction.OnThrowClick -> playSelected(ChinchonMove::Discard)
            ChinchonAction.OnCutClick -> playSelected(ChinchonMove::Cut)
            ChinchonAction.OnContinueClick -> if (match.value.isLast) goOn() else club.onContinue(::goOn)
            ChinchonAction.OnMenuClick -> match.update { it.copy(sheet = MatchSheet.MENU) }
            ChinchonAction.OnLeaveClick -> match.update { it.copy(sheet = MatchSheet.LEAVE) }
            ChinchonAction.OnSheetDismiss -> match.update { it.copy(sheet = null) }
            ChinchonAction.OnLeaveConfirm -> leave()
        }
    }

    private fun playSelected(move: (Card.Numbered) -> ChinchonMove) {
        val card = match.value.selected as? Card.Numbered ?: return
        play(move(card))
    }

    private fun play(move: ChinchonMove) {
        if (club.canPlay) send(TableAction.PlayChinchon(move))
    }

    /** Los botones se apagan hasta que conteste el servidor. */
    private fun send(action: TableAction) {
        match.update { it.copy(isSending = true) }
        club.send(action)
    }

    private fun select(card: Card) {
        val scene = scene() ?: return
        match.update { state ->
            val canThrow = state.step == ChinchonStep.THROWING && !state.isSending && card !in state.table.blocked
            if (canThrow) state.selecting(card.takeIf { it != state.selected }, scene) else state
        }
    }

    /** Cambia el orden de la mano, sin la recién robada, que espera aparte hasta tirar. */
    private fun arrange(change: (List<Card>) -> List<Card>) {
        // Antes de repartir no hay nada para ordenar.
        if (match.value.table == ChinchonTableUi()) return
        cards = change(cards.take(HAND_SIZE)) + cards.drop(HAND_SIZE)
        match.update { it.arranged(cards) }
    }

    /** «Siguiente mano» o, si el partido terminó, cómo salió. */
    private fun goOn() {
        val scene = scene() ?: return
        when {
            !club.isSettled -> {}

            scene.isOver -> {
                match.update { it.copy(handOver = null, end = scene.toEndUi()) }
            }

            club.shown?.isReady == false -> {
                send(TableAction.NextHand)
            }
        }
    }

    private fun leave() {
        match.update { it.copy(sheet = null) }
        // Si ya terminó, no queda nada que dejar.
        if (scene()?.isOver == true) goOn() else club.leave()
    }

    private fun scene(): ChinchonScene? =
        club.shown?.let { table -> table.chinchon?.let { ChinchonScene(it, cards, table.rivals()) } }

    private suspend fun show(
        table: ClubTable,
        view: ChinchonView,
    ) {
        // Quien quedó afuera ya no sigue lo que hacen los demás. La primera se muestra siempre: de ahí sale el final.
        if ((match.value.isLast && club.shown != null) || table.isLeft) return
        val before = club.show(table)
        match.update { it.copy(leaveText = table.leaveText()) }
        val isSameHand = before != null && table.isSameHandAs(before)
        cards = if (isSameHand) cards.keepingPlaceIn(view.cards) else view.cards
        pieces.show(table)
        val result = view.handResult
        when {
            Me !in view.players -> match.update { it.copy(end = scene()?.toEndUi()) }
            result != null -> showHandOver(table, result, isNew = isSameHand)
            else -> showTurn(view, isNew = before != null && !isSameHand)
        }
    }

    private suspend fun showHandOver(
        table: ClubTable,
        result: ChinchonHandResult,
        isNew: Boolean,
    ) {
        val scene = scene() ?: return
        if (match.value.handOver == null) {
            if (isNew) {
                match.update { it.handEnding(it.showing(scene), pieces.cutCard, scene) }
                delay(ChinchonPace.AFTER_HAND)
            }
            club.settle()
        }
        val handOver = scene.toHandOverUi(result)
        match.update { it.copy(handOver = if (table.isReady) handOver.waiting(table) else handOver, isSending = false) }
        club.acceptsMove = true
    }

    private suspend fun showTurn(
        view: ChinchonView,
        isNew: Boolean,
    ) {
        val scene = scene() ?: return
        if (isNew) {
            club.forgetRivalNotice()
            match.update { it.showing(scene).beforeDeal() }
        }
        if (match.value.table == ChinchonTableUi()) {
            delay(ChinchonPace.BEFORE_DEAL)
            match.update { it.showing(scene).dealing() }
            delay(ChinchonPace.dealing(view.players.size))
        }
        // Mientras se repartía se pudo haber ordenado la mano.
        match.update { it.showing(scene.copy(cards = cards)) }
        if (view.turn == Me) {
            club.settle()
            club.acceptsMove = true
        } else {
            delay(ChinchonPace.AFTER_OTHERS)
        }
    }

    private fun ChinchonState.showing(scene: ChinchonScene): ChinchonState =
        playing(scene, pieces.table, pieces.othersCards).copy(isSending = false)

    /** Un partido que recién empieza abre sin cartas, para que se las vea repartir; uno retomado, como estaba. */
    private fun ClubTable?.firstState(): ChinchonState {
        val view = this?.chinchon ?: return ChinchonState(isTimed = true)
        val scene = ChinchonScene(view, view.cards, rivals())
        pieces.show(this)
        val state = ChinchonState(isTimed = true, leaveText = leaveText()).showing(scene)
        val result = view.handResult
        val isNew = lastMove == null && view.scores.values.all { it == 0 }
        return when {
            Me !in view.players -> state.copy(end = scene.toEndUi())
            result != null -> state.copy(handOver = scene.toHandOverUi(result))
            isNew -> state.beforeDeal()
            else -> state
        }
    }
}

/** Con el partido terminado para quien usa la app, la mesa ya no cambia. */
private val ChinchonState.isLast: Boolean get() = end != null || handOver?.isLast == true

private fun ClubTable.rivals(): Map<ChinchonPlayer, RivalUi> =
    seats.drop(1).withIndex().associate { (index, seat) ->
        ChinchonPlayer.entries[index + 1] to seat.toRivalUi(isOnly = seats.size == 2)
    }

/** Los que siguen en el partido, sin contar a quien usa la app. */
private fun ClubTable.playingRivals(): List<RivalUi> =
    rivals()
        .values
        .zip(seats.drop(1))
        .filter { (_, seat) -> seat.status == SeatStatus.PLAYING }
        .map { it.first }

private fun ClubTable.leaveText(): UiText =
    playingRivals().singleOrNull()?.let { UiText.Resource(Res.string.truco_leave_text, listOf(it.nameInside)) }
        ?: UiText.Resource(Res.string.club_leave_chinchon)

/** Ya la miró: faltan los demás. */
private fun ChinchonHandOverUi.waiting(table: ClubTable): ChinchonHandOverUi =
    copy(
        waiting =
            table.playingRivals().singleOrNull()?.let {
                UiText.Resource(Res.string.club_waiting_for, listOf(it.nameInside))
            } ?: UiText.Resource(Res.string.club_waiting_others),
    )
