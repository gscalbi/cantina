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

    private companion object {
        const val BOCHIN_MASS = 0.18
    }
}

/**
 * Un tiro en movimiento. Avanza de a [STEP_SECONDS] y siempre da lo mismo: usa solo suma, resta, producto, cociente y
 * raíz, que en Android, iOS y el servidor redondean igual. El seno y el coseno, no.
 */
class BochasRoll internal constructor(
    hand: BochasHand,
    player: BochasPlayer,
    private val move: BochasMove,
) {
    private val bochin = hand.bochin?.let { RollingPiece(player = null, it.x, it.y) }
    private val bochas = hand.played.map { RollingPiece(it.player, it.spot.x, it.spot.y) }
    private var hasTouched = false

    /** Lo que se acaba de tirar. */
    val thrown: RollingPiece =
        RollingPiece(
            player = player.takeIf { move.kind != BochasThrow.BOCHIN },
            x = BochasCourt.HAND.x,
            y = BochasCourt.HAND.y,
        )

    /** Lo que hay en la cancha: primero el bochín, si ya estaba; al final [thrown]. */
    val pieces: List<RollingPiece> = listOfNotNull(bochin) + bochas + thrown

    /** El bochín tocó donde no puede, aunque después haya salido de ahí: el fondo al tirarlo, o la mitad de la cancha. */
    internal var isBochinVoid = false
        private set

    val isOver: Boolean get() = pieces.none { it.isMoving }

    init {
        launch()
    }

    /** Avanza [STEP_SECONDS]. */
    fun step() {
        for (piece in pieces) {
            if (piece.isMoving) {
                piece.slowDown()
                piece.x += piece.speedX * STEP_SECONDS
                piece.y += piece.speedY * STEP_SECONDS
            }
        }
        // Los choques van antes que las tablas: la que toca otra bocha y el fondo a la vez hizo juego, y vale.
        forEachPair(::collide)
        for (piece in pieces) if (piece.isMoving) piece.bounceOffBoards()
        settleOverlaps()
        watchBochin()
    }

    /** Separa lo que quedó encimado, también contra una tabla o ya quieto. */
    private fun settleOverlaps() {
        repeat(MAX_SETTLE_ROUNDS) {
            var isSettled = true
            forEachPair { a, b -> if (separate(a, b)) isSettled = false }
            if (isSettled) return
            for (piece in pieces) piece.keepInside()
        }
    }

    private fun watchBochin() {
        val piece = bochin ?: thrown
        val isPlaced = bochin != null
        val isBack = isPlaced && piece.y - piece.radius <= BochasCourt.MIDDLE
        val isTooFar = !isPlaced && piece.y > BochasCourt.BOCHIN_LIMIT
        if (isBack || isTooFar) isBochinVoid = true
    }

    private inline fun forEachPair(action: (RollingPiece, RollingPiece) -> Unit) {
        for (i in pieces.indices) {
            for (j in i + 1 until pieces.size) {
                if (!pieces[i].isOut && !pieces[j].isOut) action(pieces[i], pieces[j])
            }
        }
    }

    internal fun finish() {
        while (!isOver) step()
    }

    internal val bochinSpot: Spot
        get() = (bochin ?: thrown).let { Spot(it.x, it.y) }

    /** Las que valen: ni anuladas ni devueltas hasta la línea de tiro. */
    internal val playedBochas: List<PlayedBocha>
        get() =
            pieces.mapNotNull { piece ->
                piece.player
                    ?.takeUnless { piece.isOut || piece.y < BochasCourt.THROW_LINE }
                    ?.let { PlayedBocha(it, Spot(piece.x, piece.y)) }
            }

    private fun launch() {
        val slope = move.aim * MAX_SLOPE / BochasMove.MAX_AIM
        val power = move.power.toDouble() / BochasMove.MAX_POWER
        val length = sqrt(1.0 + slope * slope)
        val speed =
            if (move.kind == BochasThrow.BOCHAZO) {
                val flight = SHORTEST_FLIGHT + power * (LONGEST_FLIGHT - SHORTEST_FLIGHT)
                thrown.speedUp = GRAVITY * flight / BOCHAZO_SPEED / 2
                BOCHAZO_SPEED
            } else {
                SLOWEST_ARRIME + power * (FASTEST_ARRIME - SLOWEST_ARRIME)
            }
        thrown.speedX = speed * slope / length
        thrown.speedY = speed / length
    }

    private fun RollingPiece.slowDown() {
        if (isAirborne) {
            speedUp -= GRAVITY * STEP_SECONDS
            height += speedUp * STEP_SECONDS
            if (height <= 0.0) land()
        } else {
            val speed = sqrt(speedX * speedX + speedY * speedY)
            val kept = max(0.0, speed - ROLLING_DRAG * STEP_SECONDS) / speed
            speedX *= kept
            speedY *= kept
        }
    }

    private fun RollingPiece.land() {
        height = 0.0
        speedUp = if (speedUp < -SOFT_LANDING) -speedUp * GROUND_BOUNCE else 0.0
        speedX *= LANDING_GRIP
        speedY *= LANDING_GRIP
    }

    private fun RollingPiece.bounceOffBoards() {
        if (x < radius || x > BochasCourt.WIDTH - radius) speedX = -speedX * SIDE_BOUNCE
        if (y < radius || y > BochasCourt.LENGTH - radius) speedY = -speedY * END_BOUNCE
        // «Si tocara la cabecera sin hacer juego de ida, se anulará.»
        if (player != null && this === thrown && !hasTouched && y > BochasCourt.LENGTH - radius) isOut = true
        keepInside()
    }

    private fun RollingPiece.keepInside() {
        x = x.coerceIn(radius, BochasCourt.WIDTH - radius)
        y = y.coerceIn(radius, BochasCourt.LENGTH - radius)
    }

    /** Se reparten el envión según lo que pesan. De separarlas se ocupa [settleOverlaps]. */
    private fun collide(
        a: RollingPiece,
        b: RollingPiece,
    ) {
        if ((!a.isMoving && !b.isMoving) || overlapOf(a, b) <= 0.0) return
        if (a === thrown || b === thrown) hasTouched = true
        val (nx, ny) = directionFrom(a, b)
        val closing = (b.speedX - a.speedX) * nx + (b.speedY - a.speedY) * ny
        if (closing < 0.0) {
            val impulse = -(1.0 + BALL_BOUNCE) * closing * a.mass * b.mass / (a.mass + b.mass)
            a.speedX -= impulse / a.mass * nx
            a.speedY -= impulse / a.mass * ny
            b.speedX += impulse / b.mass * nx
            b.speedY += impulse / b.mass * ny
        }
    }

    /** Mitad cada una. Devuelve si hizo falta. */
    private fun separate(
        a: RollingPiece,
        b: RollingPiece,
    ): Boolean {
        val overlap = overlapOf(a, b)
        if (overlap <= TOUCHING) return false
        val (nx, ny) = directionFrom(a, b)
        a.x -= nx * overlap / 2
        a.y -= ny * overlap / 2
        b.x += nx * overlap / 2
        b.y += ny * overlap / 2
        return true
    }

    /** Cuánto habría que separarlas en el piso para que no se toquen. Negativo o cero si no se tocan. */
    private fun overlapOf(
        a: RollingPiece,
        b: RollingPiece,
    ): Double {
        val rise = b.height + b.radius - a.height - a.radius
        val reach = a.radius + b.radius
        return sqrt(max(0.0, reach * reach - rise * rise)) - flatDistance(a, b)
    }

    /** Una justo encima de la otra: se van una para el fondo y otra para acá. */
    private fun directionFrom(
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

    companion object {
        const val STEP_SECONDS = 1.0 / 120

        private const val GRAVITY = 9.8
        private const val ROLLING_DRAG = 1.1
        private const val MAX_SLOPE = 0.3
        private const val SLOWEST_ARRIME = 3.3
        private const val FASTEST_ARRIME = 6.1
        private const val BOCHAZO_SPEED = 8.2
        private const val SHORTEST_FLIGHT = 3.5
        private const val LONGEST_FLIGHT = 13.5
        private const val SOFT_LANDING = 1.5
        private const val GROUND_BOUNCE = 0.22
        private const val LANDING_GRIP = 0.72
        private const val SIDE_BOUNCE = 0.5
        private const val END_BOUNCE = 0.35
        private const val BALL_BOUNCE = 0.78

        /** Hasta acá se tocan sin encimarse. */
        private const val TOUCHING = 1e-6
        private const val MAX_SETTLE_ROUNDS = 40
    }
}
