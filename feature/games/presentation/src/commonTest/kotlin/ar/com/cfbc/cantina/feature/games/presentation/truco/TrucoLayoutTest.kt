package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardPose
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.Suit
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** El globo del rival, sin su nombre ni la franja de los puntos. */
private val SpeechBottom = 86.dp

class TrucoLayoutTest {
    private val cards = listOf(4, 5, 6).map { Card.Numbered(it, Suit.CUPS) }

    /** Con cada cantidad de vueltas completas, le toca a quien usa la app: abre la que sigue o contesta. */
    private val everyMoment =
        (0..3).flatMap { full ->
            val tricks = cards.take(full).map { TrucoTrickUi(rival = it, mine = it) }
            val answering = cards.drop(full).take(1).map { TrucoTrickUi(rival = it) }
            listOf(tricks, tricks + answering).map { TrucoCardsUi(tricks = it, mine = cards.drop(full)) }
        }

    @Test
    fun whilePlayingNoCardIsCoveredAndMineCanBeTouched() {
        for (isLargeText in listOf(false, true)) {
            val lowest = TrucoState().minTableHeight(isLargeText)
            for (width in listOf(320.dp, 360.dp, 411.dp)) {
                for (height in listOf(lowest, 297.dp, 388.dp, 571.dp)) {
                    everyMoment.forEach { assertCardsAreClear(width, height, isLargeText, it) }
                }
            }
        }
    }

    private fun assertCardsAreClear(
        width: Dp,
        height: Dp,
        isLargeText: Boolean,
        cards: TrucoCardsUi,
    ) {
        val layout = TrucoLayout(width, height, isLargeText, cards)
        val hand = cards.mine.indices.map(layout::hand)
        val table = layout.played(cards)
        val case = "$width x $height, $isLargeText: ${cards.tricks}"

        assertTrue(hand.all { it.width >= 49.dp }, case)
        assertTrue((hand + table).all { it.top >= SpeechBottom && it.isInside(width) }, case)
        for ((index, card) in table.withIndex()) {
            assertTrue((table.drop(index + 1) + hand).none { it.covers(card) }, case)
        }
    }

    @Test
    fun atTheEndOfTheHandCardsAreVisibleOnTheLowestTable() {
        for (height in listOf(90.dp, 125.dp, 151.dp, 168.dp)) {
            for (isLargeText in listOf(false, true)) {
                val layout = TrucoShownLayout(320.dp, height, isLargeText)
                val rival = List(3) { layout.card(it, isMine = false) }
                val mine = List(3) { layout.card(it, isMine = true) }

                assertTrue((rival + mine).all { it.width >= 24.dp && it.isInside(320.dp) }, "$height $isLargeText")
                assertTrue(rival.first().bottom < mine.first().top, "$height $isLargeText")
            }
        }
    }

    private val CardPose.top get() = center.y - height / 2
    private val CardPose.bottom get() = center.y + height / 2

    private fun TrucoLayout.played(cards: TrucoCardsUi) =
        cards.tricks.flatMapIndexed { index, trick ->
            listOfNotNull(trick.rival?.let { played(index, false) }, trick.mine?.let { played(index, true) })
        }

    private fun CardPose.covers(other: CardPose) =
        abs((center.x - other.center.x).value) < (width + other.width).value / 2 &&
            abs((center.y - other.center.y).value) < (height + other.height).value / 2

    private fun CardPose.isInside(tableWidth: Dp) = center.x - width / 2 >= 0.dp && center.x + width / 2 <= tableWidth
}
