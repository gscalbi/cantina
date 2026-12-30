package ar.com.cfbc.cantina.feature.games.presentation.best

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.ScoredSudoku
import ar.com.cfbc.cantina.feature.games.domain.SudokuEntry
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.SudokuMine
import ar.com.cfbc.cantina.feature.games.domain.SudokuStanding
import ar.com.cfbc.cantina.feature.games.domain.generateSudoku
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.FakeSession
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.FakeSudokuRemote
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuResults
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SudokuBestViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val session = FakeSession()
    private val remote = FakeSudokuRemote()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a result accepted while looking at the table appears without going blank`() =
        runTest(dispatcher) {
            val store = FakeGameStore()
            val results = SudokuResults(store, SavedSudoku(store), session, remote)
            backgroundScope.launch { results.run() }
            val board = generateSudoku(SudokuLevel.EASY, Random(7))
            results.add(SudokuGame(board, entry = SudokuEntry(userId = 1, gameId = 5)).copy(cells = board.solution))
            val viewModel = SudokuBestViewModel(SudokuLevel.EASY, session, remote, results)
            runCurrent()
            assertThat(viewModel.state.value.status).isEqualTo(SudokuBestStatus.READY)
            assertThat(viewModel.state.value.places).isEmpty()

            remote.answer = Result.Success(ScoredSudoku(points = 10, SudokuMine(10, 1, emptyMap())))
            remote.best = listOf(SudokuStanding(rank = 1, name = "Ana P.", value = 600, isMine = true))
            val statuses = mutableSetOf<SudokuBestStatus>()
            backgroundScope.launch { viewModel.state.collect { statuses += it.status } }
            advanceTimeBy(RETRY)

            assertThat(
                viewModel.state.value.places
                    .map { it.value },
            ).containsExactly(600)
            assertThat(statuses).isEqualTo(setOf(SudokuBestStatus.READY))
        }

    private companion object {
        const val RETRY = 10_001L
    }
}
