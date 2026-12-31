package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasMatch
import ar.com.cfbc.cantina.feature.games.presentation.bochas.Me
import ar.com.cfbc.cantina.feature.games.presentation.bochas.SavedBochas
import ar.com.cfbc.cantina.feature.games.presentation.club.SignedIn
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BochasSetupViewModelTest {
    private val saved = SavedBochas(FakeGameStore())
    private val server = OpeningServer()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the first time a normal match to twelve is offered`() {
        assertThat(viewModel().state.value)
            .isEqualTo(BochasSetupState(level = BochasLevel.NORMAL, target = 12, savedGame = null))
    }

    @Test
    fun `starting saves the match that was chosen only once`() =
        runTest {
            val viewModel = viewModel()
            val events = mutableListOf<SetupEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { events += it }
            }

            viewModel.onAction(BochasSetupAction.OnLevelSelect(BochasLevel.HARD))
            viewModel.onAction(BochasSetupAction.OnTargetSelect(6))
            assertThat(saved.match.value).isNull()

            viewModel.onAction(BochasSetupAction.OnStartClick)
            val started = saved.match.value
            assertThat(started?.level).isEqualTo(BochasLevel.HARD)
            assertThat(started?.game?.rules).isEqualTo(BochasRules(target = 6))

            viewModel.onAction(BochasSetupAction.OnStartClick)
            assertThat(saved.match.value).isSameInstanceAs(started)
            assertThat(events).containsExactly(SetupEvent.Started)
        }

    @Test
    fun `an unfinished match is offered with its level and is replaced only on starting another`() {
        val match = match(scores = 3 to 2)
        saved.set(match)
        val viewModel = viewModel()

        val state = viewModel.state.value
        assertThat(state.savedGame?.kind).isEqualTo(GameKind.BOCHAS)
        assertThat(state.level).isEqualTo(BochasLevel.EASY)
        assertThat(state.target).isEqualTo(6)

        viewModel.onAction(BochasSetupAction.OnTargetSelect(12))
        assertThat(saved.match.value).isEqualTo(match)
        viewModel.onAction(BochasSetupAction.OnStartClick)
        assertThat(
            saved.match.value
                ?.game
                ?.scores
                ?.values
                ?.sum(),
        ).isEqualTo(0)
    }

    @Test
    fun `a finished match only leaves its level and target`() {
        saved.set(match(scores = 6 to 2))
        val state = viewModel().state.value

        assertThat(saved.match.value).isNotNull()
        assertThat(state).isEqualTo(BochasSetupState(level = BochasLevel.EASY, target = 6, savedGame = null))
    }

    @Test
    fun `a table with people opens to twelve or to what was chosen and always for two`() =
        runTest {
            val viewModel = viewModel(withPeople = true)
            val events = mutableListOf<SetupEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { events += it }
            }
            assertThat(viewModel.state.value.target).isEqualTo(12)

            viewModel.onAction(BochasSetupAction.OnTargetSelect(6))
            viewModel.onAction(BochasSetupAction.OnAccessSelect(withCode = true))
            viewModel.onAction(BochasSetupAction.OnStartClick)
            assertThat(server.opened).containsExactly(TableSettings(ClubGame.BOCHAS, target = 6, seatCount = 2))
            assertThat(server.hasCode).isEqualTo(true)
            assertThat(events).containsExactly(SetupEvent.TableOpened)
            assertThat(saved.match.value).isNull()
        }

    @Test
    fun `whoever already waits for bochas is offered and not one of another game`() =
        runTest {
            server.waiting = listOf(waiting(id = 3, ClubGame.TRUCO), waiting(id = 4, ClubGame.BOCHAS))
            val viewModel = viewModel(withPeople = true)
            CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)).launch {
                viewModel.state.collect {}
            }
            assertThat(
                viewModel.state.value.waitingTable
                    ?.id,
            ).isEqualTo(4)

            viewModel.onAction(BochasSetupAction.OnSitClick(4))
            assertThat(server.satAt).containsExactly(4L)
            assertThat(server.opened).isEmpty()
            viewModel.viewModelScope.cancel()
        }

    private fun viewModel(withPeople: Boolean = false) =
        BochasSetupViewModel(withPeople, saved, CurrentTable(server, SignedIn), SignedIn, server)

    private fun waiting(
        id: Long,
        game: ClubGame,
    ) = OpenTable(id, TableSettings(game, target = 12), openerName = "Rubén", seatedCount = 1)

    private fun match(scores: Pair<Int, Int>): BochasMatch {
        val game = BochasGame.start(BochasRules(target = 6), Me)
        return BochasMatch(BochasLevel.EASY, game.copy(scores = BochasPlayer.entries.zip(scores.toList()).toMap()))
    }
}
