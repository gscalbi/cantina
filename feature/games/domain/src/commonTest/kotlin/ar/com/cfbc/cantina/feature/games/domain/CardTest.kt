package ar.com.cfbc.cantina.feature.games.domain

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import kotlin.random.Random
import kotlin.test.Test

class CardTest {
    @Test
    fun `each deck has its cards and none repeated`() {
        assertThat(Deck.entries.map { it.cards.distinct().size }).isEqualTo(listOf(40, 48, 50))
        assertThat(Deck.FORTY.cards.filter { it is Card.Joker || (it is Card.Numbered && it.number in 8..9) })
            .isEqualTo(emptyList())
        assertThat(Deck.FORTY_EIGHT.cards.filterIsInstance<Card.Joker>()).isEqualTo(emptyList())
    }

    @Test
    fun `shuffling keeps every card and depends only on the random`() {
        val shuffled = Deck.FIFTY.shuffled(Random(1))

        assertThat(shuffled).containsExactlyInAnyOrder(*Deck.FIFTY.cards.toTypedArray())
        assertThat(shuffled).isEqualTo(Deck.FIFTY.shuffled(Random(1)))
        assertThat(shuffled).isNotEqualTo(Deck.FIFTY.shuffled(Random(2)))
    }
}
