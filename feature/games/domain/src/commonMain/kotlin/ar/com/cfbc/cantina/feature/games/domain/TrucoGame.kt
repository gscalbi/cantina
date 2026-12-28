package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result

/** [target] son los tantos del partido, 15 o 30: la primera mitad son las malas y la segunda, las buenas. */
data class TrucoRules(
    val target: Int = LONG,
    val withFlor: Boolean = false,
) {
    init {
        require(target == SHORT || target == LONG) { "El truco es a $SHORT o a $LONG" }
    }

    companion object {
        const val SHORT = 15
        const val LONG = 30
    }
}

/**
 * Un partido de truco mano a mano. No cambia: cada jugada devuelve el partido siguiente. No guarda el resto del mazo,
 * porque no se usa.
 */
data class TrucoGame(
    val rules: TrucoRules,
    val scores: Map<TrucoPlayer, Int>,
    val hand: TrucoHand,
) {
    val winner: TrucoPlayer? get() = TrucoPlayer.entries.find { scores.getValue(it) >= rules.target }

    /** El único que puede jugar o contestar ahora; `null` si terminó la mano o el partido. */
    val turn: TrucoPlayer? get() = if (winner == null) hand.turn else null

    fun play(
        player: TrucoPlayer,
        move: TrucoMove,
    ): Result<TrucoGame, TrucoError> =
        when {
            winner != null -> Result.Failure(TrucoError.MATCH_OVER)
            hand.result != null -> Result.Failure(TrucoError.HAND_OVER)
            player != turn -> Result.Failure(TrucoError.NOT_YOUR_TURN)
            move !in legalMoves(player) -> Result.Failure(TrucoError.ILLEGAL_MOVE)
            else -> Result.Success(apply(player, move))
        }

    /** Reparte la mano siguiente, con el otro jugador de mano. [deck] es [Deck.FORTY] ya mezclado. */
    fun deal(deck: List<Card>): Result<TrucoGame, TrucoError> =
        when {
            winner != null -> Result.Failure(TrucoError.MATCH_OVER)
            hand.result == null -> Result.Failure(TrucoError.HAND_IN_PROGRESS)
            else -> Result.Success(copy(hand = dealHand(hand.mano.rival, deck)))
        }

    private fun apply(
        player: TrucoPlayer,
        move: TrucoMove,
    ): TrucoGame =
        when (move) {
            is TrucoMove.PlayCard -> {
                playCard(TrucoPlay(player, move.card))
            }

            is TrucoMove.CallTruco -> {
                copy(hand = hand.copy(truco = TrucoBid(move.call, player)))
            }

            is TrucoMove.CallEnvido -> {
                val calls = hand.envido?.calls.orEmpty() + move.call
                copy(hand = hand.copy(envido = EnvidoBid(calls, player)))
            }

            is TrucoMove.CallFlor -> {
                callFlor(FlorBid(move.call, player))
            }

            TrucoMove.Accept -> {
                if (hand.isTantoPending) {
                    endTanto(acceptedTanto())
                } else {
                    copy(hand = hand.copy(truco = hand.truco?.copy(accepted = true)))
                }
            }

            TrucoMove.Decline -> {
                if (hand.isTantoPending) endTanto(declinedTanto(player)) else endHand(player.rival, hand.trucoPoints)
            }

            TrucoMove.Fold -> {
                fold(player)
            }
        }

    private fun playCard(play: TrucoPlay): TrucoGame {
        val next = copy(hand = hand.copy(plays = hand.plays + play))
        return next.hand.winnerByTricks()?.let { next.endHand(it, hand.trucoPoints) } ?: next
    }

    private fun callFlor(bid: FlorBid): TrucoGame {
        val next = copy(hand = hand.copy(flor = bid))
        val rivalHasFlor = TrucoTanto.isFlor(hand.dealt.getValue(bid.by.rival))
        return if (rivalHasFlor) next else next.endTanto(TantoResult(bid.by, bid.call.points))
    }

    /** Irse sin haber jugado ni oído un canto regala también el envido. Con un tanto sin contestar, no lo quiere. */
    private fun fold(player: TrucoPlayer): TrucoGame {
        val points = if (hand.hasCalls || hand.hasPlayed(player)) hand.trucoPoints else SILENT_FOLD_POINTS
        val next = if (hand.isTantoPending) endTanto(declinedTanto(player)) else this
        return if (next.winner == null) next.endHand(player.rival, points) else next
    }

    private fun endTanto(result: TantoResult): TrucoGame =
        copy(hand = hand.copy(tanto = result)).award(result.winner, result.points)

    private fun endHand(
        winner: TrucoPlayer,
        points: Int,
    ): TrucoGame = copy(hand = hand.copy(result = TrucoHandResult(winner, points))).award(winner, points)

    private fun award(
        player: TrucoPlayer,
        points: Int,
    ): TrucoGame = copy(scores = scores + (player to (scores.getValue(player) + points).coerceAtMost(rules.target)))

    companion object {
        private const val SILENT_FOLD_POINTS = 2

        /** Empieza un partido y reparte la primera mano. [deck] es [Deck.FORTY] ya mezclado. */
        fun start(
            rules: TrucoRules,
            mano: TrucoPlayer,
            deck: List<Card>,
        ): TrucoGame =
            TrucoGame(rules = rules, scores = TrucoPlayer.entries.associateWith { 0 }, hand = dealHand(mano, deck))

        private const val HAND_SIZE = 3

        /** De a una, empezando por la mano. */
        private fun dealHand(
            mano: TrucoPlayer,
            deck: List<Card>,
        ): TrucoHand {
            require(deck.size == Deck.FORTY.cards.size && deck.containsAll(Deck.FORTY.cards)) {
                "El truco se reparte con el mazo de 40"
            }
            val rounds = deck.filterIsInstance<Card.Numbered>().chunked(2).take(HAND_SIZE)
            return TrucoHand(
                mano = mano,
                dealt = mapOf(mano to rounds.map { it.first() }, mano.rival to rounds.map { it.last() }),
            )
        }
    }
}
