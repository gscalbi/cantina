package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.sql.Connection
import javax.sql.DataSource
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** Lo que pasa solo en las mesas: se vence el tiempo, se va una cuenta eliminada o se borran las viejas. */
internal class MatchClock(
    private val dataSource: DataSource,
    private val clock: Clock,
    private val waits: TableWaits,
    private val turns: TurnTimer,
) {
    /** No termina. */
    suspend fun run(every: Duration) {
        while (!attempt { restartTurns() }) delay(every)
        while (true) {
            attempt { sweep() }
            delay(every)
        }
    }

    /** Con el servidor apagado nadie podía jugar: cada turno vuelve a empezar. */
    private suspend fun restartTurns() {
        dataSource.transaction {
            update(
                "UPDATE game_table SET turn_deadline = ? WHERE status = 'playing'",
                (clock.now() + TurnTime).timestamp(),
            )
        }
    }

    private suspend fun sweep() {
        for (id in dueTables()) {
            // Una mesa que falla no frena a las demás.
            attempt {
                dataSource.transaction { lockTable(id)?.let { advance(it) } }
                waits.announce(id)
            }
        }
        dataSource.transaction {
            update(
                "DELETE FROM game_table WHERE status <> 'playing' AND updated_at < ?",
                (clock.now() - TableLifetime).timestamp(),
            )
        }
    }

    private suspend fun dueTables(): List<Long> =
        dataSource.transaction {
            query(
                "SELECT id FROM game_table t WHERE (status = 'playing' AND turn_deadline <= ?) " +
                    "OR (status <> 'finished' AND EXISTS " +
                    "(SELECT 1 FROM game_seat WHERE table_id = t.id AND user_id IS NULL AND status = 'playing'))",
                clock.now().timestamp(),
            ) { getLong("id") }
        }

    private fun Connection.advance(table: GameTable) {
        if (table.status == TableStatus.FINISHED) return
        val orphan = table.seats.indexOfFirst { it.userId == null && it.status == SeatStatus.PLAYING }
        when {
            orphan >= 0 && table.status == TableStatus.WAITING -> {
                removeSeat(table, orphan, clock.now())
            }

            orphan >= 0 -> {
                val withdrawal = GameEvent.Withdrawal(orphan, SeatStatus.WITHDRAWN)
                saveTable(record(table, withdrawal, clock.now()), clock.now())
            }

            else -> {
                with(turns) { expireIfDue(table) }
            }
        }
    }

    /** `false` si falló: se reintenta en la próxima vuelta. */
    @Suppress("TooGenericExceptionCaught") // Una falla de la base no puede parar el reloj de las mesas.
    private suspend fun attempt(block: suspend () -> Unit): Boolean =
        try {
            block()
            true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            false
        }

    private companion object {
        val TableLifetime = 24.hours
    }
}
