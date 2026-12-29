package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.CardGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.Deck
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
import ar.com.cfbc.cantina.feature.games.domain.TrucoGame
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.domain.viewFor
import ar.com.cfbc.cantina.feature.games.presentation.truco.Me
import ar.com.cfbc.cantina.feature.games.presentation.truco.Rival
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoAction
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoStage
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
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
class ClubTrucoViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val server = FakeTrucoTable()
    private val currentTable = CurrentTable(server, SignedIn)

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
        return ClubTrucoViewModel(currentTable).also { viewModel ->
            backgroundScope.launch { viewModel.state.collect() }
        }
    }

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

private object SignedIn : SessionStorage {
    override val session =
        MutableStateFlow<AuthSession?>(
            AuthSession("ingreso", "acceso", "renovación", "ana@example.com", Role.CUSTOMER, SignInProvider.GOOGLE, 1),
        )

    override suspend fun set(session: AuthSession?) = error("no se usa")

    override suspend fun replace(
        expected: AuthSession,
        new: AuthSession?,
    ) = error("no se usa")
}

/** Un servidor con un partido de truco, visto por quien usa la app. */
private class FakeTrucoTable : GameTablesRemoteDataSource {
    var isOffline = false

    /** Las jugadas que llegaron de la app. */
    val moves = mutableListOf<TrucoMove>()
    private lateinit var game: TrucoGame
    private var version = 0L
    private var lastMove: LastMove? = null
    private var isReady = false
    private var changed = CompletableDeferred<Unit>()

    fun start(mano: TrucoPlayer) = change(null) { game = TrucoGame.start(TrucoRules(target = 15), mano, deckFor(mano)) }

    fun play(
        player: TrucoPlayer,
        move: TrucoMove,
        byMachine: Boolean = false,
    ) {
        val kind = if (move == TrucoMove.Fold) MoveKind.FOLD else MoveKind.PLAY_CARD
        change(LastMove(player.ordinal, kind, byMachine)) { game.play(player, move).onSuccess { game = it } }
    }

    fun dealNext() =
        change(null) {
            isReady = false
            game.deal(Deck.FORTY.cards).onSuccess { game = it }
        }

    private fun change(
        move: LastMove?,
        block: () -> Unit,
    ) {
        block()
        version++
        lastMove = move
        changed.complete(Unit)
        changed = CompletableDeferred()
    }

    private fun deckFor(mano: TrucoPlayer): List<Card> {
        val rounds = if (mano == Me) myCards.zip(rivalCards) else rivalCards.zip(myCards)
        val dealt = rounds.flatMap { it.toList() }
        return dealt + (Deck.FORTY.cards - dealt.toSet())
    }

    private fun answer(): Result<ClubTable, TableError> =
        if (isOffline) {
            Result.Failure(TableError.Network(DataError.Network.NO_INTERNET))
        } else {
            Result.Success(
                ClubTable(
                    id = 7,
                    version = version,
                    settings = TableSettings(CardGame.TRUCO, target = 15),
                    code = null,
                    status = TableStatus.PLAYING,
                    seats = listOf(TableSeat("Ana"), TableSeat("Rubén")),
                    isOpener = true,
                    isReady = isReady,
                    lastMove = lastMove,
                    truco = game.viewFor(Me),
                ),
            )
        }

    override suspend fun current(sessionId: String) = answer()

    override suspend fun awaitChange(
        sessionId: String,
        table: ClubTable,
    ): Result<ClubTable?, TableError> {
        if (table.version >= version) changed.await()
        return answer()
    }

    override suspend fun act(
        sessionId: String,
        table: ClubTable,
        action: TableAction,
    ): Result<ClubTable, TableError> {
        if (isOffline) return answer()
        when (action) {
            is TableAction.PlayTruco -> {
                moves += action.move
                play(Me, action.move)
            }

            else -> {
                change(null) { isReady = true }
            }
        }
        return answer()
    }

    override suspend fun openTables(sessionId: String): Result<List<OpenTable>, TableError> = error("no se usa")

    override suspend fun open(
        sessionId: String,
        settings: TableSettings,
        withCode: Boolean,
    ): Result<ClubTable, TableError> = error("no se usa")

    override suspend fun sit(
        sessionId: String,
        tableId: Long,
    ): Result<ClubTable, TableError> = error("no se usa")

    override suspend fun sitWithCode(
        sessionId: String,
        code: String,
    ): Result<ClubTable, TableError> = error("no se usa")

    override suspend fun stand(
        sessionId: String,
        tableId: Long,
    ): EmptyResult<TableError> = error("no se usa")
}
