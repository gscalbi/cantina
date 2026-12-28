package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.feature.games.domain.Suit.CLUBS
import ar.com.cfbc.cantina.feature.games.domain.Suit.COINS
import ar.com.cfbc.cantina.feature.games.domain.Suit.CUPS
import ar.com.cfbc.cantina.feature.games.domain.Suit.SWORDS
import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.random.Random
import kotlin.test.Test

class ChinchonLayoutTest {
    @Test
    fun `runs and groups are melds with at most one joker`() {
        val melds =
            listOf(
                run(COINS, 1, 2, 3),
                run(COINS, 7, 8, 9, 10),
                run(COINS, 10, 11, 12),
                run(COINS, 4, 6) + joker,
                run(COINS, 11, 12) + joker,
                run(COINS, 1, 2) + joker,
                group(4, CUPS, CLUBS, COINS),
                group(4, CUPS, CLUBS, COINS, SWORDS),
                group(4, CUPS, CLUBS) + joker,
                group(4, CUPS, CLUBS, COINS) + joker,
            )
        val others =
            listOf(
                run(COINS, 11, 12, 1),
                run(COINS, 12, 1) + joker,
                run(COINS, 1, 3, 4),
                run(COINS, 4, 7) + joker,
                run(COINS, 4, 6, 8) + joker,
                run(COINS, 4, 5),
                run(COINS, 4, 5) + (6 of CUPS),
                group(4, CUPS, CLUBS),
                group(4, CUPS, CLUBS) + joker + otherJoker,
                group(4, CUPS, CLUBS, COINS, SWORDS) + joker,
                run(COINS, *(1..12).toList().toIntArray()) + joker,
            )

        assertThat(melds.filterNot { ChinchonLayout.isMeld(it) }).isEmpty()
        assertThat(others.filter { ChinchonLayout.isMeld(it) }).isEmpty()
    }

    @Test
    fun `a card that fits two melds goes where fewer points are left`() {
        // Con el 7 de oro en la escalera quedarían sueltos los otros dos 7.
        val group = ChinchonLayout.bestOf(run(COINS, 5, 6, 7) + group(7, CUPS, CLUBS) + run(SWORDS, 1, 12))
        assertThat(group.melds).isEqualTo(listOf(group(7, COINS, CUPS, CLUBS)))
        assertThat(group.points).isEqualTo(5 + 6 + 1 + 12)

        val run = ChinchonLayout.bestOf(run(COINS, 5, 6, 7) + group(5, CUPS, CLUBS) + run(SWORDS, 1, 12))
        assertThat(run.melds).isEqualTo(listOf(run(COINS, 5, 6, 7)))
        assertThat(run.points).isEqualTo(5 + 5 + 1 + 12)
    }

    @Test
    fun `the joker goes to the meld that saves more points`() {
        val hand = run(COINS, 1, 2) + group(12, CUPS, CLUBS) + joker + run(SWORDS, 4, 8)
        assertThat(ChinchonLayout.bestOf(hand).melds.single()).containsExactlyInAnyOrder(12 of CUPS, 12 of CLUBS, joker)

        val alone = ChinchonLayout.bestOf(run(COINS, 1, 4, 8) + run(CUPS, 2, 6, 11) + joker)
        assertThat(alone.melds).isEmpty()
        assertThat(alone.points).isEqualTo(1 + 4 + 8 + 2 + 6 + 11 + 20)

        val both = ChinchonLayout.bestOf(run(COINS, 1, 2) + joker + group(12, CUPS, CLUBS) + otherJoker + (5 of SWORDS))
        assertThat(both.loose).isEqualTo(listOf<Card>(5 of SWORDS))
    }

    @Test
    fun `seven in a row are a single meld`() {
        assertThat(ChinchonLayout.bestOf(run(CUPS, 5, 6, 7, 8, 9, 10, 11)).melds.size).isEqualTo(1)
    }

    /** La mitad de las manos salen de un mazo corto, para que haya muchas maneras de ligar. */
    @Test
    fun `no other split leaves fewer points`() {
        val shortDeck = Deck.FIFTY.cards.filter { it is Card.Joker || (it is Card.Numbered && it.number <= 5) }
        val random = Random(1)

        repeat(HANDS) { index ->
            val hand = (if (index % 2 == 0) shortDeck else Deck.FIFTY.cards).shuffled(random).take(7)
            val layout = ChinchonLayout.bestOf(hand)

            assertThat(layout.points, hand.toString()).isEqualTo(BruteForce(hand).lowestPoints())
            assertThat(layout.melds.flatten() + layout.loose).containsExactlyInAnyOrder(*hand.toTypedArray())
            assertThat(layout.melds.filterNot { it.isMeldBySubstitution() }).isEmpty()
        }
    }

    /** Pone cada carta en un juego, en el otro o suelta, y al final mira si los dos juegos valen. */
    private class BruteForce(
        cards: List<Card>,
    ) {
        private val hand = cards.sortedByDescending { it.chinchonPoints }
        private var lowest = hand.sumOf { it.chinchonPoints }

        fun lowestPoints(): Int {
            place(index = 0, first = emptyList(), second = emptyList(), points = 0)
            return lowest
        }

        private fun place(
            index: Int,
            first: List<Card>,
            second: List<Card>,
            points: Int,
        ) {
            if (points >= lowest) return
            if (index < hand.size) {
                val card = hand[index]
                place(index + 1, first + card, second, points)
                place(index + 1, first, second + card, points)
                place(index + 1, first, second, points + card.chinchonPoints)
            } else if (listOf(first, second).all { it.isEmpty() || it.isMeldBySubstitution() }) {
                lowest = points
            }
        }
    }

    private companion object {
        const val HANDS = 5_000

        val joker = Card.Joker(1)
        val otherJoker = Card.Joker(2)

        infix fun Int.of(suit: Suit) = Card.Numbered(this, suit)

        fun run(
            suit: Suit,
            vararg numbers: Int,
        ): List<Card> = numbers.map { it of suit }

        fun group(
            number: Int,
            vararg suits: Suit,
        ): List<Card> = suits.map { number of it }

        /** Escrita distinto que la del motor a propósito: prueba el comodín como cada una de las cartas que faltan. */
        fun List<Card>.isMeldBySubstitution(): Boolean {
            val numbered = filterIsInstance<Card.Numbered>()
            return when {
                size < 3 -> {
                    false
                }

                size == numbered.size -> {
                    isMeldWithoutJoker()
                }

                size == numbered.size + 1 -> {
                    Deck.FORTY_EIGHT.cards.any {
                        it !in this &&
                            (numbered + it).isMeldWithoutJoker()
                    }
                }

                else -> {
                    false
                }
            }
        }

        fun List<Card>.isMeldWithoutJoker(): Boolean {
            val cards = filterIsInstance<Card.Numbered>().sortedBy { it.number }
            val isGroup = cards.all { it.number == cards.first().number }
            val isRun =
                cards.zipWithNext().all { (low, high) ->
                    low.suit == high.suit && low.number + 1 == high.number
                }
            return cards.size >= 3 && (isGroup || isRun)
        }
    }
}
