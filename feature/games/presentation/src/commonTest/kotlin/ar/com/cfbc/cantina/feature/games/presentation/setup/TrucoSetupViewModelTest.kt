package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.CardGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import ar.com.cfbc.cantina.feature.games.presentation.club.FakeClubTable
import ar.com.cfbc.cantina.feature.games.presentation.club.SignedIn
import ar.com.cfbc.cantina.feature.games.presentation.truco.SavedTruco
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
            val viewModel =
                TrucoSetupViewModel(
                    withPeople = true,
                    savedTruco = SavedTruco(FakeGameStore()),
                    currentTable = CurrentTable(server, storage),
                    sessionStorage = storage,
                )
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
}

private class OpeningServer : FakeClubTable() {
    val opened = mutableListOf<TableSettings>()

    override val table: ClubTable
        get() =
            ClubTable(
                id = 7,
                version = version,
                settings = opened.last(),
                code = null,
                status = TableStatus.WAITING,
                seats = listOf(TableSeat("Ana")),
                isOpener = true,
            )

    override fun play(action: TableAction) = error("no se usa")

    override suspend fun open(
        sessionId: String,
        settings: TableSettings,
        withCode: Boolean,
    ): Result<ClubTable, TableError> {
        opened += settings
        return Result.Success(table)
    }
}
