package ar.com.cfbc.cantina.server.game

import kotlinx.serialization.Serializable
import java.time.YearMonth

/** @property level `easy`, `normal`, `hard` o `expert`. */
@Serializable
internal data class StartSudokuRequest(
    val level: String,
)

/**
 * @property clues las 81 casillas, fila por fila, con 0 en las vacías. La solución no se manda.
 */
@Serializable
internal data class SudokuGameDto(
    val id: Long,
    val level: String,
    val clues: String,
    val mine: SudokuMineDto,
)

/**
 * @property cells las 81 casillas completas, fila por fila.
 * @property seconds el tiempo jugado, sin las pausas.
 */
@Serializable
internal data class FinishSudokuRequest(
    val cells: String,
    val seconds: Int,
    val usedHints: Boolean,
)

/** @property points los que sumó esta partida; con pistas, 0. */
@Serializable
internal data class SudokuResultDto(
    val points: Int,
    val mine: SudokuMineDto,
)

/** Los mejores tiempos de un nivel. */
@Serializable
internal data class SudokuTimesDto(
    val level: String,
    val best: List<SudokuTimeDto>,
    val mine: SudokuMineDto,
)

/**
 * @property name nombre de pila e inicial del apellido; `null` si no se sabe cuál es el nombre de pila.
 * @property isMine si es de quien consulta.
 */
@Serializable
internal data class SudokuTimeDto(
    val rank: Int,
    val name: String?,
    val seconds: Int,
    val isMine: Boolean,
)

/**
 * Los que más puntos sumaron en un mes.
 *
 * @property month por ejemplo `2026-12`.
 * @property months los meses en los que alguien sumó, del último al primero.
 */
@Serializable
internal data class SudokuPointsDto(
    val month: String,
    val months: List<String>,
    val best: List<SudokuPointDto>,
    val mine: SudokuMineDto,
)

/**
 * @property name nombre de pila e inicial del apellido; `null` si no se sabe cuál es el nombre de pila.
 * @property isMine si es de quien consulta.
 */
@Serializable
internal data class SudokuPointDto(
    val rank: Int,
    val name: String?,
    val points: Int,
    val isMine: Boolean,
)

/**
 * Lo de quien consulta, aunque no esté entre los mejores.
 *
 * @property points los del mes que se consulta o, si no se consulta ninguno, los de este.
 * @property pointsRank su puesto en ese mes; `null` si no sumó.
 * @property times su mejor tiempo en cada nivel en el que tiene uno.
 */
@Serializable
internal data class SudokuMineDto(
    val points: Int,
    val pointsRank: Int?,
    val times: List<SudokuOwnTimeDto>,
)

@Serializable
internal data class SudokuOwnTimeDto(
    val level: String,
    val seconds: Int,
    val rank: Int,
)

/** @property problem el [SudokuProblem], en minúsculas. */
@Serializable
internal data class SudokuProblemDto(
    val problem: String,
)

internal fun StartedSudoku.toSudokuGameDto() = SudokuGameDto(id, level.code, clues, mine.toSudokuMineDto())

internal fun SudokuTimes.toSudokuTimesDto() =
    SudokuTimesDto(
        level = level.code,
        best = best.map { SudokuTimeDto(it.rank, it.name, it.value, it.isMine) },
        mine = mine.toSudokuMineDto(),
    )

internal fun SudokuPoints.toSudokuPointsDto() =
    SudokuPointsDto(
        month = month.toString(),
        months = months.map(YearMonth::toString),
        best = best.map { SudokuPointDto(it.rank, it.name, it.value, it.isMine) },
        mine = mine.toSudokuMineDto(),
    )

internal fun SudokuMine.toSudokuMineDto() =
    SudokuMineDto(points, pointsRank, times.map { SudokuOwnTimeDto(it.level.code, it.seconds, it.rank) })
