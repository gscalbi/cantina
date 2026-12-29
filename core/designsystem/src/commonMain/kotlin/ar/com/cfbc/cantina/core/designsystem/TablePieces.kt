package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    ): TextUnit =
        sizes.find { size ->
            val result = performLayout(constraints, text, size)
            result.lineCount == 1 && !result.hasVisualOverflow
        } ?: sizes.last()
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

/** Quién está sentado, con un [detail] opcional debajo, como el nivel o los puntos. Con [isActive], es quien juega. */
@Composable
fun TableLabel(
    name: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    isActive: Boolean = false,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Column(
        modifier =
            modifier
                .background(CardPaper, LabelShape)
                .border(2.dp, SceneInk, LabelShape)
                .then(if (isActive) Modifier.border(5.dp, Sky, LabelShape) else Modifier)
                .padding(horizontal = 14.dp, vertical = if (isLargeText) 1.dp else 8.dp),
        horizontalAlignment = horizontalAlignment,
    ) {
        val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 20.sp)
        Text(
            text = name,
            color = SceneInk,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            style = style.copy(fontWeight = FontWeight.Bold),
        )
        if (detail != null) {
            Text(text = detail, color = SceneInk, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Un cartel sobre la mesa, como el que dice a quién le toca. */
@Composable
fun TableSign(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier =
            modifier
                .background(SignPaper, LabelShape)
                .border(2.dp, SceneInk, LabelShape)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        color = SceneInk,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
    )
}

private object SeatSpec {
    val Border = 2.dp
    val CodeBorder = 2.5.dp
    val Dash = 5.dp
    val CodeShape = RoundedCornerShape(14.dp)
    val CodeSizes = listOf(40.sp, 34.sp, 28.sp, 24.sp, 20.sp, 17.sp)
}

/** Una silla que espera a alguien. */
@Composable
fun OpenSeatLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Text(
        text = text,
        modifier =
            modifier
                .background(SignPaper, LabelShape)
                .drawWithContent {
                    drawContent()
                    val border = SeatSpec.Border.toPx()
                    val dash = SeatSpec.Dash.toPx()
                    drawRoundRect(
                        color = SceneInk,
                        topLeft = Offset(border / 2, border / 2),
                        size = Size(size.width - border, size.height - border),
                        cornerRadius = CornerRadius(12.dp.toPx() - border / 2),
                        style = Stroke(border, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                    )
                }.padding(horizontal = 14.dp, vertical = if (isLargeText) 1.dp else 8.dp),
        color = SceneInk,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 20.sp),
    )
}

/** Un código corto para dictar o copiar, en el medio de la mesa. [description] lo dice de a un número. */
@Composable
fun TableCode(
    code: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    BasicText(
        text = code,
        modifier =
            modifier
                .background(SignPaper, SeatSpec.CodeShape)
                .border(SeatSpec.CodeBorder, SceneInk, SeatSpec.CodeShape)
                .padding(horizontal = 22.dp, vertical = 12.dp)
                .clearAndSetSemantics { contentDescription = description },
        style =
            MaterialTheme.typography.bodyLarge.copy(
                color = SceneInk,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 1.1.em,
                letterSpacing = 0.06.em,
            ),
        autoSize = OneLineAutoSize(SeatSpec.CodeSizes),
        maxLines = 1,
    )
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
                NameAndPoints(
                    score = score,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 19.sp),
                )
                if (LocalDensity.current.fontScale <= LARGE_FONT_SCALE) Matches(points = score.points)
            }
        }
    }
}

/** Una franja arriba de la mesa con el nombre y los puntos de cada uno, para más de dos. [active] es quien juega. */
@Composable
fun PlayersStrip(
    players: List<PlayerScore>,
    active: Int?,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth().background(CardPaper).height(IntrinsicSize.Min)) {
        players.forEachIndexed { index, player ->
            if (index > 0) VerticalDivider(color = Line)
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .drawBehind {
                            val border = BubbleSpec.Border.toPx()
                            val mark = if (index == active) StripSpec.Mark.toPx() else 0f
                            drawRect(Sky, Offset(0f, size.height - border - mark), Size(size.width, mark))
                            drawRect(SceneInk, Offset(0f, size.height - border), Size(size.width, border))
                        }.semantics(mergeDescendants = true) { }
                        .padding(horizontal = 4.dp)
                        .padding(top = 2.dp, bottom = StripSpec.Mark + BubbleSpec.Border),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val style =
                    MaterialTheme.typography.labelMedium.copy(
                        color = SceneInk,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 1.15.em,
                    )
                BasicText(player.name, style = style, maxLines = 1, autoSize = StripSpec.NameAutoSize)
                BasicText(player.points.toString(), style = style, maxLines = 1, autoSize = StripSpec.NameAutoSize)
            }
        }
    }
}

private object StripSpec {
    val Mark = 5.dp
    val NameAutoSize = OneLineAutoSize(listOf(16.sp, 15.sp, 14.sp, 13.sp, 12.sp, 11.sp, 10.sp, 9.sp, 8.sp, 7.sp))
}

/** Si no entra todo se corta el nombre, nunca los puntos. */
@Composable
internal fun NameAndPoints(
    score: PlayerScore,
    style: TextStyle,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = score.name,
            modifier = Modifier.weight(1f, fill = false),
            color = SceneInk,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            style = style,
        )
        Text(text = score.points.toString(), color = SceneInk, softWrap = false, style = style)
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

/** Un borde de [color] alrededor de la carta y, con [hasOutline], una línea oscura por fuera. */
fun Modifier.cardRing(
    color: Color,
    hasOutline: Boolean = false,
): Modifier =
    drawWithContent {
        val ring = (if (hasOutline) RingSpec.Wide else RingSpec.Thin).toPx()
        if (hasOutline) drawRing(SceneInk, ring + RingSpec.Outline.toPx())
        drawRing(color, ring)
        drawContent()
    }

private object RingSpec {
    const val CORNER = 0.07f
    val Wide = 4.dp
    val Thin = 3.dp
    val Outline = 2.dp
}

/** Rellena por detrás de la carta: así no queda una línea clara entre las dos. */
private fun DrawScope.drawRing(
    color: Color,
    width: Float,
) = drawRoundRect(
    color = color,
    topLeft = Offset(-width, -width),
    size = Size(size.width + 2 * width, size.height + 2 * width),
    cornerRadius = CornerRadius(size.width * RingSpec.CORNER + width),
)

/** Una carta apagada: ahora no se puede usar. */
fun Modifier.cardDimmed(): Modifier =
    drawWithContent {
        drawContent()
        drawRoundRect(SceneInk.copy(alpha = 0.22f), cornerRadius = CornerRadius(size.width * RingSpec.CORNER))
    }

private val PreviewScores = listOf(PlayerScore("Vos", 12), PlayerScore("Máquina", 9))
private val PreviewThree = PreviewScores + PlayerScore("Máquina 2", 38)
private val PreviewRingCard = CardFace.Numbered(3, CardSuit.Cups)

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
                PlayersStrip(PreviewThree, active = 1)
                TableLabel(name = "Máquina 1", detail = "61 puntos", isActive = true)
                TableSign("Le toca a Máquina 1")
                PlayingCard(PreviewRingCard, Modifier.width(60.dp).cardRing(Sky, hasOutline = true))
                TableCode(code = "482 163", description = "4 8 2 1 6 3")
                OpenSeatLabel(text = "Lugar libre")
            }
        }
    }
}
