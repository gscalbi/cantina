package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonError
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.domain.Deck
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall
import ar.com.cfbc.cantina.feature.games.domain.FlorCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoError
import ar.com.cfbc.cantina.feature.games.domain.TrucoGame
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.domain.chooseMove
import ar.com.cfbc.cantina.feature.games.domain.viewFor
import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom

/** Una partida de cualquiera de los juegos. Las sillas se cuentan desde 0, en el orden en que se sentaron. */
internal sealed interface Match {
    /** Quién tiene que jugar; `null` si terminó la mano o la partida. */
    val turn: Int?

    val winner: Int?

    fun isIn(seat: Int): Boolean

    fun play(
        seat: Int,
        move: GameMove,
    ): Result<Match, TableProblem>

    fun deal(event: GameEvent.Deal): Match

    fun withdraw(seat: Int): Match

    /** Lo que haría la máquina, en nivel fácil, en el turno de [seat]. */
    fun easyMove(
        seat: Int,
        random: Random,
    ): GameMove

    companion object {
        /** Reparte quien abrió la mesa: empieza el que sigue. */
        fun start(
            settings: TableSettings,
            seatCount: Int,
            event: GameEvent.Deal,
        ): Match =
            when (settings.game) {
                GameKind.TRUCO -> {
                    val rules = TrucoRules(settings.target, settings.withFlor)
                    TrucoMatch(TrucoGame.start(rules, mano = TrucoPlayer.TWO, event.deck))
                }

                GameKind.CHINCHON -> {
                    val rules = ChinchonRules(seatCount, settings.target, settings.withJokers)
                    ChinchonMatch(
                        ChinchonGame.start(rules, mano = ChinchonPlayer.TWO, event.deck, event.reshuffleOrder),
                    )
                }

                GameKind.BOCHAS -> {
                    BochasMatch.start(BochasRules(settings.target), event)
                }
            }
    }
}

/** [withdrawn] pierde, sin importar cómo iba la partida. */
internal data class TrucoMatch(
    val game: TrucoGame,
    val withdrawn: TrucoPlayer? = null,
) : Match {
    override val turn: Int? get() = if (withdrawn == null) game.turn?.ordinal else null

    override val winner: Int? get() = (withdrawn?.rival ?: game.winner)?.ordinal

    override fun isIn(seat: Int): Boolean = withdrawn?.ordinal != seat

    override fun play(
        seat: Int,
        move: GameMove,
    ): Result<Match, TableProblem> {
        val trucoMove = move.toTrucoMove()
        if (trucoMove == null || withdrawn != null) return Result.Failure(TableProblem.ILLEGAL_MOVE)
        return when (val result = game.play(TrucoPlayer.entries[seat], trucoMove)) {
            is Result.Success -> Result.Success(copy(game = result.data))
            is Result.Failure -> Result.Failure(result.error.toTableProblem())
        }
    }

    override fun deal(event: GameEvent.Deal): Match = copy(game = game.deal(event.deck).orFail())

    override fun withdraw(seat: Int): Match = copy(withdrawn = TrucoPlayer.entries[seat])

    override fun easyMove(
        seat: Int,
        random: Random,
    ): GameMove = game.viewFor(TrucoPlayer.entries[seat]).chooseMove(TrucoLevel.EASY, random).toGameMove()
}

internal data class ChinchonMatch(
    val game: ChinchonGame,
) : Match {
    override val turn: Int? get() = game.turn?.ordinal

    override val winner: Int? get() = game.winner?.ordinal

    /** Si se pasaron todos a la vez, quien ganó también se pasó. */
    override fun isIn(seat: Int): Boolean {
        val player = ChinchonPlayer.entries[seat]
        return player in game.hand.players &&
            (game.scores.getValue(player) <= game.rules.target || game.winner == player)
    }

    override fun play(
        seat: Int,
        move: GameMove,
    ): Result<Match, TableProblem> {
        val chinchonMove = move.toChinchonMove() ?: return Result.Failure(TableProblem.ILLEGAL_MOVE)
        return when (val result = game.play(ChinchonPlayer.entries[seat], chinchonMove)) {
            is Result.Success -> Result.Success(ChinchonMatch(result.data))
            is Result.Failure -> Result.Failure(result.error.toTableProblem())
        }
    }

    override fun deal(event: GameEvent.Deal): Match =
        ChinchonMatch(game.deal(event.deck, event.reshuffleOrder).orFail())

    override fun withdraw(seat: Int): Match = ChinchonMatch(game.withdraw(ChinchonPlayer.entries[seat]))

    override fun easyMove(
        seat: Int,
        random: Random,
    ): GameMove =
        game
            .viewFor(ChinchonPlayer.entries[seat])
            .chooseMove(ChinchonLevel.EASY, pileMoves = emptyList())
            .toGameMove()
}

/** Para lo que ya se comprobó que vale. */
internal fun <T> Result<T, *>.orFail(): T =
    when (this) {
        is Result.Success -> data
        is Result.Failure -> error("Unexpected $error")
    }

/** La partida después de [event], que ya se comprobó que vale. */
internal fun Match?.after(
    event: GameEvent,
    settings: TableSettings,
    seatCount: Int,
): Match =
    when (event) {
        is GameEvent.Deal -> this?.deal(event) ?: Match.start(settings, seatCount, event)
        is GameEvent.Move -> checkNotNull(this).play(event.seat, event.move).orFail()
        is GameEvent.Withdrawal -> checkNotNull(this).withdraw(event.seat)
    }

private fun TrucoError.toTableProblem(): TableProblem =
    when (this) {
        TrucoError.MATCH_OVER -> TableProblem.GAME_OVER
        TrucoError.HAND_OVER, TrucoError.HAND_IN_PROGRESS -> TableProblem.HAND_OVER
        TrucoError.NOT_YOUR_TURN -> TableProblem.NOT_YOUR_TURN
        TrucoError.ILLEGAL_MOVE -> TableProblem.ILLEGAL_MOVE
    }

private fun ChinchonError.toTableProblem(): TableProblem =
    when (this) {
        ChinchonError.MATCH_OVER -> TableProblem.GAME_OVER
        ChinchonError.HAND_OVER, ChinchonError.HAND_IN_PROGRESS -> TableProblem.HAND_OVER
        ChinchonError.NOT_YOUR_TURN -> TableProblem.NOT_YOUR_TURN
        ChinchonError.ILLEGAL_MOVE -> TableProblem.ILLEGAL_MOVE
    }

private val CallMoves: Map<MoveKind, TrucoMove> =
    mapOf(
        MoveKind.TRUCO to TrucoMove.CallTruco(TrucoCall.TRUCO),
        MoveKind.RETRUCO to TrucoMove.CallTruco(TrucoCall.RETRUCO),
        MoveKind.VALE_CUATRO to TrucoMove.CallTruco(TrucoCall.VALE_CUATRO),
        MoveKind.ENVIDO to TrucoMove.CallEnvido(EnvidoCall.ENVIDO),
        MoveKind.REAL_ENVIDO to TrucoMove.CallEnvido(EnvidoCall.REAL_ENVIDO),
        MoveKind.FALTA_ENVIDO to TrucoMove.CallEnvido(EnvidoCall.FALTA_ENVIDO),
        MoveKind.FLOR to TrucoMove.CallFlor(FlorCall.FLOR),
        MoveKind.CONTRAFLOR to TrucoMove.CallFlor(FlorCall.CONTRAFLOR),
        MoveKind.CONTRAFLOR_AL_RESTO to TrucoMove.CallFlor(FlorCall.CONTRAFLOR_AL_RESTO),
        MoveKind.ACCEPT to TrucoMove.Accept,
        MoveKind.DECLINE to TrucoMove.Decline,
        MoveKind.FOLD to TrucoMove.Fold,
    )
private val CallKinds = CallMoves.entries.associate { (kind, move) -> move to kind }

/** `null` si no es una jugada de truco o trae algo que no lleva. */
private fun GameMove.toTrucoMove(): TrucoMove? {
    val move = if (kind == MoveKind.PLAY_CARD) card?.let(TrucoMove::PlayCard) else CallMoves[kind]
    return move?.takeIf { it.toGameMove() == this }
}

/** `null` si no es una jugada de chinchón o trae algo que no lleva. */
private fun GameMove.toChinchonMove(): ChinchonMove? {
    val move =
        when (kind) {
            MoveKind.DRAW_FROM_STOCK -> ChinchonMove.DrawFromStock
            MoveKind.DRAW_FROM_PILE -> ChinchonMove.DrawFromPile
            MoveKind.DISCARD -> card?.let(ChinchonMove::Discard)
            MoveKind.CUT -> card?.let(ChinchonMove::Cut)
            else -> null
        }
    return move?.takeIf { it.toGameMove() == this }
}

internal fun TrucoMove.toGameMove(): GameMove =
    if (this is TrucoMove.PlayCard) GameMove(MoveKind.PLAY_CARD, card) else GameMove(CallKinds.getValue(this))

internal fun ChinchonMove.toGameMove(): GameMove =
    when (this) {
        ChinchonMove.DrawFromStock -> GameMove(MoveKind.DRAW_FROM_STOCK)
        ChinchonMove.DrawFromPile -> GameMove(MoveKind.DRAW_FROM_PILE)
        is ChinchonMove.Discard -> GameMove(MoveKind.DISCARD, card)
        is ChinchonMove.Cut -> GameMove(MoveKind.CUT, card)
    }

/** Un reparto. Con cartas mezcladas por un [random] común, las que se ven permitirían deducir el resto. */
internal fun GameTable.newDeal(random: SecureRandom): GameEvent.Deal {
    val deck =
        when (settings.game) {
            GameKind.TRUCO -> Deck.FORTY

            GameKind.CHINCHON -> ChinchonRules(settings.seatCount, settings.target, settings.withJokers).deck

            GameKind.BOCHAS -> return GameEvent.Deal(
                bochas =
                    (match as BochasMatch?)?.nextStart() ?: BochasMatch.FirstStart,
            )
        }
    return GameEvent.Deal(deck.shuffled(random.asKotlinRandom()), deck.shuffled(random.asKotlinRandom()))
}
