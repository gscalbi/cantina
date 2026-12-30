package ar.com.cfbc.cantina.feature.games.data

import ar.com.cfbc.cantina.feature.games.domain.FinishedSudoku
import ar.com.cfbc.cantina.feature.games.domain.ScoredSudoku
import ar.com.cfbc.cantina.feature.games.domain.StartedSudoku
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.SudokuMine
import ar.com.cfbc.cantina.feature.games.domain.SudokuOwnTime
import ar.com.cfbc.cantina.feature.games.domain.SudokuPoints
import ar.com.cfbc.cantina.feature.games.domain.SudokuStanding
import ar.com.cfbc.cantina.feature.games.domain.SudokuTimes
import kotlinx.serialization.Serializable

@Serializable
data class StartSudokuRequest(
    val level: String,
)

/** @property clues las 81 casillas, fila por fila, con 0 en las vacías. */
@Serializable
data class SudokuGameDto(
    val id: Long,
    val clues: String,
    val mine: SudokuMineDto,
)

@Serializable
data class FinishSudokuRequest(
    val cells: String,
    val seconds: Int,
    val usedHints: Boolean,
)

@Serializable
data class SudokuResultDto(
    val points: Int,
    val mine: SudokuMineDto,
)

@Serializable
data class SudokuTimesDto(
    val best: List<SudokuTimeDto>,
    val mine: SudokuMineDto,
)

@Serializable
data class SudokuTimeDto(
    val rank: Int,
    val name: String?,
    val seconds: Int,
    val isMine: Boolean,
)

@Serializable
data class SudokuPointsDto(
    val month: String,
    val months: List<String>,
    val best: List<SudokuPointDto>,
    val mine: SudokuMineDto,
)

@Serializable
data class SudokuPointDto(
    val rank: Int,
    val name: String?,
    val points: Int,
    val isMine: Boolean,
)

@Serializable
data class SudokuMineDto(
    val points: Int,
    val pointsRank: Int?,
    val times: List<SudokuOwnTimeDto>,
)

@Serializable
data class SudokuOwnTimeDto(
    val level: String,
    val seconds: Int,
    val rank: Int,
)

internal val SudokuLevel.code: String get() = name.lowercase()

fun FinishedSudoku.toRequest() = FinishSudokuRequest(cells.joinToString(""), seconds, usedHints)

fun SudokuGameDto.toStartedSudoku() = StartedSudoku(id, clues.map { it.digitToInt() }, mine.toSudokuMine())

fun SudokuResultDto.toScoredSudoku() = ScoredSudoku(points, mine.toSudokuMine())

fun SudokuTimesDto.toSudokuTimes() =
    SudokuTimes(best.map { SudokuStanding(it.rank, it.name, it.seconds, it.isMine) }, mine.toSudokuMine())

fun SudokuPointsDto.toSudokuPoints() =
    SudokuPoints(
        month = month,
        months = months,
        best = best.map { SudokuStanding(it.rank, it.name, it.points, it.isMine) },
        mine = mine.toSudokuMine(),
    )

/** Un nivel que esta versión no conoce se ignora. */
fun SudokuMineDto.toSudokuMine() =
    SudokuMine(
        points = points,
        pointsRank = pointsRank,
        times =
            SudokuLevel.entries
                .mapNotNull { level -> times.find { it.level == level.code }?.let { level to it } }
                .associate { (level, time) -> level to SudokuOwnTime(time.seconds, time.rank) },
    )
