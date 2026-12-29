package ar.com.cfbc.cantina.server.game

import java.security.SecureRandom
import java.sql.Connection
import kotlin.random.asKotlinRandom
import kotlin.time.Clock

/** Lo que pasa al vencer el tiempo de una mesa, lo note primero el reloj o quien quiso jugar tarde. */
internal class TurnTimer(
    private val clock: Clock,
) {
    private val random = SecureRandom()
    private val startedAt = clock.now()

    /**
     * Si a [table], que tiene que estar bloqueada, se le venció el tiempo, juega la máquina o se reparte, y se guarda.
     * Si no, la devuelve igual. Un plazo de antes de encender el servidor no cuenta: ese turno vuelve a empezar.
     */
    fun Connection.expireIfDue(table: GameTable): GameTable {
        val deadline = table.turnDeadline?.let { maxOf(it, startedAt + TurnTime) }
        if (deadline == null || clock.now() < deadline) return table
        return expireTurn(table).also { saveTable(it, clock.now()) }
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

    private companion object {
        const val MAX_MISSED_TURNS = 3
    }
}
