package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import ar.com.cfbc.cantina.feature.games.domain.Sudoku
import ar.com.cfbc.cantina.feature.games.domain.SudokuEntry
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.SudokuResult
import ar.com.cfbc.cantina.feature.games.domain.SudokuStep
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private object StoredSudokuSpec {
    const val CELLS = 81
}

/** Cómo queda la partida en el teléfono. Los tableros van como 81 cifras seguidas. */
@Serializable
private data class StoredSudoku(
    val level: String,
    val clues: String,
    val solution: String,
    val cells: String,
    val notes: Map<Int, Set<Int>>,
    val steps: List<StoredStep>,
    val elapsedSeconds: Int,
    // Las partidas guardadas antes no los tienen.
    val hasUsedHints: Boolean = false,
    val entry: StoredEntry? = null,
)

@Serializable
private data class StoredStep(
    val cell: Int,
    val digit: Int,
    val notes: Set<Int> = emptySet(),
)

@Serializable
private data class StoredEntry(
    val userId: Long,
    val gameId: Long?,
    val bestSeconds: Int?,
    val monthPoints: Int,
    val points: Int?,
    val isRecord: Boolean,
)

private val SudokuJson = Json { ignoreUnknownKeys = true }

internal fun SudokuGame.encode(): String =
    SudokuJson.encodeToString(
        StoredSudoku(
            level = sudoku.level.name,
            clues = sudoku.clues.joinToString(""),
            solution = sudoku.solution.joinToString(""),
            cells = cells.joinToString(""),
            notes = notes,
            steps = steps.map { StoredStep(it.cell, it.digit, it.notes) },
            elapsedSeconds = elapsedSeconds,
            hasUsedHints = hasUsedHints,
            entry = entry?.toStoredEntry(),
        ),
    )

/** Una partida que ya no se puede leer se descarta: es mejor empezar otra que una app que no abre. */
internal fun String.decodeSudokuGame(): SudokuGame? =
    try {
        SudokuJson.decodeFromString<StoredSudoku>(this).toSudokuGame()
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

private fun StoredSudoku.toSudokuGame() =
    SudokuGame(
        sudoku = Sudoku(SudokuLevel.valueOf(level), clues.toCells(), solution.toCells()),
        cells = cells.toCells(),
        notes = notes,
        steps = steps.map { SudokuStep(it.cell, it.digit, it.notes) },
        elapsedSeconds = elapsedSeconds,
        hasUsedHints = hasUsedHints,
        entry = entry?.toSudokuEntry(),
    )

private fun SudokuEntry.toStoredEntry() =
    StoredEntry(userId, gameId, bestSeconds, monthPoints, result?.points, result?.isRecord == true)

private fun StoredEntry.toSudokuEntry() =
    SudokuEntry(userId, gameId, bestSeconds, monthPoints, points?.let { SudokuResult(it, isRecord) })

private fun String.toCells(): List<Int> {
    require(length == StoredSudokuSpec.CELLS)
    return map { it.digitToInt() }
}
