package ar.com.cfbc.cantina.feature.games.domain

/**
 * Qué le espera a una mano según la carta que robe. Da lo mismo que probar cada una con [ChinchonLayout], pero la
 * máquina lo pregunta cientos de veces por jugada: por eso las cartas son bits y los juegos ya están armados.
 */
internal class ChinchonOutlook(
    cards: Collection<Card>,
) {
    private val hand = cards.toBits()
    private val ownMelds = allMelds.filter { it and hand.inv() == 0L }

    /** Los juegos a los que les falta una sola carta, según cuál. */
    private val almostMelds = allMelds.filter { (it and hand.inv()).countOneBits() == 1 }.groupBy { it and hand.inv() }

    /** Las sueltas de cada manera de armar hasta dos juegos. */
    private val looseCards =
        listOf(hand) + ownMelds.map { hand - it } +
            ownMelds.flatMap { first -> ownMelds.filter { it and first == 0L }.map { hand - first - it } }

    /** Los puntos sueltos que quedan al robar [card] y tirar la más alta de las que no ligan. */
    fun pointsAfterDrawing(card: Card): Int {
        val bit = card.bit
        val withoutLinking = looseCards.map { it + bit }
        val linking =
            almostMelds[bit].orEmpty().flatMap { meld ->
                val rest = hand + bit - meld
                listOf(rest) + ownMelds.filter { it and meld == 0L }.map { rest - it }
            }
        return (withoutLinking + linking).minOf(::pointsWithoutHighest)
    }

    companion object {
        private const val MIN_MELD_SIZE = 3

        /** Siete cartas en la mano y la que se roba. */
        private const val MAX_RUN_SIZE = 8

        private val deck = Deck.FIFTY.cards
        private val bits = deck.withIndex().associate { (index, card) -> card to (1L shl index) }
        private val points = deck.map { it.chinchonPoints }
        private val jokers = deck.filterIsInstance<Card.Joker>()

        /** Todos los juegos que entran en una mano. */
        private val allMelds: List<Long> =
            (groups() + runs()).flatMap { meld -> listOf(meld) + withJoker(meld) }.map { it.toBits() }.distinct()

        /** Los juegos de tres que [card] arma con otras dos: esas dos, para cada uno. */
        fun pairsLinkingWith(card: Card): List<List<Card>> = pairsByCard.getValue(card)

        private val pairsByCard: Map<Card, List<List<Card>>> =
            allMelds.filter { it.countOneBits() == MIN_MELD_SIZE }.map { it.toCards() }.let { melds ->
                deck.associateWith { card -> melds.filter { card in it }.map { it - card } }
            }

        private fun groups(): List<List<Card>> =
            deck.filterIsInstance<Card.Numbered>().groupBy { it.number }.values.flatMap { all ->
                listOf(all) + all.map { all - it }
            }

        private fun runs(): List<List<Card>> =
            deck.filterIsInstance<Card.Numbered>().groupBy { it.suit }.values.flatMap { suit ->
                (MIN_MELD_SIZE..MAX_RUN_SIZE).flatMap { suit.windowed(it) }
            }

        private fun withJoker(meld: List<Card>): List<List<Card>> =
            meld.flatMap { replaced -> jokers.map { meld - replaced + it } }

        private val Card.bit: Long get() = bits.getValue(this)

        private fun Collection<Card>.toBits(): Long = sumOf { it.bit }

        private fun Long.toCards(): List<Card> = deck.filter { it.bit and this != 0L }

        /** El comodín no se puede tirar. */
        private fun pointsWithoutHighest(loose: Long): Int {
            var sum = 0
            var highest = 0
            var rest = loose
            while (rest != 0L) {
                val index = rest.countTrailingZeroBits()
                sum += points[index]
                if (deck[index] is Card.Numbered) highest = maxOf(highest, points[index])
                rest = rest and (rest - 1)
            }
            return sum - highest
        }
    }
}
