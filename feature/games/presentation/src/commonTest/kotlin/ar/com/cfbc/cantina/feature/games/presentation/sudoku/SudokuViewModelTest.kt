package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import ar.com.cfbc.cantina.feature.games.domain.SudokuEntry
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.generateSudoku
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SudokuViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val session = FakeSession()
    private val remote = FakeSudokuRemote()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `finishing with the account that started it sends the result`() =
        runTest(dispatcher) {
            finishAs(userId = 1)

            assertThat(remote.sent).containsExactly(5L)
        }

    @Test
    fun `finishing signed out or with another account never counts for the one that started it`() =
        runTest(dispatcher) {
            listOf(null, 2L).forEach { userId ->
                val viewModel = finishAs(userId)

                session.session.value = sessionOf(userId = 1)
                runCurrent()

                assertThat(remote.sent).isEmpty()
                assertThat(viewModel.state.value.tally).isInstanceOf<SudokuTally.NotCounting>()
            }
        }

    /** La cuenta 1 empezó la partida y falta una casilla. */
    private fun TestScope.finishAs(userId: Long?): SudokuViewModel {
        val board = generateSudoku(SudokuLevel.EASY, Random(7))
        val started = SudokuGame(board, entry = SudokuEntry(userId = 1, gameId = 5))
        val last = started.cells.indexOf(0)
        val store = FakeGameStore()
        val saved = SavedSudoku(store)
        saved.change { started.copy(cells = board.solution.toMutableList().also { it[last] = 0 }) }
        val results = SudokuResults(store, saved, session, remote).also { backgroundScope.launch { it.run() } }
        val viewModel = SudokuViewModel(saved, results, session, remote, LastGame(store))
        session.session.value = userId?.let(::sessionOf)
        runCurrent()

        viewModel.onAction(SudokuAction.OnCellClick(last))
        viewModel.onAction(SudokuAction.OnDigitClick(board.solution[last]))
        runCurrent()
        return viewModel
    }
}
