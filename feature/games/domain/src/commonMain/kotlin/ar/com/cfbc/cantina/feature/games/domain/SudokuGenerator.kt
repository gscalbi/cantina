package ar.com.cfbc.cantina.feature.games.domain

import kotlin.random.Random

private object GeneratorLimits {
    /** Sirve al menos uno de cada diez tableros: agotar los intentos es imposible en la práctica. */
    const val MAX_ATTEMPTS = 500
}

/**
 * Un sudoku de [level] con una sola solución y que se resuelve sin adivinar. Es cálculo puro: se llama fuera del hilo
 * principal.
 */
fun generateSudoku(
    level: SudokuLevel,
    random: Random,
): Sudoku = (1..GeneratorLimits.MAX_ATTEMPTS).firstNotNullOf { digSudoku(level, random) }

/** El sudoku que empieza con [clues], ya armado por el servidor, o `null` si no se puede completar. */
fun sudokuFrom(
    level: SudokuLevel,
    clues: List<Int>,
): Sudoku? {
    val solution = clues.toIntArray()
    // Tiene una sola solución: el orden en que se prueba no cambia el resultado.
    return if (solution.fillRandomly(Random.Default)) Sudoku(level, clues, solution.toList()) else null
}

/** Un tablero al azar con sus números sacados, o `null` si resultó más fácil que [level]. */
private fun digSudoku(
    level: SudokuLevel,
    random: Random,
): Sudoku? {
    val solution = IntArray(SudokuGrid.CELL_COUNT).apply { fillRandomly(random) }
    val clues = solution.copyOf().apply { dig(level, random) }
    return Sudoku(level, clues.toList(), solution.toList()).takeIf { SudokuSolver(clues).solve(level) == level }
}

/** Saca cada número que las técnicas de [level] puedan volver a poner: así el tablero siempre se puede resolver. */
private fun IntArray.dig(
    level: SudokuLevel,
    random: Random,
) {
    var clueCount = size
    for (cell in indices.shuffled(random)) {
        if (clueCount == level.minClues) return
        val digit = this[cell]
        this[cell] = 0
        if (SudokuSolver(this).canFill(cell, limit = level)) clueCount-- else this[cell] = digit
    }
}

/** Con menos, los primeros niveles tendrían tan pocos números como los últimos. */
private val SudokuLevel.minClues: Int
    get() =
        when (this) {
            SudokuLevel.EASY -> 38
            SudokuLevel.NORMAL -> 30
            SudokuLevel.HARD -> 26
            SudokuLevel.EXPERT -> 0
        }

/** Completa el tablero probando, siempre por la casilla con menos opciones. */
private fun IntArray.fillRandomly(random: Random): Boolean {
    val cell = indices.filter { this[it] == 0 }.minByOrNull { digitsAt(it).countOneBits() } ?: return true
    val digits = digitsAt(cell)
    val isFilled =
        (1..SudokuGrid.SIZE).filter { digits and (1 shl it) != 0 }.shuffled(random).any { digit ->
            this[cell] = digit
            fillRandomly(random)
        }
    if (!isFilled) this[cell] = 0
    return isFilled
}

/** Los números que entran en [cell]: el bit `n` es el número `n`. */
private fun IntArray.digitsAt(cell: Int): Int =
    SudokuGrid.peers[cell].fold((2 shl SudokuGrid.SIZE) - 2) { digits, peer -> digits and (1 shl this[peer]).inv() }
