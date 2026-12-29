package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.generateSudoku
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.random.Random
import kotlin.test.Test

class SavedSudokuTest {
    private class FakeSudokuStore(
        var value: String? = null,
    ) : SudokuStore {
        override fun read() = value

        override fun write(value: String) {
            this.value = value
        }
    }

    private val store = FakeSudokuStore()
    private val game = SudokuGame(generateSudoku(SudokuLevel.EASY, Random(7)))
    private val empty = game.cells.indices.filter { game.cells[it] == 0 }

    @Test
    fun `closing the app keeps the board the notes the steps and the time`() {
        val saved = SavedSudoku(store)
        saved.change { game.put(empty[0], 5).toggleNote(empty[1], 3).toggleNote(empty[1], 8) }
        saved.addSecond()
        saved.save()

        val reopened = SavedSudoku(store).game.value

        assertThat(reopened).isEqualTo(saved.game.value)
        assertThat(
            reopened
                ?.undo()
                ?.undo()
                ?.undo()
                ?.cells,
        ).isEqualTo(game.cells)
    }

    @Test
    fun `a saved game that cannot be read is discarded`() {
        val otherLevel = game.encode().replace("EASY", "OTHER")
        val extraCell = game.encode().replace(""""cells":"""", """"cells":"1""")
        listOf("", "{}", otherLevel, extraCell)
            .forEach { broken -> assertThat(SavedSudoku(FakeSudokuStore(broken)).game.value).isNull() }
    }

    @Test
    fun `the clock stops when it is solved`() {
        val saved = SavedSudoku(store)
        saved.change { game.copy(cells = game.sudoku.solution, elapsedSeconds = 90) }

        saved.addSecond()

        assertThat(saved.game.value?.elapsedSeconds).isEqualTo(90)
    }
}
