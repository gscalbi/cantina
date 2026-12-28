package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.PathParser

// El mazo de design/app/naipes.js, en unidades de la carta: 100 × 154. Cada palo y cada figura se dibuja una vez.

private object ArtSpec {
    const val LINE = 2.4f
    const val EDGE = 2.6f
    const val FRAME = 1.6f
    const val ACE_SCALE = 1.6f
    const val PIP_SCALE = 0.64f
    const val SMALL_PIP_SCALE = 0.56f
    const val LAST_BIG_PIP = 5
    const val INDEX_PIP_SCALE = 0.36f
    const val FIGURE_SCALE = 0.82f
    const val BLADE_TILT = 38f
    const val BACK_TILE = 16f
    const val BACK_STRIPE = 8f
    val PairColumns = listOf(38f, 62f)
    val IndexPip = Offset(13.5f, 35f)

    // Tapa el recuadro debajo del palo, sin llegar al borde de la carta.
    val IndexPatch = Rect(8f, 30f, 19f, 43f)
    val FigureCorner = Offset(9f, 11f)
}

/** Color de una pieza que cambia con el palo. */
private val SuitTone = Color.Unspecified

/** Un relleno con su trazo encima. Transparente es que no lo lleva. */
private class Piece(
    private val path: Path,
    private val fill: Color,
    private val line: Color,
    width: Float,
    cap: StrokeCap,
) {
    private val stroke = Stroke(width = width, cap = cap, join = StrokeJoin.Round)

    fun DrawScope.draw(tone: Color) {
        if (fill != Color.Transparent) drawPath(path, fill.takeOrElse { tone })
        if (line != Color.Transparent) drawPath(path, line.takeOrElse { tone }, style = stroke)
    }
}

private fun piece(
    data: String,
    fill: Color = Color.Transparent,
    line: Color = SceneInk,
    width: Float = ArtSpec.LINE,
    cap: StrokeCap = StrokeCap.Round,
) = Piece(PathParser().parsePathString(data).toPath(), fill, line, width, cap)

private fun dot(
    x: Float,
    y: Float,
    radius: Float,
    fill: Color = SceneInk,
    line: Color = Color.Transparent,
    width: Float = ArtSpec.LINE,
) = Piece(Path().apply { addOval(Rect(Offset(x, y), radius)) }, fill, line, width, StrokeCap.Butt)

private fun roundRect(
    bounds: Rect,
    radius: Float,
) = Path().apply { addRoundRect(RoundRect(bounds, radius, radius)) }

private fun DrawScope.drawPieces(
    pieces: List<Piece>,
    tone: Color = SceneInk,
) = pieces.forEach { with(it) { draw(tone) } }

// Palos, centrados en 0

private val CoinPip =
    listOf(
        dot(0f, 0f, 18f, CardGold, SceneInk, 2.6f),
        dot(0f, 0f, 12f, CardGoldLight, SceneInk, 1.6f),
        piece("M0-8 2.4-2.6 8 0 2.4 2.6 0 8-2.4 2.6-8 0-2.4-2.6Z", CardGoldDark, width = 1.2f),
    )

private val CupPip =
    listOf(
        piece("M-13-17H13C13-3 8 3 0 4-8 3-13-3-13-17Z", CardRed, width = 2.6f),
        piece("M-12-11H12", line = CardGold, width = 4f, cap = StrokeCap.Butt),
        piece("M-13-17H13", width = 2.6f),
        piece("M-3 4H3V11C8 12 10 14 10 18H-10C-10 14-8 12-3 11Z", CardGold),
    )

private val SwordPip =
    listOf(
        piece("M-3.6 7V-15L0-22 3.6-15V7Z", CardBlade),
        piece("M0-15V5", line = CardPaper, width = 1.6f, cap = StrokeCap.Butt),
        piece("M-10 7H10", width = 7f),
        piece("M-10 7H10", line = CardGold, width = 3f),
        piece("M0 11V19", width = 6.5f),
        piece("M0 11V18", line = CardFrame, width = 2.6f),
    )

private val ClubPip =
    listOf(
        piece(
            "M-5-19C-1-22 4-21 6-17 9-12 5-8 6-4 9-3 9 1 6 2 5 8 5 14 3 20H-3" +
                "C-4 14-4 9-5 4-9 4-10-1-6-3-8-9-9-15-5-19Z",
            CardGreen,
            width = 2.5f,
        ),
        piece("M1-14C3-9 0-4 1 4", line = CardGreenLight, width = 2.2f),
    )

private class SuitArt(
    val pip: List<Piece>,
    val tone: Color,
    val tilt: Float,
    gaps: Int,
) {
    val frame = framePiece(gaps)
}

private val SuitArts =
    mapOf(
        CardSuit.Coins to SuitArt(CoinPip, CardGold, tilt = 0f, gaps = 0),
        CardSuit.Cups to SuitArt(CupPip, CardRed, tilt = 0f, gaps = 1),
        CardSuit.Swords to SuitArt(SwordPip, CardBlue, ArtSpec.BLADE_TILT, gaps = 2),
        CardSuit.Clubs to SuitArt(ClubPip, CardGreen, ArtSpec.BLADE_TILT, gaps = 3),
    )

private val CardSuit.art get() = SuitArts.getValue(this)

/** El recuadro. Sus cortes dicen el palo, como en el mazo español: oro 0, copa 1, espada 2 y basto 3. */
private fun framePiece(gaps: Int): Piece {
    val halfGap = 4f
    val centers = List(gaps) { 50f + (it - (gaps - 1) / 2f) * 16f }
    val starts = listOf(26f) + centers.map { it + halfGap }
    val ends = centers.map { it - halfGap } + 74f
    val dashes = listOf(18f, 136f).flatMap { y -> starts.zip(ends) { from, to -> "M$from ${y}H$to" } }
    return piece(
        data = dashes.joinToString("") + "M12 36V118M88 36V118",
        line = CardFrame,
        width = ArtSpec.FRAME,
        cap = StrokeCap.Butt,
    )
}

// Números del 2 al 9

private val PipSpots =
    mapOf(
        2 to listOf(50f to 46f, 50f to 108f),
        3 to listOf(50f to 38f, 50f to 77f, 50f to 116f),
        4 to pairs(48f, 106f),
        5 to pairs(46f) + (50f to 77f) + pairs(108f),
        6 to pairs(42f, 77f, 112f),
        7 to pairs(42f) + (50f to 59f) + pairs(79f, 114f),
        8 to pairs(40f, 65f, 90f, 115f),
        9 to pairs(40f, 65f) + (50f to 77f) + pairs(91f, 116f),
    )

private fun pairs(vararg rows: Float) = rows.flatMap { y -> ArtSpec.PairColumns.map { x -> x to y } }

// Figuras

private val Body = piece("M22 134C22 108 31 92 50 92S78 108 78 134Z", SuitTone)

private val Knave =
    listOf(
        Body,
        piece("M50 94V134"),
        piece("M41 95 50 104 59 95", CardPaper),
        piece("M32 62C30 78 32 88 37 90H63C68 88 70 78 68 62Z", CardHair),
        piece("M37 60H63V74C63 85 57 91 50 91S37 85 37 74Z", CardSkin),
        dot(44f, 71f, 2f),
        dot(56f, 71f, 2f),
        piece("M46 81C49 84 52 84 55 81"),
        piece("M29 60C30 46 44 40 56 42 66 44 72 52 71 60Z", SuitTone),
        piece("M62 45C68 34 78 32 82 36 80 44 74 50 66 52Z", CardPaper),
    )

private const val BRIDLE = "M27 77C32 77 36 82 36 90M36 79 55 68"

private val Horse =
    listOf(
        piece(
            "M70 134C75 112 76 86 66 66 60 54 53 49 49 38L42 48C34 53 28 66 20 82 17 89 22 97 29 95 36 94 " +
                "41 89 48 90 45 104 35 116 32 134Z",
            CardHorse,
        ),
        piece("M49 38C62 46 74 60 77 80 80 98 77 116 76 134H64C68 112 69 86 60 68 55 58 50 50 49 38Z", CardMane),
        dot(41f, 63f, 2.8f),
        piece(BRIDLE, width = 5.4f, cap = StrokeCap.Butt),
        piece(BRIDLE, line = SuitTone, width = 2.6f, cap = StrokeCap.Butt),
        piece("M23 88 26 90"),
    )

private val King =
    listOf(
        Body,
        piece("M34 97C38 91 62 91 66 97L61 108C54 112 46 112 39 108Z", CardPaper),
        piece("M42 101V105M50 102V107M58 101V105"),
        piece("M35 60H65V74C65 86 58 92 50 92S35 86 35 74Z", CardSkin),
        piece("M35 70C38 78 42 76 50 76S62 78 65 70V80C65 94 57 100 50 100S35 94 35 80Z", CardPaper),
        piece("M45 83C48 85 52 85 55 83"),
        dot(43.5f, 68f, 2f),
        dot(56.5f, 68f, 2f),
        piece("M32 60 29 39 40 48 50 34 60 48 71 39 68 60Z", CardGold),
        dot(50f, 53f, 2.8f, CardRed, SceneInk, 1.4f),
    )

private class Figure(
    val pieces: List<Piece>,
    val pipAt: Offset,
    val pipScale: Float,
)

private val Figures =
    mapOf(
        CardSpec.KNAVE to Figure(Knave, Offset(68f, 120f), 0.7f),
        CardSpec.HORSE to Figure(Horse, Offset(44f, 118f), 0.78f),
        CardSpec.KING to Figure(King, Offset(50f, 122f), 0.62f),
    )

private val JokerPieces =
    listOf(
        piece("M26 122C26 104 36 97 50 97S74 104 74 122Z", CardSky),
        piece("M50 97V122"),
        piece("M34 98 41 110 50 99 59 110 66 98C60 93 40 93 34 98Z", CardPaper),
        piece("M36 66H64V78C64 90 58 96 50 96S36 90 36 78Z", CardSkin),
        dot(43.5f, 75f, 2.1f),
        dot(56.5f, 75f, 2.1f),
        piece("M42 83C46 90 54 90 58 83Z", CardPaper),
        piece("M34 68C30 56 24 52 18 58 20 42 34 36 50 48V68Z", CardSky),
        piece("M66 68C70 56 76 52 82 58 80 42 66 36 50 48V68Z", CardPaper),
        piece("M32 68H68"),
        dot(18f, 60f, 4.4f, CardGold, SceneInk),
        dot(82f, 60f, 4.4f, CardGold, SceneInk),
    )

// Papel y dorso

private val CardOutline =
    Piece(
        path = roundRect(Rect(1.5f, 1.5f, 98.5f, 152.5f), radius = 9f),
        fill = CardPaper,
        line = SceneInk,
        width = ArtSpec.EDGE,
        cap = StrokeCap.Butt,
    )

private val BackArea = roundRect(Rect(8f, 8f, 92f, 146f), radius = 5f)

/** El cuadrillé como una sola figura: así los cruces no se oscurecen ni se ven uniones entre cuadros. */
private val BackStripes =
    Path().apply {
        val stripes = Path()
        for (column in 0..(CardSpec.WIDTH / ArtSpec.BACK_TILE).toInt()) {
            stripes.addRect(Rect(Offset(column * ArtSpec.BACK_TILE, 0f), Size(ArtSpec.BACK_STRIPE, CardSpec.HEIGHT)))
        }
        for (row in 0..(CardSpec.HEIGHT / ArtSpec.BACK_TILE).toInt()) {
            stripes.addRect(Rect(Offset(0f, row * ArtSpec.BACK_TILE), Size(CardSpec.WIDTH, ArtSpec.BACK_STRIPE)))
        }
        op(stripes, BackArea, PathOperation.Intersect)
    }

private val BackPieces =
    listOf(
        CardOutline,
        Piece(BackArea, CardBackBase, Color.Transparent, width = 0f, cap = StrokeCap.Butt),
        Piece(BackStripes, CardBackStripe, Color.Transparent, width = 0f, cap = StrokeCap.Butt),
        Piece(BackArea, Color.Transparent, CardFrame, ArtSpec.FRAME, StrokeCap.Butt),
        dot(50f, 77f, 25f, CardPaper, CardFrame, ArtSpec.FRAME),
    )

/** El dorso sin el escudo, que es una imagen y se dibuja aparte. */
internal fun DrawScope.drawCardBack() = drawPieces(BackPieces)

/** La cara sin el número de las esquinas, que es texto y se dibuja aparte. */
internal fun DrawScope.drawCardFace(face: CardFace) {
    drawPieces(listOf(CardOutline))
    when (face) {
        CardFace.Joker -> {
            drawPieces(listOf(CardSuit.Coins.art.frame))
            drawPieces(JokerPieces)
        }

        is CardFace.Numbered -> {
            drawPieces(listOf(face.suit.art.frame))
            drawCenter(face)
            drawIndexPip(face.suit)
            withTransform({ rotate(degrees = 180f, pivot = CardSpec.Center) }) { drawIndexPip(face.suit) }
        }
    }
}

private fun DrawScope.drawCenter(face: CardFace.Numbered) {
    val suit = face.suit
    val figure = Figures[face.number]
    if (figure != null) {
        withTransform({
            translate(ArtSpec.FigureCorner.x, ArtSpec.FigureCorner.y)
            scale(ArtSpec.FIGURE_SCALE, ArtSpec.FIGURE_SCALE, Offset.Zero)
        }) {
            drawPieces(figure.pieces, suit.art.tone)
            drawPip(suit, figure.pipAt, figure.pipScale)
        }
    } else if (face.number == 1) {
        drawPip(suit, CardSpec.Center, ArtSpec.ACE_SCALE)
    } else {
        val scale = if (face.number > ArtSpec.LAST_BIG_PIP) ArtSpec.SMALL_PIP_SCALE else ArtSpec.PIP_SCALE
        PipSpots.getValue(face.number).forEach { (x, y) -> drawPip(suit, Offset(x, y), scale) }
    }
}

private fun DrawScope.drawIndexPip(suit: CardSuit) {
    drawRect(CardPaper, ArtSpec.IndexPatch.topLeft, ArtSpec.IndexPatch.size)
    drawPip(suit, ArtSpec.IndexPip, ArtSpec.INDEX_PIP_SCALE)
}

private fun DrawScope.drawPip(
    suit: CardSuit,
    at: Offset,
    scale: Float,
) = withTransform({
    translate(at.x, at.y)
    scale(scale, scale, Offset.Zero)
    rotate(suit.art.tilt, Offset.Zero)
}) { drawPieces(suit.art.pip) }
