package ar.com.cfbc.cantina.feature.games.domain

/** Un juego sobre la mesa: las [cards] que bajó [owner] y las sueltas que le sumaron, con quién acomodó cada una. */
data class ChinchonMeld(
    val owner: ChinchonPlayer,
    val cards: List<Card>,
    val added: Map<Card.Numbered, ChinchonPlayer> = emptyMap(),
)

/** Las cartas a la vista cuando termina una mano. */
internal data class ChinchonTable(
    val melds: List<ChinchonMeld>,
    val loose: Map<ChinchonPlayer, List<Card>>,
) {
    fun points(player: ChinchonPlayer): Int = loose.getValue(player).sumOf { it.chinchonPoints }

    /**
     * El turno de [player] para acomodar. Elige a la vez cómo arma sus juegos y dónde pone las sueltas, porque a veces
     * conviene desarmar uno propio. No puede desarmar uno donde ya acomodó otro.
     */
    fun layOff(
        player: ChinchonPlayer,
        hand: List<Card>,
    ): ChinchonTable {
        val locked = melds.filter { it.owner == player && it.added.isNotEmpty() }
        return ChinchonLayout
            .allOf(hand)
            .filter { layout -> locked.all { it.cards in layout.melds } }
            .flatMap { withLayout(player, it).reachableBy(player) }
            .minBy { it.points(player) }
    }

    private fun withLayout(
        player: ChinchonPlayer,
        layout: ChinchonLayout,
    ): ChinchonTable {
        val (own, others) = melds.partition { it.owner == player }
        val ownMelds = layout.melds.map { cards -> own.find { it.cards == cards } ?: ChinchonMeld(player, cards) }
        return ChinchonTable(melds = others + ownMelds, loose = loose + (player to layout.loose))
    }

    /** Todas las mesas a las que llega [player] acomodando ninguna, una o más sueltas. */
    private fun reachableBy(player: ChinchonPlayer): List<ChinchonTable> =
        generateSequence(setOf(this)) { tables ->
            tables.flatMap { it.withOneMore(player) }.toSet().ifEmpty { null }
        }.flatten().toList()

    private fun withOneMore(player: ChinchonPlayer): List<ChinchonTable> =
        loose.getValue(player).filterIsInstance<Card.Numbered>().flatMap { card ->
            melds.filter { ChinchonLayout.isMeld(it.cards + it.added.keys + card) }.map { meld ->
                ChinchonTable(
                    melds = melds.map { if (it == meld) it.copy(added = it.added + (card to player)) else it },
                    loose = loose + (player to loose.getValue(player) - card),
                )
            }
        }

    companion object {
        /** Cada uno baja lo mejor de su mano, sin mirar los juegos ajenos. */
        fun of(hands: Map<ChinchonPlayer, List<Card>>): ChinchonTable {
            val layouts = hands.mapValues { (_, cards) -> ChinchonLayout.bestOf(cards) }
            return ChinchonTable(
                melds = layouts.flatMap { (player, layout) -> layout.melds.map { ChinchonMeld(player, it) } },
                loose = layouts.mapValues { (_, layout) -> layout.loose },
            )
        }
    }
}
