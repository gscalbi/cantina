package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.LastMove
import ar.com.cfbc.cantina.feature.games.domain.MoveKind
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableProblem
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Un servidor con un partido de bochas, visto por quien usa la app. */
internal class FakeBochasTable(
    private val timeSource: TimeSource.WithComparableMarks,
) : FakeClubTable() {
    /** Los tiros que llegaron de la app, valgan o no. */
    val moves = mutableListOf<BochasMove>()

    /** Cuánto tarda en contestar una jugada. */
    var latency = 0L

    /** Cuánto tarda en llegar la respuesta de una jugada que ya se hizo. */
    var answerLatency = 0L

    /** Cuánto tarda en decir cómo está la mesa. */
    var loadLatency = 0L
    var refuses = false

    /** Hace la jugada, pero la respuesta no llega. */
    var losesAnswer = false
    lateinit var game: BochasGame
        private set
    private var deadline: TimeMark? = null
    private var hasRivalLeft = false

    override val table: ClubTable
        get() =
            ClubTable(
                id = 7,
                version = version,
                settings = TableSettings(ClubGame.BOCHAS, target = game.rules.target),
                code = null,
                status = if (hasRivalLeft || game.winner != null) TableStatus.FINISHED else TableStatus.PLAYING,
                seats = listOf(TableSeat("Ana"), TableSeat("Rubén")),
                isOpener = true,
                // Llega en segundos enteros: la misma mesa pedida dos veces no trae el mismo momento.
                turnEndsAt = deadline?.let { timeSource.markNow() + (-it.elapsedNow()).inWholeSeconds.seconds },
                isReady = isReady,
                lastMove = lastMove,
                winner = if (hasRivalLeft) 0 else game.winner?.ordinal,
                bochas = game,
            )

    fun start(game: BochasGame) = changeTurn(null) { this.game = game }

    fun play(
        player: BochasPlayer,
        move: BochasMove,
        byMachine: Boolean = false,
    ) = changeTurn(LastMove(player.ordinal, MoveKind.valueOf(move.kind.name), byMachine, move)) {
        game.play(player, move).onSuccess { game = it }
    }

    fun nextHand() =
        changeTurn(null) {
            isReady = false
            game.nextHand().onSuccess { game = it }
        }

    fun withdrawRival() = change(LastMove(seat = 1, MoveKind.WITHDRAWN)) { hasRivalLeft = true }

    private fun changeTurn(
        move: LastMove?,
        block: () -> Unit,
    ) = change(move) {
        block()
        deadline = timeSource.markNow() + 60.seconds
    }

    override fun play(action: TableAction) {
        val move = (action as TableAction.PlayBochas).move
        moves += move
        if (!refuses) play(BochasPlayer.ONE, move)
    }

    override suspend fun current(sessionId: String): Result<ClubTable?, TableError> {
        delay(loadLatency)
        return super.current(sessionId)
    }

    override suspend fun act(
        sessionId: String,
        table: ClubTable,
        action: TableAction,
    ): Result<ClubTable, TableError> {
        delay(latency)
        super.act(sessionId, table, action)
        delay(answerLatency)
        return when {
            refuses -> Result.Failure(TableError.Refused(TableProblem.STALE_VERSION, this.table))
            losesAnswer -> Result.Failure(TableError.Network(DataError.Network.REQUEST_TIMEOUT))
            else -> answer()
        }
    }
}
