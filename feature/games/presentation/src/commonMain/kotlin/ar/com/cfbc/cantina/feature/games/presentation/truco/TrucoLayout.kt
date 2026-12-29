package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardPose
import kotlin.math.abs

/** Medidas de `design/app/juegos.css`. */
private object TrucoLayoutSpec {
    const val HAND_WIDTH = 0.3f
    const val HAND_HEIGHT = 0.2f
    const val HAND_TILT = 6f
    const val PLAYED_SCALE = 0.6f
    const val PLAYED_TILT = 4f
    const val TRICK_HEIGHT = 1.3f
    const val BACK_TILT = 8f
    const val CARD_HEIGHT = 1.54f
    const val SHOWN_WIDTH = 0.27f
    const val SHOWN_ROWS = 3.2f
    val HandMaxWidth = 112.dp
    val LargeTextMaxWidth = 84.dp
    val LargeTextMinWidth = 60.dp
    val LargeSpeechRoom = 78.dp
    val StripHeight = 78.dp
    val HandGap = 3.dp
    val HandDrop = 5.dp
    val HandBottom = 14.dp
    val TrickBottom = 30.dp
    val TrickGap = 9.dp
    val NarrowWidth = 365.dp
    val ShownMaxWidth = 100.dp
    val ShownGap = 12.dp
    val ShownRoom = 44.dp
    val NameRow = 58.dp
    val LargeNameRow = 52.dp
    val LargeShownRoom = 30.dp
    val SpeechBottom = 134.dp
    val PaperHeight = 150.dp
    val PaperRoom = 140.dp
}

/** Con letra grande la mesa cambia: una franja con los puntos arriba y cartas que dejan lugar para lo que se canta. */
internal enum class TrucoTextSize { Usual, Large, LargeWithTricks }

/** Dónde va cada carta en una mesa de [width] × [height]. */
internal class TrucoLayout(
    private val width: Dp,
    private val height: Dp,
    private val textSize: TrucoTextSize,
) {
    private val isNarrow = width <= TrucoLayoutSpec.NarrowWidth
    private val handWidth =
        if (textSize == TrucoTextSize.Usual) {
            minOf(
                TrucoLayoutSpec.HandMaxWidth,
                width * TrucoLayoutSpec.HAND_WIDTH,
                height * TrucoLayoutSpec.HAND_HEIGHT,
            )
        } else {
            // Entran la franja, el globo y las cartas sin taparse, mientras la carta se siga leyendo.
            val free =
                height - TrucoLayoutSpec.StripHeight - TrucoLayoutSpec.LargeSpeechRoom - TrucoLayoutSpec.HandBottom
            val fitting =
                if (textSize == TrucoTextSize.LargeWithTricks) {
                    (free - TrucoLayoutSpec.TrickBottom) / (TrucoLayoutSpec.TRICK_HEIGHT + TrucoLayoutSpec.CARD_HEIGHT)
                } else {
                    free / TrucoLayoutSpec.CARD_HEIGHT
                }
            fitting.coerceIn(TrucoLayoutSpec.LargeTextMinWidth, TrucoLayoutSpec.LargeTextMaxWidth)
        }
    private val nameRow =
        if (textSize == TrucoTextSize.Usual) TrucoLayoutSpec.NameRow else TrucoLayoutSpec.LargeNameRow
    private val shownRoom =
        if (textSize == TrucoTextSize.Usual) TrucoLayoutSpec.ShownRoom else TrucoLayoutSpec.LargeShownRoom
    private val shownWidth =
        minOf(
            TrucoLayoutSpec.ShownMaxWidth,
            width * TrucoLayoutSpec.SHOWN_WIDTH,
            (height - nameRow * 2 - shownRoom) / TrucoLayoutSpec.SHOWN_ROWS,
        )

    /** Lo que ocupa la mano, desde abajo: el globo propio va justo encima. */
    val handHeight: Dp = CardPose(DpOffset.Zero, handWidth).height

    /** Arriba del papel con los fósforos. */
    val paperTop: Dp = (height - 490.dp).coerceIn(44.dp, 84.dp)

    private val tricksTop =
        height - handHeight - TrucoLayoutSpec.TrickBottom - handWidth * TrucoLayoutSpec.TRICK_HEIGHT

    /** Si entran el nombre del rival y, debajo, su globo. Si no, mientras habla va solo el globo. */
    val fitsNameAndSpeech: Boolean = tricksTop >= TrucoLayoutSpec.SpeechBottom

    fun hand(
        index: Int,
        count: Int,
    ): CardPose {
        val fromCenter = index - (count - 1) / 2f
        val drop = TrucoLayoutSpec.HandDrop * abs(fromCenter)
        val gap = TrucoLayoutSpec.HandGap
        val top = height - TrucoLayoutSpec.HandBottom - handHeight
        return CardPose(
            center =
                DpOffset(
                    rowCenter(count, handWidth, gap, top) + (handWidth + gap) * fromCenter,
                    top + handHeight / 2 + drop,
                ),
            width = handWidth,
            rotation = TrucoLayoutSpec.HAND_TILT * fromCenter,
        )
    }

    fun played(
        trick: Int,
        trickCount: Int,
        isMine: Boolean,
    ): CardPose {
        val cardWidth = handWidth * TrucoLayoutSpec.PLAYED_SCALE
        val cardHeight = handHeight * TrucoLayoutSpec.PLAYED_SCALE
        val bottom = height - handHeight - TrucoLayoutSpec.TrickBottom
        val top = tricksTop
        val gap = TrucoLayoutSpec.TrickGap
        val x = rowCenter(trickCount, cardWidth, gap, tricksTop) + (cardWidth + gap) * (trick - (trickCount - 1) / 2f)
        return CardPose(
            center = DpOffset(x, if (isMine) bottom - cardHeight / 2 else top + cardHeight / 2),
            width = cardWidth,
            rotation = if (isMine) TrucoLayoutSpec.PLAYED_TILT else -TrucoLayoutSpec.PLAYED_TILT,
        )
    }

    /** El medio de una fila de [count] cartas: el de la mesa o, si llega al papel de los puntos, más a la izquierda. */
    private fun rowCenter(
        count: Int,
        cardWidth: Dp,
        gap: Dp,
        top: Dp,
    ): Dp {
        if (textSize != TrucoTextSize.Usual || top > paperTop + TrucoLayoutSpec.PaperHeight) return width / 2
        val halfWidth = (cardWidth * count + gap * (count - 1)) / 2
        return minOf(width / 2, width - TrucoLayoutSpec.PaperRoom - halfWidth)
    }

    /** Las del rival, tapadas, asomando arriba. */
    fun back(
        index: Int,
        count: Int,
    ): CardPose {
        val cardWidth = if (isNarrow) 44.dp else 56.dp
        val step = if (isNarrow) 18.dp else 24.dp
        val left = if (isNarrow) 138.dp else 154.dp
        val cardHeight = CardPose(DpOffset.Zero, cardWidth).height
        return CardPose(
            center = DpOffset(left + cardWidth / 2 + step * index, cardHeight / 2 - 50.dp),
            width = cardWidth,
            rotation = TrucoLayoutSpec.BACK_TILT * (index - (count - 1) / 2f),
        )
    }

    /** Al terminar la mano: arriba las del rival y abajo las propias, en el orden en que se jugaron. */
    fun shown(
        index: Int,
        count: Int,
        isMine: Boolean,
    ): CardPose {
        val rowHeight = (height - nameRow * 2) / 2
        val fromTop = nameRow + rowHeight / 2
        return CardPose(
            center =
                DpOffset(
                    width / 2 + (shownWidth + TrucoLayoutSpec.ShownGap) * (index - (count - 1) / 2f),
                    if (isMine) height - fromTop else fromTop,
                ),
            width = shownWidth,
        )
    }
}
