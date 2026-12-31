package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.CardGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableProblem
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import ar.com.cfbc.cantina.feature.games.presentation.club.FakeClubTable
import ar.com.cfbc.cantina.feature.games.presentation.club.SignedIn
import ar.com.cfbc.cantina.feature.games.presentation.truco.SavedTruco
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrucoSetupViewModelTest {
    private val session = MutableStateFlow<AuthSession?>(null)
    private val storage =
        object : SessionStorage by SignedIn {
            override val session = this@TrucoSetupViewModelTest.session
        }
    private val server = OpeningServer()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the table asked for is opened once after signing in and not after going back`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onAction(TrucoSetupAction.OnTargetSelect(15))
            val events = mutableListOf<SetupEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { events += it }
            }

            viewModel.onAction(TrucoSetupAction.OnStartClick)
            viewModel.onAction(TrucoSetupAction.OnResume)
            session.value = SignedIn.session.value
            viewModel.onAction(TrucoSetupAction.OnResume)
            assertThat(events).containsExactly(SetupEvent.SignInRequired)

            session.value = null
            viewModel.onAction(TrucoSetupAction.OnStartClick)
            session.value = SignedIn.session.value
            repeat(2) { viewModel.onAction(TrucoSetupAction.OnResume) }
            assertThat(events)
                .containsExactly(SetupEvent.SignInRequired, SetupEvent.SignInRequired, SetupEvent.TableOpened)
            assertThat(server.opened).containsExactly(TableSettings(CardGame.TRUCO, target = 15))
        }

    @Test
    fun `whoever already waits for a truco is offered before opening another table`() =
        runTest {
            session.value = SignedIn.session.value
            server.waiting = listOf(waiting(id = 3, CardGame.CHINCHON), waiting(id = 4, CardGame.TRUCO))
            val viewModel = viewModel()
            val events = mutableListOf<SetupEvent>()
            CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)).launch {
                launch { viewModel.state.collect {} }
                viewModel.events.collect { events += it }
            }
            assertThat(
                viewModel.state.value.waitingTable
                    ?.id,
            ).isEqualTo(4)

            viewModel.onAction(TrucoSetupAction.OnSitClick(4))
            assertThat(server.satAt).containsExactly(4L)
            assertThat(server.opened).isEmpty()
            assertThat(events).containsExactly(SetupEvent.TableOpened)
            viewModel.viewModelScope.cancel()
        }

    @Test
    fun `a table that filled up is not offered again`() =
        runTest {
            session.value = SignedIn.session.value
            server.waiting = listOf(waiting(id = 4, CardGame.TRUCO))
            server.refusal = TableProblem.TABLE_FULL
            val viewModel = viewModel()
            CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)).launch {
                viewModel.state.collect {}
            }

            viewModel.onAction(TrucoSetupAction.OnSitClick(4))
            assertThat(viewModel.state.value.waitingTable).isNull()
            assertThat(viewModel.state.value.error).isNotNull()

            // La lista que ya venía en camino todavía la trae.
            advanceTimeBy(5_001)
            assertThat(viewModel.state.value.waitingTable).isNull()

            server.waiting += waiting(id = 5, CardGame.TRUCO)
            advanceTimeBy(5_000)
            assertThat(
                viewModel.state.value.waitingTable
                    ?.id,
            ).isEqualTo(5)

            // No poder abrir otra no quita la que espera.
            server.refusal = TableProblem.ROOM_FULL
            viewModel.onAction(TrucoSetupAction.OnStartClick)
            assertThat(
                viewModel.state.value.waitingTable
                    ?.id,
            ).isEqualTo(5)
            viewModel.viewModelScope.cancel()
        }

    private fun viewModel() =
        TrucoSetupViewModel(
            withPeople = true,
            savedTruco = SavedTruco(FakeGameStore()),
            currentTable = CurrentTable(server, storage),
            sessionStorage = storage,
            remote = server,
        )

    private fun waiting(
        id: Long,
        game: CardGame,
    ) = OpenTable(id, TableSettings(game, target = 50), openerName = "Rubén", seatedCount = 1)
}

private class OpeningServer : FakeClubTable() {
    val opened = mutableListOf<TableSettings>()
    val satAt = mutableListOf<Long>()
    var waiting = emptyList<OpenTable>()
    var refusal: TableProblem? = null

    override val table: ClubTable
        get() =
            ClubTable(
                id = 7,
                version = version,
                settings = opened.lastOrNull() ?: TableSettings(CardGame.TRUCO, target = 30),
                code = null,
                status = TableStatus.WAITING,
                seats = listOf(TableSeat("Ana")),
                isOpener = true,
            )

    override fun play(action: TableAction) = error("no se usa")

    override suspend fun openTables(sessionId: String) = Result.Success(waiting)

    override suspend fun sit(
        sessionId: String,
        tableId: Long,
    ): Result<ClubTable, TableError> {
        refusal?.let { return Result.Failure(TableError.Refused(it)) }
        satAt += tableId
        return Result.Success(table)
    }

    override suspend fun open(
        sessionId: String,
        settings: TableSettings,
        withCode: Boolean,
    ): Result<ClubTable, TableError> {
        refusal?.let { return Result.Failure(TableError.Refused(it)) }
        opened += settings
        return Result.Success(table)
    }
}
