package ar.com.cfbc.cantina.feature.games.domain

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.random.Random
import kotlin.test.Test
import kotlin.time.measureTimedValue

class SudokuTest {
    private val solved = generateSudoku(SudokuLevel.EASY, Random(1)).solution

    @Test
    fun `easy boards have one solution and need their level`() = checkBoards(SudokuLevel.EASY)

    @Test
    fun `normal boards have one solution and need their level`() = checkBoards(SudokuLevel.NORMAL)

    @Test
    fun `hard boards have one solution and need their level`() = checkBoards(SudokuLevel.HARD)

    @Test
    fun `expert boards have one solution and need their level`() = checkBoards(SudokuLevel.EXPERT)

    private fun checkBoards(level: SudokuLevel) {
        val boards = List(BOARDS_PER_LEVEL) { seed -> measureTimedValue { generateSudoku(level, Random(seed)) } }

        for ((sudoku) in boards) {
            val clues = sudoku.clues.toIntArray()
            assertThat(isSudokuComplete(sudoku.solution)).isTrue()
            assertThat(clues.indices.all { clues[it] == 0 || clues[it] == sudoku.solution[it] }).isTrue()
            assertThat(countSolutions(clues.copyOf())).isEqualTo(1)
            assertThat(SudokuSolver(clues).solve(limit = level)).isEqualTo(level)
            SudokuLevel.entries.filter { it < level }.forEach { easier ->
                assertThat(SudokuSolver(clues).solve(limit = easier)).isNull()
            }
        }
        val clueCounts = boards.map { (sudoku) -> sudoku.clues.count { it != 0 } }
        println(
            "$level: hasta ${boards.maxOf { it.duration }}; de ${clueCounts.min()} a ${clueCounts.max()} números dados",
        )
    }

    @Test
    fun `a repeated number marks both cells in its row column and box`() {
        val empty = List(81) { 0 }

        assertThat(repeatedSudokuCells(empty.with(0 to 5, 8 to 5))).isEqualTo(setOf(0, 8))
        assertThat(repeatedSudokuCells(empty.with(0 to 5, 72 to 5))).isEqualTo(setOf(0, 72))
        assertThat(repeatedSudokuCells(empty.with(0 to 5, 20 to 5))).isEqualTo(setOf(0, 20))
        assertThat(repeatedSudokuCells(empty.with(0 to 5, 30 to 5, 1 to 6))).isEqualTo(emptySet())
    }

    @Test
    fun `it is complete only when full and without repeated numbers`() {
        assertThat(isSudokuComplete(solved)).isTrue()
        assertThat(isSudokuComplete(solved.with(40 to 0))).isFalse()
        assertThat(isSudokuComplete(solved.with(40 to solved[41]))).isFalse()
    }

    private fun List<Int>.with(vararg changes: Pair<Int, Int>): List<Int> =
        toMutableList().also { cells -> changes.forEach { (cell, digit) -> cells[cell] = digit } }

    /** Prueba todas las combinaciones, sin usar nada del código que se prueba, y corta al encontrar la segunda. */
    private fun countSolutions(cells: IntArray): Int {
        val (cell, options) =
            cells.indices
                .filter { cells[it] == 0 }
                .map { cell -> cell to (1..9).filter { digit -> cells.accepts(cell, digit) } }
                .minByOrNull { (_, options) -> options.size }
                ?: return 1
        var solutions = 0
        for (digit in options) {
            cells[cell] = digit
            solutions += countSolutions(cells)
            if (solutions > 1) break
        }
        cells[cell] = 0
        return solutions
    }

    private fun IntArray.accepts(
        cell: Int,
        digit: Int,
    ): Boolean =
        indices.none { other ->
            val isPeer =
                other / 9 == cell / 9 ||
                    other % 9 == cell % 9 ||
                    (other / 27 == cell / 27 && other % 9 / 3 == cell % 9 / 3)
            isPeer && this[other] == digit
        }

    private companion object {
        const val BOARDS_PER_LEVEL = 200
    }
}
