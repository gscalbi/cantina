package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result

/**
 * La cuenta con la que se empezó una partida. [gameId] es la partida en el servidor, o `null` si se empezó sin
 * conexión y no suma. [bestSeconds] y [monthPoints] son los que tenía antes de terminarla.
 */
data class SudokuEntry(
    val userId: Long,
    val gameId: Long?,
    val bestSeconds: Int? = null,
    val monthPoints: Int = 0,
    val result: SudokuResult? = null,
)

/** Lo que contestó el servidor. Con [points] en 0, la partida no sumó. */
data class SudokuResult(
    val points: Int,
    val isRecord: Boolean,
)

/** Lo que se manda al resolver el tablero. [cells] son las 81 casillas. */
data class FinishedSudoku(
    val gameId: Long,
    val cells: List<Int>,
    val seconds: Int,
    val usedHints: Boolean,
)

/** Lo propio en las dos tablas, aunque no se esté entre los mejores. [pointsRank] es `null` si no sumó ese mes. */
data class SudokuMine(
    val points: Int,
    val pointsRank: Int?,
    val times: Map<SudokuLevel, SudokuOwnTime>,
)

data class SudokuOwnTime(
    val seconds: Int,
    val rank: Int,
)

data class StartedSudoku(
    val id: Long,
    val clues: List<Int>,
    val mine: SudokuMine,
)

data class ScoredSudoku(
    val points: Int,
    val mine: SudokuMine,
)

/** Un puesto. [value] son los segundos o los puntos; [name] es `null` si no se sabe. */
data class SudokuStanding(
    val rank: Int,
    val name: String?,
    val value: Int,
    val isMine: Boolean,
)

/** Los mejores tiempos de un nivel, del primero al último. */
data class SudokuTimes(
    val best: List<SudokuStanding>,
    val mine: SudokuMine,
)

/** Los que más sumaron en [month], por ejemplo `2026-12`. [months] son los meses en los que alguien sumó. */
data class SudokuPoints(
    val month: String,
    val months: List<String>,
    val best: List<SudokuStanding>,
    val mine: SudokuMine,
)

/** Las partidas y las tablas de la cuenta. Todo va atado a la sesión que lo pidió. */
interface SudokuRemoteDataSource {
    suspend fun start(
        sessionId: String,
        level: SudokuLevel,
    ): Result<StartedSudoku, DataError.Network>

    /** Mandar dos veces la misma partida no suma de nuevo. */
    suspend fun finish(
        sessionId: String,
        game: FinishedSudoku,
    ): Result<ScoredSudoku, DataError.Network>

    suspend fun times(
        sessionId: String,
        level: SudokuLevel,
    ): Result<SudokuTimes, DataError.Network>

    /** Con [month] `null`, los de este mes. */
    suspend fun points(
        sessionId: String,
        month: String?,
    ): Result<SudokuPoints, DataError.Network>
}
