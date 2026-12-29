package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.server.database.transaction
import java.security.SecureRandom
import java.sql.Connection
import javax.sql.DataSource
import kotlin.time.Clock

/** Las partidas en juego. Cada cambio pasa con la mesa bloqueada y por las reglas del juego. */
internal class PostgresMatchDataSource(
    private val dataSource: DataSource,
    private val clock: Clock,
    private val waits: TableWaits,
) {
    private val random = SecureRandom()

    /** La mesa que ve [userId] y su silla; `null` si no está en ninguna. */
    suspend fun findCurrent(userId: Long): Pair<GameTable, Int>? =
        dataSource.transaction { currentTableId(userId)?.let { findOwn(userId, it) } }

    /** `null` si no existe o no es la suya. */
    suspend fun find(
        userId: Long,
        tableId: Long,
    ): Pair<GameTable, Int>? = dataSource.transaction { findOwn(userId, tableId) }

    private fun Connection.findOwn(
        userId: Long,
        tableId: Long,
    ): Pair<GameTable, Int>? = loadTable(tableId)?.let { table -> table.seatOf(userId)?.let { table to it } }

    /**
     * Juega si la mesa sigue en la [version] que vio el jugador. La misma jugada repetida, por ejemplo porque se perdió
     * la respuesta, no se hace dos veces.
     */
    suspend fun play(
        userId: Long,
        tableId: Long,
        version: Long,
        move: GameMove,
    ): TableChange =
        dataSource.changeTable(userId, tableId, waits) { table, seat ->
            fun refused(problem: TableProblem) = TableChange.Refused(problem, table, seat)
            when {
                table.match == null -> {
                    refused(TableProblem.GAME_NOT_STARTED)
                }

                table.version != version -> {
                    val isRepeated = wasPlayed(tableId, version, seat, move)
                    if (isRepeated) TableChange.Unchanged(table, seat) else refused(TableProblem.STALE_VERSION)
                }

                table.status == TableStatus.FINISHED -> {
                    refused(TableProblem.GAME_OVER)
                }

                else -> {
                    when (val result = table.match.play(seat, move)) {
                        is Result.Failure -> refused(result.error)
                        is Result.Success -> TableChange.Changed(apply(table, GameEvent.Move(seat, move)), seat)
                    }
                }
            }
        }

    /**
     * Terminada una mano, avisa que ya la miró. Se reparte cuando avisan todos los que siguen. No cambia nada si esa
     * mano ya no es la que está en la mesa.
     */
    suspend fun readyForNextHand(
        userId: Long,
        tableId: Long,
        version: Long,
    ): TableChange =
        dataSource.changeTable(userId, tableId, waits) { table, seat ->
            val isWaitingForDeal = table.isPlaying(seat) && table.match?.turn == null
            if (table.version != version || !isWaitingForDeal) return@changeTable TableChange.Unchanged(table, seat)
            val ready = table.withSeat(seat) { copy(isReady = true) }
            if (ready.isReadyToDeal) {
                TableChange.Changed(apply(ready, table.settings.newDeal(random)), seat)
            } else {
                saveTable(ready, clock.now())
                TableChange.Unchanged(ready, seat)
            }
        }

    /** Pierde el truco o queda afuera del chinchón, y puede sentarse en otra mesa. */
    suspend fun withdraw(
        userId: Long,
        tableId: Long,
    ): TableChange =
        dataSource.changeTable(userId, tableId, waits) { table, seat ->
            when {
                table.match == null -> {
                    TableChange.Refused(TableProblem.GAME_NOT_STARTED, table, seat)
                }

                table.isPlaying(seat) -> {
                    leave(table.seats[seat])
                    val rest = apply(table, GameEvent.Withdrawal(seat, SeatStatus.WITHDRAWN))
                    // Los demás podían estar esperando solo a quien se fue.
                    val next = if (rest.isReadyToDeal) apply(rest, table.settings.newDeal(random)) else rest
                    TableChange.Changed(next, seat)
                }

                else -> {
                    TableChange.Unchanged(table, seat)
                }
            }
        }

    private fun Connection.apply(
        table: GameTable,
        event: GameEvent,
    ): GameTable = record(table, event, clock.now()).also { saveTable(it, clock.now()) }
}
