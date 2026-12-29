package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.CardGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.LastMove
import ar.com.cfbc.cantina.feature.games.domain.MoveKind
import ar.com.cfbc.cantina.feature.games.domain.SeatStatus
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import ar.com.cfbc.cantina.feature.games.domain.chooseMove
import ar.com.cfbc.cantina.feature.games.domain.viewFor
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonAction
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonState
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.HAND_SIZE
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.Me
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class ClubChinchonViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val server = FakeChinchonTable()
    private val currentTable = CurrentTable(server, SignedIn)
    private val seenTable = SeenTable()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a whole match of four is followed without losing or repeating a card`() =
        runTest(dispatcher) {
            val viewModel = openTable(players = 4)
            advanceTimeBy(LONG_WAIT)
            var hands = 0
            while (viewModel.state.value.end == null) {
                val state = viewModel.state.value
                if (state.handOver == null) state.assertShows(server)
                when {
                    state.handOver != null -> {
                        hands++
                        viewModel.onAction(ChinchonAction.OnContinueClick)
                        runCurrent()
                        server.dealNext()
                    }

                    server.turn == Me -> {
                        viewModel.playAsEasyMachine()
                    }

                    else -> {
                        server.playAsEasyMachine()
                    }
                }
                advanceTimeBy(LONG_WAIT)
            }
            assertThat(hands).isGreaterThan(1)
        }

    @Test
    fun `a card thrown twice or before it is seen is sent only once`() =
        runTest(dispatcher) {
            val viewModel = openTable(players = 2)
            viewModel.onAction(ChinchonAction.OnStockClick)
            advanceTimeBy(LONG_WAIT)
            assertThat(server.moves).isEmpty()

            repeat(2) { viewModel.onAction(ChinchonAction.OnStockClick) }
            advanceTimeBy(LONG_WAIT)
            assertThat(server.moves).containsExactly(ChinchonMove.DrawFromStock)
        }

    @Test
    fun `the order given to the cards stays while the others play`() =
        runTest(dispatcher) {
            val viewModel = openTable(players = 2)
            advanceTimeBy(LONG_WAIT)
            val dealt = viewModel.state.value.myCards
            viewModel.onAction(ChinchonAction.OnCardMove(dealt.first(), HAND_SIZE - 1))
            val arranged = dealt.drop(1) + dealt.first()
            // Robar y tirar cada uno.
            repeat(4) {
                if (server.turn == Me) viewModel.playAsEasyMachine() else server.playAsEasyMachine()
                advanceTimeBy(LONG_WAIT)
            }
            val cards = viewModel.state.value.myCards
            assertThat(cards.filter { it in dealt }).isEqualTo(arranged.filter { it in cards })
        }

    @Test
    fun `when time runs out the machine plays the whole turn and it is told`() =
        runTest(dispatcher) {
            val viewModel = openTable(players = 2)
            advanceTimeBy(LONG_WAIT)
            server.playWholeTurn()
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.notice).isNotNull()
            viewModel.state.value.assertShows(server)
            assertThat(viewModel.state.value.myCards.size).isEqualTo(HAND_SIZE)

            viewModel.onAction(ChinchonAction.OnContinueClick)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.notice).isNull()
        }

    @Test
    fun `a match that ended while away shows its last hand and how it went`() =
        runTest(dispatcher) {
            openTable(players = 2)
            while (server.game.winner == null) {
                if (server.turn == null) server.dealNext() else server.playAsEasyMachine()
            }
            advanceTimeBy(LONG_WAIT)

            val viewModel = reopenTable()
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.handOver).isNotNull()
            viewModel.onAction(ChinchonAction.OnContinueClick)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.end).isNotNull()
        }

    @Test
    fun `someone leaving a table of three is not a missed turn`() =
        runTest(dispatcher) {
            val viewModel = openTable(players = 3)
            advanceTimeBy(LONG_WAIT)
            server.withdraw(ChinchonPlayer.TWO)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.notice).isNull()
            assertThat(
                viewModel.state.value.seats[1]
                    .isOut,
            ).isTrue()
            viewModel.state.value.assertShows(server)
            viewModel.onAction(ChinchonAction.OnStockClick)
            advanceTimeBy(LONG_WAIT)
            assertThat(server.moves).containsExactly(ChinchonMove.DrawFromStock)
        }

    private fun TestScope.openTable(players: Int): ClubChinchonViewModel {
        server.start(players)
        backgroundScope.launch { currentTable.follow() }
        runCurrent()
        return reopenTable()
    }

    /** Como al volver a la mesa desde la sala. */
    private fun TestScope.reopenTable(): ClubChinchonViewModel =
        ClubChinchonViewModel(currentTable, seenTable).also { viewModel ->
            backgroundScope.launch { viewModel.state.collect {} }
        }

    /** El turno de quien usa la app, tocando la pantalla. */
    private fun ClubChinchonViewModel.playAsEasyMachine() {
        when (val move = server.easyMove()) {
            ChinchonMove.DrawFromStock -> {
                onAction(ChinchonAction.OnStockClick)
            }

            ChinchonMove.DrawFromPile -> {
                onAction(ChinchonAction.OnPileClick)
            }

            is ChinchonMove.Discard -> {
                onAction(ChinchonAction.OnCardClick(move.card))
                onAction(ChinchonAction.OnThrowClick)
            }

            is ChinchonMove.Cut -> {
                onAction(ChinchonAction.OnCardClick(move.card))
                onAction(ChinchonAction.OnCutClick)
            }
        }
    }

    private companion object {
        const val LONG_WAIT = 10_000L
    }
}

private val ChinchonState.myCards: List<Card> get() = seats.first().cards

/** Cada carta está en un solo lugar, y las que se ven son las del servidor. */
private fun ChinchonState.assertShows(server: FakeChinchonTable) {
    val hand = server.game.hand
    assertThat(myCards.toSet()).isEqualTo(hand.cards[Me].orEmpty().toSet())
    assertThat(table.pile.lastOrNull()).isEqualTo(hand.pile.lastOrNull())
    seats.drop(1).zip(ChinchonPlayer.entries.drop(1)).forEach { (seat, player) ->
        assertThat(seat.cards.size).isEqualTo(hand.cards[player].orEmpty().size)
    }
    val keys = (seats.flatMap { it.cards } + table.stock + table.pile).map(table::keyOf)
    assertThat(keys.toSet().size).isEqualTo(keys.size)
    assertThat(keys.size).isNotEqualTo(0)
}

/** Un servidor con un partido de chinchón, visto por quien usa la app. */
private class FakeChinchonTable : FakeClubTable() {
    /** Las jugadas que llegaron de la app. */
    val moves = mutableListOf<ChinchonMove>()
    lateinit var game: ChinchonGame
        private set
    private val random = Random(seed = 7)
    private var withdrawn = emptySet<ChinchonPlayer>()

    val turn: ChinchonPlayer? get() = game.turn

    override val table: ClubTable
        get() =
            ClubTable(
                id = 7,
                version = version,
                settings = TableSettings(CardGame.CHINCHON, game.rules.target, game.rules.playerCount),
                code = null,
                status = if (game.winner == null) TableStatus.PLAYING else TableStatus.FINISHED,
                seats = game.scores.keys.map { TableSeat("Persona ${it.ordinal}", statusOf(it)) },
                isOpener = true,
                isReady = isReady,
                lastMove = lastMove,
                winner = game.winner?.ordinal,
                chinchon = game.viewFor(Me),
            )

    private fun statusOf(player: ChinchonPlayer) =
        when {
            player in withdrawn -> SeatStatus.WITHDRAWN
            player !in game.hand.players || game.scores.getValue(player) > game.rules.target -> SeatStatus.ELIMINATED
            else -> SeatStatus.PLAYING
        }

    fun start(players: Int) =
        change(null) {
            val rules = ChinchonRules(players, ChinchonRules.SHORT)
            game = ChinchonGame.start(rules, Me, rules.deck.shuffled(random), rules.deck.shuffled(random))
        }

    fun dealNext() {
        val deck = game.rules.deck
        game.deal(deck.shuffled(random), deck.shuffled(random)).onSuccess { next ->
            change(null) {
                isReady = false
                game = next
            }
        }
    }

    fun easyMove(): ChinchonMove = game.viewFor(checkNotNull(turn)).chooseMove(ChinchonLevel.EASY, game.hand.pileMoves)

    fun playAsEasyMachine() = play(easyMove())

    /** Como cuando se vence el tiempo: roba y tira sin que se vea el medio. */
    fun playWholeTurn() {
        val player = checkNotNull(turn)
        game.play(player, easyMove()).onSuccess { game = it }
        change(LastMove(player.ordinal, easyMove().kind, byMachine = true)) {
            game.play(player, easyMove()).onSuccess { game = it }
        }
    }

    fun withdraw(player: ChinchonPlayer) =
        change(LastMove(player.ordinal, MoveKind.WITHDRAWN)) {
            withdrawn = withdrawn + player
            game = game.withdraw(player)
        }

    override fun play(action: TableAction) {
        val move = (action as TableAction.PlayChinchon).move
        moves += move
        play(move)
    }

    private fun play(move: ChinchonMove) {
        val player = checkNotNull(turn)
        change(LastMove(player.ordinal, move.kind)) { game.play(player, move).onSuccess { game = it } }
    }

    private val ChinchonMove.kind: MoveKind
        get() =
            when (this) {
                ChinchonMove.DrawFromStock -> MoveKind.DRAW_FROM_STOCK
                ChinchonMove.DrawFromPile -> MoveKind.DRAW_FROM_PILE
                is ChinchonMove.Discard -> MoveKind.DISCARD
                is ChinchonMove.Cut -> MoveKind.CUT
            }
}
