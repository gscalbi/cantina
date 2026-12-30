package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.feature.games.domain.FinishedSudoku
import ar.com.cfbc.cantina.feature.games.domain.ScoredSudoku
import ar.com.cfbc.cantina.feature.games.domain.StartedSudoku
import ar.com.cfbc.cantina.feature.games.domain.SudokuEntry
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.SudokuMine
import ar.com.cfbc.cantina.feature.games.domain.SudokuOwnTime
import ar.com.cfbc.cantina.feature.games.domain.SudokuPoints
import ar.com.cfbc.cantina.feature.games.domain.SudokuRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.SudokuResult
import ar.com.cfbc.cantina.feature.games.domain.SudokuStanding
import ar.com.cfbc.cantina.feature.games.domain.SudokuTimes
import ar.com.cfbc.cantina.feature.games.domain.generateSudoku
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test

class SudokuResultsTest {
    private val store = FakeGameStore()
    private val session = FakeSession()
    private val remote = FakeSudokuRemote()
    private val board = generateSudoku(SudokuLevel.EASY, Random(7))
    private val solved =
        SudokuGame(board, entry = SudokuEntry(userId = 1, gameId = 5, bestSeconds = 700))
            .copy(cells = board.solution, elapsedSeconds = 600)

    @Test
    fun `a result without connection survives closing the app and is sent once it returns`() =
        runTest {
            val app = Job()
            val offline = open(scope = this + app)
            offline.add(solved)
            runCurrent()
            assertThat(offline.isWaiting.value).isTrue()
            app.cancel()

            val reopenedGame = SavedSudoku(store)
            val reopened = open(reopenedGame)
            remote.answer = Result.Success(scored(seconds = 600))
            advanceTimeBy(RETRY)

            assertThat(reopened.isWaiting.value).isFalse()
            assertThat(
                reopenedGame.game.value
                    ?.entry
                    ?.result,
            ).isEqualTo(SudokuResult(points = 10, isRecord = true))
            assertThat(SavedSudoku(store).game.value).isEqualTo(reopenedGame.game.value)
            assertThat(store.read("sudoku_results")).isNull()
        }

    @Test
    fun `another account does not send it`() =
        runTest {
            session.session.value = sessionOf(userId = 2)
            open().add(solved)
            advanceTimeBy(RETRY)
            assertThat(remote.sent).isEmpty()

            session.session.value = sessionOf(userId = 1)
            runCurrent()

            assertThat(remote.sent).containsExactly(5L)
        }

    @Test
    fun `a refused result is closed without points and not sent again`() =
        runTest {
            remote.answer = Result.Failure(DataError.Network.CONFLICT)
            val saved = SavedSudoku(store)
            open(saved).add(solved)
            advanceTimeBy(RETRY)

            assertThat(
                saved.game.value
                    ?.entry
                    ?.result,
            ).isEqualTo(SudokuResult(points = 0, isRecord = false))
            assertThat(remote.sent).containsExactly(5L)
        }

    @Test
    fun `a slower time is not a record`() =
        runTest {
            remote.answer = Result.Success(scored(seconds = 550))
            val saved = SavedSudoku(store)
            open(saved).add(solved)
            runCurrent()

            assertThat(
                saved.game.value
                    ?.entry
                    ?.result,
            ).isEqualTo(SudokuResult(points = 10, isRecord = false))
        }

    @Test
    fun `a late result updates what the board being played shows`() =
        runTest {
            val saved = SavedSudoku(store)
            val results = open(saved)
            results.add(solved)
            runCurrent()
            val other = SudokuGame(board, entry = SudokuEntry(userId = 1, gameId = 6, bestSeconds = 700))
            saved.change { other }

            remote.answer = Result.Success(scored(seconds = 600))
            advanceTimeBy(RETRY)

            assertThat(saved.game.value)
                .isEqualTo(other.copy(entry = SudokuEntry(1, gameId = 6, bestSeconds = 600, monthPoints = 35)))
        }

    private fun TestScope.open(
        saved: SavedSudoku = SavedSudoku(store),
        scope: CoroutineScope = backgroundScope,
    ): SudokuResults {
        saved.change { solved }
        return SudokuResults(store, saved, session, remote).also { scope.launch { it.run() } }
    }

    private fun scored(seconds: Int) =
        ScoredSudoku(points = 10, SudokuMine(35, 1, mapOf(SudokuLevel.EASY to SudokuOwnTime(seconds, rank = 1))))

    private companion object {
        const val RETRY = 10_001L
    }
}

internal fun sessionOf(userId: Long) =
    AuthSession("sesion-$userId", "acceso", "renovacion", "ana@test", Role.CUSTOMER, SignInProvider.DEVELOPMENT, userId)

internal class FakeSession : SessionStorage {
    override val session = MutableStateFlow<AuthSession?>(sessionOf(userId = 1))

    override suspend fun set(session: AuthSession?) {
        this.session.value = session
    }

    override suspend fun replace(
        expected: AuthSession,
        new: AuthSession?,
    ) = session.compareAndSet(expected, new)
}

internal class FakeSudokuRemote : SudokuRemoteDataSource {
    val sent = mutableListOf<Long>()
    var answer: Result<ScoredSudoku, DataError.Network> = Result.Failure(DataError.Network.NO_INTERNET)
    var best = emptyList<SudokuStanding>()

    override suspend fun finish(
        sessionId: String,
        game: FinishedSudoku,
    ): Result<ScoredSudoku, DataError.Network> {
        sent += game.gameId
        return answer
    }

    override suspend fun start(
        sessionId: String,
        level: SudokuLevel,
    ): Result<StartedSudoku, DataError.Network> = error("No se usa")

    override suspend fun times(
        sessionId: String,
        level: SudokuLevel,
    ): Result<SudokuTimes, DataError.Network> =
        Result.Success(SudokuTimes(best, SudokuMine(points = 0, pointsRank = null, times = emptyMap())))

    override suspend fun points(
        sessionId: String,
        month: String?,
    ): Result<SudokuPoints, DataError.Network> = error("No se usa")
}
