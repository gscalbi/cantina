package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.generateSudoku
import ar.com.cfbc.cantina.feature.games.presentation.GameStore
import ar.com.cfbc.cantina.feature.games.presentation.di.platformGamesPresentationModule
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.koin.dsl.koinApplication
import platform.Foundation.NSUserDefaults
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class UserDefaultsSudokuStoreTest {
    @BeforeTest
    @AfterTest
    fun clear() = NSUserDefaults.standardUserDefaults.removeObjectForKey("sudoku")

    @Test
    fun `the game is kept on the phone and read again by a new store`() {
        val game = SudokuGame(generateSudoku(SudokuLevel.EASY, Random(7)))
        val empty = game.cells.indices.filter { game.cells[it] == 0 }
        val saved = SavedSudoku(newStore())
        assertThat(saved.game.value).isNull()

        saved.change { game.put(empty[0], 5).toggleNote(empty[1], 3) }

        assertThat(SavedSudoku(newStore()).game.value).isEqualTo(saved.game.value)
    }

    private fun newStore(): GameStore = koinApplication { modules(platformGamesPresentationModule) }.koin.get()
}
