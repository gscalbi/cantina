package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Las copas del podio, del primero al tercero. [stepHeight] es lo que sigue su escalón debajo del texto. */
enum class Trophy(
    internal val color: Color,
    internal val width: Dp,
    internal val stepHeight: Dp,
) {
    Gold(TrophyGold, 56.dp, 46.dp),
    Silver(TrophySilver, 44.dp, 18.dp),
    Bronze(TrophyBronze, 40.dp, 10.dp),
}

private object TrophySpec {
    const val WIDTH = 60f
    const val HEIGHT = 62f
    const val LINE = 3f
    const val HANDLE_LINE = 3.4f
    const val SHINE_ALPHA = 0.8f
    val Handles = path("M14 12H4c0 14 5 18 13 19M46 12h10c0 14-5 18-13 19")
    val Bowl = path("M13 5h34c1 20-4 33-17 34C17 38 12 25 13 5Z")
    val Shine = path("M20 11c0 9 1 15 4 19")
    val Stem = path("M27 39h6v9h-6z")
    val Base = path("M17 48h26v9H17z")

    private fun path(data: String) = PathParser().parsePathString(data).toPath()
}

/** El dibujo de una copa. Es decorativo. */
@Composable
fun TrophyArt(
    trophy: Trophy,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier.aspectRatio(TrophySpec.WIDTH / TrophySpec.HEIGHT).drawBehind {
            scale(size.width / TrophySpec.WIDTH, pivot = Offset.Zero) { drawTrophy(trophy.color) }
        },
    )
}

private fun DrawScope.drawTrophy(color: Color) {
    val line = Stroke(TrophySpec.LINE, join = StrokeJoin.Round)
    val round = Stroke(TrophySpec.HANDLE_LINE, cap = StrokeCap.Round)
    drawPath(TrophySpec.Handles, SceneInk, style = round)
    drawPath(TrophySpec.Bowl, color)
    drawPath(TrophySpec.Bowl, SceneInk, style = line)
    drawPath(TrophySpec.Shine, Color.White, TrophySpec.SHINE_ALPHA, round)
    drawPath(TrophySpec.Stem, color)
    drawPath(TrophySpec.Stem, SceneInk, style = line)
    drawPath(TrophySpec.Base, TrophyWood)
    drawPath(TrophySpec.Base, SceneInk, style = line)
}

/** Quien está en el podio. [description] es lo que dice el lector de pantalla. */
data class PodiumPlace(
    val name: String,
    val value: String,
    val description: String,
    val isMine: Boolean = false,
)

private object PodiumSpec {
    const val MAX_NAME_LINES = 3
    const val MIN_NAME_SCALE = 0.8f

    /** De izquierda a derecha. */
    val Order = listOf(Trophy.Silver, Trophy.Gold, Trophy.Bronze)
}

private val PodiumGap = 8.dp
private val NamePadding = 5.dp
private val StepLine = 2.5.dp
private val StepShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)

/**
 * Los tres primeros sobre el mantel. [places] va del primero al tercero. El lugar que falta queda con su número y sin
 * copa: el podio mide lo mismo con uno, con tres o mientras carga.
 */
@Composable
fun Podium(
    places: List<PodiumPlace>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.cloth().padding(horizontal = 20.dp).padding(top = 28.dp)) {
            val stepWidth = (maxWidth - PodiumGap * (PodiumSpec.Order.size - 1)) / PodiumSpec.Order.size
            val names = rememberNameSize(places, stepWidth - NamePadding * 2)
            Row(
                modifier = Modifier.semantics { isTraversalGroup = true },
                horizontalArrangement = Arrangement.spacedBy(PodiumGap),
                verticalAlignment = Alignment.Bottom,
            ) {
                PodiumSpec.Order.forEach { trophy ->
                    Step(trophy, places.getOrNull(trophy.ordinal), names, Modifier.width(stepWidth))
                }
            }
        }
        HorizontalDivider(thickness = StepLine, color = Ink)
    }
}

/**
 * Cómo van los tres nombres: la misma letra y, con el valor debajo, el alto del más largo. Así el primero siempre
 * queda arriba.
 */
private class NameSize(
    val style: TextStyle,
    val height: Dp,
)

/** Si un apellido largo no entra en un renglón, la letra baja un poco antes de partirlo. */
@Composable
private fun rememberNameSize(
    places: List<PodiumPlace>,
    width: Dp,
): NameSize {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val valueStyle = MaterialTheme.typography.bodyLarge
    val style = valueStyle.copy(fontWeight = FontWeight.Bold)
    val names = places.map { it.name }.ifEmpty { listOf("") }
    return remember(names, width, density, style) {
        with(density) {
            val longestWord = names.maxOf { measurer.measure(it, style).multiParagraph.minIntrinsicWidth }
            val scale = (width.toPx() / longestWord.coerceAtLeast(1f)).coerceIn(PodiumSpec.MIN_NAME_SCALE, 1f)
            val fitted = style.copy(fontSize = style.fontSize * scale)
            val constraints = Constraints(maxWidth = width.roundToPx())
            val height =
                names.maxOf {
                    measurer
                        .measure(
                            it,
                            fitted,
                            maxLines = PodiumSpec.MAX_NAME_LINES,
                            constraints = constraints,
                        ).size.height
                }
            NameSize(fitted, (height + measurer.measure("0", valueStyle).size.height).toDp())
        }
    }
}

@Composable
private fun Step(
    trophy: Trophy,
    place: PodiumPlace?,
    names: NameSize,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier.clearAndSetSemantics {
                if (place != null) {
                    contentDescription = place.description
                    traversalIndex = trophy.ordinal.toFloat()
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.height(trophy.width * (TrophySpec.HEIGHT / TrophySpec.WIDTH))) {
            if (place != null) TrophyArt(trophy, Modifier.width(trophy.width))
        }
        Surface(
            modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
            shape = StepShape,
            color = if (place?.isMine == true) Pale else Color.White,
            border = BorderStroke(StepLine, Ink),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = NamePadding).padding(top = 8.dp, bottom = trophy.stepHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = (trophy.ordinal + 1).toString(), style = MaterialTheme.typography.headlineMedium)
                Column(
                    modifier = Modifier.heightIn(min = names.height),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = place?.name.orEmpty(),
                        style = names.style,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = PodiumSpec.MAX_NAME_LINES,
                    )
                    Text(text = place?.value.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun PodiumPreview(vararg names: String) {
    CantinaTheme {
        Podium(names.map { PodiumPlace(it, value = "05:48", description = it, isMine = it == names.last()) })
    }
}

@Preview
@Composable
private fun PodiumFullPreview() = PodiumPreview("Elsa P.", "Maximiliano Fernández", "Beto F.")

@Preview
@Composable
private fun PodiumOnePreview() = PodiumPreview("Elsa P.")

@Preview
@Composable
private fun PodiumEmptyPreview() = PodiumPreview()
