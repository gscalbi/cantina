package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Error

/** Por qué no se pudo hacer algo con una mesa. */
sealed interface TableError : Error {
    data class Network(
        val error: DataError.Network,
    ) : TableError

    /** El servidor dijo que no. [table] es la mesa propia como está ahora, si hay una. */
    data class Refused(
        val problem: TableProblem,
        val table: ClubTable? = null,
    ) : TableError
}

/** No se sabe si el servidor hizo lo que se le pidió. */
val TableError.isLostAnswer: Boolean
    get() =
        when ((this as? TableError.Network)?.error) {
            DataError.Network.REQUEST_TIMEOUT,
            DataError.Network.NO_INTERNET,
            DataError.Network.SERVER_ERROR,
            DataError.Network.UNKNOWN,
            -> true

            else -> false
        }

/** Los motivos del servidor, con el mismo nombre. */
enum class TableProblem {
    INVALID_TABLE,
    NOT_FOUND,
    ALREADY_SEATED,
    TABLE_FULL,
    NOT_OPENER,
    NOT_ENOUGH_PLAYERS,
    GAME_NOT_STARTED,
    GAME_STARTED,
    GAME_OVER,
    HAND_OVER,
    STALE_VERSION,
    NOT_YOUR_TURN,
    ILLEGAL_MOVE,
    LIMIT_REACHED,
    ROOM_FULL,
}
