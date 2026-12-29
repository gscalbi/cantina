package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result

/** Quien pasa de [target] puntos queda afuera. */
data class ChinchonRules(
    val playerCount: Int,
    val target: Int = LONG,
    val withJokers: Boolean = true,
) {
    init {
        require(playerCount in 2..ChinchonPlayer.entries.size) { "El chinchón es de 2 a 4" }
        require(target == SHORT || target == LONG) { "El chinchón es a $SHORT o a $LONG" }
    }

    /** El que se mezcla para repartir. */
    val deck: Deck get() = if (withJokers) Deck.FIFTY else Deck.FORTY_EIGHT

    companion object {
        const val SHORT = 50
        const val LONG = 100

        /** Lo más que puede quedar suelto para cortar. */
        internal const val MAX_CUT_POINTS = 5
    }
}

/**
 * Un partido de chinchón. No cambia: cada jugada devuelve el partido siguiente. [scores] guarda también a los que ya
 * quedaron afuera.
 */
data class ChinchonGame(
    val rules: ChinchonRules,
    val scores: Map<ChinchonPlayer, Int>,
    val hand: ChinchonHand,
) {
    /** El último que queda. Si en una mano se pasaron todos, el de menos puntos; si empatan, quien cortó o la mano. */
    val winner: ChinchonPlayer?
        get() {
            val playersIn = playersIn()
            return if (playersIn.isEmpty()) winnerAmongAllOut() else playersIn.singleOrNull()
        }

    /** El único que puede jugar ahora; `null` si terminó la mano o el partido. */
    val turn: ChinchonPlayer? get() = hand.turn

    fun play(
        player: ChinchonPlayer,
        move: ChinchonMove,
    ): Result<ChinchonGame, ChinchonError> =
        when {
            winner != null -> Result.Failure(ChinchonError.MATCH_OVER)
            hand.result != null -> Result.Failure(ChinchonError.HAND_OVER)
            player != turn -> Result.Failure(ChinchonError.NOT_YOUR_TURN)
            move !in legalMoves(player) -> Result.Failure(ChinchonError.ILLEGAL_MOVE)
            else -> Result.Success(apply(player, move))
        }

    /**
     * Reparte la mano siguiente entre los que quedan. [deck] y [reshuffleOrder] son el mazo de [ChinchonRules.deck]
     * mezclado dos veces por separado: el segundo da el orden del pozo si hay que mezclarlo, y tampoco se muestra.
     */
    fun deal(
        deck: List<Card>,
        reshuffleOrder: List<Card>,
    ): Result<ChinchonGame, ChinchonError> =
        when {
            winner != null -> {
                Result.Failure(ChinchonError.MATCH_OVER)
            }

            hand.result == null -> {
                Result.Failure(ChinchonError.HAND_IN_PROGRESS)
            }

            else -> {
                val players = playersIn()
                Result.Success(copy(hand = rules.dealHand(players.drop(1) + players.first(), deck, reshuffleOrder)))
            }
        }

    /**
     * [player] se retira y queda afuera. Los demás siguen la mano sin sus cartas. No cambia nada si ya no jugaba o si
     * el partido terminó.
     */
    fun withdraw(player: ChinchonPlayer): ChinchonGame =
        if (winner != null || player !in playersIn()) this else copy(hand = hand.withoutPlayer(player))

    private fun apply(
        player: ChinchonPlayer,
        move: ChinchonMove,
    ): ChinchonGame =
        when (move) {
            ChinchonMove.DrawFromStock -> copy(hand = hand.drawFromStock(player))
            ChinchonMove.DrawFromPile -> copy(hand = hand.drawFromPile(player))
            is ChinchonMove.Discard -> discard(player, move.card)
            is ChinchonMove.Cut -> copy(hand = hand.without(player, move.card)).endHand(cutter = player)
        }

    /** Con el mazo terminado se mezcla el pozo; la segunda vez se cierra la mano. */
    private fun discard(
        player: ChinchonPlayer,
        card: Card,
    ): ChinchonGame {
        val next =
            hand
                .without(player, card)
                .copy(
                    pile = hand.pile + card,
                    turn = hand.playerAfter(player),
                    takenFromPile = null,
                    pileMoves = hand.pileMoves + ChinchonPileMove(player, card, isTaken = false),
                )
        return when {
            next.stock.isNotEmpty() -> copy(hand = next)
            next.reshuffleOrder != null -> copy(hand = next.reshuffled(next.reshuffleOrder))
            else -> copy(hand = next).endHand(cutter = null)
        }
    }

    private fun endHand(cutter: ChinchonPlayer?): ChinchonGame {
        val table = hand.table(cutter)
        val cutterMelds = table.melds.filter { it.owner == cutter }.map { it.cards.filterIsInstance<Card.Numbered>() }
        val isWinningChinchon = cutterMelds.any { it.size == ChinchonHand.SIZE }
        val points =
            hand.players.associateWith { player ->
                when {
                    player == cutter && table.loose.getValue(player).isEmpty() -> ALL_MELDED_POINTS
                    isWinningChinchon -> rules.target + 1 - scores.getValue(player)
                    else -> table.points(player)
                }
            }
        return copy(
            scores = scores.mapValues { (player, score) -> score + (points[player] ?: 0) },
            hand = hand.copy(turn = null, result = ChinchonHandResult(cutter, table.melds, table.loose, points)),
        )
    }

    /** Los que no se pasaron, empezando por la mano. */
    private fun playersIn(): List<ChinchonPlayer> = hand.players.filter { scores.getValue(it) <= rules.target }

    private fun winnerAmongAllOut(): ChinchonPlayer {
        val lowest = hand.players.minOf { scores.getValue(it) }
        val tied = hand.players.filter { scores.getValue(it) == lowest }
        return tied.find { it == hand.result?.cutter } ?: tied.first()
    }

    companion object {
        private const val ALL_MELDED_POINTS = -10

        /** Empieza un partido y reparte la primera mano. Los mazos son como en [deal]. */
        fun start(
            rules: ChinchonRules,
            mano: ChinchonPlayer,
            deck: List<Card>,
            reshuffleOrder: List<Card>,
        ): ChinchonGame {
            val players = ChinchonPlayer.entries.take(rules.playerCount)
            require(mano in players) { "La mano tiene que estar en la mesa" }
            val fromMano = players.dropWhile { it != mano } + players.takeWhile { it != mano }
            return ChinchonGame(
                rules = rules,
                scores = players.associateWith { 0 },
                hand = rules.dealHand(fromMano, deck, reshuffleOrder),
            )
        }

        /** De a una, empezando por la mano, y una vista para el pozo. */
        private fun ChinchonRules.dealHand(
            players: List<ChinchonPlayer>,
            deck: List<Card>,
            reshuffleOrder: List<Card>,
        ): ChinchonHand {
            val expected = this.deck.cards
            require(listOf(deck, reshuffleOrder).all { it.size == expected.size && it.containsAll(expected) }) {
                "El chinchón se reparte con el mazo de ${expected.size}"
            }
            val dealtCount = players.size * ChinchonHand.SIZE
            val rounds = deck.take(dealtCount).chunked(players.size)
            return ChinchonHand(
                players = players,
                cards = players.withIndex().associate { (seat, player) -> player to rounds.map { it[seat] } },
                stock = deck.drop(dealtCount + 1),
                pile = listOf(deck[dealtCount]),
                reshuffleOrder = reshuffleOrder,
                turn = players.first(),
            )
        }
    }
}
