package ar.com.cfbc.cantina.feature.games.domain

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.random.Random
import kotlin.test.Test

class SudokuGameTest {
    private val sudoku = generateSudoku(SudokuLevel.EASY, Random(7))
    private val game = SudokuGame(sudoku)
    private val clue = sudoku.clues.indexOfFirst { it != 0 }
    private val empty = sudoku.clues.indices.filter { sudoku.clues[it] == 0 }

    @Test
    fun `a given number cannot be changed erased or noted`() {
        assertThat(game.put(clue, 9 - game.cells[clue])).isEqualTo(game)
        assertThat(game.erase(clue)).isEqualTo(game)
        assertThat(game.toggleNote(clue, 1)).isEqualTo(game)
    }

    @Test
    fun `undo brings back the replaced number and the notes it erased`() {
        val noted = game.toggleNote(empty[0], 2).toggleNote(empty[0], 7)
        val placed = noted.put(empty[0], 5)

        assertThat(placed.notes).isEqualTo(emptyMap())
        assertThat(placed.undo()).isEqualTo(noted)
        assertThat(
            placed
                .undo()
                .undo()
                .undo()
                .undo(),
        ).isEqualTo(game)
    }

    @Test
    fun `erasing nothing leaves no step to undo`() {
        assertThat(game.erase(empty[0]).steps).isEqualTo(emptyList())
    }

    @Test
    fun `a hint fixes the chosen cell and otherwise the first one that needs it`() {
        val wrong = sudoku.solution[empty[3]] % 9 + 1

        assertThat(game.put(empty[3], wrong).hintCell(empty[3])).isEqualTo(empty[3])
        assertThat(game.hintCell(clue)).isEqualTo(empty[0])
        assertThat(game.hintCell(null)).isEqualTo(empty[0])
    }

    @Test
    fun `it is solved with the last right number and then nothing changes`() {
        val almost = empty.dropLast(1).fold(game) { board, cell -> board.put(cell, sudoku.solution[cell]) }
        val last = empty.last()
        val solved = almost.put(last, sudoku.solution[last])

        assertThat(almost.isSolved).isFalse()
        assertThat(solved.isSolved).isTrue()
        assertThat(solved.erase(last)).isEqualTo(solved)
        assertThat(solved.undo()).isEqualTo(solved)
        assertThat(solved.hintCell(last)).isNull()
    }
}
