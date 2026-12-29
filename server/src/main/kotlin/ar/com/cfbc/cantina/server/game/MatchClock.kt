package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.security.SecureRandom
import java.sql.Connection
import javax.sql.DataSource
import kotlin.random.asKotlinRandom
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** Lo que pasa solo en las mesas: se vence el tiempo, se va una cuenta eliminada o se borran las viejas. */
internal class MatchClock(
    private val dataSource: DataSource,
    private val clock: Clock,
    private val waits: TableWaits,
) {
    private val random = SecureRandom()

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
        val now = clock.now()
        val orphan = table.seats.indexOfFirst { it.userId == null && it.status == SeatStatus.PLAYING }
        val deadline = table.turnDeadline
        when {
            orphan >= 0 && table.status == TableStatus.WAITING -> {
                removeSeat(table, orphan, now)
            }

            orphan >= 0 -> {
                val withdrawal = GameEvent.Withdrawal(orphan, SeatStatus.WITHDRAWN)
                saveTable(record(table, withdrawal, now), now)
            }

            deadline != null && deadline <= now -> {
                saveTable(expireTurn(table), now)
            }
        }
    }

    /** Terminada una mano, reparte la siguiente. Si no, a la tercera vez seguida la persona queda afuera. */
    private fun Connection.expireTurn(table: GameTable): GameTable {
        val seat = table.match?.turn ?: return record(table, table.settings.newDeal(random), clock.now())
        val missed = table.withSeat(seat) { copy(missedTurns = missedTurns + 1) }
        return if (missed.seats[seat].missedTurns < MAX_MISSED_TURNS) {
            playMachine(missed, seat)
        } else {
            record(missed, GameEvent.Withdrawal(seat, SeatStatus.TIMED_OUT), clock.now())
        }
    }

    /** En el chinchón el turno es robar y tirar: la máquina lo completa. */
    private fun Connection.playMachine(
        table: GameTable,
        seat: Int,
    ): GameTable {
        var next = table
        do {
            val move = checkNotNull(next.match).easyMove(seat, random.asKotlinRandom())
            next = record(next, GameEvent.Move(seat, move, byMachine = true), clock.now())
        } while (next.settings.game == GameKind.CHINCHON && next.match?.turn == seat)
        return next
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
        const val MAX_MISSED_TURNS = 3
        val TableLifetime = 24.hours
    }
}
