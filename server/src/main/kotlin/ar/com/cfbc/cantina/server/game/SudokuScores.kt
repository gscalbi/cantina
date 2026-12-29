package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.timestamp
import java.sql.Connection
import java.sql.ResultSet
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

/** Un puesto en una tabla. [value] son los segundos o los puntos. */
internal data class SudokuStanding(
    val rank: Int,
    val name: String?,
    val value: Int,
    val isMine: Boolean,
)

internal data class SudokuOwnTime(
    val level: SudokuLevel,
    val seconds: Int,
    val rank: Int,
)

/** Lo de quien consulta, aunque no esté entre los mejores. */
internal data class SudokuMine(
    val points: Int,
    val pointsRank: Int?,
    val times: List<SudokuOwnTime>,
)

internal data class SudokuTimes(
    val level: SudokuLevel,
    val best: List<SudokuStanding>,
    val mine: SudokuMine,
)

internal data class SudokuPoints(
    val month: YearMonth,
    val months: List<YearMonth>,
    val best: List<SudokuStanding>,
    val mine: SudokuMine,
)

private object SudokuBoards {
    const val PLACES = 10

    /** Los días y los meses son los de Argentina. */
    val Zone: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")
}

internal fun Clock.today(): LocalDate = now().toJavaInstant().atZone(SudokuBoards.Zone).toLocalDate()

internal fun Clock.thisMonth(): YearMonth = YearMonth.from(today())

private val YearMonth.start: Instant
    get() =
        atDay(1)
            .atStartOfDay(SudokuBoards.Zone)
            .toInstant()
            .toKotlinInstant()

internal fun Connection.sudokuTimes(
    userId: Long,
    level: SudokuLevel,
    month: YearMonth,
): SudokuTimes {
    val ranked = rankTimes(userId)
    val best = ranked.filter { it.level == level && it.rank <= SudokuBoards.PLACES }
    return SudokuTimes(level, best.toStandings(userId), mine(userId, ranked, rankPoints(userId, month)))
}

internal fun Connection.sudokuPoints(
    userId: Long,
    month: YearMonth,
): SudokuPoints {
    val ranked = rankPoints(userId, month)
    val best = ranked.filter { it.rank <= SudokuBoards.PLACES }
    return SudokuPoints(
        month,
        sudokuMonths(),
        best.toStandings(userId),
        mine(userId, rankTimes(userId), ranked),
    )
}

internal fun Connection.sudokuMine(
    userId: Long,
    month: YearMonth,
): SudokuMine = mine(userId, rankTimes(userId), rankPoints(userId, month))

private fun mine(
    userId: Long,
    times: List<RankedPlayer>,
    points: List<RankedPlayer>,
): SudokuMine {
    val ownPoints = points.find { it.userId == userId }
    return SudokuMine(
        points = ownPoints?.value ?: 0,
        pointsRank = ownPoints?.rank,
        times =
            times.filter { it.userId == userId }.map { SudokuOwnTime(checkNotNull(it.level), it.value, it.rank) },
    )
}

/** @property level solo en la tabla de tiempos. */
private data class RankedPlayer(
    val userId: Long,
    val firstName: String?,
    val lastName: String?,
    val rank: Int,
    val value: Int,
    val level: SudokuLevel?,
)

/** Los primeros de cada nivel y además [userId], cada persona con su mejor tiempo. Si empatan, quien llegó primero. */
private fun Connection.rankTimes(userId: Long): List<RankedPlayer> =
    query(
        "WITH best AS (SELECT DISTINCT ON (level, user_id) level, user_id, seconds, finished_at, id FROM sudoku_game " +
            "WHERE points > 0 ORDER BY level, user_id, seconds, finished_at, id), " +
            "ranked AS (SELECT level, user_id, seconds AS value, " +
            "row_number() OVER (PARTITION BY level ORDER BY seconds, finished_at, id) AS rank FROM best) " +
            "SELECT r.*, u.first_name, u.last_name FROM ranked r JOIN app_user u ON u.id = r.user_id " +
            "WHERE r.rank <= ? OR r.user_id = ? ORDER BY r.rank",
        SudokuBoards.PLACES,
        userId,
    ) { toRankedPlayer(enumOf<SudokuLevel>(getString("level"))) }.sortedBy { it.level }

/** Los primeros de [month] y además [userId]. Si empatan, quien llegó primero a ese puntaje. */
private fun Connection.rankPoints(
    userId: Long,
    month: YearMonth,
): List<RankedPlayer> =
    query(
        "WITH total AS (SELECT user_id, sum(points) AS value, max(finished_at) AS reached_at, max(id) AS last_id " +
            "FROM sudoku_game WHERE points > 0 AND finished_at >= ? AND finished_at < ? GROUP BY user_id), " +
            "ranked AS (SELECT user_id, value, " +
            "row_number() OVER (ORDER BY value DESC, reached_at, last_id) AS rank FROM total) " +
            "SELECT r.*, u.first_name, u.last_name FROM ranked r JOIN app_user u ON u.id = r.user_id " +
            "WHERE r.rank <= ? OR r.user_id = ? ORDER BY r.rank",
        month.start.timestamp(),
        month.plusMonths(1).start.timestamp(),
        SudokuBoards.PLACES,
        userId,
    ) { toRankedPlayer(level = null) }

private fun ResultSet.toRankedPlayer(level: SudokuLevel?) =
    RankedPlayer(
        userId = getLong("user_id"),
        firstName = getString("first_name"),
        lastName = getString("last_name"),
        rank = getInt("rank"),
        value = getInt("value"),
        level = level,
    )

private fun Connection.sudokuMonths(): List<YearMonth> =
    query(
        "SELECT DISTINCT to_char(finished_at AT TIME ZONE ?, 'YYYY-MM') AS month FROM sudoku_game " +
            "WHERE points > 0 ORDER BY month DESC",
        SudokuBoards.Zone.id,
    ) { YearMonth.parse(getString("month")) }

/** El apellido completo se muestra solo a los que quedan iguales en la misma tabla. */
private fun List<RankedPlayer>.toStandings(userId: Long): List<SudokuStanding> {
    val names = map { nameWithInitial(it.firstName, it.lastName) }
    return mapIndexed { index, player ->
        val isRepeated = names.count { it.equals(names[index], ignoreCase = true) } > 1
        val name = if (isRepeated) fullName(player.firstName, player.lastName) else names[index]
        SudokuStanding(player.rank, name, player.value, isMine = player.userId == userId)
    }
}
