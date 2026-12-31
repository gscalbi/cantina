package ar.com.cfbc.cantina.feature.games.domain

import kotlin.math.max
import kotlin.math.sqrt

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

    /** El bochín tocó donde no puede, aunque haya salido de ahí: el fondo al tirarlo o, después, la mitad. */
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

    private fun RollingPiece.bounceOffBoards() {
        if (x < radius || x > BochasCourt.WIDTH - radius) speedX = -speedX * SIDE_BOUNCE
        val isAtBack = y > BochasCourt.LENGTH - radius
        if (y < radius || isAtBack) speedY = -speedY * END_BOUNCE
        keepInside()
        if (this === thrown && isAtBack) voidIfUntouched()
    }

    /** «Si tocara la cabecera sin hacer juego de ida, se anulará.» El bochín no se anula: se acomoda. */
    private fun voidIfUntouched() {
        // Ya contra la tabla, puede estar tocando otra que en el mismo paso todavía no alcanzaba.
        if (pieces.any { it !== thrown && !it.isOut && overlapOf(thrown, it) > 0.0 }) hasTouched = true
        if (thrown.player != null && !hasTouched) thrown.isOut = true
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

    companion object {
        const val STEP_SECONDS = 1.0 / 120

        internal const val GRAVITY = 9.8

        /** Cuánto se abre hacia el costado, por metro hacia el fondo, un tiro con [BochasMove.MAX_AIM]. */
        const val MAX_SLOPE = 0.3

        private const val SLOWEST_ARRIME = 3.3
        private const val FASTEST_ARRIME = 6.1
        private const val BOCHAZO_SPEED = 8.2
        private const val SHORTEST_FLIGHT = 3.5
        private const val LONGEST_FLIGHT = 13.5
        private const val SIDE_BOUNCE = 0.5
        private const val END_BOUNCE = 0.35
        private const val BALL_BOUNCE = 0.78

        /** Casi siempre alcanza con una o dos; muchas juntas contra el fondo necesitan más. */
        private const val MAX_SETTLE_ROUNDS = 400
    }
}
