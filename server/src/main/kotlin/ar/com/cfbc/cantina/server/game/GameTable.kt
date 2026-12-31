package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.core.domain.Error
import ar.com.cfbc.cantina.feature.games.domain.Card
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Lo que tiene cada uno para jugar y, terminada una mano, para mirarla antes de que se reparta la siguiente. */
internal val TurnTime = 60.seconds

internal enum class GameKind { TRUCO, CHINCHON, BOCHAS }

internal data class TableSettings(
    val game: GameKind,
    val target: Int,
    val withFlor: Boolean,
    val withJokers: Boolean,
    val seatCount: Int,
)

internal enum class TableStatus { WAITING, PLAYING, FINISHED }

internal enum class SeatStatus {
    /** Esperando que empiece o en la partida. */
    PLAYING,

    /** Se pasó de puntos en el chinchón. */
    ELIMINATED,
    WITHDRAWN,

    /** Se le venció el tiempo tres veces seguidas. */
    TIMED_OUT,
}

/** @property userId `null` si eliminó la cuenta. */
internal data class Seat(
    val id: Long,
    val userId: Long?,
    val name: String?,
    val status: SeatStatus,
    val isCurrent: Boolean,
    val missedTurns: Int,
    val isReady: Boolean,
)

internal enum class MoveKind {
    PLAY_CARD,
    TRUCO,
    RETRUCO,
    VALE_CUATRO,
    ENVIDO,
    REAL_ENVIDO,
    FALTA_ENVIDO,
    FLOR,
    CONTRAFLOR,
    CONTRAFLOR_AL_RESTO,
    ACCEPT,
    DECLINE,
    FOLD,
    DRAW_FROM_STOCK,
    DRAW_FROM_PILE,
    DISCARD,
    CUT,
    BOCHIN,
    ARRIME,
    BOCHAZO,
}

/** Una jugada de cualquiera de los juegos. [aim] y [power] son de un tiro de bochas. */
internal data class GameMove(
    val kind: MoveKind,
    val card: Card.Numbered? = null,
    val aim: Int? = null,
    val power: Int? = null,
)

/** Con qué empieza una mano de bochas: los tantos de cada silla y la que tira el bochín. */
internal data class BochasStart(
    val scores: List<Int>,
    val starter: Int,
)

/** Lo que cambia una partida. Los guardados, en orden, la vuelven a armar igual. */
internal sealed interface GameEvent {
    /** Empieza una mano. [reshuffleOrder] solo se usa en el chinchón. En las bochas hay [bochas] y no cartas. */
    data class Deal(
        val deck: List<Card> = emptyList(),
        val reshuffleOrder: List<Card> = emptyList(),
        val bochas: BochasStart? = null,
    ) : GameEvent

    data class Move(
        val seat: Int,
        val move: GameMove,
        val byMachine: Boolean = false,
    ) : GameEvent

    /** [reason] es [SeatStatus.WITHDRAWN] o [SeatStatus.TIMED_OUT]. */
    data class Withdrawal(
        val seat: Int,
        val reason: SeatStatus,
    ) : GameEvent
}

/**
 * Una mesa con las cartas de todos: hacia afuera sale solo lo que ve cada uno.
 *
 * @property seats en el orden en que se sentaron. El primero abrió la mesa.
 * @property code `null` si es abierta.
 * @property match `null` si no empezó.
 */
internal data class GameTable(
    val id: Long,
    val settings: TableSettings,
    val code: String?,
    val status: TableStatus,
    val version: Long,
    val turnDeadline: Instant?,
    val seats: List<Seat>,
    val match: Match?,
    val lastEvent: GameEvent?,
) {
    /** La silla de [userId], si esta es su mesa. */
    fun seatOf(userId: Long): Int? = seats.indexOfFirst { it.userId == userId && it.isCurrent }.takeIf { it >= 0 }

    fun isPlaying(seat: Int): Boolean = status == TableStatus.PLAYING && seats[seat].status == SeatStatus.PLAYING

    /** Terminó una mano y la miraron todos los que siguen. */
    val isReadyToDeal: Boolean
        get() =
            status == TableStatus.PLAYING &&
                match?.turn == null &&
                seats.all { it.isReady || it.status != SeatStatus.PLAYING }

    /** La mesa después de [event], que dejó la partida en [next]. */
    fun after(
        event: GameEvent,
        next: Match,
        now: Instant,
    ): GameTable {
        val isOver = next.winner != null
        // Que se retire otro no le da más tiempo a quien está jugando.
        val keepsTurn = event is GameEvent.Withdrawal && next.turn == match?.turn
        return copy(
            status = if (isOver) TableStatus.FINISHED else TableStatus.PLAYING,
            version = version + 1,
            turnDeadline = if (isOver) null else turnDeadline.takeIf { keepsTurn } ?: (now + TurnTime),
            seats =
                seats.mapIndexed { index, seat ->
                    val isPlaying = seat.status == SeatStatus.PLAYING
                    when {
                        event is GameEvent.Withdrawal && event.seat == index -> seat.copy(status = event.reason)
                        isPlaying && !next.isIn(index) -> seat.copy(status = SeatStatus.ELIMINATED)
                        event is GameEvent.Move && event.seat == index && !event.byMachine -> seat.copy(missedTurns = 0)
                        event is GameEvent.Deal -> seat.copy(isReady = false)
                        else -> seat
                    }
                },
            match = next,
            lastEvent = event,
        )
    }

    fun withSeat(
        index: Int,
        change: Seat.() -> Seat,
    ): GameTable = copy(seats = seats.mapIndexed { i, seat -> if (i == index) seat.change() else seat })
}

/** Por qué no se hizo lo que se pidió con una mesa. */
internal enum class TableProblem : Error {
    INVALID_TABLE,

    /** No existe, ya no es la suya o el código no es de ninguna. */
    NOT_FOUND,

    /** Ya está en otra mesa. */
    ALREADY_SEATED,

    /** Está en otra, de un juego que su app no conoce. Las apps publicadas lo muestran como un rechazo cualquiera. */
    SEATED_IN_UNKNOWN_GAME,
    TABLE_FULL,

    /** Solo empieza quien abrió la mesa. */
    NOT_OPENER,
    NOT_ENOUGH_PLAYERS,
    GAME_NOT_STARTED,

    /** Para dejar una partida empezada hay que retirarse. */
    GAME_STARTED,
    GAME_OVER,

    /** Terminó la mano: falta repartir la siguiente. */
    HAND_OVER,

    /** La jugada es para una mesa que ya cambió. */
    STALE_VERSION,
    NOT_YOUR_TURN,
    ILLEGAL_MOVE,

    /** Jugó demasiadas partidas en un día. */
    LIMIT_REACHED,

    /** No entran más mesas. */
    ROOM_FULL,
}
