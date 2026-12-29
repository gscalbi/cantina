package ar.com.cfbc.cantina.feature.games.domain

/**
 * Cómo terminó una mano. [cutter] es `null` si se cerró porque se acabó el mazo. [points] es lo que anota cada uno.
 */
data class ChinchonHandResult(
    val cutter: ChinchonPlayer?,
    val melds: List<ChinchonMeld>,
    val loose: Map<ChinchonPlayer, List<Card>>,
    val points: Map<ChinchonPlayer, Int>,
)

/** Lo que pasó con una carta del pozo a la vista de todos: [player] la tomó o, si no, la dejó ahí. */
data class ChinchonPileMove(
    val player: ChinchonPlayer,
    val card: Card,
    val isTaken: Boolean,
)

/**
 * Una mano, con las cartas de todos y el mazo: a cada jugador se le muestra solo su [ChinchonView]. [players] son los
 * que siguen en el partido, en orden de juego: el primero es la mano y el último, quien reparte.
 */
data class ChinchonHand(
    val players: List<ChinchonPlayer>,
    val cards: Map<ChinchonPlayer, List<Card>>,
    /** El mazo: se roba la primera. */
    val stock: List<Card>,
    /** El pozo: la última es la que está a la vista. */
    val pile: List<Card>,
    /** En qué orden quedan las cartas del pozo cuando se mezcla; `null` si ya se mezcló. */
    val reshuffleOrder: List<Card>?,
    /** Quién juega; `null` si la mano terminó. */
    val turn: ChinchonPlayer?,
    /** La que tomó del pozo quien está jugando: no la puede tirar en este turno. */
    val takenFromPile: Card? = null,
    /** Lo que pasó por el pozo, en orden. No va en la vista: acordarse es parte del juego. */
    val pileMoves: List<ChinchonPileMove> = emptyList(),
    val result: ChinchonHandResult? = null,
) {
    internal fun playerAfter(player: ChinchonPlayer): ChinchonPlayer =
        players[(players.indexOf(player) + 1) % players.size]

    internal fun hasDrawn(player: ChinchonPlayer): Boolean = cards.getValue(player).size > SIZE

    internal fun drawFromStock(player: ChinchonPlayer): ChinchonHand =
        copy(cards = cards + (player to cards.getValue(player) + stock.first()), stock = stock.drop(1))

    internal fun drawFromPile(player: ChinchonPlayer): ChinchonHand =
        copy(
            cards = cards + (player to cards.getValue(player) + pile.last()),
            pile = pile.dropLast(1),
            takenFromPile = pile.last(),
            pileMoves = pileMoves + ChinchonPileMove(player, pile.last(), isTaken = true),
        )

    internal fun without(
        player: ChinchonPlayer,
        card: Card,
    ): ChinchonHand = copy(cards = cards + (player to cards.getValue(player) - card))

    /** Sin [player]. Si ya había robado, esa carta vuelve a donde estaba y roba el siguiente. */
    internal fun withoutPlayer(player: ChinchonPlayer): ChinchonHand {
        val drawn = cards.getValue(player).last().takeIf { hasDrawn(player) }
        val next = if (turn == player) playerAfter(player) else turn
        return copy(
            players = players - player,
            cards = cards - player,
            stock = if (takenFromPile == null) listOfNotNull(drawn) + stock else stock,
            pile = if (takenFromPile != null) pile + listOfNotNull(drawn) else pile,
            turn = next.takeIf { players.size > 2 },
            takenFromPile = takenFromPile.takeIf { turn != player },
            pileMoves = pileMoves.filterNot { it.isTaken && it.player == player },
        )
    }

    /**
     * Mezcla el pozo y lo pone de mazo, dejando la última a la vista. Lo descartado puede volver a salir; de lo que
     * pasó por el pozo solo queda saber qué cartas tomó cada uno y todavía tiene.
     */
    internal fun reshuffled(order: List<Card>): ChinchonHand {
        val covered = pile.dropLast(1).toSet()
        return copy(
            stock = order.filter { it in covered },
            pile = pile.takeLast(1),
            reshuffleOrder = null,
            pileMoves = pileMoves.filter { it.isTaken && it.card in cards.getValue(it.player) },
        )
    }

    /** Lo que queda en la mesa. Si alguien cortó, los demás acomodan en orden desde el siguiente. */
    internal fun table(cutter: ChinchonPlayer?): ChinchonTable {
        val laidDown = ChinchonTable.of(cards)
        if (cutter == null) return laidDown
        return generateSequence(playerAfter(cutter)) { playerAfter(it) }
            .takeWhile { it != cutter }
            .fold(laidDown) { table, player -> table.layOff(player, cards.getValue(player)) }
    }

    internal companion object {
        const val SIZE = 7
    }
}
