package ar.com.cfbc.cantina.feature.games.domain

/** Una manera de separar una mano en juegos y cartas sueltas. */
data class ChinchonLayout(
    val melds: List<List<Card>>,
    val loose: List<Card>,
) {
    /** Los puntos sueltos. */
    val points: Int get() = loose.sumOf { it.chinchonPoints }

    companion object {
        internal const val JOKER_POINTS = 20
        private const val MIN_MELD_SIZE = 3
        private const val MAX_GROUP_SIZE = 4
        private const val MAX_RUN_SIZE = 12

        /** Con más cartas entrarían tres juegos, y [allOf] busca hasta dos. */
        private const val MAX_CARDS = 8

        /** La que deja menos puntos en una mano de hasta ocho cartas; si da igual, la de menos juegos y más largos. */
        fun bestOf(cards: List<Card>): ChinchonLayout = allOf(cards).first()

        /** Todas las maneras de separar [cards], de menos a más puntos sueltos. */
        internal fun allOf(cards: List<Card>): List<ChinchonLayout> {
            require(cards.size <= MAX_CARDS) { "Una mano tiene hasta $MAX_CARDS cartas" }
            val melds = meldsIn(cards)
            val pairs =
                melds.flatMapIndexed { index, first ->
                    melds.drop(index + 1).filter { it.intersect(first).isEmpty() }.map { listOf(first, it) }
                }
            return (listOf(emptyList<List<Card>>()) + melds.map { listOf(it) } + pairs)
                .map { ChinchonLayout(melds = it, loose = cards - it.flatten().toSet()) }
                .sortedWith(compareBy({ it.points }, { it.melds.size }))
        }

        /** Un juego tiene dos cartas con número o más, así que aparece una sola vez: por su palo o por su número. */
        private fun meldsIn(cards: List<Card>): List<List<Card>> {
            val numbered = cards.filterIsInstance<Card.Numbered>()
            val jokers = cards.filterIsInstance<Card.Joker>()
            return (numbered.groupBy { it.suit }.values + numbered.groupBy { it.number }.values)
                .flatMap { subsets(it + jokers) }
                .filter(::isMeld)
        }

        private fun subsets(cards: List<Card>): List<List<Card>> =
            cards.fold(listOf(emptyList())) { subsets, card -> subsets + subsets.map { it + card } }

        /** Tres o cuatro del mismo número, o tres o más seguidas del mismo palo, con un comodín donde haga falta. */
        internal fun isMeld(cards: List<Card>): Boolean {
            val numbered = cards.filterIsInstance<Card.Numbered>()
            val numbers = numbered.map { it.number }
            return when {
                cards.size < MIN_MELD_SIZE || cards.size - numbered.size > 1 -> false
                numbers.distinct().size == 1 -> cards.size <= MAX_GROUP_SIZE
                numbered.distinctBy { it.suit }.size > 1 -> false
                else -> cards.size <= MAX_RUN_SIZE && numbers.max() - numbers.min() < cards.size
            }
        }
    }
}

internal val Card.chinchonPoints: Int
    get() =
        when (this) {
            is Card.Numbered -> number
            is Card.Joker -> ChinchonLayout.JOKER_POINTS
        }
