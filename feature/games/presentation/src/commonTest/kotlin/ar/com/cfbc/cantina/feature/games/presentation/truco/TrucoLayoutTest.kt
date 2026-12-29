package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardPose
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.Suit
import kotlin.test.Test
import kotlin.test.assertTrue

/** La franja de los puntos y el globo de un renglón, con letra grande. */
private val SpeechBottom = 122.dp

class TrucoLayoutTest {
    private val cards = listOf(4, 5, 6).map { Card.Numbered(it, Suit.CUPS) }

    @Test
    fun withLargeTextNoCardIsUnderWhatTheRivalSays() {
        for (width in listOf(320.dp, 360.dp, 411.dp)) {
            for (played in 0..2) {
                val tricks = cards.take(played).map { TrucoTrickUi(rival = it, mine = it) }
                val state =
                    TrucoState(
                        stage = TrucoStage.PLAYING,
                        cards = TrucoCardsUi(tricks = tricks, mine = cards.drop(played)),
                    )
                val layout = TrucoLayout(width, state.minTableHeight(isLargeText = true), isLargeText = true, state)
                val hand =
                    state.cards.mine.indices
                        .map(layout::hand)
                val table = tricks.indices.flatMap { listOf(layout.played(it, true), layout.played(it, false)) }

                assertTrue((hand + table).all { it.top >= SpeechBottom && it.isInside(width) }, "$width $played")
            }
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

    private fun CardPose.isInside(tableWidth: Dp) = center.x - width / 2 >= 0.dp && center.x + width / 2 <= tableWidth
}
