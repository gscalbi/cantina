package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.queryLong
import ar.com.cfbc.cantina.server.database.update
import java.sql.Connection
import java.sql.ResultSet

private const val DEAL = "deal"

/**
 * Lo que hace falta para armar la partida de [table], en orden y hasta su versión. En las bochas alcanza con la última
 * mano: cada tiro cuesta más que una carta y las manos anuladas no tienen límite.
 */
internal fun Connection.loadEvents(table: GameTable): List<GameEvent> {
    val start = if (table.settings.game == GameKind.BOCHAS) lastDeal(table) else 0
    return query(
        "SELECT kind, seat, card, aim, power, by_machine, deck, reshuffle_order, score_0, score_1, starter " +
            "FROM game_event WHERE table_id = ? AND version BETWEEN ? AND ? ORDER BY version",
        table.id,
        start,
        table.version,
    ) { toGameEvent() }
}

private fun Connection.lastDeal(table: GameTable): Long =
    queryLong(
        "SELECT version FROM game_event WHERE table_id = ? AND version <= ? AND kind = ? ORDER BY version DESC LIMIT 1",
        table.id,
        table.version,
        DEAL,
    ) ?: 0

private fun ResultSet.getIntOrNull(column: String): Int? = getInt(column).takeUnless { wasNull() }

private fun ResultSet.toBochasStart(): BochasStart? =
    getIntOrNull("starter")?.let { starter ->
        BochasStart(listOf("score_0", "score_1").map { checkNotNull(getIntOrNull(it)) }, starter)
    }

private fun ResultSet.toGameEvent(): GameEvent {
    val kind = getString("kind")
    val seat = getInt("seat")
    return when (kind) {
        DEAL -> {
            GameEvent.Deal(getString("deck").toCards(), getString("reshuffle_order").toCards(), toBochasStart())
        }

        SeatStatus.WITHDRAWN.code, SeatStatus.TIMED_OUT.code -> {
            GameEvent.Withdrawal(seat, enumOf(kind))
        }

        else -> {
            val card = getString("card")?.let(::numberedCardOrNull)
            val move = GameMove(enumOf(kind), card, getIntOrNull("aim"), getIntOrNull("power"))
            GameEvent.Move(seat, move, getBoolean("by_machine"))
        }
    }
}

internal fun Connection.insertEvent(
    tableId: Long,
    version: Long,
    event: GameEvent,
) = when (event) {
    is GameEvent.Deal -> insertDeal(tableId, version, event)
    is GameEvent.Move -> insertMove(tableId, version, event)
    is GameEvent.Withdrawal -> insertWithdrawal(tableId, version, event)
}

private fun Connection.insertDeal(
    tableId: Long,
    version: Long,
    deal: GameEvent.Deal,
) {
    val (deck, order) = listOf(deal.deck, deal.reshuffleOrder).map { cards -> cards.joinToString(",") { it.code } }
    update(
        "INSERT INTO game_event (table_id, version, kind, deck, reshuffle_order, score_0, score_1, starter) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        tableId,
        version,
        DEAL,
        deck,
        order,
        deal.bochas?.scores?.get(0),
        deal.bochas?.scores?.get(1),
        deal.bochas?.starter,
    )
}

private fun Connection.insertMove(
    tableId: Long,
    version: Long,
    event: GameEvent.Move,
) {
    val (kind, card, aim, power) = event.move
    update(
        "INSERT INTO game_event (table_id, version, kind, seat, card, aim, power, by_machine) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        tableId,
        version,
        kind.code,
        event.seat,
        card?.code,
        aim,
        power,
        event.byMachine,
    )
}

private fun Connection.insertWithdrawal(
    tableId: Long,
    version: Long,
    event: GameEvent.Withdrawal,
) {
    update(
        "INSERT INTO game_event (table_id, version, kind, seat) VALUES (?, ?, ?, ?)",
        tableId,
        version,
        event.reason.code,
        event.seat,
    )
}
