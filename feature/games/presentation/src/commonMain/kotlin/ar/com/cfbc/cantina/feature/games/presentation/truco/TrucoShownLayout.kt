package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardPose

/**
 * Las cartas al terminar la mano en una mesa de [width] × [height]: arriba las del rival y abajo las propias, en el
 * orden en que se jugaron. Los nombres van arriba y abajo o, si así las cartas quedarían chicas, a la izquierda.
 */
internal class TrucoShownLayout(
    private val width: Dp,
    private val height: Dp,
    isLargeText: Boolean,
) {
    private val nameRow = if (isLargeText) LargeNameRow else NameRow
    private val stackedWidth =
        minOf(MaxWidth, width * WIDTH, (height - nameRow * 2 - if (isLargeText) LargeRoom else Room) / ROWS)

    val hasNamesBeside: Boolean = stackedWidth < ComfortableWidth
    val nameWidth: Dp = if (isLargeText) LargeNameWidth else NameWidth

    private val left = if (hasNamesBeside) Side + nameWidth else 0.dp
    private val cardWidth =
        if (hasNamesBeside) {
            minOf(
                MaxWidth,
                (width - left - Side - Gap * COUNT) / COUNT,
                (height - RowGap * COUNT) / 2 / CARD_HEIGHT,
            ).coerceAtLeast(MinWidth)
        } else {
            stackedWidth
        }

    fun card(
        index: Int,
        isMine: Boolean,
    ): CardPose {
        val fromTop =
            if (hasNamesBeside) height / QUARTERS else nameRow + (height - nameRow * 2) / QUARTERS
        return CardPose(
            center =
                DpOffset(
                    left + (width - left) / 2 + (cardWidth + Gap) * (index - 1),
                    if (isMine) height - fromTop else fromTop,
                ),
            width = cardWidth,
        )
    }

    companion object {
        /** Con esto las cartas entran, legibles, al lado de los nombres. */
        val MinHeight = 168.dp

        private const val COUNT = 3
        private const val QUARTERS = 4
        private const val CARD_HEIGHT = 1.54f
        private const val WIDTH = 0.27f
        private const val ROWS = 3.2f
        private val MaxWidth = 100.dp
        private val ComfortableWidth = 56.dp
        private val MinWidth = 24.dp
        private val Gap = 12.dp
        private val RowGap = 14.dp
        private val Side = 12.dp
        private val Room = 44.dp
        private val NameRow = 58.dp
        private val NameWidth = 104.dp
        private val LargeRoom = 30.dp
        private val LargeNameRow = 52.dp
        private val LargeNameWidth = 148.dp
    }
}
