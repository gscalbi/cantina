package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasMatch
import ar.com.cfbc.cantina.feature.games.presentation.bochas.Me
import ar.com.cfbc.cantina.feature.games.presentation.bochas.SavedBochas
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the first time a normal match to twelve is offered`() {
        assertThat(BochasSetupViewModel(saved).state.value)
            .isEqualTo(BochasSetupState(BochasLevel.NORMAL, target = 12, savedGame = null))
    }

    @Test
    fun `starting saves the match that was chosen only once`() =
        runTest {
            val viewModel = BochasSetupViewModel(saved)
            val events = mutableListOf<BochasSetupEvent>()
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
            assertThat(events).containsExactly(BochasSetupEvent.Started)
        }

    @Test
    fun `an unfinished match is offered with its level and is replaced only on starting another`() {
        val match = match(scores = 3 to 2)
        saved.set(match)
        val viewModel = BochasSetupViewModel(saved)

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
        val state = BochasSetupViewModel(saved).state.value

        assertThat(saved.match.value).isNotNull()
        assertThat(state).isEqualTo(BochasSetupState(BochasLevel.EASY, target = 6, savedGame = null))
    }

    private fun match(scores: Pair<Int, Int>): BochasMatch {
        val game = BochasGame.start(BochasRules(target = 6), Me)
        return BochasMatch(BochasLevel.EASY, game.copy(scores = BochasPlayer.entries.zip(scores.toList()).toMap()))
    }
}
