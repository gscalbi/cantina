package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.BochasError
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import kotlin.random.Random

/** [withdrawn] pierde, sin importar cómo iba el partido. */
internal data class BochasMatch(
    val game: BochasGame,
    val withdrawn: BochasPlayer? = null,
) : Match {
    override val turn: Int? get() = if (withdrawn == null) game.turn?.ordinal else null

    override val winner: Int? get() = (withdrawn?.rival ?: game.winner)?.ordinal

    override fun isIn(seat: Int): Boolean = withdrawn?.ordinal != seat

    override fun play(
        seat: Int,
        move: GameMove,
    ): Result<Match, TableProblem> {
        val bochasMove = move.toBochasMove()
        if (bochasMove == null || withdrawn != null) return Result.Failure(TableProblem.ILLEGAL_MOVE)
        return when (val result = game.play(BochasPlayer.entries[seat], bochasMove)) {
            is Result.Success -> Result.Success(copy(game = result.data))
            is Result.Failure -> Result.Failure(result.error.toTableProblem())
        }
    }

    override fun deal(event: GameEvent.Deal): Match = start(game.rules, event)

    /** Con qué empieza la mano que sigue. */
    fun nextStart(): BochasStart =
        game.nextHand().orFail().let { next ->
            BochasStart(BochasPlayer.entries.map(next.scores::getValue), next.hand.starter.ordinal)
        }

    override fun withdraw(seat: Int): Match = copy(withdrawn = BochasPlayer.entries[seat])

    override fun easyMove(
        seat: Int,
        random: Random,
    ): GameMove = game.placeholderMove().toGameMove()

    companion object {
        /** Empieza quien se sentó. */
        val FirstStart = BochasStart(scores = listOf(0, 0), starter = 1)

        /** Una mano, la primera o cualquiera: con lo que trae [event] alcanza y no se mira lo anterior. */
        fun start(
            rules: BochasRules,
            event: GameEvent.Deal,
        ): BochasMatch {
            val (scores, starter) = requireNotNull(event.bochas) { "A bochas hand without its start" }
            require(scores.all { it in 0 until rules.target }) { "Not a start: $scores" }
            val hand = BochasHand(BochasPlayer.entries[starter])
            return BochasMatch(BochasGame(rules, BochasPlayer.entries.zip(scores).toMap(), hand))
        }
    }
}

/** Provisorio: se reemplaza por `chooseMove(BochasLevel.EASY, random)` cuando exista la máquina de bochas. */
private fun BochasGame.placeholderMove(): BochasMove =
    BochasMove(
        kind = if (BochasThrow.BOCHIN in legalThrows) BochasThrow.BOCHIN else BochasThrow.ARRIME,
        aim = 0,
        power = 480,
    )

private fun BochasError.toTableProblem(): TableProblem =
    when (this) {
        BochasError.MATCH_OVER -> TableProblem.GAME_OVER
        BochasError.HAND_OVER, BochasError.HAND_IN_PROGRESS -> TableProblem.HAND_OVER
        BochasError.NOT_YOUR_TURN -> TableProblem.NOT_YOUR_TURN
        BochasError.ILLEGAL_MOVE -> TableProblem.ILLEGAL_MOVE
    }

/** `null` si no es un tiro de bochas, le falta algo o trae una carta. Si está en rango lo mira el juego. */
private fun GameMove.toBochasMove(): BochasMove? {
    val throwKind = enumOrNull<BochasThrow>(kind.code)
    if (throwKind == null || aim == null || power == null) return null
    return BochasMove(throwKind, aim, power).takeIf { it.toGameMove() == this }
}

internal fun BochasMove.toGameMove(): GameMove = GameMove(enumOf(kind.code), aim = aim, power = power)
