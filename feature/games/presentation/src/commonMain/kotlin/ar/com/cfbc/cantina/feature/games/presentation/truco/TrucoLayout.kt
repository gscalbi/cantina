package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardPose
import kotlin.math.abs

/** Medidas de `design/app/juegos.css`, salvo que las dos cartas de una vuelta no se tapan. */
private object TrucoLayoutSpec {
    const val HAND_WIDTH = 0.3f
    const val HAND_HEIGHT = 0.2f
    const val HAND_TILT = 6f
    const val PLAYED_SCALE = 0.6f
    const val PLAYED_TILT = 4f

    /** Entre la carta del rival y la propia, según su ancho: inclinadas, no llegan a tocarse. */
    const val PLAYED_GAP = 0.15f
    const val BACK_TILT = 8f
    const val CARD_HEIGHT = 1.54f
    const val TRICKS = 3
    val HandMaxWidth = 112.dp
    val HandGap = 3.dp
    val HandDrop = 5.dp
    val HandBottom = 14.dp

    /** Lo más chicas que las dibuja el diseño. Con menos lugar, van en fila. */
    val PlayedMinWidth = 35.dp
    val PlayedBottom = 10.dp
    val TrickGap = 9.dp
    val NarrowWidth = 365.dp

    /** Lo que ocupan arriba el nombre y el globo, o el globo solo. */
    val NameAndSpeech = 134.dp
    val Speech = 86.dp
    val PaperHeight = 147.dp
    val PaperRoom = 135.dp
}

/** Con letra grande o en una mesa baja, todas las cartas van en una fila, de borde a borde. */
private object TrucoRowSpec {
    const val PLAYED_SCALE = 0.75f

    /** En la última vuelta: cinco jugadas, una en la mano y lo que las separa. */
    const val MOST_PLAYED = 5
    val MostGaps = 24.dp

    /** Tres en la mano y una jugada, que es lo más ancho para la mano. */
    const val WIDEST_HAND = 3.75f
    val WidestHandGaps = 14.dp

    /** Un dedo, 48 dp, aunque la de al lado, inclinada, le pise el borde. */
    val MinWidth = 49.dp
    val LargeTextWidth = 62.dp
    val MaxWidth = 84.dp
    val Side = 8.dp
    val PairGap = 2.dp
    val TrickGap = 6.dp
    val BeforeHand = 8.dp
    val HandDrop = 2.dp
    val Bottom = 8.dp

    /** Los puntos, el globo de un renglón y el margen de abajo. */
    val Room = 126.dp
    val LargeTextRoom = 134.dp
}

/**
 * El alto que pide la mesa para que las cartas se puedan leer y tocar, hable o no el rival: así no se mueven de lugar.
 * Los botones se quedan con el resto y se desplazan.
 */
internal fun TrucoState.minTableHeight(isLargeText: Boolean): Dp =
    when {
        stage != TrucoStage.PLAYING -> TrucoShownLayout.MinHeight
        isLargeText -> TrucoRowSpec.LargeTextRoom + TrucoRowSpec.LargeTextWidth * TrucoLayoutSpec.CARD_HEIGHT
        else -> TrucoRowSpec.Room + TrucoRowSpec.MinWidth * TrucoLayoutSpec.CARD_HEIGHT
    }

/**
 * Dónde va cada carta en una mesa de [width] × [height] mientras se juega: las jugadas arriba de la mano o, si no
 * entran ahí, en su misma fila ([isRow]). Ninguna tapa a otra.
 */
internal class TrucoLayout(
    private val width: Dp,
    private val height: Dp,
    isLargeText: Boolean,
    private val cards: TrucoCardsUi,
) {
    private val isNarrow = width <= TrucoLayoutSpec.NarrowWidth
    private val stackedHand =
        minOf(
            TrucoLayoutSpec.HandMaxWidth,
            width * TrucoLayoutSpec.HAND_WIDTH,
            height * TrucoLayoutSpec.HAND_HEIGHT,
        )
    private val stackedBottom =
        height - TrucoLayoutSpec.HandBottom - stackedHand * TrucoLayoutSpec.CARD_HEIGHT - TrucoLayoutSpec.PlayedBottom
    private val stackedPlayed = minOf(stackedHand * TrucoLayoutSpec.PLAYED_SCALE, fittingPlayed())

    /** Los puntos van en una franja arriba y no en el papel, que le sacaría lugar a la fila. */
    val isRow: Boolean = isLargeText || stackedPlayed < TrucoLayoutSpec.PlayedMinWidth

    private val handWidth = if (isRow) rowHand(isLargeText) else stackedHand
    private val playedWidth = if (isRow) rowPlayed() else stackedPlayed
    private val handHeight = handWidth * TrucoLayoutSpec.CARD_HEIGHT
    private val playedHeight = playedWidth * TrucoLayoutSpec.CARD_HEIGHT
    private val handBottom = height - if (isRow) TrucoRowSpec.Bottom else TrucoLayoutSpec.HandBottom
    private val handTop = handBottom - handHeight
    private val playedBottom = if (isRow) handBottom else stackedBottom
    private val playedTop =
        if (isRow) handTop else playedBottom - playedHeight * 2 - playedWidth * TrucoLayoutSpec.PLAYED_GAP

    /** Desde abajo hasta donde empieza la mano: el globo propio va justo encima. */
    val handRoom: Dp = height - handTop

    /** Arriba del papel con los fósforos. */
    val paperTop: Dp = (height - 490.dp).coerceIn(44.dp, 84.dp)

    /** Si entran el nombre del rival y, debajo, su globo. Si no, mientras habla va solo el globo. */
    val fitsNameAndSpeech: Boolean =
        (if (cards.tricks.isEmpty()) handTop else playedTop) >= TrucoLayoutSpec.NameAndSpeech

    private val handRow = rowWidth(cards.mine.size, handWidth, TrucoLayoutSpec.HandGap)
    private val rowLeft = (width - playedEnd(cards.tricks.size) - handRow) / 2

    fun hand(index: Int): CardPose {
        val fromCenter = index - (cards.mine.size - 1) / 2f
        val center =
            if (isRow) rowLeft + playedEnd(cards.tricks.size) + handRow / 2 else besidePaper(handRow, handTop)
        val drop = if (isRow) TrucoRowSpec.HandDrop else TrucoLayoutSpec.HandDrop
        return CardPose(
            center =
                DpOffset(
                    center + (handWidth + TrucoLayoutSpec.HandGap) * fromCenter,
                    handTop + handHeight / 2 + drop * abs(fromCenter),
                ),
            width = handWidth,
            rotation = TrucoLayoutSpec.HAND_TILT * fromCenter,
        )
    }

    /** La del rival va más arriba que la propia; en la fila, además, a su izquierda. */
    fun played(
        trick: Int,
        isMine: Boolean,
    ): CardPose {
        val left =
            if (isRow) {
                val isSecond = isMine && cards.tricks[trick].rival != null
                rowLeft + playedEnd(trick) + if (isSecond) playedWidth + TrucoRowSpec.PairGap else 0.dp
            } else {
                val row = rowWidth(cards.tricks.size, playedWidth, TrucoLayoutSpec.TrickGap)
                besidePaper(row, playedTop) - row / 2 + (playedWidth + TrucoLayoutSpec.TrickGap) * trick
            }
        val tilt = if (isRow) 0f else TrucoLayoutSpec.PLAYED_TILT
        return CardPose(
            center =
                DpOffset(
                    left + playedWidth / 2,
                    if (isMine) playedBottom - playedHeight / 2 else playedTop + playedHeight / 2,
                ),
            width = playedWidth,
            rotation = if (isMine) tilt else -tilt,
        )
    }

    /** Las del rival, tapadas, asomando arriba. */
    fun back(index: Int): CardPose {
        val cardWidth = if (isNarrow) 44.dp else 56.dp
        val step = if (isNarrow) 18.dp else 24.dp
        val left = if (isNarrow) 138.dp else 154.dp
        return CardPose(
            center =
                DpOffset(
                    left + cardWidth / 2 + step * index,
                    cardWidth * TrucoLayoutSpec.CARD_HEIGHT / 2 - 50.dp,
                ),
            width = cardWidth,
            rotation = TrucoLayoutSpec.BACK_TILT * (index - (cards.rivalCount - 1) / 2f),
        )
    }

    /** El ancho con el que las tres vueltas entran entre el globo y la mano, al lado del papel. */
    private fun fittingPlayed(): Dp =
        minOf(
            (stackedBottom - TrucoLayoutSpec.Speech) / (TrucoLayoutSpec.CARD_HEIGHT * 2 + TrucoLayoutSpec.PLAYED_GAP),
            (width - TrucoLayoutSpec.PaperRoom) / TrucoLayoutSpec.TRICKS - TrucoLayoutSpec.TrickGap,
        )

    private fun rowHand(isLargeText: Boolean): Dp {
        val room = if (isLargeText) TrucoRowSpec.LargeTextRoom else TrucoRowSpec.Room
        return minOf(
            (height - room) / TrucoLayoutSpec.CARD_HEIGHT,
            (width - TrucoRowSpec.Side * 2 - TrucoRowSpec.WidestHandGaps) / TrucoRowSpec.WIDEST_HAND,
        ).coerceIn(TrucoRowSpec.MinWidth, TrucoRowSpec.MaxWidth)
    }

    /** No cambia durante la mano: es el que entra en la última vuelta. */
    private fun rowPlayed(): Dp =
        minOf(
            handWidth * TrucoRowSpec.PLAYED_SCALE,
            (width - TrucoRowSpec.Side * 2 - handWidth - TrucoRowSpec.MostGaps) / TrucoRowSpec.MOST_PLAYED,
        )

    /** Dónde terminan las primeras [count] vueltas de la fila, con el espacio que las separa de lo que sigue. */
    private fun playedEnd(count: Int): Dp {
        if (!isRow || count == 0) return 0.dp
        val played = cards.tricks.take(count).map { listOfNotNull(it.rival, it.mine).size }
        val tricks = played.map { rowWidth(it, playedWidth, TrucoRowSpec.PairGap) }.reduce(Dp::plus)
        val afterLast = if (count == cards.tricks.size) TrucoRowSpec.BeforeHand else TrucoRowSpec.TrickGap
        return tricks + TrucoRowSpec.TrickGap * (count - 1) + afterLast
    }

    /** El medio de una fila de ancho [row]: el de la mesa o, si llega al papel de los puntos, más a la izquierda. */
    private fun besidePaper(
        row: Dp,
        top: Dp,
    ): Dp {
        if (top > paperTop + TrucoLayoutSpec.PaperHeight) return width / 2
        return minOf(width / 2, width - TrucoLayoutSpec.PaperRoom - row / 2)
    }
}

private fun rowWidth(
    count: Int,
    cardWidth: Dp,
    gap: Dp,
): Dp = if (count == 0) 0.dp else cardWidth * count + gap * (count - 1)
