package ar.com.cfbc.cantina.feature.games.presentation.room

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.Deck
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import ar.com.cfbc.cantina.feature.games.domain.TrucoGame
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasMatch
import ar.com.cfbc.cantina.feature.games.presentation.bochas.SavedBochas
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.SavedChinchon
import ar.com.cfbc.cantina.feature.games.presentation.club.FakeClubTable
import ar.com.cfbc.cantina.feature.games.presentation.club.SignedIn
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import ar.com.cfbc.cantina.feature.games.presentation.truco.Me
import ar.com.cfbc.cantina.feature.games.presentation.truco.SavedTruco
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoMatch
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GamesRoomViewModelTest {
    private val server = LosingServer()
    private val events = mutableListOf<GamesRoomEvent>()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `whoever waits for a rival is counted even with a saved game`() =
        runWith(savedTruco = startedTruco()) {
            watch(it)

            assertThat(it.state.value.savedGame).isNotNull()
            assertThat(it.state.value.waitingCount).isEqualTo(1)
            assertThat(it.state.value.isWithPeople).isFalse()
        }

    @Test
    fun `an unfinished bochas match is offered unless another game was opened later`() {
        val lastGame = LastGame(FakeGameStore()).apply { set(GameKind.BOCHAS) }
        runWith(savedTruco = startedTruco(), savedBochas = startedBochas(), lastGame = lastGame) { viewModel ->
            assertThat(viewModel.offeredGame).isEqualTo(GameKind.BOCHAS)

            lastGame.set(GameKind.TRUCO)
            assertThat(viewModel.offeredGame).isEqualTo(GameKind.TRUCO)
        }
    }

    @Test
    fun `a finished bochas match is not offered`() =
        runWith(savedBochas = startedBochas(points = BochasRules.LONG)) { viewModel ->
            assertThat(viewModel.offeredGame).isNull()
        }

    @Test
    fun `without signing in nobody is asked for`() =
        runWith(sessionStorage = SignedOut) { viewModel ->
            watch(viewModel)
            advanceTimeBy(60_000)

            assertThat(viewModel.state.value.isSignedIn).isFalse()
            assertThat(server.requestCount).isEqualTo(0)
        }

    @Test
    fun `coming from a table that closed shows the others and says why only once`() {
        val savedState = SavedStateHandle(mapOf("isTableClosed" to true))
        runWith(savedState) { viewModel ->
            watch(viewModel)

            assertThat(viewModel.state.value.isWithPeople).isTrue()
            assertThat(viewModel.state.value.notice).isNotNull()
            assertThat(viewModel.state.value.waitingCount).isEqualTo(1)
        }
        runWith(savedState) { recreated -> assertThat(recreated.state.value.notice).isNull() }
    }

    /** Se sentó en la última silla y la respuesta se perdió: la partida empezó y ya no está en la lista de mesas. */
    @Test
    fun `the match opens when the connection is back however long it takes`() =
        runWith { viewModel ->
            watch(viewModel)

            viewModel.onAction(GamesRoomAction.OnSitClick(7))
            advanceTimeBy(60_000)
            assertThat(events).isEmpty()
            assertThat(viewModel.state.value.isSitting).isFalse()

            server.isOffline = false
            advanceTimeBy(3_000)
            assertThat(events).containsExactly(GamesRoomEvent.Seated)
            assertThat(server.sitCount).isEqualTo(1)
        }

    @Test
    fun `the search stops in the background and goes on when coming back`() =
        runWith { viewModel ->
            val watching = watch(viewModel)

            viewModel.onAction(GamesRoomAction.OnSitClick(7))
            watching.cancel()
            val requests = server.requestCount
            advanceTimeBy(60_000)
            assertThat(server.requestCount).isEqualTo(requests)

            server.isOffline = false
            watch(viewModel)
            assertThat(events).containsExactly(GamesRoomEvent.Seated)
            assertThat(server.sitCount).isEqualTo(1)
        }

    /** Al terminar corta lo que haya quedado buscando: en tiempo virtual no se detiene nunca. */
    private fun runWith(
        savedState: SavedStateHandle = SavedStateHandle(),
        savedTruco: SavedTruco = SavedTruco(FakeGameStore()),
        savedBochas: SavedBochas = SavedBochas(FakeGameStore()),
        lastGame: LastGame = LastGame(FakeGameStore()),
        sessionStorage: SessionStorage = SignedIn,
        block: suspend TestScope.(GamesRoomViewModel) -> Unit,
    ) = runTest {
        val viewModel =
            GamesRoomViewModel(
                savedState = savedState,
                savedSudoku = SavedSudoku(FakeGameStore()),
                savedTruco = savedTruco,
                savedChinchon = SavedChinchon(FakeGameStore()),
                savedBochas = savedBochas,
                lastGame = lastGame,
                sessionStorage = sessionStorage,
                remote = server,
                currentTable = CurrentTable(server, sessionStorage),
            )
        try {
            block(viewModel)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    private fun TestScope.watch(viewModel: GamesRoomViewModel) =
        CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)).launch {
            launch { viewModel.state.collect {} }
            viewModel.events.collect { events += it }
        }
}

private fun startedTruco() =
    SavedTruco(FakeGameStore()).apply {
        set(TrucoMatch(TrucoLevel.EASY, TrucoGame.start(TrucoRules(), Me, Deck.FORTY.shuffled(Random(7)))))
    }

private fun startedBochas(points: Int = 0) =
    SavedBochas(FakeGameStore()).apply {
        val game = BochasGame.start(BochasRules(), BochasPlayer.ONE)
        set(BochasMatch(BochasLevel.EASY, game.copy(scores = game.scores + (BochasPlayer.ONE to points))))
    }

private val GamesRoomViewModel.offeredGame: GameKind? get() = state.value.savedGame?.kind

private object SignedOut : SessionStorage by SignedIn {
    override val session = MutableStateFlow<AuthSession?>(null)
}

private class LosingServer : FakeClubTable() {
    var sitCount = 0
        private set
    var requestCount = 0
        private set

    override val table =
        ClubTable(
            id = 7,
            version = 1,
            settings = TableSettings(ClubGame.TRUCO, target = 15),
            code = null,
            status = TableStatus.PLAYING,
            seats = listOf(TableSeat("Ana"), TableSeat("Rubén")),
            isOpener = false,
        )

    override fun play(action: TableAction) = error("no se usa")

    override suspend fun current(sessionId: String): Result<ClubTable?, TableError> {
        requestCount++
        return if (sitCount == 0) Result.Success(null) else super.current(sessionId)
    }

    override suspend fun openTables(sessionId: String): Result<List<OpenTable>, TableError> {
        requestCount++
        return if (isOffline) NoAnswer else Result.Success(listOf(Waiting))
    }

    override suspend fun sit(
        sessionId: String,
        tableId: Long,
    ): Result<ClubTable, TableError> {
        sitCount++
        isOffline = true
        return NoAnswer
    }

    private companion object {
        val Waiting =
            OpenTable(id = 7, TableSettings(ClubGame.TRUCO, target = 15), openerName = "Rubén", seatedCount = 1)
        val NoAnswer = Result.Failure(TableError.Network(DataError.Network.NO_INTERNET))
    }
}
