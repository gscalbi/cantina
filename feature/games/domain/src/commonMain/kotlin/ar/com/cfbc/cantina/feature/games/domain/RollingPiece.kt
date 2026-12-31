package ar.com.cfbc.cantina.feature.games.domain

import kotlin.math.max
import kotlin.math.sqrt

/** Una bocha o el bochín mientras se mueve. [player] es `null` en el bochín y [height] lo que está del piso. */
class RollingPiece internal constructor(
    val player: BochasPlayer?,
    x: Double,
    y: Double,
) {
    var x: Double = x
        internal set
    var y: Double = y
        internal set
    var height: Double = 0.0
        internal set

    /** Se anuló: llegó al fondo sin tocar nada. El bochín nunca se anula así. */
    var isOut: Boolean = false
        internal set

    val radius: Double get() = if (player == null) BochasCourt.BOCHIN_RADIUS else BochasCourt.BOCHA_RADIUS

    internal var speedX = 0.0
    internal var speedY = 0.0
    internal var speedUp = 0.0
    internal val mass: Double get() = if (player == null) BOCHIN_MASS else 1.0
    internal val isAirborne: Boolean get() = height > 0.0 || speedUp > 0.0
    internal val isMoving: Boolean get() = !isOut && (isAirborne || speedX != 0.0 || speedY != 0.0)

    internal companion object {
        private const val BOCHIN_MASS = 0.18

        const val ROLLING_DRAG = 1.1
        const val SOFT_LANDING = 1.5
        const val GROUND_BOUNCE = 0.22
        const val LANDING_GRIP = 0.72

        /** Hasta acá se tocan sin encimarse. */
        const val TOUCHING = 1e-6
    }
}

internal fun RollingPiece.slowDown() {
    if (isAirborne) {
        speedUp -= BochasRoll.GRAVITY * BochasRoll.STEP_SECONDS
        height += speedUp * BochasRoll.STEP_SECONDS
        if (height <= 0.0) land()
    } else {
        val speed = sqrt(speedX * speedX + speedY * speedY)
        val kept = max(0.0, speed - RollingPiece.ROLLING_DRAG * BochasRoll.STEP_SECONDS) / speed
        speedX *= kept
        speedY *= kept
    }
}

private fun RollingPiece.land() {
    height = 0.0
    speedUp = if (speedUp < -RollingPiece.SOFT_LANDING) -speedUp * RollingPiece.GROUND_BOUNCE else 0.0
    speedX *= RollingPiece.LANDING_GRIP
    speedY *= RollingPiece.LANDING_GRIP
}

internal fun RollingPiece.keepInside() {
    x = x.coerceIn(radius, BochasCourt.WIDTH - radius)
    y = y.coerceIn(radius, BochasCourt.LENGTH - radius)
}

/** Mitad cada una. Devuelve si hizo falta. */
internal fun separate(
    a: RollingPiece,
    b: RollingPiece,
): Boolean {
    val overlap = overlapOf(a, b)
    if (overlap <= RollingPiece.TOUCHING) return false
    val (nx, ny) = directionFrom(a, b)
    a.x -= nx * overlap / 2
    a.y -= ny * overlap / 2
    b.x += nx * overlap / 2
    b.y += ny * overlap / 2
    return true
}

/** Cuánto habría que separarlas en el piso para que no se toquen. Negativo o cero si no se tocan. */
internal fun overlapOf(
    a: RollingPiece,
    b: RollingPiece,
): Double {
    val rise = b.height + b.radius - a.height - a.radius
    val reach = a.radius + b.radius
    return sqrt(max(0.0, reach * reach - rise * rise)) - flatDistance(a, b)
}

/** Una justo encima de la otra: se van una para el fondo y otra para acá. */
internal fun directionFrom(
    a: RollingPiece,
    b: RollingPiece,
): Pair<Double, Double> {
    val distance = flatDistance(a, b)
    return if (distance == 0.0) 0.0 to 1.0 else (b.x - a.x) / distance to (b.y - a.y) / distance
}

private fun flatDistance(
    a: RollingPiece,
    b: RollingPiece,
): Double {
    val dx = b.x - a.x
    val dy = b.y - a.y
    return sqrt(dx * dx + dy * dy)
}
