package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private object BubbleSpec {
    const val ENTER_MILLIS = 200
    const val ENTER_ALPHA = 0.25f
    val Border = 2.5.dp
    val Radius = 20.dp
    val TailLeft = 32.dp
    val TailWidth = 26.dp
    val TailHeight = 14.dp
    val TailRoom = 16.dp
    val FontSizes = listOf(27.sp, 24.sp, 21.sp)
    val LargeTextFontSizes = listOf(20.sp, 18.sp, 16.sp, 14.sp)
}

private val LabelShape = RoundedCornerShape(12.dp)

/**
 * Lo que alguien canta en la mesa. La punta va hacia arriba, donde está el rival, o hacia abajo si lo dice
 * quien usa la app ([isMine]). El lector de pantalla lo dice al aparecer.
 */
@Composable
fun SpeechBubble(
    text: String,
    modifier: Modifier = Modifier,
    isMine: Boolean = false,
) {
    val shape = BubbleShape(tailsDown = isMine)
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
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
                .then(entrance)
                // El lugar de la punta es parte del globo: si no, se corta mientras aparece.
                .padding(
                    top = if (isMine) 0.dp else BubbleSpec.TailRoom,
                    bottom = if (isMine) BubbleSpec.TailRoom else 0.dp,
                ).background(CardPaper, shape)
                .border(BubbleSpec.Border, SceneInk, shape)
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
        // Con letra grande ya sobra tamaño, y un globo más alto taparía las cartas.
        autoSize = if (isLargeText) LargeTextAutoSize else BubbleAutoSize,
    )
}

/** Achica un poco un texto para que entre en un renglón. Si ni así entra, usa los que haga falta. */
internal data class OneLineAutoSize(
    val sizes: List<TextUnit>,
) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(
        constraints: Constraints,
        text: AnnotatedString,
    ): TextUnit = sizes.find { performLayout(constraints, text, it).lineCount == 1 } ?: sizes.last()
}

private val BubbleAutoSize = OneLineAutoSize(BubbleSpec.FontSizes)
private val LargeTextAutoSize = OneLineAutoSize(BubbleSpec.LargeTextFontSizes)

private class BubbleShape(
    private val tailsDown: Boolean,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        with(density) {
            val left = BubbleSpec.TailLeft.toPx()
            val right = left + BubbleSpec.TailWidth.toPx()
            val edge = if (tailsDown) size.height else 0f
            val out = if (tailsDown) 1 else -1
            val body = Path()
            body.addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(BubbleSpec.Radius.toPx())))
            val tail =
                Path().apply {
                    // Entra un poco en el globo para que la unión no deje una línea.
                    moveTo(left, edge - out * BubbleSpec.Border.toPx())
                    lineTo(left, edge)
                    lineTo((left + right) / 2, edge + out * BubbleSpec.TailHeight.toPx())
                    lineTo(right, edge)
                    lineTo(right, edge - out * BubbleSpec.Border.toPx())
                    close()
                }
            Outline.Generic(Path.combine(PathOperation.Union, body, tail))
        }
}

/** Quién está sentado, con un [detail] opcional debajo, como el nivel o los puntos. */
@Composable
fun TableLabel(
    name: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Column(
        modifier =
            modifier
                .background(CardPaper, LabelShape)
                .border(2.dp, SceneInk, LabelShape)
                .padding(horizontal = 14.dp, vertical = if (isLargeText) 1.dp else 8.dp),
    ) {
        val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 20.sp)
        Text(text = name, color = SceneInk, style = style.copy(fontWeight = FontWeight.Bold))
        if (detail != null) {
            Text(text = detail, color = SceneInk, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** El papel de los puntos como una franja arriba de la mesa, para dos jugadores. Con letra grande, sin fósforos. */
@Composable
fun ScoreStrip(
    scores: List<PlayerScore>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(CardPaper)
                .drawWithContent {
                    drawContent()
                    val border = BubbleSpec.Border.toPx()
                    drawRect(SceneInk, Offset(0f, size.height - border), Size(size.width, border))
                }.padding(bottom = BubbleSpec.Border),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        scores.forEach { score ->
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "${score.name} ${score.points}",
                    color = SceneInk,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 19.sp),
                )
                if (LocalDensity.current.fontScale <= LARGE_FONT_SCALE) Matches(points = score.points)
            }
        }
    }
}

private object WinnerSpec {
    const val CHECK_WIDTH = 0.09f
    val Gap = 5.dp
    val Border = 4.dp
    val Radius = 12.dp
    val BadgeRadius = 15.dp
    val BadgeEdge = 2.dp
    val BadgeOffset = Offset(-6f, 5f)
    val Check = listOf(Offset(-0.45f, 0.02f), Offset(-0.12f, 0.36f), Offset(0.46f, -0.32f))
}

/** La carta que ganó la vuelta: borde verde y un tilde en la esquina, por fuera de la carta. */
fun Modifier.winnerMark(): Modifier =
    drawWithContent {
        val gap = WinnerSpec.Gap.toPx()
        val frame = Size(size.width + 2 * gap, size.height + 2 * gap)
        val radius = CornerRadius(WinnerSpec.Radius.toPx())
        val border = WinnerSpec.Border.toPx()
        drawRoundRect(Good, Offset(-gap, -gap), frame, radius)
        val inner = Size(frame.width - 2 * border, frame.height - 2 * border)
        drawRoundRect(CardPaper, Offset(border - gap, border - gap), inner, CornerRadius(radius.x - border))
        drawContent()
        drawWinnerBadge(Offset(size.width, 0f) + WinnerSpec.BadgeOffset * density)
    }

private fun DrawScope.drawWinnerBadge(center: Offset) {
    val radius = WinnerSpec.BadgeRadius.toPx()
    val inner = radius - WinnerSpec.BadgeEdge.toPx()
    drawCircle(CardPaper, radius, center)
    drawCircle(Good, inner, center)
    val check =
        Path().apply {
            WinnerSpec.Check.map { center + it * inner }.forEachIndexed { index, point ->
                if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
            }
        }
    val width = 2 * radius * WinnerSpec.CHECK_WIDTH
    drawPath(check, CardPaper, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private val PreviewScores = listOf(PlayerScore("Vos", 12), PlayerScore("Máquina", 9))

@Preview
@Composable
private fun TablePiecesPreview() {
    CantinaTheme {
        Box(modifier = Modifier.cloth()) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                TableLabel(name = "La máquina", detail = "Difícil")
                SpeechBubble(text = "¡Envido!")
                SpeechBubble(text = "¡Truco!", modifier = Modifier.align(Alignment.End), isMine = true)
                PlayingCard(CardFace.Numbered(1, CardSuit.Clubs), Modifier.width(90.dp).winnerMark())
                ScoreStrip(PreviewScores)
            }
        }
    }
}
