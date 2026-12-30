package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private object BubbleSpec {
    const val ENTER_MILLIS = 200
    const val ENTER_ALPHA = 0.25f
    val Radius = 20.dp
    val TailLeft = 32.dp
    val TailWidth = 26.dp
    val TailHeight = 14.dp
    val TailRoom = 16.dp
    val FontSizes = listOf(27.sp, 24.sp, 21.sp)
    val LargeTextFontSizes = listOf(20.sp, 18.sp, 16.sp, 14.sp)
}

/**
 * A quién apunta un globo que va suelto en un renglón de ancho [room]: [x] es el medio de su nombre. El globo sale
 * debajo y, si no entra entero, se corre a la izquierda; la punta se queda en [x].
 */
@Immutable
data class BubbleTarget(
    val x: Dp,
    val room: Dp,
) {
    internal fun bubbleLeft(width: Dp): Dp =
        minOf(x - BubbleSpec.TailLeft - BubbleSpec.TailWidth / 2, room - width).coerceAtLeast(0.dp)
}

/**
 * Lo que alguien canta en la mesa. La punta va hacia arriba, donde está el rival, o hacia abajo si lo dice
 * quien usa la app ([isMine]). Con [target], el globo va debajo de ese nombre. Si es [isTight], las cartas quedan justo
 * debajo y no puede ser más alto que con la letra común. El lector de pantalla lo dice al aparecer.
 */
@Composable
fun SpeechBubble(
    text: String,
    modifier: Modifier = Modifier,
    isMine: Boolean = false,
    target: BubbleTarget? = null,
    isTight: Boolean = false,
) {
    val shape = BubbleShape(tailsDown = isMine, target = target)
    val fontScale = LocalDensity.current.fontScale
    // Cada texto estrena su entrada: con la del anterior, ya terminada, se vería entero un instante antes de entrar.
    val entrance =
        key(text) {
            Modifier.enterOnChange(
                key = Unit,
                fromY = if (isMine) 6.dp else (-6).dp,
                fromAlpha = BubbleSpec.ENTER_ALPHA,
                millis = BubbleSpec.ENTER_MILLIS,
                animateFirst = true,
            )
        }
    BasicText(
        text = text,
        modifier =
            modifier
                .then(if (target != null) Modifier.placedUnder(target) else Modifier)
                .then(entrance)
                // El lugar de la punta es parte del globo: si no, se corta mientras aparece.
                .padding(
                    top = if (isMine) 0.dp else BubbleSpec.TailRoom,
                    bottom = if (isMine) BubbleSpec.TailRoom else 0.dp,
                ).background(CardPaper, shape)
                .border(TableBorder, SceneInk, shape)
                .semantics { liveRegion = LiveRegionMode.Polite }
                // Con un texto corto, como un número, la punta no llega a la esquina redondeada.
                .widthIn(min = BubbleSpec.TailLeft + BubbleSpec.TailWidth + BubbleSpec.Radius)
                .padding(start = 18.dp, top = 8.dp, end = 18.dp, bottom = 10.dp),
        style =
            MaterialTheme.typography.headlineMedium.copy(
                color = SceneInk,
                lineHeight = 1.1.em,
                textAlign = TextAlign.Center,
            ),
        autoSize = OneLineAutoSize(bubbleFontSizes(fontScale, isTight, isUnderStrip = target != null)),
    )
}

private fun Modifier.placedUnder(target: BubbleTarget): Modifier =
    layout { measurable, constraints ->
        val bubble = measurable.measure(constraints)
        layout(bubble.width, bubble.height) {
            bubble.place(target.bubbleLeft(bubble.width.toDp()).roundToPx(), 0)
        }
    }

/** Con la letra agrandada ya sobra tamaño, y un globo más alto taparía las cartas. */
private fun bubbleFontSizes(
    fontScale: Float,
    isTight: Boolean,
    isUnderStrip: Boolean,
): List<TextUnit> =
    with(BubbleSpec) {
        when {
            fontScale > LARGE_FONT_SCALE -> LargeTextFontSizes

            fontScale <= 1f || !isTight -> FontSizes

            // La franja también creció con la letra: queda el alto justo.
            isUnderStrip -> FontSizes.drop(1).map { it / fontScale }

            // Un canto largo no ocupa más que con la letra común.
            else -> FontSizes + FontSizes.last() / fontScale
        }
    }

private class BubbleShape(
    private val tailsDown: Boolean,
    private val target: BubbleTarget?,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        with(density) {
            val tailWidth = BubbleSpec.TailWidth.toPx()
            val radius = BubbleSpec.Radius.toPx()
            val left =
                if (target == null) {
                    BubbleSpec.TailLeft.toPx()
                } else {
                    val center = (target.x - target.bubbleLeft(size.width.toDp())).toPx()
                    // Sin llegar a las esquinas redondeadas.
                    (center - tailWidth / 2).coerceIn(radius, size.width - radius - tailWidth)
                }
            val right = left + tailWidth
            val edge = if (tailsDown) size.height else 0f
            val out = if (tailsDown) 1 else -1
            val body = Path()
            body.addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(radius)))
            val tail =
                Path().apply {
                    // Entra un poco en el globo para que la unión no deje una línea.
                    moveTo(left, edge - out * TableBorder.toPx())
                    lineTo(left, edge)
                    lineTo((left + right) / 2, edge + out * BubbleSpec.TailHeight.toPx())
                    lineTo(right, edge)
                    lineTo(right, edge - out * TableBorder.toPx())
                    close()
                }
            Outline.Generic(Path.combine(PathOperation.Union, body, tail))
        }
}
