package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import kotlin.test.Test

class CardTableTest {
    private val dealer = CardPose(DpOffset(180.dp, 0.dp), 56.dp)
    private val hand = CardPose(DpOffset(100.dp, 300.dp), 100.dp)
    private val seven = TableCard("7-swords", CardFace.Numbered(7, CardSuit.Swords), hand)

    @Test
    fun `a new card leaves the dealer face down`() {
        val dealt = emptyList<CardSlot>().seat(listOf(seven), dealer).single()

        assertThat(dealt.shownPose).isEqualTo(dealer)
        assertThat(dealt.shownFace).isNull()
    }

    @Test
    fun `a card that changes place keeps its slot and starts from where it was`() {
        val slot = CardSlot(seven)
        val played = seven.copy(pose = dealer)

        val moved = listOf(slot).seat(listOf(played), dealer).single()

        assertThat(moved).isSameInstanceAs(slot)
        assertThat(moved.card).isEqualTo(played)
        assertThat(moved.shownPose).isEqualTo(hand)
    }

    @Test
    fun `a card dealt again while it was being gathered is a new one`() {
        val old = CardSlot(seven)
        val gathered = listOf(old).seat(emptyList(), dealer)

        val again = gathered.seat(listOf(seven), dealer)

        assertThat(again.map { it.card.key }).containsExactly("7-swords", "7-swords")
        assertThat(again.first()).isSameInstanceAs(old)
        assertThat(again.last()).isNotSameInstanceAs(old)
        assertThat(old.shownAlpha).isEqualTo(1f)
    }

    @Test
    fun `without motion a new card is already in place and a gathered one is gone`() {
        val gathered = seven.copy(key = "6-swords")

        val slot = listOf(CardSlot(gathered)).seat(listOf(seven), dealer = null).single()

        assertThat(slot.shownPose).isEqualTo(hand)
        assertThat(slot.shownFace).isEqualTo(seven.face)
    }
}
