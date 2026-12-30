package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.domain.Suit
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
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
class ChinchonViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = FakeGameStore()
    private val saved = SavedChinchon(store)
    private val match get() = checkNotNull(saved.match.value)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a hasty or repeated tap does not draw`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)

            viewModel.onAction(ChinchonAction.OnStockClick)
            assertThat(match.myCards.size).isEqualTo(HAND_SIZE)

            advanceTimeBy(DEALT)
            repeat(2) { viewModel.onAction(ChinchonAction.OnStockClick) }
            assertThat(match.myCards).isEqualTo(myCards + drawn)
        }

    @Test
    fun `the machine waits while the table is hidden`() =
        runTest(dispatcher) {
            saved.set(newMatch(mano = ChinchonPlayer.TWO))
            val viewModel = viewModel()
            advanceTimeBy(LONG_WAIT)
            assertThat(match.game.turn).isEqualTo(ChinchonPlayer.TWO)

            backgroundScope.launch { viewModel.state.collect() }
            advanceTimeBy(LONG_WAIT)
            assertThat(match.game.turn).isEqualTo(Me)
        }

    @Test
    fun `arranging the hand keeps the turn as it was`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)
            advanceTimeBy(DEALT)
            viewModel.onAction(ChinchonAction.OnStockClick)
            advanceTimeBy(DEALT)
            viewModel.onAction(ChinchonAction.OnCardClick(drawn))
            assertThat(viewModel.state.value.canCut).isTrue()

            viewModel.onAction(ChinchonAction.OnCardMove(myCards.last(), 0))
            viewModel.onAction(ChinchonAction.OnCutClick)

            // Sin esperar de nuevo: el toque ya valía, y lo acomodado se guarda.
            assertThat(match.game.hand.result).isNotNull()
            assertThat(match.myCards).isEqualTo(listOf(myCards.last()) + myCards.dropLast(1))
        }

    @Test
    fun `cutting shows the hand of everyone and dealing again needs a tap`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)
            advanceTimeBy(DEALT)
            viewModel.onAction(ChinchonAction.OnStockClick)
            advanceTimeBy(DEALT)
            viewModel.onAction(ChinchonAction.OnCardClick(drawn))
            viewModel.onAction(ChinchonAction.OnCutClick)
            advanceTimeBy(1)
            assertThat(viewModel.state.value.table.cutCard).isEqualTo(drawn)
            assertThat(
                viewModel.state.value.seats
                    .map { it.points },
            ).containsExactly(0, 0)

            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.handOver).isNotNull()

            viewModel.onAction(ChinchonAction.OnContinueClick)
            // Hasta que termina de repartir: las cartas son al azar y, después, la máquina podría cortar enseguida.
            advanceTimeBy(DEALT)
            assertThat(viewModel.state.value.handOver).isNull()
            assertThat(
                viewModel.state.value.seats
                    .first()
                    .points,
            ).isEqualTo(LOOSE_POINTS)
        }

    private fun TestScope.openTable(mano: ChinchonPlayer): ChinchonViewModel {
        saved.set(newMatch(mano))
        return viewModel().also { viewModel -> backgroundScope.launch { viewModel.state.collect() } }
    }

    private fun viewModel() = ChinchonViewModel(saved, LastGame(store), thinkingDispatcher = dispatcher)

    private fun newMatch(mano: ChinchonPlayer): ChinchonMatch {
        val rules = ChinchonRules(playerCount = 2, withJokers = false)
        val rounds = if (mano == Me) myCards.zip(machineCards) else machineCards.zip(myCards)
        val dealt = rounds.flatMap { it.toList() } + Card.Numbered(12, Suit.SWORDS) + drawn
        val deck = dealt + (rules.deck.cards - dealt.toSet())
        return ChinchonMatch(ChinchonLevel.EASY, ChinchonGame.start(rules, mano, deck, rules.deck.cards))
    }

    private companion object {
        const val DEALT = 3_000L
        const val LONG_WAIT = 10_000L
        const val LOOSE_POINTS = 2
        val drawn = Card.Numbered(12, Suit.CLUBS)
        val myCards =
            listOf(4, 5, 6).map { Card.Numbered(it, Suit.COINS) } +
                listOf(Suit.CUPS, Suit.SWORDS, Suit.CLUBS).map { Card.Numbered(11, it) } +
                Card.Numbered(2, Suit.CUPS)
        val machineCards =
            listOf(1, 3, 5, 7).map { Card.Numbered(it, Suit.SWORDS) } +
                listOf(2, 4, 8).map { Card.Numbered(it, Suit.CLUBS) }
    }
}
