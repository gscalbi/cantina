package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.round
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.card_clubs
import ar.com.cfbc.cantina.core.designsystem.generated.resources.card_coins
import ar.com.cfbc.cantina.core.designsystem.generated.resources.card_cups
import ar.com.cfbc.cantina.core.designsystem.generated.resources.card_face_down
import ar.com.cfbc.cantina.core.designsystem.generated.resources.card_joker
import ar.com.cfbc.cantina.core.designsystem.generated.resources.card_swords
import ar.com.cfbc.cantina.core.designsystem.generated.resources.escudo_cfbc
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

internal object CardSpec {
    const val WIDTH = 100f
    const val HEIGHT = 154f
    const val KNAVE = 10
    const val HORSE = 11
    const val KING = 12
    const val CREST_SIZE = 34f
    val Center = Offset(50f, 77f)
    val CrestCorner = Offset(33f, 60f)
}

enum class CardSuit(
    internal val cardName: StringResource,
) {
    Coins(Res.string.card_coins),
    Cups(Res.string.card_cups),
    Swords(Res.string.card_swords),
    Clubs(Res.string.card_clubs),
}

/** Lo que muestra una carta boca arriba. */
sealed interface CardFace {
    /** [number] va de 1 a 12: 10 es la sota, 11 el caballo y 12 el rey. */
    data class Numbered(
        val number: Int,
        val suit: CardSuit,
    ) : CardFace

    data object Joker : CardFace
}

private object IndexSpec {
    const val SIZE = 20f
    const val FIGURE_SIZE = 17f
    const val JOKER = "C"
    val Baseline = Offset(13f, 24f)
    val Spacing = (-0.05).em
}

/** Un naipe del mazo propio; sin [face], boca abajo. El ancho lo pone quien lo usa y el dibujo es nítido en todos. */
@Composable
fun PlayingCard(
    face: CardFace?,
    modifier: Modifier = Modifier,
) = PlayingCard(face, rememberCardBacks(), modifier)

@Composable
internal fun PlayingCard(
    face: CardFace?,
    backs: CardBacks,
    modifier: Modifier = Modifier,
) {
    val name = cardName(face)
    val named =
        modifier.semantics {
            contentDescription = name
            role = Role.Image
        }
    if (face == null) CardBack(backs, named) else CardFront(face, named)
}

@Composable
private fun cardName(face: CardFace?): String =
    when (face) {
        null -> stringResource(Res.string.card_face_down)
        CardFace.Joker -> stringResource(Res.string.card_joker)
        is CardFace.Numbered -> stringResource(face.suit.cardName, face.number)
    }

@Composable
private fun CardFront(
    face: CardFace,
    modifier: Modifier,
) {
    val measurer = rememberTextMeasurer()
    val index = if (face is CardFace.Numbered) face.number.toString() else IndexSpec.JOKER
    val indexSize = if (index.length > 1) IndexSpec.FIGURE_SIZE else IndexSpec.SIZE
    val style = MaterialTheme.typography.titleSmall.copy(color = SceneInk, letterSpacing = IndexSpec.Spacing)
    Spacer(
        modifier.aspectRatio(CardSpec.WIDTH / CardSpec.HEIGHT).drawWithCache {
            val unit = size.width / CardSpec.WIDTH
            // El tamaño sale del ancho de la carta: la letra grande del sistema no lo cambia.
            val text = measurer.measure(index, style.copy(fontSize = (indexSize * unit).toSp()))
            val corner = IndexSpec.Baseline * unit - Offset(text.size.width / 2f, text.firstBaseline)
            drawOnce {
                inCardUnits { drawCardFace(face) }
                drawText(text, topLeft = corner)
                rotate(degrees = 180f) { drawText(text, topLeft = corner) }
            }
        },
    )
}

@Composable
private fun CardBack(
    backs: CardBacks,
    modifier: Modifier,
) = Spacer(modifier.aspectRatio(CardSpec.WIDTH / CardSpec.HEIGHT).drawWithCache { drawRaster(backs.at(this)) })

/** El dorso ya dibujado en cada tamaño: al repartir aparecen treinta juntos y son todos iguales. */
internal class CardBacks(
    private val crest: ImageBitmap,
) {
    private val images = mutableMapOf<Size, ImageBitmap>()

    fun at(scope: CacheDrawScope): ImageBitmap = images.getOrPut(scope.size) { scope.rasterize() }

    private fun CacheDrawScope.rasterize(): ImageBitmap {
        val unit = size.width / CardSpec.WIDTH
        val crestSide = (CardSpec.CREST_SIZE * unit).roundToInt()
        val corner = (CardSpec.CrestCorner * unit).round()
        val smallCrest = crest.shrunkTo(crestSide)
        return raster {
            inCardUnits { drawCardBack() }
            drawImage(smallCrest, dstOffset = corner, dstSize = IntSize(crestSide, crestSide))
        }
    }
}

@Composable
internal fun rememberCardBacks(): CardBacks {
    val crest = imageResource(Res.drawable.escudo_cfbc)
    return remember(crest) { CardBacks(crest) }
}

private fun DrawScope.inCardUnits(block: DrawScope.() -> Unit) =
    scale(size.width / CardSpec.WIDTH, pivot = Offset.Zero, block = block)

@Preview(widthDp = 760)
@Composable
private fun DeckPreview() {
    CantinaTheme {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CardSuit.entries.forEach { suit ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (number in 1..CardSpec.KING) {
                        PlayingCard(CardFace.Numbered(number, suit), Modifier.width(56.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlayingCard(face = null, modifier = Modifier.width(56.dp))
                PlayingCard(face = CardFace.Joker, modifier = Modifier.width(56.dp))
            }
        }
    }
}
