package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.queryLong
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import java.security.SecureRandom
import java.sql.Connection
import javax.sql.DataSource
import kotlin.time.Clock
import kotlin.time.Instant

/** Una mesa abierta que espera gente. */
internal data class OpenTable(
    val id: Long,
    val settings: TableSettings,
    val openerName: String?,
    val seatedCount: Int,
)

/**
 * Las mesas hasta que empieza la partida. Quien se sienta bloquea primero su cuenta y después la mesa: la misma persona
 * no entra en dos y dos personas no ocupan la última silla.
 */
internal class PostgresLobbyDataSource(
    private val dataSource: DataSource,
    private val clock: Clock,
    private val waits: TableWaits,
    private val turns: TurnTimer,
) {
    private val random = SecureRandom()

    /** Las que puede elegir [userId]: la suya no está, ni las de un juego que no está en [games]. */
    suspend fun openTables(
        userId: Long,
        games: Set<GameKind>,
    ): List<OpenTable> =
        dataSource.transaction {
            query(
                "SELECT t.id, t.game, t.target, t.with_flor, t.with_jokers, t.seat_count, u.first_name, u.last_name, " +
                    "(SELECT count(*) FROM game_seat s WHERE s.table_id = t.id) AS seated " +
                    "FROM game_table t LEFT JOIN app_user u ON u.id = " +
                    "(SELECT s.user_id FROM game_seat s WHERE s.table_id = t.id ORDER BY s.id LIMIT 1) " +
                    "WHERE t.status = 'waiting' AND t.code IS NULL " +
                    "AND NOT EXISTS (SELECT 1 FROM game_seat s WHERE s.table_id = t.id AND s.user_id = ?) " +
                    "ORDER BY t.id",
                userId,
            ) { OpenTable(getLong("id"), toTableSettings(), publicName(), getInt("seated")) }
                .filter { it.settings.game in games }
        }

    suspend fun create(
        userId: Long,
        settings: TableSettings,
        withCode: Boolean,
    ): TableChange =
        seating(userId) {
            // De a una: si no, dos que cuentan a la vez entran en el último lugar.
            query("SELECT pg_advisory_xact_lock(?)", CREATION_LOCK) { }
            val active = queryLong("SELECT count(*) FROM game_table WHERE status <> 'finished'")
            if (checkNotNull(active) >= MAX_ACTIVE_TABLES) return@seating TableChange.Refused(TableProblem.ROOM_FULL)
            var id: Long? = null
            // Si el código está en uso no se guarda: se prueba con otro.
            while (id == null) id = insertTable(settings, if (withCode) newCode(random) else null, clock.now())
            sitDown(userId, id)
        }

    /**
     * Una mesa con código no se encuentra por su número: contesta que no existe. Tampoco una de un juego que no está en
     * [games]: quien se siente no podría verla.
     */
    suspend fun sit(
        userId: Long,
        tableId: Long,
        games: Set<GameKind>,
    ): TableChange =
        seating(userId, tableId) {
            val table = lockTable(tableId)?.takeIf { it.code == null && it.settings.game in games }
            sitAt(userId, table)
        }

    suspend fun sitWithCode(
        userId: Long,
        code: String,
        games: Set<GameKind>,
    ): TableChange {
        val tableId = dataSource.transaction { queryLong("SELECT id FROM game_table WHERE code = ?", code) }
        return seating(userId, tableId) {
            sitAt(userId, tableId?.let { lockTable(it) }?.takeIf { it.settings.game in games })
        }
    }

    /** Empezar sin esperar a que se llene. */
    suspend fun start(
        userId: Long,
        tableId: Long,
    ): TableChange =
        dataSource.changeTable(userId, tableId, waits, turns) { table, seat ->
            val people = table.seats.count { it.userId != null }
            when {
                table.status != TableStatus.WAITING -> TableChange.Unchanged(table, seat)
                seat != 0 -> TableChange.Refused(TableProblem.NOT_OPENER, table to seat)
                people < 2 -> TableChange.Refused(TableProblem.NOT_ENOUGH_PLAYERS, table to seat)
                else -> TableChange.Changed(startMatch(withoutDeletedAccounts(table)), seat)
            }
        }

    /** Si se levanta quien la abrió, la mesa se cierra. De una partida en juego hay que retirarse. */
    suspend fun stand(
        userId: Long,
        tableId: Long,
    ): TableChange =
        dataSource.changeTable(userId, tableId, waits, turns) { table, seat ->
            if (table.isPlaying(seat)) return@changeTable TableChange.Refused(TableProblem.GAME_STARTED, table to seat)
            if (table.status == TableStatus.WAITING) removeSeat(table, seat, clock.now()) else leave(table.seats[seat])
            TableChange.Left(table.id)
        }

    /**
     * Bloquea la cuenta y comprueba que no esté jugando en otra mesa ni haya jugado demasiado.
     *
     * @param targetId en qué mesa se quiere sentar: si ya está, no cambia nada.
     */
    private suspend fun seating(
        userId: Long,
        targetId: Long? = null,
        sit: Connection.() -> TableChange,
    ): TableChange =
        dataSource
            .transaction {
                val account = query("SELECT 1 FROM app_user WHERE id = ? FOR NO KEY UPDATE", userId) { }
                if (account.isEmpty()) return@transaction TableChange.AccountGone
                // Entre una lectura y la otra pudo retirarse: sin silla no es su mesa y no puede verla.
                val own = currentTableId(userId)?.let { findOwn(userId, it) }
                val played = queryLong("SELECT count(*) FROM game_seat WHERE user_id = ?", userId)
                when {
                    own != null && own.first.id == targetId -> {
                        TableChange.Unchanged(own.first, own.second)
                    }

                    own != null && (own.first.status == TableStatus.WAITING || own.first.isPlaying(own.second)) -> {
                        TableChange.Refused(TableProblem.ALREADY_SEATED, own)
                    }

                    checkNotNull(played) >= MAX_TABLES_PER_ACCOUNT -> {
                        TableChange.Refused(TableProblem.LIMIT_REACHED)
                    }

                    else -> {
                        sit()
                    }
                }
            }.also(waits::announce)

    private fun Connection.sitAt(
        userId: Long,
        table: GameTable?,
    ): TableChange =
        when {
            table == null -> TableChange.Refused(TableProblem.NOT_FOUND)

            table.status != TableStatus.WAITING -> TableChange.Refused(TableProblem.TABLE_FULL)

            // Quien la abrió eliminó su cuenta: ya no es de nadie, y [MatchClock] la cierra y avisa.
            table.seats.first().userId == null -> TableChange.Refused(TableProblem.NOT_FOUND)

            else -> sitDown(userId, withoutDeletedAccounts(table).id)
        }

    /** Al eliminar la cuenta la silla queda sin nadie hasta que pasa [MatchClock]: no se la cuenta como ocupada. */
    private fun Connection.withoutDeletedAccounts(table: GameTable): GameTable {
        val (deleted, seats) = table.seats.partition { it.userId == null }
        for (seat in deleted) update("DELETE FROM game_seat WHERE id = ?", seat.id)
        return table.copy(seats = seats)
    }

    /** Ocupa la silla que sigue. Con la última empieza la partida. */
    private fun Connection.sitDown(
        userId: Long,
        tableId: Long,
    ): TableChange {
        update("UPDATE game_seat SET is_current = false WHERE user_id = ? AND is_current", userId)
        update("INSERT INTO game_seat (table_id, user_id) VALUES (?, ?)", tableId, userId)
        val seated = checkNotNull(loadTable(tableId)).let { it.copy(version = it.version + 1) }
        val isFull = seated.seats.size == seated.settings.seatCount
        val table = if (isFull) startMatch(seated) else seated.also { saveTable(it, clock.now()) }
        return TableChange.Changed(table, table.seats.lastIndex)
    }

    private fun Connection.startMatch(waiting: GameTable): GameTable {
        val table = waiting.copy(settings = waiting.settings.copy(seatCount = waiting.seats.size))
        return record(table, table.settings.newDeal(random), clock.now()).also { saveTable(it, clock.now()) }
    }

    private companion object {
        /** Con todas llenas, los que juegan no pasan de 400. */
        const val MAX_ACTIVE_TABLES = 100

        /** Un número cualquiera, que no usa nadie más, para abrir de a una mesa. */
        const val CREATION_LOCK = 12L

        /** Las terminadas se borran al día. */
        const val MAX_TABLES_PER_ACCOUNT = 50
    }
}

/** `null` si [code] está en uso. */
private fun Connection.insertTable(
    settings: TableSettings,
    code: String?,
    now: Instant,
): Long? =
    queryLong(
        "INSERT INTO game_table (game, target, with_flor, with_jokers, seat_count, code, updated_at) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (code) DO NOTHING RETURNING id",
        settings.game.code,
        settings.target,
        settings.withFlor,
        settings.withJokers,
        settings.seatCount,
        code,
        now.timestamp(),
    )

/** Seis números. */
private fun newCode(random: SecureRandom): String =
    (1..CodeFormat.LENGTH).joinToString("") { random.nextInt(CodeFormat.DIGITS).toString() }

private object CodeFormat {
    const val LENGTH = 6
    const val DIGITS = 10
}
