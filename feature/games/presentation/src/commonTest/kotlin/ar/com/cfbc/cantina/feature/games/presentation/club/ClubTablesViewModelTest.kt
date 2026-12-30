package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.CardGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

/** Se sentó en la última silla y la respuesta se perdió: la partida empezó y ya no está en la lista de mesas. */
@OptIn(ExperimentalCoroutinesApi::class)
class ClubTablesViewModelTest {
    private val server = LosingServer()
    private val events = mutableListOf<ClubTablesEvent>()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the match opens when the connection is back however long it takes`() =
        runWith { viewModel ->
            watch(viewModel)

            viewModel.onAction(ClubTablesAction.OnSitClick(7))
            advanceTimeBy(60_000)
            assertThat(events).isEmpty()
            assertThat(viewModel.state.value.isSitting).isFalse()

            server.isOffline = false
            advanceTimeBy(3_000)
            assertThat(events).containsExactly(ClubTablesEvent.Seated)
            assertThat(server.sitCount).isEqualTo(1)
        }

    @Test
    fun `the search stops in the background and goes on when coming back`() =
        runWith { viewModel ->
            val watching = watch(viewModel)

            viewModel.onAction(ClubTablesAction.OnSitClick(7))
            watching.cancel()
            val requests = server.requestCount
            advanceTimeBy(60_000)
            assertThat(server.requestCount).isEqualTo(requests)

            server.isOffline = false
            watch(viewModel)
            assertThat(events).containsExactly(ClubTablesEvent.Seated)
            assertThat(server.sitCount).isEqualTo(1)
        }

    /** Al terminar corta lo que haya quedado buscando: en tiempo virtual no se detiene nunca. */
    private fun runWith(block: suspend TestScope.(ClubTablesViewModel) -> Unit) =
        runTest {
            val viewModel = ClubTablesViewModel(notice = null, server, CurrentTable(server, SignedIn), SignedIn)
            try {
                block(viewModel)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    private fun TestScope.watch(viewModel: ClubTablesViewModel) =
        CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)).launch {
            launch { viewModel.state.collect {} }
            viewModel.events.collect { events += it }
        }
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
            settings = TableSettings(CardGame.TRUCO, target = 15),
            code = null,
            status = TableStatus.PLAYING,
            seats = listOf(TableSeat("Ana"), TableSeat("Rubén")),
            isOpener = false,
        )

    override fun play(action: TableAction) = error("no se usa")

    override suspend fun current(sessionId: String): Result<ClubTable, TableError> {
        requestCount++
        return super.current(sessionId)
    }

    override suspend fun openTables(sessionId: String): Result<List<OpenTable>, TableError> {
        requestCount++
        return if (isOffline) NoAnswer else Result.Success(emptyList())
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
        val NoAnswer = Result.Failure(TableError.Network(DataError.Network.NO_INTERNET))
    }
}
