package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasRoll
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.Spot
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan

/** Las medidas del gesto que se probó y se eligió, en dp. */
private object PullSpec {
    /** Menos que esto hacia abajo no tira: así se cancela. */
    const val LEAST_DOWN = 8f

    /** Hasta acá sale con la fuerza mínima. */
    const val SLACK = 14f
    const val LONGEST = 184f

    /** Con menos lugar, un temblor del dedo cambiaría mucho la fuerza. */
    const val SHORTEST = 80f

    /** Apunta más despacio que el dedo, para poder afinar. */
    const val TURN = 0.42f
    const val MAX_ANGLE = 0.3f

    // La línea muestra cuánta fuerza lleva, no dónde va a parar.
    const val LINE_SHORTEST = 2.4
    const val LINE_GROWTH = 4.6
    const val FLIGHT_LOWEST = 0.45
    const val FLIGHT_GROWTH = 0.9
}

/** El tiro que saldría si se soltara el dedo ahora, en las medidas de [BochasMove]. */
internal data class ThrowPull(
    val aim: Int,
    val power: Int,
)

/**
 * El tiro de haber llevado el dedo [dx] a la derecha y [dy] hacia abajo; `null` si volvió a donde empezó. Con [reach]
 * sale con toda la fuerza. Todo en dp.
 */
internal fun pullOf(
    dx: Float,
    dy: Float,
    reach: Float,
): ThrowPull? {
    if (dy <= PullSpec.LEAST_DOWN) return null
    val angle = (atan2(-dx, dy) * PullSpec.TURN).coerceIn(-PullSpec.MAX_ANGLE, PullSpec.MAX_ANGLE)
    val aim = tan(angle) / BochasRoll.MAX_SLOPE * BochasMove.MAX_AIM
    val power = (hypot(dx, dy) - PullSpec.SLACK) / (reach - PullSpec.SLACK) * BochasMove.MAX_POWER
    return ThrowPull(
        aim = aim.roundToInt().coerceIn(-BochasMove.MAX_AIM, BochasMove.MAX_AIM),
        power = power.roundToInt().coerceIn(0, BochasMove.MAX_POWER),
    )
}

/** Cuánto hay que llevar el dedo para toda la fuerza, con [room] dp entre donde se apoyó y el borde de abajo. */
internal fun reachWithin(room: Float): Float = room.coerceIn(PullSpec.SHORTEST, PullSpec.LONGEST)

/** La línea de puntos: hacia dónde sale y, por lo larga, con cuánta fuerza. */
internal fun ThrowPull.toCourtAim(kind: BochasThrow): CourtAim {
    val power = power.toDouble() / BochasMove.MAX_POWER
    val slope = aim * BochasRoll.MAX_SLOPE / BochasMove.MAX_AIM
    val ahead = (PullSpec.LINE_SHORTEST + power * PullSpec.LINE_GROWTH) / sqrt(1 + slope * slope)
    return CourtAim(
        to = Spot(x = BochasCourt.HAND.x + slope * ahead, y = BochasCourt.HAND.y + ahead),
        height = if (kind == BochasThrow.BOCHAZO) PullSpec.FLIGHT_LOWEST + power * PullSpec.FLIGHT_GROWTH else 0.0,
    )
}
