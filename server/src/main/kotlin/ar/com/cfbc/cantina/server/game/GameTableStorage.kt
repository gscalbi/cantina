package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.update
import java.sql.Connection
import java.sql.ResultSet
import kotlin.time.Instant
import kotlin.time.toKotlinInstant

/** Bloquea la mesa hasta el final de la transacción: los cambios pasan de a uno. `null` si no existe. */
internal fun Connection.lockTable(id: Long): GameTable? {
    query("SELECT 1 FROM game_table WHERE id = ? FOR UPDATE", id) { }
    return loadTable(id)
}

/**
 * Vuelve a jugar la partida desde el principio: una larga, de 900 jugadas, son unos 15 ms. Las bochas, solo desde que
 * empezó la mano. Sin bloquear la mesa, puede haber un cambio a mitad de la lectura: las jugadas se leen hasta la
 * versión que dice la mesa.
 */
internal fun Connection.loadTable(id: Long): GameTable? {
    val table =
        query(
            "SELECT id, game, target, with_flor, with_jokers, seat_count, code, status, version, turn_deadline " +
                "FROM game_table WHERE id = ?",
            id,
        ) { toGameTable() }.singleOrNull() ?: return null
    val seats =
        query(
            "SELECT s.id, s.user_id, u.first_name, u.last_name, s.status, s.is_current, s.missed_turns, s.is_ready " +
                "FROM game_seat s LEFT JOIN app_user u ON u.id = s.user_id WHERE s.table_id = ? ORDER BY s.id",
            id,
        ) { toSeat() }
    val events = loadEvents(table)
    val match = events.fold(null as Match?) { match, event -> match.after(event, table.settings, seats.size) }
    return table.copy(seats = seats, match = match, lastEvent = events.lastOrNull())
}

private fun ResultSet.toGameTable() =
    GameTable(
        id = getLong("id"),
        settings = toTableSettings(),
        code = getString("code"),
        status = enumOf(getString("status")),
        version = getLong("version"),
        turnDeadline = getTimestamp("turn_deadline")?.toInstant()?.toKotlinInstant(),
        seats = emptyList(),
        match = null,
        lastEvent = null,
    )

internal fun ResultSet.toTableSettings() =
    TableSettings(
        game = enumOf(getString("game")),
        target = getInt("target"),
        withFlor = getBoolean("with_flor"),
        withJokers = getBoolean("with_jokers"),
        seatCount = getInt("seat_count"),
    )

private fun ResultSet.toSeat() =
    Seat(
        id = getLong("id"),
        userId = getLong("user_id").takeUnless { wasNull() },
        name = publicName(),
        status = enumOf(getString("status")),
        isCurrent = getBoolean("is_current"),
        missedTurns = getInt("missed_turns"),
        isReady = getBoolean("is_ready"),
    )

/**
 * Guarda la mesa y cómo le va a cada uno, con la mesa bloqueada. [Seat.isCurrent] se cambia aparte: quien ya quedó
 * afuera puede estar sentándose en otra.
 */
internal fun Connection.saveTable(
    table: GameTable,
    now: Instant,
) {
    update(
        "UPDATE game_table SET status = ?, version = ?, turn_deadline = ?, seat_count = ?, updated_at = ? WHERE id = ?",
        table.status.code,
        table.version,
        table.turnDeadline?.timestamp(),
        table.settings.seatCount,
        now.timestamp(),
        table.id,
    )
    for (seat in table.seats) {
        update(
            "UPDATE game_seat SET status = ?, missed_turns = ?, is_ready = ? WHERE id = ?",
            seat.status.code,
            seat.missedTurns,
            seat.isReady,
            seat.id,
        )
    }
}

/** Aplica [event], que ya se comprobó que vale, y lo guarda. Después falta [saveTable]. */
internal fun Connection.record(
    table: GameTable,
    event: GameEvent,
    now: Instant,
): GameTable {
    val next = table.after(event, table.match.after(event, table.settings, table.seats.size), now)
    insertEvent(table.id, next.version, event)
    return next
}
