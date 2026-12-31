package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.PlayedBocha
import ar.com.cfbc.cantina.feature.games.domain.Spot
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasAction
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasPace
import ar.com.cfbc.cantina.feature.games.presentation.bochas.Me
import ar.com.cfbc.cantina.feature.games.presentation.bochas.Rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_machine_for_me
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_title
import assertk.assertThat
import assertk.assertions.containsExactly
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
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClubBochasViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val server = FakeBochasTable(dispatcher.scheduler.timeSource)
    private val currentTable = CurrentTable(server, SignedIn)

    /** Los tiros que se vieron rodar. */
    private val rolled = mutableListOf<BochasMove>()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `my throw rolls before the server answers and is not repeated when it does`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin())
            server.latency = SLOW_ANSWER

            viewModel.throwBall(Near)
            runCurrent()
            assertThat(viewModel.state.value.rolling).isEqualTo(Near)
            assertThat(viewModel.state.value.clock).isNull()
            assertThat(server.moves).isEmpty()

            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.rolling).isNull()
            assertThat(viewModel.state.value.game).isEqualTo(server.game)
            assertThat(rolled).containsExactly(Near)
        }

    @Test
    fun `an answer slower than the ball leaves it where it stopped until it comes`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin())
            server.latency = ROLLING + SLOW_ANSWER

            viewModel.throwBall(Near)
            advanceTimeBy(ROLLING + 1)
            assertThat(viewModel.state.value.rolling).isEqualTo(Near)

            advanceTimeBy(SLOW_ANSWER)
            assertThat(viewModel.state.value.rolling).isNull()
            assertThat(viewModel.state.value.game).isEqualTo(server.game)
            assertThat(rolled).containsExactly(Near)
        }

    @Test
    fun `nothing is thrown twice nor out of turn`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin())
            repeat(2) { viewModel.throwBall(Near) }
            runCurrent()
            viewModel.throwBall(Near)
            advanceTimeBy(LONG_WAIT)
            assertThat(server.game.turn).isEqualTo(Rival)
            viewModel.throwBall(Near)
            advanceTimeBy(LONG_WAIT)

            assertThat(server.moves).containsExactly(Near)
            assertThat(rolled).containsExactly(Near)
        }

    @Test
    fun `a throw the server refuses comes back to the hand and can be thrown again`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin())
            val before = server.game
            server.refuses = true
            server.latency = SLOW_ANSWER

            viewModel.throwBall(Near)
            advanceTimeBy(SLOW_ANSWER + 1)
            assertThat(viewModel.state.value.rolling).isNull()
            assertThat(viewModel.state.value.game).isEqualTo(before)
            assertThat(viewModel.state.value.canThrow).isTrue()

            server.refuses = false
            viewModel.throwBall(Near)
            advanceTimeBy(LONG_WAIT)
            assertThat(server.moves).containsExactly(Near, Near)
            assertThat(viewModel.state.value.game).isEqualTo(server.game)
        }

    @Test
    fun `without connection the ball comes back with the notice and is thrown once it returns`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin())
            val before = server.game
            server.isOffline = true
            viewModel.throwBall(Near)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.rolling).isNull()
            assertThat(viewModel.state.value.game).isEqualTo(before)
            assertThat(viewModel.noticeTitle()).isEqualTo(Res.string.club_offline_title)
            viewModel.throwBall(Near)
            assertThat(viewModel.state.value.rolling).isNull()

            server.isOffline = false
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.notice).isNull()
            viewModel.throwBall(Near)
            advanceTimeBy(LONG_WAIT)
            assertThat(server.moves).containsExactly(Near)
        }

    @Test
    fun `a throw that counted although its answer was lost is shown but does not roll again`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin())
            server.losesAnswer = true

            viewModel.throwBall(Near)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.rolling).isNull()
            assertThat(viewModel.state.value.game).isEqualTo(server.game)
            assertThat(server.moves).containsExactly(Near)
            assertThat(rolled).containsExactly(Near)
        }

    /** Al volver a la app se pide la mesa y se tira antes de que llegue: trae la de antes del tiro. */
    @Test
    fun `the table from before my throw does not stop the ball`() =
        runTest(dispatcher) {
            server.start(withBochin())
            val following = backgroundScope.launch { currentTable.follow() }
            runCurrent()
            following.cancel()
            val viewModel = viewModel()
            advanceTimeBy(READY)
            server.loadLatency = SLOW_ANSWER
            backgroundScope.launch { currentTable.follow() }
            advanceTimeBy(SLOW_ANSWER / 2)
            server.latency = SLOW_ANSWER

            viewModel.throwBall(Near)
            advanceTimeBy(SLOW_ANSWER)
            assertThat(server.moves).isEmpty()
            assertThat(viewModel.state.value.rolling).isEqualTo(Near)

            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.game).isEqualTo(server.game)
            assertThat(rolled).containsExactly(Near)
        }

    @Test
    fun `a late answer to the bochin does not stop the bocha already thrown`() =
        runTest(dispatcher) {
            val viewModel = openTable(BochasGame.start(BochasRules(), Me))
            server.answerLatency = ROLLING + SLOW_ANSWER / 2
            viewModel.throwBall(Bochin)
            advanceTimeBy(ROLLING + 1)
            viewModel.throwBall(Near)
            runCurrent()
            assertThat(viewModel.state.value.rolling).isEqualTo(Near)

            advanceTimeBy(SLOW_ANSWER)
            assertThat(server.moves).containsExactly(Bochin, Near)
            assertThat(viewModel.state.value.rolling).isEqualTo(Near)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.game).isEqualTo(server.game)
            assertThat(rolled).containsExactly(Bochin, Near)
        }

    @Test
    fun `the throw of the rival rolls from the table before it`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin(starter = Rival))
            val before = server.game

            server.play(Rival, Near)
            advanceTimeBy(ROLLING / 2)
            assertThat(viewModel.state.value.rolling).isEqualTo(Near)
            assertThat(viewModel.state.value.game).isEqualTo(before)

            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.rolling).isNull()
            assertThat(viewModel.state.value.game).isEqualTo(server.game)
            assertThat(viewModel.state.value.canThrow).isTrue()
        }

    @Test
    fun `with something missed in between the table is shown as it is now`() =
        runTest(dispatcher) {
            val viewModel = openTable(BochasGame.start(BochasRules(), Rival))
            // Los dos juntos: la app se entera de una sola vez.
            server.play(Rival, Bochin)
            server.play(Rival, Near)
            advanceTimeBy(1)

            assertThat(viewModel.state.value.game).isEqualTo(server.game)
            assertThat(viewModel.state.value.note).isNull()
            advanceTimeBy(LONG_WAIT)
            assertThat(rolled).isEmpty()
        }

    @Test
    fun `nothing is thrown once the time is over`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin())
            advanceTimeBy(30_000)
            assertThat(
                viewModel.state.value.clock
                    ?.isMine,
            ).isEqualTo(true)
            assertThat(viewModel.state.value.canThrow).isTrue()

            advanceTimeBy(31_000)
            assertThat(viewModel.state.value.canThrow).isFalse()
            viewModel.throwBall(Near)
            advanceTimeBy(LONG_WAIT)
            assertThat(server.moves).isEmpty()
        }

    @Test
    fun `what the machine threw for me rolls first and then is read before throwing`() =
        runTest(dispatcher) {
            val viewModel = openTable(BochasGame.start(BochasRules(), Me))
            server.play(Me, Bochin, byMachine = true)
            advanceTimeBy(ROLLING / 2)
            assertThat(viewModel.state.value.rolling).isEqualTo(Bochin)
            assertThat(viewModel.state.value.isByMachine).isTrue()
            assertThat(viewModel.state.value.notice).isNull()

            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.noticeTitle()).isEqualTo(Res.string.club_machine_for_me)
            viewModel.throwBall(Near)
            assertThat(viewModel.state.value.rolling).isNull()

            viewModel.onAction(BochasAction.OnContinueClick)
            advanceTimeBy(BochasPace.HASTY_TAP + 1)
            assertThat(viewModel.state.value.notice).isNull()
            viewModel.throwBall(Near)
            runCurrent()
            assertThat(server.moves).containsExactly(Near)
        }

    @Test
    fun `a lost throw of the machine is told before its notice`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin())
            server.play(Me, Lost, byMachine = true)
            advanceTimeBy(ROLLING + BochasPace.VOID - 1)
            assertThat(viewModel.state.value.note).isNotNull()
            assertThat(viewModel.state.value.notice).isNull()

            advanceTimeBy(2)
            assertThat(viewModel.noticeTitle()).isEqualTo(Res.string.club_machine_for_me)
        }

    @Test
    fun `a throw that came late gives way to the one of the machine`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin())
            server.refuses = true
            server.latency = SLOW_ANSWER
            viewModel.throwBall(Near)
            runCurrent()
            server.play(Me, Far, byMachine = true)
            runCurrent()
            assertThat(viewModel.state.value.rolling).isNull()

            advanceTimeBy(BochasPace.MACHINE - 1)
            assertThat(viewModel.state.value.notice).isNull()
            advanceTimeBy(2)
            assertThat(viewModel.state.value.rolling).isEqualTo(Far)
            assertThat(viewModel.state.value.notice).isNull()
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.noticeTitle()).isEqualTo(Res.string.club_machine_for_me)
            assertThat(viewModel.state.value.game).isEqualTo(server.game)
            assertThat(rolled).containsExactly(Near, Far)
        }

    @Test
    fun `the next hand waits for the rival`() =
        runTest(dispatcher) {
            val viewModel = openTable(lastBocha())
            viewModel.throwBall(Near)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.hand.result).isNotNull()
            assertThat(viewModel.state.value.isWaitingRival).isFalse()

            viewModel.onAction(BochasAction.OnContinueClick)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.isWaitingRival).isTrue()
            assertThat(viewModel.state.value.hand.result).isNotNull()

            server.nextHand()
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.isWaitingRival).isFalse()
            assertThat(viewModel.state.value.hand).isEqualTo(BochasHand(starter = Me))
            assertThat(viewModel.state.value.canThrow).isTrue()
        }

    @Test
    fun `without connection the next hand can be asked for again`() =
        runTest(dispatcher) {
            val viewModel = openTable(lastBocha())
            viewModel.throwBall(Near)
            advanceTimeBy(LONG_WAIT)
            server.isOffline = true
            viewModel.onAction(BochasAction.OnContinueClick)
            advanceTimeBy(LONG_WAIT)
            server.isOffline = false
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.isWaitingRival).isFalse()

            viewModel.onAction(BochasAction.OnContinueClick)
            advanceTimeBy(1)
            assertThat(viewModel.state.value.isWaitingRival).isTrue()
        }

    @Test
    fun `the last bocha of the match ends it after reading the hand`() =
        runTest(dispatcher) {
            val viewModel = openTable(lastBocha(myScore = 11))
            viewModel.throwBall(Near)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.isMatchOver).isFalse()

            viewModel.onAction(BochasAction.OnContinueClick)
            advanceTimeBy(1)
            assertThat(viewModel.state.value.isMatchOver).isTrue()
            assertThat(
                viewModel.state.value.game.scores
                    .getValue(Me),
            ).isEqualTo(12)
        }

    @Test
    fun `leaving while the winning bocha rolls shows the final score`() =
        runTest(dispatcher) {
            val viewModel = openTable(lastBocha(myScore = 11))
            viewModel.throwBall(Near)
            advanceTimeBy(ROLLING / 2)
            viewModel.onAction(BochasAction.OnLeaveConfirm)
            advanceTimeBy(LONG_WAIT)

            assertThat(viewModel.state.value.isMatchOver).isTrue()
            assertThat(viewModel.state.value.game).isEqualTo(server.game)
        }

    @Test
    fun `when the rival leaves the table tells it with the end of bochas`() =
        runTest(dispatcher) {
            val viewModel = openTable(withBochin())
            val table = ClubTableViewModel(currentTable)
            backgroundScope.launch { table.state.collect() }
            runCurrent()
            assertThat(table.state.value.stage).isEqualTo(ClubStage.BOCHAS)

            viewModel.throwBall(Near)
            advanceTimeBy(ROLLING / 2)
            server.withdrawRival()
            advanceTimeBy(LONG_WAIT)
            assertThat(table.state.value.stage).isEqualTo(ClubStage.OVER)
            assertThat(
                table.state.value.end
                    ?.game,
            ).isEqualTo(ClubGame.BOCHAS)
            assertThat(
                table.state.value.end
                    ?.hasWon,
            ).isEqualTo(true)
        }

    /** Abre la mesa y espera a que se pueda tirar. */
    private fun TestScope.openTable(game: BochasGame): ClubBochasViewModel {
        server.start(game)
        backgroundScope.launch { currentTable.follow() }
        runCurrent()
        return viewModel().also { advanceTimeBy(READY) }
    }

    private fun TestScope.viewModel(): ClubBochasViewModel =
        ClubBochasViewModel(currentTable, SeenTable(), thinkingDispatcher = dispatcher).also { watch(it) }

    /** Hace de pantalla: mira el estado y avisa cuando terminó de mostrar cada tiro. */
    private fun TestScope.watch(viewModel: ClubBochasViewModel): Job =
        backgroundScope.launch {
            viewModel.state.map { it.rolling }.distinctUntilChanged().collectLatest { rolling ->
                if (rolling != null) {
                    rolled += rolling
                    delay(ROLLING)
                    viewModel.onAction(BochasAction.OnThrowSeen)
                }
            }
        }

    private fun ClubBochasViewModel.throwBall(move: BochasMove) = onAction(BochasAction.OnThrow(move.aim, move.power))

    private fun ClubBochasViewModel.noticeTitle() = (state.value.notice?.title as? UiText.Resource)?.id

    private fun withBochin(starter: BochasPlayer = Me): BochasGame =
        BochasGame.start(BochasRules(), starter).let { it.copy(hand = it.hand.copy(bochin = Spot(2.0, 11.6))) }

    /** Queda una bocha propia por tirar y ya hay otra que gana la mano. */
    private fun lastBocha(myScore: Int = 0): BochasGame {
        val start = withBochin()
        val played = listOf(PlayedBocha(Me, Spot(2.4, 11.6)))
        return start.copy(
            scores = start.scores + (Me to myScore),
            hand = start.hand.copy(played = played, left = mapOf(Me to 1, Rival to 0)),
        )
    }

    private companion object {
        val Bochin = BochasMove(BochasThrow.BOCHIN, aim = 0, power = 480)
        val Near = BochasMove(BochasThrow.ARRIME, aim = 0, power = 500)
        val Far = BochasMove(BochasThrow.ARRIME, aim = 100, power = 300)

        /** Llega al fondo sin tocar nada. */
        val Lost = BochasMove(BochasThrow.ARRIME, aim = 200, power = BochasMove.MAX_POWER)

        /** Lo que tarda en frenar una bocha en la pantalla. */
        const val ROLLING = 4_000L
        const val SLOW_ANSWER = 1_000L

        /** Más que la pausa para mirar la cancha antes de que tire el otro. */
        const val READY = 1_500L
        const val LONG_WAIT = 10_000L
    }
}
