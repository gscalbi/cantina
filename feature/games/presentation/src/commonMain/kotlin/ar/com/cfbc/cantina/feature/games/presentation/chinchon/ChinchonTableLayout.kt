package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardPose

/** Medidas de `design/app/juegos.css`. */
private object ChinchonLayoutSpec {
    const val CARD_HEIGHT = 1.54f
    const val HAND_TILT = 1.6f
    const val PILE_HEIGHT = 0.14f
    const val LARGE_TEXT_PILE_HEIGHT = 0.1f
    const val TOP_SEAT_TOP = 0.09f
    val RowMinWidth = 380.dp

    /** Un dedo. */
    val MinCard = 48.dp
    val PileMaxWidth = 76.dp
    val LargeTextPileMaxWidth = 64.dp
    val PileGap = 14.dp
    val DrawnMaxWidth = 76.dp
    val Lift = 16.dp

    /** Entre los montones y la mano, con el cartel de a quién le toca o sin él. */
    val SignRoom = 72.dp
    val SignGap = 20.dp
    val Gap = 14.dp

    /** Un nombre con sus puntos, con la letra apenas agrandada. */
    val LabelHeight = 64.dp
    val MyLabelRoom = 128.dp
    val StripHeight = 50.dp
    val LargeTextStripHeight = 84.dp

    /** Con letra grande y menos alto que este, la franja común no deja ver un dedo de cada carta. */
    val LargeTextStripMinTable = 220.dp
}

/** Las siete en una fila. */
private object OneRowSpec {
    val Side = 8.dp
    val Bottom = 26.dp
    val MaxCard = 82.dp

    /** Los márgenes y lo que se ve de las seis de atrás. */
    val OtherCards = 306.dp
}

/** Dos filas de cuatro: la recién robada va en el octavo lugar. */
private object TwoRowsSpec {
    const val PER_ROW = 4

    /** Lo que se ve de una carta de atrás, según su ancho: el número y el palo. */
    const val SHOWN_BEHIND = 0.64f
    val Gap = 2.dp
    val Bottom = 8.dp
    val MaxCard = 92.dp
    val Margins = 22.dp

    /** Entre la mano y los montones cuando van al lado, y hasta los bordes. */
    val BesideGap = 6.dp
}

/** Las cartas de los demás asoman por los bordes de la mesa. */
private object SeatSpec {
    const val SIDE_TOP = 0.26f
    const val TILT = 5f
    const val TURN = 90f
    val BackWidth = 46.dp

    /** Lo que se ve de cada carta detrás de la siguiente, en el borde de arriba y en los costados. */
    val TopStep = 18.dp
    val SideStep = 11.dp
    val TopCenter = 3.dp
    val SideCenter = 1.dp

    /** Del nombre de un rival al medio de sus cartas. */
    val AboveLabel = 44.dp

    /** Del otro lado del borde de arriba, donde no se ven. */
    val Hidden = (-80).dp
}

/** Dónde se sienta cada rival. Se juega hacia la derecha. */
internal enum class SeatSide { RIGHT, TOP, LEFT }

/**
 * Dónde va cada cosa en una mesa de [width] × [height]. Si no entran los nombres alrededor de la mesa van en una franja
 * arriba, y si tampoco entra el cartel de a quién le toca, no va. En una pantalla baja, los montones van al lado de la
 * mano.
 */
internal class ChinchonTableLayout(
    private val width: Dp,
    private val height: Dp,
    isLargeText: Boolean,
    rivalCount: Int,
) {
    /** Con letra grande, en una pantalla angosta o con el teléfono acostado, la mano va en dos filas. */
    val hasTwoRows: Boolean =
        isLargeText || width < ChinchonLayoutSpec.RowMinWidth || height < minHeight(isLargeText = false)

    private val handBottom = height - if (hasTwoRows) TwoRowsSpec.Bottom else OneRowSpec.Bottom
    private val handScale =
        if (hasTwoRows) ChinchonLayoutSpec.CARD_HEIGHT + TwoRowsSpec.SHOWN_BEHIND else ChinchonLayoutSpec.CARD_HEIGHT
    private val widestCard =
        if (hasTwoRows) {
            minOf(TwoRowsSpec.MaxCard, (width - TwoRowsSpec.Margins) / TwoRowsSpec.PER_ROW)
        } else {
            minOf(OneRowSpec.MaxCard, width - OneRowSpec.OtherCards)
        }
    private val widestPile =
        if (isLargeText) {
            minOf(ChinchonLayoutSpec.LargeTextPileMaxWidth, height * ChinchonLayoutSpec.LARGE_TEXT_PILE_HEIGHT)
        } else {
            minOf(ChinchonLayoutSpec.PileMaxWidth, height * ChinchonLayoutSpec.PILE_HEIGHT)
        }.coerceAtLeast(ChinchonLayoutSpec.MinCard)

    /** Lo que queda arriba con la carta más ancha y el cartel. */
    private val spareHeight =
        handBottom - widestCard * handScale - ChinchonLayoutSpec.SignRoom -
            widestPile * ChinchonLayoutSpec.CARD_HEIGHT - ChinchonLayoutSpec.Gap

    /** Si los nombres y las cartas de los demás van alrededor de la mesa. */
    val hasSeats: Boolean = !isLargeText && spareHeight >= topSeatTop + ChinchonLayoutSpec.LabelHeight

    /** Si la letra de la franja con los nombres no se agranda, para dejarle el lugar a la mano. */
    val hasSmallStrip: Boolean = isLargeText && height < ChinchonLayoutSpec.LargeTextStripMinTable

    /** El alto de la franja con los nombres. */
    val stripHeight: Dp =
        if (isLargeText && !hasSmallStrip) {
            ChinchonLayoutSpec.LargeTextStripHeight
        } else {
            ChinchonLayoutSpec.StripHeight
        }

    val hasSign: Boolean = !isLargeText && (hasSeats || spareHeight >= stripHeight)

    /** Lo más ancha que puede ser una carta de la mano con los montones arriba. */
    private val cardUnderPiles =
        (
            handBottom - stripHeight - ChinchonLayoutSpec.Gap * 2 -
                ChinchonLayoutSpec.MinCard * ChinchonLayoutSpec.CARD_HEIGHT
        ) / handScale

    /** Si arriba no dejan a la vista un dedo de cada carta de atrás. */
    private val hasPilesBeside =
        hasTwoRows && !hasSign && cardUnderPiles * TwoRowsSpec.SHOWN_BEHIND < ChinchonLayoutSpec.MinCard

    /** Para las dos filas, con los montones al lado. */
    private val roomBesidePiles = handBottom - stripHeight - TwoRowsSpec.BesideGap

    private val pileRoom = if (hasSign) ChinchonLayoutSpec.SignRoom else ChinchonLayoutSpec.Gap
    private val cardWidth =
        when {
            hasSign -> {
                widestCard
            }

            hasPilesBeside -> {
                val piles = ChinchonLayoutSpec.MinCard * 2 + TwoRowsSpec.BesideGap * 4
                val fittingWidth = (width - piles - TwoRowsSpec.Gap * (TwoRowsSpec.PER_ROW - 1)) / TwoRowsSpec.PER_ROW
                minOf(fittingWidth, (roomBesidePiles - ChinchonLayoutSpec.MinCard) / ChinchonLayoutSpec.CARD_HEIGHT)
            }

            else -> {
                cardUnderPiles
            }
        }.coerceIn(ChinchonLayoutSpec.MinCard, widestCard)
    private val cardHeight = cardWidth * ChinchonLayoutSpec.CARD_HEIGHT

    /** De una carta a la siguiente, en una fila. */
    private val step = (width - OneRowSpec.Side * 2 - cardWidth) / (HAND_SIZE - 1)

    /** Lo que se ve de la fila de atrás. Con los montones al lado sobra alto: se ve todo lo que entre. */
    private val shownBehind =
        when {
            hasPilesBeside -> {
                (roomBesidePiles - cardHeight)
                    .coerceIn(cardWidth * TwoRowsSpec.SHOWN_BEHIND, cardHeight + TwoRowsSpec.Gap)
            }

            hasTwoRows -> {
                cardWidth * TwoRowsSpec.SHOWN_BEHIND
            }

            else -> {
                0.dp
            }
        }
    private val handTop = handBottom - cardHeight - shownBehind
    private val pilesBottom = if (hasPilesBeside) handBottom else handTop - pileRoom
    private val rowWidth = (cardWidth + TwoRowsSpec.Gap) * TwoRowsSpec.PER_ROW - TwoRowsSpec.Gap
    private val rowLeft = if (hasPilesBeside) TwoRowsSpec.BesideGap else (width - rowWidth) / 2
    private val pileWidth =
        when {
            hasSign -> {
                // Entre los propios puntos y la carta recién robada.
                val drawnRoom = OneRowSpec.Side + if (hasTwoRows) 0.dp else ChinchonLayoutSpec.DrawnMaxWidth + 8.dp
                val room = width - ChinchonLayoutSpec.MyLabelRoom - drawnRoom
                minOf(widestPile, (room - ChinchonLayoutSpec.PileGap) / 2)
            }

            hasPilesBeside -> {
                ChinchonLayoutSpec.MinCard
            }

            else -> {
                minOf(widestPile, (pilesBottom - stripHeight - ChinchonLayoutSpec.Gap) / ChinchonLayoutSpec.CARD_HEIGHT)
            }
        }.coerceAtLeast(ChinchonLayoutSpec.MinCard)
    private val pileGap = if (hasPilesBeside) TwoRowsSpec.BesideGap else ChinchonLayoutSpec.PileGap
    private val pileHeight = pileWidth * ChinchonLayoutSpec.CARD_HEIGHT
    private val pilesTop = pilesBottom - pileHeight

    private val topSeatTop: Dp
        get() = (height * ChinchonLayoutSpec.TOP_SEAT_TOP).coerceIn(44.dp, 56.dp)

    /** Desde abajo hasta el cartel de a quién le toca. */
    val signBottom: Dp = height - handTop + ChinchonLayoutSpec.SignGap

    /** El medio de los propios puntos, a la izquierda de los montones. */
    val myLabelCenter: Dp = pilesTop + pileHeight / 2

    val rivals =
        RivalSeats(
            width = width,
            isVisible = hasSeats,
            rivalCount = rivalCount,
            topLabelTop = topSeatTop,
            sideLabelTop =
                minOf(
                    height * SeatSpec.SIDE_TOP,
                    pilesTop - ChinchonLayoutSpec.LabelHeight - ChinchonLayoutSpec.Gap,
                ),
        )

    fun stock(): CardPose = pile(left = pilesLeft)

    /** Cada una un poco girada, según su lugar en el pozo. */
    fun pile(index: Int): CardPose =
        pile(left = pilesLeft + pileWidth + pileGap)
            .copy(rotation = if (index % 2 == 0) -3f else 5f)

    private val pilesLeft: Dp
        get() {
            val centered = (width - pileWidth * 2 - pileGap) / 2
            return when {
                hasPilesBeside -> width - TwoRowsSpec.BesideGap - pileWidth * 2 - pileGap
                hasSeats -> maxOf(centered, ChinchonLayoutSpec.MyLabelRoom)
                else -> centered
            }
        }

    private fun pile(left: Dp) = CardPose(DpOffset(left + pileWidth / 2, pilesTop + pileHeight / 2), pileWidth)

    /** Si una carta de los montones, soltada con el medio en [point], llegó a la mano. */
    fun reachesHand(point: DpOffset): Boolean =
        if (hasPilesBeside) point.x < rowLeft + rowWidth else point.y + pileHeight / 2 > handTop

    /** La carta [index] de la mano. La recién robada es la octava. */
    fun hand(
        index: Int,
        isSelected: Boolean = false,
    ): CardPose =
        when {
            hasTwoRows -> inTwoRows(index)
            index < HAND_SIZE -> inOneRow(index).lifted(isSelected)
            else -> drawnAside().lifted(isSelected)
        }

    private fun inTwoRows(index: Int): CardPose {
        val column = index % TwoRowsSpec.PER_ROW
        val top = if (index < TwoRowsSpec.PER_ROW) handTop else handBottom - cardHeight
        return CardPose(
            DpOffset(rowLeft + (cardWidth + TwoRowsSpec.Gap) * column + cardWidth / 2, top + cardHeight / 2),
            cardWidth,
        )
    }

    private fun inOneRow(index: Int): CardPose =
        CardPose(
            center = DpOffset(cardLeft(index) + cardWidth / 2, handTop + cardHeight / 2),
            width = cardWidth,
            rotation = ChinchonLayoutSpec.HAND_TILT * (index - (HAND_SIZE - 1) / 2f),
        )

    /** Arriba a la derecha, separada de las otras hasta tirar. */
    private fun drawnAside(): CardPose {
        // No la toca la última de la fila cuando se levanta.
        val gap = ChinchonLayoutSpec.Lift + if (hasSign) 10.dp else 6.dp
        val top = if (hasSign) 0.dp else stripHeight
        val fitting = (handTop - gap - top - ChinchonLayoutSpec.Gap) / ChinchonLayoutSpec.CARD_HEIGHT
        val drawnWidth = minOf(ChinchonLayoutSpec.DrawnMaxWidth, fitting).coerceAtLeast(ChinchonLayoutSpec.MinCard)
        return CardPose(
            center =
                DpOffset(
                    width - OneRowSpec.Side - drawnWidth / 2,
                    handTop - gap - drawnWidth * ChinchonLayoutSpec.CARD_HEIGHT / 2,
                ),
            width = drawnWidth,
        )
    }

    /** El lugar de la mano más cercano a [point], sin contar el de la recién robada. */
    fun slotAt(point: DpOffset): Int =
        (0 until HAND_SIZE).minBy { index ->
            val center = hand(index).center
            val x = (center.x - point.x).value
            val y = (center.y - point.y).value
            x * x + y * y
        }

    /** De dónde a dónde va la raya que une un juego, de la carta [first] a la [last], cuando la mano va en una fila. */
    fun meldLine(
        first: Int,
        last: Int,
    ): ClosedRange<Dp> = cardLeft(first) + 4.dp..cardLeft(last) + step - 6.dp

    private fun cardLeft(index: Int): Dp = OneRowSpec.Side + step * index

    companion object {
        /** Lo que pide la mesa para que se pueda leer y tocar todo. Los botones se quedan con el resto. */
        fun minHeight(isLargeText: Boolean): Dp = if (isLargeText) 300.dp else 266.dp
    }
}

private fun CardPose.lifted(isLifted: Boolean): CardPose =
    if (isLifted) copy(center = DpOffset(center.x, center.y - ChinchonLayoutSpec.Lift)) else this

/** Dónde van el nombre y las cartas de cada rival. Si no entran, [isVisible] es falso y las cartas quedan afuera. */
internal class RivalSeats(
    private val width: Dp,
    private val isVisible: Boolean,
    private val rivalCount: Int,
    private val topLabelTop: Dp,
    private val sideLabelTop: Dp,
) {
    fun side(rival: Int): SeatSide =
        when (rivalCount) {
            1 -> SeatSide.TOP
            2 -> if (rival == 0) SeatSide.RIGHT else SeatSide.LEFT
            else -> SeatSide.entries[rival]
        }

    /** Dónde empieza el nombre de un rival. */
    fun labelTop(side: SeatSide): Dp = if (side == SeatSide.TOP) topLabelTop else sideLabelTop

    /** La carta [index] de las [count] que tiene un rival. */
    fun back(
        rival: Int,
        index: Int,
        count: Int,
    ): CardPose {
        val side = side(rival)
        val fromCenter = index - (count - 1) / 2f
        val tilt = SeatSpec.TILT * fromCenter
        val sideCenter = labelTop(side) - SeatSpec.AboveLabel + SeatSpec.SideStep * fromCenter
        val (center, rotation) =
            when {
                !isVisible -> {
                    DpOffset(width * (rival + 1) / rivalCount, SeatSpec.Hidden) to 0f
                }

                side == SeatSide.TOP -> {
                    DpOffset(width / 2 + SeatSpec.TopStep * fromCenter, SeatSpec.TopCenter) to tilt
                }

                side == SeatSide.LEFT -> {
                    DpOffset(SeatSpec.SideCenter, sideCenter) to SeatSpec.TURN + tilt
                }

                else -> {
                    DpOffset(width - SeatSpec.SideCenter, sideCenter) to -SeatSpec.TURN - tilt
                }
            }
        return CardPose(center, SeatSpec.BackWidth, rotation)
    }
}
