package ar.com.cfbc.cantina.feature.games.presentation.truco

import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.Deck
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall
import ar.com.cfbc.cantina.feature.games.domain.Suit
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoGame
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.domain.viewFor
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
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
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrucoViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = FakeGameStore()
    private val saved = SavedTruco(store)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a hasty or repeated tap does not play two cards`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)

            viewModel.onAction(TrucoAction.OnCardClick(myCards[0]))
            assertThat(playedBy(Me)).isEmpty()

            advanceTimeBy(DEALT)
            myCards.forEach { viewModel.onAction(TrucoAction.OnCardClick(it)) }
            assertThat(playedBy(Me)).containsExactly(myCards[0])

            // Apenas contesta la máquina, el toque que venía de antes no vale.
            while (saved.match.value
                    ?.game
                    ?.turn != Me
            ) {
                advanceTimeBy(1)
            }
            viewModel.onAction(TrucoAction.OnCardClick(myCards[1]))
            assertThat(playedBy(Me)).containsExactly(myCards[0])
        }

    @Test
    fun `the machine waits while the table is hidden`() =
        runTest(dispatcher) {
            saved.set(match(mano = Rival))
            val viewModel = viewModel()
            advanceTimeBy(LONG_WAIT)
            assertThat(playedBy(Rival)).isEmpty()

            backgroundScope.launch { viewModel.state.collect() }
            advanceTimeBy(LONG_WAIT)
            assertThat(
                saved.match.value
                    ?.game
                    ?.turn,
            ).isEqualTo(Me)
        }

    @Test
    fun `folding explains the hand and dealing again needs a tap`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)
            advanceTimeBy(DEALT)

            viewModel.onAction(TrucoAction.OnCallClick(TrucoMove.Fold))
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.stage).isEqualTo(TrucoStage.HAND_OVER)
            assertThat(viewModel.state.value.rivalScore).isEqualTo(2)

            viewModel.onAction(TrucoAction.OnContinueClick)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.stage).isEqualTo(TrucoStage.PLAYING)
            assertThat(
                saved.match.value
                    ?.game
                    ?.hand
                    ?.mano,
            ).isEqualTo(Rival)
        }

    @Test
    fun `the next hand turns the buttons on once it is dealt`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Rival)
            advanceTimeBy(LONG_WAIT)
            viewModel.onAction(TrucoAction.OnCallClick(TrucoMove.Fold))
            advanceTimeBy(LONG_WAIT)
            viewModel.onAction(TrucoAction.OnContinueClick)
            advanceTimeBy(DEALING)
            val card =
                viewModel.state.value.cards.mine
                    .first()

            assertThat(viewModel.state.value.panel.isEnabled).isFalse()
            viewModel.onAction(TrucoAction.OnCardClick(card))
            assertThat(playedBy(Me)).isEmpty()

            advanceTimeBy(DEALT)
            assertThat(viewModel.state.value.panel.isEnabled).isTrue()
            viewModel.onAction(TrucoAction.OnCardClick(card))
            assertThat(playedBy(Me)).containsExactly(card)
        }

    @Test
    fun `playing a card while the envido is explained goes on with the hand`() =
        runTest(dispatcher) {
            val start = match(mano = Me)
            start.game.play(Me, TrucoMove.CallEnvido(EnvidoCall.ENVIDO)).onSuccess { called ->
                called.play(Rival, TrucoMove.Accept).onSuccess { saved.set(start.copy(game = it)) }
            }
            val viewModel = viewModel()
            backgroundScope.launch { viewModel.state.collect() }
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.panel.title).isNotNull()

            viewModel.onAction(TrucoAction.OnCardClick(myCards[0]))
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.panel.title).isNull()
        }

    @Test
    fun `accepting an envido does not look like accepting the truco it came before`() =
        runTest(dispatcher) {
            val start = match(mano = Rival)
            val moves =
                listOf(
                    Rival to TrucoMove.CallTruco(TrucoCall.TRUCO),
                    Me to TrucoMove.CallEnvido(EnvidoCall.ENVIDO),
                    Rival to TrucoMove.CallEnvido(EnvidoCall.REAL_ENVIDO),
                )
            saved.set(start)
            moves.forEach { (player, move) ->
                saved.match.value
                    ?.game
                    ?.play(player, move)
                    ?.onSuccess { saved.set(start.copy(game = it)) }
            }
            val viewModel = viewModel()
            backgroundScope.launch { viewModel.state.collect() }
            advanceTimeBy(DEALT)

            viewModel.onAction(TrucoAction.OnCallClick(TrucoMove.Accept))
            advanceTimeBy(1)
            assertThat(viewModel.state.value.iSay).isNotNull()
            assertThat(viewModel.state.value.rivalSays).isNull()

            advanceTimeBy(LONG_WAIT)
            viewModel.onAction(TrucoAction.OnContinueClick)
            advanceTimeBy(1)
            assertThat(viewModel.state.value.rivalSays).isNotNull()
        }

    @Test
    fun `a truco the machine declined does not wait for an answer`() {
        val start = match(mano = Me)
        start.game.play(Me, TrucoMove.CallTruco(TrucoCall.TRUCO)).onSuccess { called ->
            called.play(Rival, TrucoMove.Decline).onSuccess { saved.set(start.copy(game = it)) }
        }
        val view =
            checkNotNull(saved.match.value)
                .game
                .viewFor(Me)
        assertThat(view.pendingCall()).isNull()
        assertThat(view.waitingPanel(machineRival(TrucoLevel.NORMAL))).isEqualTo(TrucoPanelUi())
    }

    private fun TestScope.openTable(mano: TrucoPlayer): TrucoViewModel {
        saved.set(match(mano))
        return viewModel().also { viewModel -> backgroundScope.launch { viewModel.state.collect() } }
    }

    private fun viewModel() = TrucoViewModel(saved, LastGame(store), thinkingDispatcher = dispatcher)

    private fun match(mano: TrucoPlayer): TrucoMatch {
        val rounds = if (mano == Me) myCards.zip(machineCards) else machineCards.zip(myCards)
        val dealt = rounds.flatMap { it.toList() }
        return TrucoMatch(
            TrucoLevel.EASY,
            TrucoGame.start(TrucoRules(target = 15), mano, dealt + (Deck.FORTY.cards - dealt.toSet())),
        )
    }

    private fun playedBy(player: TrucoPlayer) =
        saved.match.value
            ?.game
            ?.hand
            ?.plays
            .orEmpty()
            .filter { it.player == player }
            .map { it.card }

    private companion object {
        const val DEALT = 2_000L

        /** Se juntaron las cartas y las nuevas todavía están llegando. */
        const val DEALING = 1_400L
        const val LONG_WAIT = 10_000L
        val myCards =
            listOf(Card.Numbered(4, Suit.CUPS), Card.Numbered(5, Suit.CLUBS), Card.Numbered(6, Suit.COINS))
        val machineCards =
            listOf(Card.Numbered(10, Suit.CUPS), Card.Numbered(11, Suit.CLUBS), Card.Numbered(12, Suit.COINS))
    }
}
