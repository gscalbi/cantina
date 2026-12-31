package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.runtime.Immutable
import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.Spot
import ar.com.cfbc.cantina.feature.games.domain.distanceTo

/** Todo lo que se ve en la cancha en un momento. [camera] es el `progress` de [CourtCamera]. */
@Immutable
internal data class CourtScene(
    val pieces: List<CourtPiece>,
    val camera: Float = CourtCamera.THROWING,
    val aim: CourtAim? = null,
    val measure: CourtMeasure? = null,
)

/**
 * Una bocha, o el bochín si [player] es `null`. [height] es lo que está del piso. Si no se sabe cuánto giró, [spin] es
 * el de haber llegado rodando derecho desde la mano.
 */
@Immutable
internal data class CourtPiece(
    val player: BochasPlayer?,
    val spot: Spot,
    val height: Double = 0.0,
    val spin: BallSpin =
        BallSpin.Held.rolled(
            spot.x - BochasCourt.HAND.x,
            spot.y - BochasCourt.HAND.y,
            radiusOf(player),
        ),
) {
    val radius: Double get() = radiusOf(player)
}

/** La línea de puntos, desde la mano hasta [to]. En el bochazo va subiendo y termina a [height] metros del piso. */
@Immutable
internal data class CourtAim(
    val to: Spot,
    val height: Double = 0.0,
)

/**
 * El círculo alrededor de [bochin] que pasa por la bocha [closest], y una línea hasta ella. Con [rival], la mejor del
 * otro, también se dibuja una hasta esa.
 */
@Immutable
internal data class CourtMeasure(
    val bochin: Spot,
    val closest: Spot,
    val rival: Spot? = null,
)

/** El bochín y las bochas que hay en la cancha. */
internal fun BochasHand.toCourtPieces(): List<CourtPiece> =
    listOfNotNull(bochin?.let { CourtPiece(player = null, it) }) + played.map { CourtPiece(it.player, it.spot) }

/** La bocha que manda y la mejor del otro, para medirlas al terminar la mano; `null` si sigue o si se anuló. */
internal fun BochasHand.toCourtMeasure(): CourtMeasure? {
    val bochin = bochin
    val winner = result?.winner
    val closest = winner?.let(::closestOf)
    return if (bochin == null || closest == null) null else CourtMeasure(bochin, closest, closestOf(winner.rival))
}

/** Desde dónde se mira con todo quieto: al terminar la mano, tan cerca como dejen el bochín y las que suman. */
internal fun BochasHand.toCameraProgress(): Float =
    if (result == null) {
        CourtCamera.THROWING
    } else {
        val counted = scoring.ifEmpty { played }.map { it.spot }
        CourtCamera.progressToSee(listOfNotNull(bochin) + counted)
    }

private fun BochasHand.closestOf(player: BochasPlayer): Spot? =
    bochin?.let { bochin -> played.filter { it.player == player }.map { it.spot }.minByOrNull(bochin::distanceTo) }

/** La misma pieza como se veía en [shown], si estaba ahí: así no pierde el giro. */
internal fun CourtPiece.keepingSpinOf(shown: List<CourtPiece>): CourtPiece =
    shown.find { it.player == player && it.spot == spot } ?: this

private fun radiusOf(player: BochasPlayer?): Double =
    if (player == null) BochasCourt.BOCHIN_RADIUS else BochasCourt.BOCHA_RADIUS
