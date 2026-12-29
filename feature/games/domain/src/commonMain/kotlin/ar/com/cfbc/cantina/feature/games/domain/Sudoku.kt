package ar.com.cfbc.cantina.feature.games.domain

/** De menor a mayor, según la técnica más difícil que hace falta para resolverlo sin adivinar. */
enum class SudokuLevel {
    /** Alcanza con ver el único lugar de un número en una fila, columna o cuadro. */
    EASY,

    /** Además, hay que ver el único número que entra en una casilla. */
    NORMAL,

    /** Además, hay que descartar por el cruce entre un cuadro y una línea. */
    HARD,

    /** Además, hay que descartar con pares, con tríos o con un número alineado en varias líneas (X-Wing, Swordfish). */
    EXPERT,
}

/**
 * Las listas tienen las 81 casillas, fila por fila. [clues] trae los números dados y 0 en las vacías; [solution] es la
 * única manera de completarlo.
 */
data class Sudoku(
    val level: SudokuLevel,
    val clues: List<Int>,
    val solution: List<Int>,
)

/** Las casillas de [cells] cuyo número se repite en su fila, columna o cuadro. */
fun repeatedSudokuCells(cells: List<Int>): Set<Int> =
    SudokuGrid.houses
        .flatMap { house ->
            house
                .filter { cells[it] != 0 }
                .groupBy { cells[it] }
                .values
                .filter { it.size > 1 }
                .flatten()
        }.toSet()

/** Los números de [cells] que ya están puestos las nueve veces, sin repetirse. */
fun completeSudokuDigits(cells: List<Int>): Set<Int> {
    val repeated = repeatedSudokuCells(cells)
    return cells.indices
        .filter { cells[it] != 0 && it !in repeated }
        .groupBy { cells[it] }
        .filterValues { it.size == SudokuGrid.SIZE }
        .keys
}

fun isSudokuComplete(cells: List<Int>): Boolean = 0 !in cells && repeatedSudokuCells(cells).isEmpty()
