package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.generateSudoku
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.queryLong
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.sql.Connection
import java.time.YearMonth
import javax.sql.DataSource
import kotlin.random.asKotlinRandom
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toKotlinInstant

internal data class StartedSudoku(
    val id: Long,
    val level: SudokuLevel,
    val clues: String,
    val mine: SudokuMine,
)

/** Por qué no se aceptó una partida terminada. */
internal enum class SudokuProblem {
    /** No existe o es de otra persona. */
    NOT_FOUND,
    WRONG_SOLUTION,
    IMPOSSIBLE_TIME,

    /** Ya se había aceptado con otro tiempo o con otras pistas. */
    ALREADY_FINISHED,
}

internal sealed interface SudokuFinish {
    data class Accepted(
        val points: Int,
        val mine: SudokuMine,
    ) : SudokuFinish

    data class Refused(
        val problem: SudokuProblem,
    ) : SudokuFinish
}

internal class PostgresSudokuDataSource(
    private val dataSource: DataSource,
    private val clock: Clock,
) {
    private val random = SecureRandom().asKotlinRandom()

    /** `null` si la cuenta se eliminó mientras tanto. */
    suspend fun start(
        userId: Long,
        level: SudokuLevel,
    ): StartedSudoku? {
        val sudoku = withContext(Dispatchers.Default) { generateSudoku(level, random) }
        val clues = sudoku.clues.joinToString("")
        return dataSource.transaction {
            val account = query("SELECT 1 FROM app_user WHERE id = ? FOR NO KEY UPDATE", userId) { }
            if (account.isEmpty()) return@transaction null
            val id =
                queryLong(
                    "INSERT INTO sudoku_game (user_id, level, clues, solution, started_at) " +
                        "VALUES (?, ?, ?, ?, ?) RETURNING id",
                    userId,
                    level.code,
                    clues,
                    sudoku.solution.joinToString(""),
                    clock.now().timestamp(),
                )
            update(
                // La condición va también afuera: pudo terminarse mientras se esperaba su bloqueo.
                "DELETE FROM sudoku_game WHERE finished_at IS NULL AND id IN (SELECT id FROM sudoku_game " +
                    "WHERE user_id = ? AND finished_at IS NULL ORDER BY id DESC OFFSET ?)",
                userId,
                MAX_UNFINISHED,
            )
            StartedSudoku(checkNotNull(id), level, clues, sudokuMine(userId, clock.thisMonth()))
        }
    }

    /** Bloquea la partida: de dos envíos a la vez, el segundo ve lo que dejó el primero y no suma de nuevo. */
    suspend fun finish(
        userId: Long,
        gameId: Long,
        result: FinishSudokuRequest,
    ): SudokuFinish =
        dataSource.transaction {
            val game = lockSudoku(userId, gameId) ?: return@transaction SudokuFinish.Refused(SudokuProblem.NOT_FOUND)
            val now = clock.now()
            val points = if (result.usedHints) 0 else game.level.points
            val isRepeated = game.seconds == result.seconds && game.points == points
            val problem =
                when {
                    result.cells != game.solution -> SudokuProblem.WRONG_SOLUTION
                    game.seconds != null && !isRepeated -> SudokuProblem.ALREADY_FINISHED
                    !isRepeated && !game.canTake(result.seconds, now) -> SudokuProblem.IMPOSSIBLE_TIME
                    else -> null
                }
            if (problem != null) return@transaction SudokuFinish.Refused(problem)
            if (!isRepeated) {
                update(
                    "UPDATE sudoku_game SET finished_at = ?, seconds = ?, points = ? WHERE id = ?",
                    now.timestamp(),
                    result.seconds,
                    points,
                    gameId,
                )
            }
            SudokuFinish.Accepted(points, sudokuMine(userId, clock.thisMonth()))
        }

    suspend fun times(
        userId: Long,
        level: SudokuLevel,
    ): SudokuTimes = dataSource.transaction { sudokuTimes(userId, level, clock.thisMonth()) }

    /** @param month `null` es este mes. */
    suspend fun points(
        userId: Long,
        month: YearMonth?,
    ): SudokuPoints = dataSource.transaction { sudokuPoints(userId, month ?: clock.thisMonth()) }

    private companion object {
        /** Las más viejas se borran al empezar otra. */
        const val MAX_UNFINISHED = 20
    }
}

/** @property seconds y [points] son `null` hasta que se termina. */
private data class StoredSudoku(
    val level: SudokuLevel,
    val solution: String,
    val startedAt: Instant,
    val seconds: Int?,
    val points: Int?,
) {
    /** Ni más de lo que pasó desde que empezó, ni menos que el mínimo de su nivel. */
    fun canTake(
        seconds: Int,
        now: Instant,
    ): Boolean = seconds in level.minSeconds..(now - startedAt).inWholeSeconds
}

private fun Connection.lockSudoku(
    userId: Long,
    gameId: Long,
): StoredSudoku? =
    query(
        "SELECT level, solution, started_at, seconds, points FROM sudoku_game " +
            "WHERE id = ? AND user_id = ? FOR UPDATE",
        gameId,
        userId,
    ) {
        StoredSudoku(
            level = enumOf(getString("level")),
            solution = getString("solution"),
            startedAt = getTimestamp("started_at").toInstant().toKotlinInstant(),
            seconds = getObject("seconds", Int::class.javaObjectType),
            points = getObject("points", Int::class.javaObjectType),
        )
    }.singleOrNull()

private val SudokuLevel.points: Int
    get() =
        when (this) {
            SudokuLevel.EASY -> 10
            SudokuLevel.NORMAL -> 25
            SudokuLevel.HARD -> 50
            SudokuLevel.EXPERT -> 100
        }

/** El tiempo más corto que suma. */
private val SudokuLevel.minSeconds: Int
    get() =
        when (this) {
            SudokuLevel.EASY -> 90
            SudokuLevel.NORMAL -> 120
            SudokuLevel.HARD -> 150
            SudokuLevel.EXPERT -> 180
        }
