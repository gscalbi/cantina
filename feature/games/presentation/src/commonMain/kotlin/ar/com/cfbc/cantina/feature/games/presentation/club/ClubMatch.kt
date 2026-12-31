package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.MoveKind
import ar.com.cfbc.cantina.feature.games.domain.SeatStatus
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableConnection
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import ar.com.cfbc.cantina.feature.games.presentation.TurnClockUi
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoPace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Lo que va encima de la partida: el aviso que tapa los botones y el tiempo que queda. */
internal data class ClubOverlay(
    val notice: ClubNotice?,
    val clock: TurnClockUi?,
    /** Si [notice] es porque se cortó la conexión. */
    val isOffline: Boolean,
)

/**
 * Lo común a los juegos entre gente: las novedades de la mesa, los avisos, el reloj, y que nada se juegue dos veces
 * ni sobre una mesa que ya cambió. Juega el servidor: cada pantalla solo muestra lo que pasó.
 */
internal class ClubMatch(
    private val currentTable: CurrentTable,
    private val seen: SeenTable,
    private val scope: CoroutineScope,
) {
    private val machineNotice = MutableStateFlow<ClubNotice?>(null)
    private val turnEnd = MutableStateFlow<TurnEnd?>(null)
    private val connection = currentTable.state.map { it.connection }.distinctUntilChanged()

    /** Si el servidor no aceptó una jugada, la mesa vuelve a mostrarse aunque no haya cambiado. */
    private val redraws = MutableStateFlow(0)
    private var settling: Job? = null
    private var lastSend = 0

    /** La última que se mostró. */
    var shown: ClubTable? = null
        private set

    /** Si todavía no se sabe qué hizo el servidor con la última jugada. */
    var isSending = false
        private set

    /** Si la pantalla ya muestra lo que se puede tocar. Se apaga con cada jugada. */
    var acceptsMove = false

    val overlay: Flow<ClubOverlay> =
        combine(connection, machineNotice, turnEnd.toClock()) { connection, machine, clock ->
            val offline = connection.toNotice()
            ClubOverlay(offline ?: machine, clock.takeIf { offline == null }, isOffline = offline != null)
        }

    /** Cada novedad, en orden: mientras se muestra una, las otras esperan. */
    val tables: Flow<ClubTable> =
        combine(currentTable.state.mapNotNull { it.table }, redraws, ::Pair)
            .distinctUntilChanged()
            .buffer(Channel.UNLIMITED)
            .map { (table) -> table }

    init {
        // Lo que aparece o se va con la conexión no se toca sin querer.
        scope.launch { connection.collect { settle() } }
    }

    val isSettled: Boolean get() = settling?.isActive != true

    val canPlay: Boolean
        get() =
            acceptsMove && isSettled && machineNotice.value == null &&
                currentTable.value.table?.version == shown?.version

    fun settle(millis: Long = TrucoPace.HASTY_TAP) {
        settling?.cancel()
        settling = scope.launch { delay(millis) }
    }

    fun redraw() = redraws.update { it + 1 }

    fun send(action: TableAction) {
        acceptsMove = false
        seen.playedVersion = shown?.version
        isSending = true
        val send = ++lastSend
        scope.launch {
            val result = currentTable.act(action)
            // La novedad pudo llegar antes que esta respuesta, y ya haberse jugado otra vez.
            if (send != lastSend) return@launch
            isSending = false
            result.onFailure { redraw() }
        }
    }

    fun leave() {
        scope.launch { currentTable.leave() }
    }

    /** El botón de un aviso o, si no hay ninguno, el de la partida, que hace [goOn]. */
    fun onContinue(goOn: () -> Unit) {
        when {
            currentTable.value.connection != TableConnection.CONNECTED -> {
                currentTable.retry()
            }

            !isSettled -> {}

            machineNotice.value != null -> {
                settle()
                machineNotice.value = null
            }

            acceptsMove -> {
                goOn()
            }
        }
    }

    /** Empieza a mostrar [table] y devuelve cómo estaba, para contar qué cambió; `null` si es la primera vez. */
    fun show(table: ClubTable): ClubTable? {
        val before = shown?.takeIf { it.id == table.id }
        val lastSeen = seen.table?.takeIf { it.id == table.id }
        val turn = table.turnSeat
        acceptsMove = false
        shown = table
        turnEnd.value = table.turnEndsAt?.takeIf { turn != null }?.let { TurnEnd(it, isMine = turn == 0) }
        if (lastSeen?.version != table.version) showMachineNotice(lastSeen, table)
        seen.show(table)
        return before
    }

    /**
     * El de la jugada propia queda hasta leerlo; el de otro, hasta que juegue alguien más. [before] es como se la vio
     * la última vez, aunque haya sido antes de volver a la sala; `null` si nunca.
     */
    private fun showMachineNotice(
        before: ClubTable?,
        table: ClubTable,
    ) {
        // La última jugada puede ser ya la de otro. Que alguien se retire no es haber perdido el turno.
        val isOnlyLeaving = table.version == before?.version?.plus(1) && table.lastMove?.kind?.isLeaving == true
        val hasMissedTurn = before?.turnSeat == 0 && seen.playedVersion != before.version && !isOnlyLeaving
        val notice = table.machineNotice(isMyTurn = table.turnSeat == 0, hasMissedTurn)
        if (notice != null) {
            settle()
            machineNotice.value = notice
        } else if (table.lastMove?.seat != 0) {
            forgetRivalNotice()
        }
    }

    fun forgetRivalNotice() {
        if (machineNotice.value?.isAboutMe != false) return
        settle()
        machineNotice.value = null
    }
}

/** Quién tiene que jugar; `null` si terminó la mano. */
private val ClubTable.turnSeat: Int? get() = truco?.turn?.ordinal ?: chinchon?.turn?.ordinal ?: bochas?.turn?.ordinal

internal val MoveKind.isLeaving: Boolean get() = this == MoveKind.WITHDRAWN || this == MoveKind.TIMED_OUT

/** Lo dejó quien usa la app, o terminó porque lo dejó otro. Eso lo cuenta otra pantalla, no la del juego. */
internal val ClubTable.isLeft: Boolean
    get() {
        val mine = seats.first().status
        val hasOtherLeft = status == TableStatus.FINISHED && lastMove?.kind?.isLeaving == true
        return mine == SeatStatus.WITHDRAWN || mine == SeatStatus.TIMED_OUT || hasOtherLeft
    }
