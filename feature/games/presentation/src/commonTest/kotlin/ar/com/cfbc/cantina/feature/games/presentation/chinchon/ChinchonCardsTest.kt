package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.Suit
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test

class ChinchonCardsTest {
    private val joker = Card.Joker(1)

    @Test
    fun `sorting puts the melds first and loose cards by suit`() {
        val hand = listOf(coins(9), cups(2), coins(4), cups(11), coins(6), coins(5), cups(1))

        assertThat(hand.sortedByMelds())
            .containsExactly(coins(4), coins(5), coins(6), cups(1), cups(2), cups(11), coins(9))
    }

    @Test
    fun `the joker goes where the missing card would be`() {
        assertThat(listOf(joker, coins(6), coins(4)).inMeldOrder()).containsExactly(coins(4), joker, coins(6))
        assertThat(listOf(joker, coins(4), coins(5)).inMeldOrder()).containsExactly(coins(4), coins(5), joker)
        assertThat(listOf(coins(12), joker, coins(11)).inMeldOrder()).containsExactly(joker, coins(11), coins(12))
        assertThat(listOf(joker, coins(12), cups(12)).inMeldOrder()).containsExactly(cups(12), coins(12), joker)
    }

    @Test
    fun `a line joins the cards of a meld only while they are together`() {
        val run = listOf(coins(4), coins(5), coins(6))
        val aces = listOf(coins(1), cups(1), Card.Numbered(1, Suit.CLUBS))
        val hand = listOf(coins(4), coins(5), cups(9), coins(6)) + aces

        assertThat(meldRuns(hand, listOf(run, aces))).containsExactly(0..1, 3..3, 4..6)
    }

    private fun coins(number: Int) = Card.Numbered(number, Suit.COINS)

    private fun cups(number: Int) = Card.Numbered(number, Suit.CUPS)
}
