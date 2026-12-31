package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableProblem
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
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
            assertThat(server.opened).containsExactly(TableSettings(ClubGame.TRUCO, target = 15))
        }

    @Test
    fun `whoever already waits for a truco is offered before opening another table`() =
        runTest {
            session.value = SignedIn.session.value
            server.waiting = listOf(waiting(id = 3, ClubGame.CHINCHON), waiting(id = 4, ClubGame.TRUCO))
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
            server.waiting = listOf(waiting(id = 4, ClubGame.TRUCO))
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

            server.waiting += waiting(id = 5, ClubGame.TRUCO)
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
        game: ClubGame,
    ) = OpenTable(id, TableSettings(game, target = 50), openerName = "Rubén", seatedCount = 1)
}
