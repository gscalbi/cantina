package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.generateSudoku
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import kotlin.random.Random
import kotlin.test.Test

class SavedSudokuTest {
    private val store = FakeGameStore()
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
    fun `closing the app remembers that hints were used and an older game opens without them`() {
        val used = game.use(checkNotNull(game.hint()))
        val older = game.put(empty[0], 5).encode()

        assertThat(older.contains("hasUsedHints")).isFalse()
        assertThat(SavedSudoku(FakeGameStore("sudoku" to used.encode())).game.value).isEqualTo(used)
        assertThat(SavedSudoku(FakeGameStore("sudoku" to older)).game.value).isEqualTo(game.put(empty[0], 5))
    }

    @Test
    fun `a saved game that cannot be read is discarded`() {
        val otherLevel = game.encode().replace("EASY", "OTHER")
        val extraCell = game.encode().replace(""""cells":"""", """"cells":"1""")
        listOf("", "{}", otherLevel, extraCell)
            .forEach { broken -> assertThat(SavedSudoku(FakeGameStore("sudoku" to broken)).game.value).isNull() }
    }

    @Test
    fun `the clock stops when it is solved`() {
        val saved = SavedSudoku(store)
        saved.change { game.copy(cells = game.sudoku.solution, elapsedSeconds = 90) }

        saved.addSecond()

        assertThat(saved.game.value?.elapsedSeconds).isEqualTo(90)
    }
}
