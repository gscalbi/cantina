package ar.com.cfbc.cantina.feature.games.domain

internal object SudokuGrid {
    const val SIZE = 9
    const val CELL_COUNT = SIZE * SIZE
    private const val BOX_SIZE = 3

    val rows = List(SIZE) { row -> IntArray(SIZE) { column -> row * SIZE + column } }
    val columns = List(SIZE) { column -> IntArray(SIZE) { row -> row * SIZE + column } }
    val boxes =
        List(SIZE) { box ->
            IntArray(SIZE) { spot ->
                val row = box / BOX_SIZE * BOX_SIZE + spot / BOX_SIZE
                val column = box % BOX_SIZE * BOX_SIZE + spot % BOX_SIZE
                row * SIZE + column
            }
        }

    /** Las 27 filas, columnas y cuadros: en cada uno va una vez cada número. */
    val houses = rows + columns + boxes

    /** Las 20 casillas que no pueden repetir el número de cada una. */
    val peers =
        List(CELL_COUNT) { cell ->
            houses
                .filter { cell in it }
                .flatMap { it.toList() }
                .distinct()
                .minus(cell)
                .toIntArray()
        }
}
