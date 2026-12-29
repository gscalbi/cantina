package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardPose
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val Finger = 48.dp

class ChinchonTableLayoutTest {
    @Test
    fun everyCardCanBeSeenAndTouched() {
        for (isLargeText in listOf(false, true)) {
            val lowest = ChinchonTableLayout.minHeight(isLargeText)
            for (width in listOf(320.dp, 360.dp, 380.dp, 411.dp, 445.dp)) {
                for (height in listOf(200.dp, lowest, 300.dp, 388.dp, 480.dp, 571.dp, 640.dp)) {
                    for (rivals in 1..3) {
                        val layout = ChinchonTableLayout(width, height, isLargeText, rivals)
                        layout.assertIsClear(width, height, isLargeText, "$width x $height, $isLargeText, $rivals")
                    }
                }
            }
        }
    }

    private fun ChinchonTableLayout.assertIsClear(
        width: Dp,
        height: Dp,
        isLargeText: Boolean,
        case: String,
    ) {
        val hand = List(HAND_SIZE) { hand(it) }
        val drawn = hand(HAND_SIZE)
        val piles = listOf(stock(), pile(0))
        val all = hand + drawn + piles

        val top = if (hasSeats) 0.dp else stripHeight
        assertTrue(all.all { it.left >= 0.dp && it.right <= width && it.bottom <= height && it.top >= top }, case)
        assertTrue(all.all { it.width >= Finger }, case)
        // De cada una queda a la vista lugar para un dedo: a la izquierda en una fila y arriba en dos.
        if (hasTwoRows) {
            // Con menos alto que el pedido se ven al menos el número y el palo.
            val shown = if (height < ChinchonTableLayout.minHeight(isLargeText)) 30.dp else Finger - 0.5.dp
            assertTrue((0..3).all { hand[4].top - hand[it].top >= shown }, case)
            assertTrue((0..2).all { hand[it].right <= hand[it + 1].left }, case)
        } else {
            assertTrue(hand.zipWithNext().all { (card, next) -> next.left - card.left >= Finger - 0.1.dp }, case)
        }
        assertTrue(piles.none { pile -> (hand + drawn).any { it.covers(pile) } }, case)
        assertTrue(!piles.first().covers(piles.last()), case)
        if (!hasTwoRows) assertTrue(hand.none { it.covers(drawn) }, case)
    }

    @Test
    fun aCardDroppedOnAnotherTakesItsPlace() {
        for (width in listOf(320.dp, 411.dp)) {
            val layout = ChinchonTableLayout(width, 571.dp, isLargeText = false, rivalCount = 3)
            for (index in 0 until HAND_SIZE) assertEquals(index, layout.slotAt(layout.hand(index).center))
        }
    }

    private val CardPose.left get() = center.x - width / 2
    private val CardPose.right get() = center.x + width / 2
    private val CardPose.top get() = center.y - height / 2
    private val CardPose.bottom get() = center.y + height / 2

    private fun CardPose.covers(other: CardPose) =
        abs((center.x - other.center.x).value) < (width + other.width).value / 2 &&
            abs((center.y - other.center.y).value) < (height + other.height).value / 2
}
