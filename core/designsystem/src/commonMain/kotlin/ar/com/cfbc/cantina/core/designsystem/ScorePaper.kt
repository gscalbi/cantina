package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_rival
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_you
import org.jetbrains.compose.resources.stringResource

private object MatchSpec {
    const val PER_SQUARE = 5
    const val SQUARE = 32f
    const val MARGIN = 2f
    const val OUTLINE = 4.6f
    const val STICK = 2.4f
    const val HEAD = 2.9f
    const val HEAD_OUTLINE = 1f
    const val MANY_POINTS = 15
    val Size = 24.dp
    val SmallSize = 20.dp

    // Cabeza y punta de cada fósforo: los cuatro lados y la diagonal.
    val Sticks =
        listOf(
            Offset(2f, 4f) to Offset(2f, 24f),
            Offset(4f, 2f) to Offset(24f, 2f),
            Offset(26f, 4f) to Offset(26f, 24f),
            Offset(4f, 26f) to Offset(24f, 26f),
            Offset(4f, 24f) to Offset(24f, 4f),
        )
}

private object PaperSpec {
    const val TILT = 2f
    val Width = 112.dp
    val MinHeight = 146.dp
    val Border = 2.5.dp
    val Start = 12.5.dp
    val End = 8.5.dp

    /** Lo más chica que queda la letra: con esto entra «Máquina 29» y un nombre más largo se corta. */
    val MinText = 14.dp
    val Shape = RoundedCornerShape(6.dp)
}

data class PlayerScore(
    val name: String,
    val points: Int,
)

/**
 * El papel blanco del truco: nombre y puntos, con los fósforos debajo de cada uno. Con letra grande o en una mesa baja
 * va [ScoreStrip] (design/app/NOTAS.md).
 */
@Composable
fun ScorePaper(
    scores: List<PlayerScore>,
    modifier: Modifier = Modifier,
) {
    val hasMany = scores.any { it.points > MatchSpec.MANY_POINTS }
    val matchSize = if (hasMany) MatchSpec.SmallSize else MatchSpec.Size
    val style = fittingStyle(scores, MaterialTheme.typography.labelMedium)
    Column(
        modifier =
            modifier
                .rotate(PaperSpec.TILT)
                .width(PaperSpec.Width)
                .heightIn(min = PaperSpec.MinHeight)
                .background(CardPaper, PaperSpec.Shape)
                .border(PaperSpec.Border, SceneInk, PaperSpec.Shape)
                .padding(start = PaperSpec.Start, end = PaperSpec.End, top = 10.5.dp, bottom = 10.5.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        scores.forEach { score ->
            Column {
                NameAndPoints(score, style)
                Matches(points = score.points, squareSize = matchSize)
            }
        }
    }
}

/**
 * El papel no se ensancha, porque taparía las cartas: si «Máquina 29» no entra, la letra baja lo justo para todos,
 * hasta [PaperSpec.MinText].
 */
@Composable
private fun fittingStyle(
    scores: List<PlayerScore>,
    style: TextStyle,
): TextStyle {
    val measurer = rememberTextMeasurer()
    val widest =
        scores.maxOfOrNull { measurer.measure("${it.name}  ${it.points}", style, softWrap = false).size.width } ?: 0
    return with(LocalDensity.current) {
        val room = (PaperSpec.Width - PaperSpec.Start - PaperSpec.End).toPx()
        if (widest <= room) return style
        val chosen = style.fontSize.toPx()
        val least = minOf(PaperSpec.MinText.toPx(), chosen)
        style.copy(fontSize = (chosen * room / widest).coerceAtLeast(least).toSp())
    }
}

/** Cinco fósforos por cuadrado, el quinto en diagonal. Es adorno: los puntos se leen al lado. */
@Composable
internal fun Matches(
    points: Int,
    squareSize: Dp = MatchSpec.SmallSize,
) {
    FlowRow(modifier = Modifier.heightIn(min = squareSize)) {
        repeat((points + MatchSpec.PER_SQUARE - 1) / MatchSpec.PER_SQUARE) { index ->
            val count = (points - index * MatchSpec.PER_SQUARE).coerceAtMost(MatchSpec.PER_SQUARE)
            Spacer(
                Modifier.size(squareSize).drawWithCache { drawOnce { drawSquare(count) } },
            )
        }
    }
}

private fun DrawScope.drawSquare(count: Int) =
    scale(size.width / MatchSpec.SQUARE, pivot = Offset.Zero) {
        translate(MatchSpec.MARGIN, MatchSpec.MARGIN) {
            MatchSpec.Sticks.take(count).forEach { (head, tip) -> drawMatch(head, tip) }
        }
    }

private fun DrawScope.drawMatch(
    head: Offset,
    tip: Offset,
) {
    drawLine(SceneInk, head, tip, MatchSpec.OUTLINE, StrokeCap.Round)
    drawLine(MatchWood, head, tip, MatchSpec.STICK, StrokeCap.Round)
    drawCircle(CardRed, MatchSpec.HEAD, head)
    drawCircle(SceneInk, MatchSpec.HEAD, head, style = Stroke(MatchSpec.HEAD_OUTLINE))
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

@Preview
@Composable
private fun ScorePaperPreview() = ScorePaperSample(you = 12, rival = 9)

@Preview
@Composable
private fun ScorePaperManyPreview() = ScorePaperSample(you = 30, rival = 29)

@Composable
private fun ScorePaperSample(
    you: Int,
    rival: Int,
) {
    CantinaTheme {
        Box(modifier = Modifier.cloth().padding(16.dp)) {
            ScorePaper(
                listOf(
                    PlayerScore(stringResource(Res.string.sample_you), you),
                    PlayerScore(stringResource(Res.string.sample_rival), rival),
                ),
            )
        }
    }
}
