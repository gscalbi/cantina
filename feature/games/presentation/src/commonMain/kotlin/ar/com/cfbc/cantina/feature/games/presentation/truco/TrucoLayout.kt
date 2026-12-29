package ar.com.cfbc.cantina.feature.games.presentation.truco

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
    val HandMaxWidth = 112.dp
    val HandGap = 3.dp
    val HandDrop = 5.dp
    val HandBottom = 14.dp
    val TrickBottom = 30.dp
    val TrickGap = 9.dp
    val NarrowWidth = 365.dp

    /** Lo que ocupan arriba el nombre y el globo, o el globo solo. */
    val NameAndSpeech = 134.dp
    val Speech = 82.dp
    val PaperHeight = 150.dp
    val PaperRoom = 140.dp

    // Con letra grande.
    val LargeMaxWidth = 84.dp
    val LargeMinWidth = 60.dp
    val LargeSpeech = 78.dp
    val Strip = 44.dp

    // En una mesa baja.
    const val LOW_PLAYED_SCALE = 0.75f

    /** Tres cartas en la mano y una jugada, que es lo más ancho. */
    const val LOW_ROW = 3.75f
    val LowMinWidth = 40.dp

    /** Con letra grande, los puntos, el globo y los márgenes de la mano. */
    val LowRoom = 142.dp
    val LowRowGaps = 40.dp
    val LowSide = 12.dp
}

/**
 * El alto que pide la mesa para que las cartas se puedan leer, hable o no el rival: así no se mueven de lugar. Los
 * botones se quedan con el resto y se desplazan.
 */
internal fun TrucoState.minTableHeight(isLargeText: Boolean): Dp =
    when {
        stage != TrucoStage.PLAYING -> TrucoShownLayout.MinHeight
        isLargeText -> TrucoLayoutSpec.LowRoom + TrucoLayoutSpec.LargeMinWidth * TrucoLayoutSpec.CARD_HEIGHT
        else -> 0.dp
    }

/**
 * Dónde va cada carta en una mesa de [width] × [height] mientras se juega. Si la mesa es baja, las jugadas van al lado
 * de las de la mano y no encima: así nada se tapa.
 */
internal class TrucoLayout(
    private val width: Dp,
    private val height: Dp,
    private val isLargeText: Boolean,
    private val state: TrucoState,
) {
    private val isNarrow = width <= TrucoLayoutSpec.NarrowWidth
    private val roomyWidth = if (isLargeText) roomyLargeWidth() else roomyUsualWidth()

    /** No entran, de arriba abajo, lo que se canta, las cartas jugadas y la mano. */
    private val isLow =
        if (isLargeText) {
            roomyWidth < TrucoLayoutSpec.LargeMinWidth
        } else {
            tricksTop(roomyWidth) < TrucoLayoutSpec.Speech
        }

    private val handWidth = if (isLow) lowWidth() else roomyWidth

    /** Lo que ocupa la mano, desde abajo: el globo propio va justo encima. */
    val handHeight: Dp = CardPose(DpOffset.Zero, handWidth).height

    /** Arriba del papel con los fósforos. */
    val paperTop: Dp = (height - 490.dp).coerceIn(44.dp, 84.dp)

    /** Si entran el nombre del rival y, debajo, su globo. Si no, mientras habla va solo el globo. */
    val fitsNameAndSpeech: Boolean = !isLow && tricksTop(handWidth) >= TrucoLayoutSpec.NameAndSpeech

    private val handTop = height - TrucoLayoutSpec.HandBottom - handHeight
    private val playedWidth =
        handWidth * if (isLow) TrucoLayoutSpec.LOW_PLAYED_SCALE else TrucoLayoutSpec.PLAYED_SCALE
    private val handRow = rowWidth(state.cards.mine.size, handWidth, TrucoLayoutSpec.HandGap)
    private val playedRow = rowWidth(state.cards.tricks.size, playedWidth, TrucoLayoutSpec.TrickGap)

    /** En una mesa baja, las jugadas y la mano son una sola fila. */
    private val lowGap = if (state.cards.tricks.isEmpty()) 0.dp else TrucoLayoutSpec.TrickGap
    private val lowRow = playedRow + lowGap + handRow
    private val lowLeft = rowCenter(lowRow, handTop) - lowRow / 2

    fun hand(index: Int): CardPose {
        val fromCenter = index - (state.cards.mine.size - 1) / 2f
        val rowCenter = if (isLow) lowLeft + lowRow - handRow / 2 else rowCenter(handRow, handTop)
        return CardPose(
            center =
                DpOffset(
                    rowCenter + (handWidth + TrucoLayoutSpec.HandGap) * fromCenter,
                    handTop + handHeight / 2 + TrucoLayoutSpec.HandDrop * abs(fromCenter),
                ),
            width = handWidth,
            rotation = TrucoLayoutSpec.HAND_TILT * fromCenter,
        )
    }

    fun played(
        trick: Int,
        isMine: Boolean,
    ): CardPose {
        val cardHeight = CardPose(DpOffset.Zero, playedWidth).height
        val top = if (isLow) handTop else tricksTop(handWidth)
        val bottom = if (isLow) handTop + handHeight else height - handHeight - TrucoLayoutSpec.TrickBottom
        val left = if (isLow) lowLeft else rowCenter(playedRow, top) - playedRow / 2
        return CardPose(
            center =
                DpOffset(
                    left + playedWidth / 2 + (playedWidth + TrucoLayoutSpec.TrickGap) * trick,
                    if (isMine) bottom - cardHeight / 2 else top + cardHeight / 2,
                ),
            width = playedWidth,
            rotation = if (isMine) TrucoLayoutSpec.PLAYED_TILT else -TrucoLayoutSpec.PLAYED_TILT,
        )
    }

    /** Las del rival, tapadas, asomando arriba. */
    fun back(index: Int): CardPose {
        val cardWidth = if (isNarrow) 44.dp else 56.dp
        val step = if (isNarrow) 18.dp else 24.dp
        val left = if (isNarrow) 138.dp else 154.dp
        val cardHeight = CardPose(DpOffset.Zero, cardWidth).height
        return CardPose(
            center = DpOffset(left + cardWidth / 2 + step * index, cardHeight / 2 - 50.dp),
            width = cardWidth,
            rotation = TrucoLayoutSpec.BACK_TILT * (index - (state.cards.rivalCount - 1) / 2f),
        )
    }

    private fun roomyUsualWidth(): Dp =
        minOf(
            TrucoLayoutSpec.HandMaxWidth,
            width * TrucoLayoutSpec.HAND_WIDTH,
            height * TrucoLayoutSpec.HAND_HEIGHT,
        )

    private fun roomyLargeWidth(): Dp {
        val free = height - TrucoLayoutSpec.Strip - TrucoLayoutSpec.LargeSpeech - TrucoLayoutSpec.HandBottom
        val fitting =
            if (state.cards.tricks.isEmpty()) {
                free / TrucoLayoutSpec.CARD_HEIGHT
            } else {
                (free - TrucoLayoutSpec.TrickBottom) / (TrucoLayoutSpec.TRICK_HEIGHT + TrucoLayoutSpec.CARD_HEIGHT)
            }
        return minOf(fitting, TrucoLayoutSpec.LargeMaxWidth)
    }

    private fun lowWidth(): Dp {
        val side = if (isLargeText) TrucoLayoutSpec.LowSide * 2 else TrucoLayoutSpec.PaperRoom
        val byWidth = (width - side - TrucoLayoutSpec.LowRowGaps) / TrucoLayoutSpec.LOW_ROW
        val byHeight =
            if (isLargeText) {
                (height - TrucoLayoutSpec.LowRoom) / TrucoLayoutSpec.CARD_HEIGHT
            } else {
                roomyWidth
            }
        return minOf(byWidth, byHeight).coerceIn(TrucoLayoutSpec.LowMinWidth, TrucoLayoutSpec.LargeMaxWidth)
    }

    private fun tricksTop(handWidth: Dp): Dp =
        height - TrucoLayoutSpec.TrickBottom - handWidth * (TrucoLayoutSpec.CARD_HEIGHT + TrucoLayoutSpec.TRICK_HEIGHT)

    /** El medio de una fila de ancho [row]: el de la mesa o, si llega al papel de los puntos, más a la izquierda. */
    private fun rowCenter(
        row: Dp,
        top: Dp,
    ): Dp {
        if (isLargeText || top > paperTop + TrucoLayoutSpec.PaperHeight) return width / 2
        return minOf(width / 2, width - TrucoLayoutSpec.PaperRoom - row / 2)
    }
}

private fun rowWidth(
    count: Int,
    cardWidth: Dp,
    gap: Dp,
): Dp = if (count == 0) 0.dp else cardWidth * count + gap * (count - 1)
