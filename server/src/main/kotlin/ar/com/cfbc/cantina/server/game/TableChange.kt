package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.database.queryLong
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import java.sql.Connection
import javax.sql.DataSource
import kotlin.time.Instant

internal sealed interface TableChange {
    /** @property seat la silla de quien hizo el cambio, contando desde 0. */
    data class Changed(
        val table: GameTable,
        val seat: Int,
    ) : TableChange

    /** Ya estaba hecho: no cambió nada. */
    data class Unchanged(
        val table: GameTable,
        val seat: Int,
    ) : TableChange

    /** Se levantó de la mesa. */
    data class Left(
        val tableId: Long,
    ) : TableChange

    /** @property own la mesa de quien lo pidió y su silla, si está en una: así ve por qué no se pudo. */
    data class Refused(
        val problem: TableProblem,
        val own: Pair<GameTable, Int>? = null,
    ) : TableChange

    /** La cuenta se eliminó mientras llegaba el cambio. */
    data object AccountGone : TableChange
}

/** La mesa y la silla de [userId]; `null` si [tableId] no existe o ya no es la suya. */
internal fun Connection.findOwn(
    userId: Long,
    tableId: Long,
): Pair<GameTable, Int>? = loadTable(tableId)?.let { table -> table.seatOf(userId)?.let { table to it } }

/**
 * Cambia una mesa en la que está [userId], bloqueada, y avisa a los que esperan. Si se le venció el tiempo, antes juega
 * la máquina: nadie juega tarde. Una ajena es como si no existiera.
 */
internal suspend fun DataSource.changeTable(
    userId: Long,
    tableId: Long,
    waits: TableWaits,
    turns: TurnTimer,
    change: Connection.(table: GameTable, seat: Int) -> TableChange,
): TableChange =
    transaction {
        val table = lockTable(tableId)
        val seat = table?.seatOf(userId)
        if (table == null || seat == null) return@transaction TableChange.Refused(TableProblem.NOT_FOUND) to false
        val onTime = with(turns) { expireIfDue(table) }
        change(onTime, seat) to (onTime.version != table.version)
    }.let { (result, hasExpired) ->
        if (hasExpired) waits.announce(tableId)
        result.also(waits::announce)
    }

internal fun TableWaits.announce(change: TableChange) =
    when (change) {
        is TableChange.Changed -> announce(change.table.id)
        is TableChange.Left -> announce(change.tableId)
        is TableChange.Unchanged, is TableChange.Refused, TableChange.AccountGone -> Unit
    }

internal fun Connection.currentTableId(userId: Long): Long? =
    queryLong("SELECT table_id FROM game_seat WHERE user_id = ? AND is_current", userId)

/** La mesa deja de ser la que ve la persona. */
internal fun Connection.leave(seat: Seat) {
    update("UPDATE game_seat SET is_current = false WHERE id = ?", seat.id)
}

/** Saca a alguien de una mesa que todavía espera. Sin quien la abrió, se cierra. */
internal fun Connection.removeSeat(
    table: GameTable,
    seat: Int,
    now: Instant,
) {
    if (seat == 0) {
        update("DELETE FROM game_table WHERE id = ?", table.id)
    } else {
        val removed = table.seats[seat]
        update("DELETE FROM game_seat WHERE id = ?", removed.id)
        saveTable(table.copy(version = table.version + 1, seats = table.seats - removed), now)
    }
}
