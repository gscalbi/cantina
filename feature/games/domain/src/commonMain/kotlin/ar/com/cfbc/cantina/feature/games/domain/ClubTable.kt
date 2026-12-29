package ar.com.cfbc.cantina.feature.games.domain

import kotlin.time.TimeMark

/** Los juegos que se juegan entre gente del club. */
enum class CardGame { TRUCO, CHINCHON }

/** Cómo se arma una mesa. [target] es hasta cuánto se juega; el truco no mira [withJokers] ni el chinchón, [withFlor]. */
data class TableSettings(
    val game: CardGame,
    val target: Int,
    val seatCount: Int = 2,
    val withFlor: Boolean = false,
    val withJokers: Boolean = true,
)

/** Una mesa a la que se puede sentar cualquiera. [openerName] es `null` si no se sabe el nombre de quien la abrió. */
data class OpenTable(
    val id: Long,
    val settings: TableSettings,
    val openerName: String?,
    val seatedCount: Int,
)

enum class TableStatus { WAITING, PLAYING, FINISHED }

enum class SeatStatus {
    /** Esperando que empiece o en la partida. */
    PLAYING,

    /** Se pasó de puntos en el chinchón. */
    ELIMINATED,
    WITHDRAWN,

    /** Se le venció el tiempo tres veces seguidas. */
    TIMED_OUT,
}

/** @property name nombre de pila; `null` si no se sabe cuál es. */
data class TableSeat(
    val name: String?,
    val status: SeatStatus = SeatStatus.PLAYING,
)

/**
 * La mesa del club en la que está quien usa la app. Las sillas se cuentan desde la suya: es la 0, la siguiente es la 1,
 * y en [truco] y [chinchon] es siempre el jugador `ONE`.
 *
 * @property version cambia con cada novedad.
 * @property code para compartir; `null` si la mesa es abierta.
 * @property isOpener si la abrió quien usa la app.
 * @property turnEndsAt cuándo juega la máquina o, terminada una mano, se reparte otra; `null` si no corre el tiempo.
 * @property isReady si ya avisó que miró la mano que terminó.
 * @property lastMove lo que cambió la mesa a esta versión; `null` si se repartió o si todavía no empezó.
 */
data class ClubTable(
    val id: Long,
    val version: Long,
    val settings: TableSettings,
    val code: String?,
    val status: TableStatus,
    val seats: List<TableSeat>,
    val isOpener: Boolean,
    val turnEndsAt: TimeMark? = null,
    val isReady: Boolean = false,
    val lastMove: LastMove? = null,
    val winner: Int? = null,
    val truco: TrucoView? = null,
    val chinchon: ChinchonView? = null,
) {
    /** Falta que empiece o se está jugando: hasta que se levante o se retire, no puede sentarse en otra. */
    val isTaken: Boolean
        get() =
            when (status) {
                TableStatus.WAITING -> true
                TableStatus.PLAYING -> seats.first().status == SeatStatus.PLAYING
                TableStatus.FINISHED -> false
            }
}

/** La última jugada o por qué alguien quedó afuera, sin su carta. */
data class LastMove(
    val seat: Int,
    val kind: MoveKind,
    /** Jugó la máquina porque se venció el tiempo. */
    val byMachine: Boolean = false,
)

enum class MoveKind {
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
    WITHDRAWN,
    TIMED_OUT,
}

/** Lo que se puede pedir en la mesa propia. */
sealed interface TableAction {
    /** Empezar con los que ya se sentaron. */
    data object Start : TableAction

    data class PlayTruco(
        val move: TrucoMove,
    ) : TableAction

    data class PlayChinchon(
        val move: ChinchonMove,
    ) : TableAction

    /** Ya miró la mano que terminó. */
    data object NextHand : TableAction

    /** Pierde el truco o queda afuera del chinchón. */
    data object Withdraw : TableAction
}
