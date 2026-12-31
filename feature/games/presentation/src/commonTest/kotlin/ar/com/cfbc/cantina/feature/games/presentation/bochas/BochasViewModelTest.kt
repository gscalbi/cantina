package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.BochasError
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.PlayedBocha
import ar.com.cfbc.cantina.feature.games.domain.Spot
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_note_back
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_note_bochin_void
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
class BochasViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = FakeGameStore()
    private val saved = SavedBochas(store)
    private val savedGame: BochasGame get() = checkNotNull(saved.match.value).game

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a whole match is played until someone wins and then shows how it ended`() =
        runTest(dispatcher) {
            for (starter in BochasPlayer.entries) {
                val random = Random(3)
                val viewModel = open(BochasGame.start(BochasRules(target = 6), starter))
                var turns = 0
                while (!viewModel.state.value.isMatchOver) {
                    val state = viewModel.state.value
                    when {
                        state.hand.result != null -> viewModel.onAction(BochasAction.OnContinueClick)
                        state.isMyTurn -> viewModel.throwBall(random.nextInt(-90, 90), random.nextInt(300, 700))
                    }
                    advanceTimeBy(LONG_WAIT)
                    check(turns++ < 600) { "No termina" }
                }

                assertThat(savedGame.winner).isNotNull()
                assertThat(viewModel.state.value.game).isEqualTo(savedGame)
            }
        }

    @Test
    fun `a throw is saved while the ball still rolls`() =
        runTest(dispatcher) {
            val viewModel = open(withBochin())
            val before = savedGame

            viewModel.throwBall(aim = 0, power = 500)
            advanceTimeBy(ROLLING)
            assertThat(viewModel.state.value.game).isEqualTo(before)
            assertThat(viewModel.state.value.rolling).isEqualTo(BochasMove(BochasThrow.ARRIME, aim = 0, power = 500))
            assertThat(savedGame.hand.left).isEqualTo(mapOf(Me to 3, Rival to 4))

            // Se cierra la app: al volver el tiro ya está jugado y no se puede repetir.
            val reopened = BochasViewModel(SavedBochas(store), LastGame(store), dispatcher)
            assertThat(reopened.state.value.rolling).isNull()
            assertThat(reopened.state.value.game).isEqualTo(savedGame)
            assertThat(reopened.state.value.isMyTurn).isFalse()
        }

    @Test
    fun `a double tap does not throw two bochas`() =
        runTest(dispatcher) {
            // Con la máquina ganando, después del primer tiro vuelve a tocar.
            val hand = withBochin().hand
            val lost = hand.copy(played = listOf(PlayedBocha(Rival, Spot(2.0, 11.3))))
            val viewModel = open(withBochin().copy(hand = lost))

            repeat(2) { viewModel.throwBall(aim = 300, power = 400) }
            runCurrent()
            viewModel.throwBall(aim = 300, power = 400)
            assertThat(savedGame.hand.left.getValue(Me)).isEqualTo(3)

            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.isMyTurn).isTrue()
            viewModel.throwBall(aim = 300, power = 400)
            assertThat(savedGame.hand.left.getValue(Me)).isEqualTo(2)
        }

    @Test
    fun `nothing is thrown while it is the turn of the machine`() =
        runTest(dispatcher) {
            val viewModel = open(BochasGame.start(BochasRules(), Rival))
            advanceTimeBy(BochasPace.MACHINE / 2)
            viewModel.throwBall(aim = 0, power = 500)

            assertThat(viewModel.state.value.rolling).isNull()
            assertThat(savedGame.hand.bochin).isNull()
        }

    @Test
    fun `a bochin that does not count is explained and then goes to the center`() =
        runTest(dispatcher) {
            val viewModel = open(BochasGame.start(BochasRules(), Me))

            viewModel.throwBall(aim = 0, power = 0)
            advanceTimeBy(ROLLING + BochasPace.VOID / 2)
            assertThat(viewModel.note()).isEqualTo(Res.string.bochas_note_bochin_void)
            assertThat(viewModel.state.value.hand.bochin).isNull()

            advanceTimeBy(BochasPace.VOID)
            assertThat(viewModel.state.value.hand.bochin).isEqualTo(BochasCourt.DEFAULT_BOCHIN)
            assertThat(viewModel.state.value.isMyTurn).isTrue()
        }

    @Test
    fun `a bocha that touched nothing stays in sight while it says why it is out`() =
        runTest(dispatcher) {
            val viewModel = open(withBochin())

            viewModel.throwBall(aim = 500, power = BochasMove.MAX_POWER)
            advanceTimeBy(ROLLING + BochasPace.VOID / 2)
            assertThat(viewModel.note()).isEqualTo(Res.string.bochas_note_back)
            assertThat(viewModel.state.value.rolling).isNotNull()

            advanceTimeBy(BochasPace.VOID)
            assertThat(viewModel.state.value.rolling).isNull()
            assertThat(viewModel.state.value.hand.played).isEmpty()
        }

    @Test
    fun `a void hand gives no points and is played again by the same starter`() =
        runTest(dispatcher) {
            val start =
                BochasGame
                    .start(BochasRules(), Rival)
                    .after(Rival, BochasMove(BochasThrow.BOCHIN, aim = 0, power = 174))
                    .after(Rival, BochasMove(BochasThrow.ARRIME, aim = -192, power = 137))
            val viewModel = open(start)

            viewModel.onAction(BochasAction.OnKindSelect(BochasThrow.BOCHAZO))
            viewModel.throwBall(aim = -2, power = 296)
            advanceTimeBy(LONG_WAIT)
            val result = checkNotNull(viewModel.state.value.hand.result)
            assertThat(result.winner).isNull()

            viewModel.onAction(BochasAction.OnContinueClick)
            advanceTimeBy(1)
            assertThat(viewModel.state.value.hand.starter).isEqualTo(Rival)
            assertThat(savedGame.scores.values.sum()).isEqualTo(0)
        }

    @Test
    fun `the last bocha ends the hand and a hasty or repeated tap does not skip it`() =
        runTest(dispatcher) {
            val lastOne = withBochin().hand.copy(left = mapOf(Me to 1, Rival to 0))
            val viewModel = open(withBochin().copy(hand = lastOne))

            viewModel.throwBall(aim = 0, power = 500)
            advanceTimeBy(ROLLING + 1)
            assertThat(
                viewModel.state.value.hand.result
                    ?.winner,
            ).isEqualTo(Me)
            viewModel.onAction(BochasAction.OnContinueClick)
            assertThat(savedGame.hand.result).isNotNull()

            advanceTimeBy(LONG_WAIT)
            viewModel.throwBall(aim = 0, power = 500)
            advanceTimeBy(LONG_WAIT)
            viewModel.onAction(BochasAction.OnContinueClick)
            viewModel.onAction(BochasAction.OnContinueClick)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.isMyTurn).isTrue()
            assertThat(viewModel.state.value.hand.bochin).isNull()
            assertThat(savedGame.scores).isEqualTo(mapOf(Me to 1, Rival to 0))
        }

    @Test
    fun `each turn starts on arrimar`() =
        runTest(dispatcher) {
            val viewModel = open(withBochin())

            viewModel.onAction(BochasAction.OnKindSelect(BochasThrow.BOCHAZO))
            viewModel.throwBall(aim = 0, power = 500)
            assertThat(
                viewModel.state.value.rolling
                    ?.kind,
            ).isEqualTo(BochasThrow.BOCHAZO)
            assertThat(viewModel.state.value.kind).isEqualTo(BochasThrow.ARRIME)
        }

    @Test
    fun `the machine waits while the court is hidden`() =
        runTest(dispatcher) {
            saved.set(BochasMatch(BochasLevel.EASY, BochasGame.start(BochasRules(), Rival)))
            val viewModel = viewModel()
            advanceTimeBy(LONG_WAIT)
            assertThat(savedGame.hand.bochin).isNull()

            watch(viewModel)
            advanceTimeBy(BochasPace.MACHINE + ROLLING + BochasPace.VOID)
            assertThat(savedGame.hand.bochin).isNotNull()
        }

    @Test
    fun `turning the phone while the ball rolls keeps the same throw`() =
        runTest(dispatcher) {
            saved.set(BochasMatch(BochasLevel.EASY, withBochin()))
            val viewModel = viewModel()
            val screen = backgroundScope.launch { viewModel.state.collect() }
            advanceTimeBy(1)
            viewModel.throwBall(aim = 0, power = 500)
            advanceTimeBy(ROLLING / 2)
            val played = savedGame

            screen.cancel()
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.rolling).isNotNull()

            watch(viewModel)
            advanceTimeBy(ROLLING + 1)
            assertThat(viewModel.state.value.rolling).isNull()
            assertThat(viewModel.state.value.game).isEqualTo(played)
            assertThat(savedGame).isEqualTo(played)
        }

    @Test
    fun `leaving forgets the match and opening it marks bochas as the last game`() =
        runTest(dispatcher) {
            val viewModel = open(withBochin())
            assertThat(LastGame(store).kind.value).isEqualTo(GameKind.BOCHAS)

            viewModel.onAction(BochasAction.OnLeaveConfirm)
            advanceTimeBy(LONG_WAIT)
            assertThat(SavedBochas(store).match.value).isNull()
        }

    /** Abre la pantalla y espera a que se pueda tirar. */
    private fun TestScope.open(game: BochasGame): BochasViewModel {
        saved.set(BochasMatch(BochasLevel.EASY, game))
        return viewModel().also {
            watch(it)
            advanceTimeBy(1)
        }
    }

    /** Hace de pantalla: mira el estado y avisa cuando terminó de mostrar cada tiro. */
    private fun TestScope.watch(viewModel: BochasViewModel): Job =
        backgroundScope.launch {
            viewModel.state.map { it.rolling }.distinctUntilChanged().collectLatest { rolling ->
                if (rolling != null) {
                    delay(ROLLING)
                    viewModel.onAction(BochasAction.OnThrowSeen)
                }
            }
        }

    private fun viewModel() = BochasViewModel(saved, LastGame(store), thinkingDispatcher = dispatcher)

    private fun BochasViewModel.throwBall(
        aim: Int,
        power: Int,
    ) = onAction(BochasAction.OnThrow(aim, power))

    private fun BochasViewModel.note() = (state.value.note as? UiText.Resource)?.id

    private fun withBochin(): BochasGame =
        BochasGame.start(BochasRules(), Me).let { it.copy(hand = it.hand.copy(bochin = Spot(2.0, 11.6))) }

    private fun BochasGame.after(
        player: BochasPlayer,
        move: BochasMove,
    ): BochasGame =
        when (val result: Result<BochasGame, BochasError> = play(player, move)) {
            is Result.Success -> result.data
            is Result.Failure -> error("${result.error}")
        }

    private companion object {
        /** Lo que tarda en frenar una bocha en la pantalla. */
        const val ROLLING = 4_000L
        const val LONG_WAIT = 10_000L
    }
}
