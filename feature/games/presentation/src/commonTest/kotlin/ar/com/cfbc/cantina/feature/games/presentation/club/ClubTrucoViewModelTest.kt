package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.Deck
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.LastMove
import ar.com.cfbc.cantina.feature.games.domain.MoveKind
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.Suit
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoGame
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.domain.viewFor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_truco
import ar.com.cfbc.cantina.feature.games.presentation.truco.Me
import ar.com.cfbc.cantina.feature.games.presentation.truco.Rival
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoAction
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoStage
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoState
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.jetbrains.compose.resources.StringResource
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClubTrucoViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val server = FakeTrucoTable()
    private val currentTable = CurrentTable(server, SignedIn)
    private val seenTable = SeenTable()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a repeated tap or one meant for what was there before is not played`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)
            viewModel.onAction(TrucoAction.OnCardClick(myCards[0]))
            advanceTimeBy(DEALT)
            assertThat(server.moves).isEmpty()

            myCards.forEach { viewModel.onAction(TrucoAction.OnCardClick(it)) }
            advanceTimeBy(DEALT)
            server.answerAndLead()
            runCurrent()
            viewModel.onAction(TrucoAction.OnCardClick(myCards[1]))
            advanceTimeBy(DEALT)
            assertThat(server.moves).containsExactly(TrucoMove.PlayCard(myCards[0]))
        }

    @Test
    fun `what the machine played for someone is read before playing on`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)
            advanceTimeBy(DEALT)
            server.play(Me, TrucoMove.PlayCard(myCards[0]), byMachine = true)
            server.answerAndLead()
            advanceTimeBy(DEALT)
            assertThat(viewModel.state.value.panel.title).isNotNull()
            viewModel.onAction(TrucoAction.OnCardClick(myCards[1]))
            runCurrent()
            assertThat(server.moves).isEmpty()

            viewModel.onAction(TrucoAction.OnContinueClick)
            advanceTimeBy(DEALT)
            assertThat(viewModel.state.value.panel.title).isNull()
            viewModel.onAction(TrucoAction.OnCardClick(myCards[1]))
            runCurrent()
            assertThat(server.moves).containsExactly(TrucoMove.PlayCard(myCards[1]))
        }

    @Test
    fun `what the machine played while away is told once`() =
        runTest(dispatcher) {
            openTable(mano = Me).viewModelScope.cancel()
            server.play(Me, TrucoMove.PlayCard(myCards[0]), byMachine = true)
            runCurrent()

            val back = reopenTable()
            advanceTimeBy(DEALT)
            assertThat(back.state.value.panel.title).isNotNull()
            back.viewModelScope.cancel()

            val again = reopenTable()
            advanceTimeBy(DEALT)
            assertThat(again.state.value.panel.title).isNull()
        }

    @Test
    fun `a truco called after playing on without closing the envido can be answered`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)
            advanceTimeBy(DEALT)
            viewModel.onAction(TrucoAction.OnCallClick(TrucoMove.CallEnvido(EnvidoCall.ENVIDO)))
            advanceTimeBy(DEALT)
            server.play(Rival, TrucoMove.Decline)
            advanceTimeBy(DEALT)
            assertThat(viewModel.state.value.panel.title).isNotNull()

            viewModel.onAction(TrucoAction.OnCardClick(myCards[0]))
            advanceTimeBy(DEALT)
            server.play(Rival, TrucoMove.CallTruco(TrucoCall.TRUCO))
            advanceTimeBy(DEALT)
            assertThat(viewModel.state.value.rivalSays).isNotNull()
            assertThat(viewModel.offeredMoves()).contains(TrucoMove.Accept)
        }

    @Test
    fun `a truco called while the envido is being read is said together with its answers`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Rival)
            advanceTimeBy(DEALT)
            server.play(Rival, TrucoMove.CallEnvido(EnvidoCall.ENVIDO))
            advanceTimeBy(DEALT)
            viewModel.onAction(TrucoAction.OnCallClick(TrucoMove.CallEnvido(EnvidoCall.REAL_ENVIDO)))
            advanceTimeBy(DEALT)
            server.play(Rival, TrucoMove.Decline)
            server.play(Rival, TrucoMove.CallTruco(TrucoCall.TRUCO))
            advanceTimeBy(DEALT)
            assertThat(viewModel.state.value.panel.title).isNotNull()
            assertThat(viewModel.offeredMoves()).isEmpty()
            assertThat(viewModel.state.value.rivalSays).isNull()

            viewModel.onAction(TrucoAction.OnContinueClick)
            advanceTimeBy(DEALT)
            assertThat(viewModel.state.value.rivalSays).isNotNull()
            assertThat(viewModel.offeredMoves()).contains(TrucoMove.Accept)
        }

    @Test
    fun `a truco called right after accepting the envido is not said without its answers`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Rival)
            advanceTimeBy(DEALT)
            server.play(Rival, TrucoMove.CallEnvido(EnvidoCall.ENVIDO))
            advanceTimeBy(DEALT)
            viewModel.onAction(TrucoAction.OnCallClick(TrucoMove.CallEnvido(EnvidoCall.REAL_ENVIDO)))
            runCurrent()
            val states = mutableListOf<TrucoState>()
            backgroundScope.launch { viewModel.state.toList(states) }
            // Las dos juntas: la app se entera de una sola vez.
            server.play(Rival, TrucoMove.Accept)
            server.play(Rival, TrucoMove.CallTruco(TrucoCall.TRUCO))
            advanceTimeBy(LONG_WAIT)
            assertThat(states.filter { it.says(Res.string.truco_say_truco) }).isEmpty()

            viewModel.onAction(TrucoAction.OnContinueClick)
            advanceTimeBy(DEALT)
            assertThat(viewModel.state.value.says(Res.string.truco_say_truco)).isTrue()
            assertThat(viewModel.offeredMoves()).contains(TrucoMove.Accept)
        }

    @Test
    fun `the envido is told again when the same cards are dealt twice`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)
            advanceTimeBy(DEALT)
            viewModel.onAction(TrucoAction.OnCallClick(TrucoMove.CallEnvido(EnvidoCall.ENVIDO)))
            advanceTimeBy(DEALT)
            server.play(Rival, TrucoMove.Decline)
            advanceTimeBy(DEALT)
            viewModel.onAction(TrucoAction.OnCardClick(myCards[0]))
            advanceTimeBy(DEALT)
            server.play(Rival, TrucoMove.Fold)
            advanceTimeBy(DEALT)
            server.dealSame(mano = Rival)
            advanceTimeBy(DEALT)
            server.play(Rival, TrucoMove.CallEnvido(EnvidoCall.ENVIDO))
            advanceTimeBy(DEALT)
            viewModel.onAction(TrucoAction.OnCallClick(TrucoMove.Accept))
            advanceTimeBy(DEALT)
            assertThat(viewModel.state.value.panel.title).isNotNull()
        }

    @Test
    fun `without connection nothing is played and the table comes back alone`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)
            advanceTimeBy(DEALT)
            server.isOffline = true
            viewModel.onAction(TrucoAction.OnCardClick(myCards[0]))
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.panel.title).isNotNull()
            assertThat(viewModel.state.value.cards.isPlayable).isEqualTo(false)

            server.isOffline = false
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.panel.title).isNull()
            assertThat(viewModel.state.value.cards.isPlayable).isTrue()
            viewModel.onAction(TrucoAction.OnCardClick(myCards[0]))
            runCurrent()
            assertThat(server.moves).containsExactly(TrucoMove.PlayCard(myCards[0]))
        }

    @Test
    fun `the next hand waits for both and is dealt again`() =
        runTest(dispatcher) {
            val viewModel = openTable(mano = Me)
            advanceTimeBy(DEALT)
            viewModel.onAction(TrucoAction.OnCallClick(TrucoMove.Fold))
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.stage).isEqualTo(TrucoStage.HAND_OVER)

            viewModel.onAction(TrucoAction.OnContinueClick)
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.stage).isEqualTo(TrucoStage.HAND_OVER)
            assertThat(viewModel.state.value.panel.rows).isEmpty()

            server.dealNext()
            advanceTimeBy(LONG_WAIT)
            assertThat(viewModel.state.value.stage).isEqualTo(TrucoStage.PLAYING)
            assertThat(viewModel.state.value.cards.mine.size).isEqualTo(3)
        }

    private fun TestScope.openTable(mano: TrucoPlayer): ClubTrucoViewModel {
        server.start(mano)
        backgroundScope.launch { currentTable.follow() }
        runCurrent()
        return reopenTable()
    }

    /** Como al volver a la mesa desde la sala. */
    private fun TestScope.reopenTable(): ClubTrucoViewModel =
        ClubTrucoViewModel(currentTable, seenTable).also { viewModel ->
            backgroundScope.launch { viewModel.state.collect() }
        }

    private fun ClubTrucoViewModel.offeredMoves(): List<TrucoMove> =
        state.value.panel.rows
            .flatten()
            .mapNotNull { (it.action as? TrucoAction.OnCallClick)?.move }

    private fun TrucoState.says(text: StringResource) = (rivalSays as? UiText.Resource)?.id == text

    /** El rival gana la baza y sale con otra: vuelve a tocarle a quien usa la app. */
    private fun FakeTrucoTable.answerAndLead() = rivalCards.take(2).forEach { play(Rival, TrucoMove.PlayCard(it)) }

    private companion object {
        const val DEALT = 3_000L
        const val LONG_WAIT = 10_000L
    }
}

private val myCards = listOf(Card.Numbered(4, Suit.CUPS), Card.Numbered(5, Suit.CLUBS), Card.Numbered(6, Suit.COINS))
private val rivalCards =
    listOf(Card.Numbered(10, Suit.CUPS), Card.Numbered(11, Suit.CLUBS), Card.Numbered(12, Suit.COINS))

/** Un servidor con un partido de truco, visto por quien usa la app. */
private class FakeTrucoTable : FakeClubTable() {
    /** Las jugadas que llegaron de la app. */
    val moves = mutableListOf<TrucoMove>()
    private lateinit var game: TrucoGame

    override val table: ClubTable
        get() =
            ClubTable(
                id = 7,
                version = version,
                settings = TableSettings(ClubGame.TRUCO, target = 15),
                code = null,
                status = TableStatus.PLAYING,
                seats = listOf(TableSeat("Ana"), TableSeat("Rubén")),
                isOpener = true,
                isReady = isReady,
                lastMove = lastMove,
                truco = game.viewFor(Me),
            )

    fun start(mano: TrucoPlayer) = change(null) { game = TrucoGame.start(TrucoRules(target = 15), mano, deckFor(mano)) }

    fun play(
        player: TrucoPlayer,
        move: TrucoMove,
        byMachine: Boolean = false,
    ) {
        val kind =
            when (move) {
                is TrucoMove.PlayCard -> MoveKind.PLAY_CARD
                is TrucoMove.CallTruco -> MoveKind.valueOf(move.call.name)
                is TrucoMove.CallEnvido -> MoveKind.valueOf(move.call.name)
                is TrucoMove.CallFlor -> MoveKind.valueOf(move.call.name)
                TrucoMove.Accept -> MoveKind.ACCEPT
                TrucoMove.Decline -> MoveKind.DECLINE
                TrucoMove.Fold -> MoveKind.FOLD
            }
        change(LastMove(player.ordinal, kind, byMachine)) { game.play(player, move).onSuccess { game = it } }
    }

    fun dealNext(deck: List<Card> = Deck.FORTY.cards) =
        change(null) {
            isReady = false
            game.deal(deck).onSuccess { game = it }
        }

    fun dealSame(mano: TrucoPlayer) = dealNext(deckFor(mano))

    private fun deckFor(mano: TrucoPlayer): List<Card> {
        val rounds = if (mano == Me) myCards.zip(rivalCards) else rivalCards.zip(myCards)
        val dealt = rounds.flatMap { it.toList() }
        return dealt + (Deck.FORTY.cards - dealt.toSet())
    }

    override fun play(action: TableAction) {
        val move = (action as TableAction.PlayTruco).move
        moves += move
        play(Me, move)
    }
}
