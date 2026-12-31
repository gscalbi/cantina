package ar.com.cfbc.cantina.feature.games.domain

import kotlin.math.roundToInt
import kotlin.random.Random

/** Lo que suele errar cada nivel, en las unidades de [BochasMove]: a 10 m, 33 de [aim] son 10 cm. */
private class UsualMiss(
    val aim: Int,
    val power: Int,
)

private fun BochasLevel.usualMiss(kind: BochasThrow): UsualMiss {
    val isBochazo = kind == BochasThrow.BOCHAZO
    return when (this) {
        BochasLevel.EASY -> if (isBochazo) UsualMiss(aim = 200, power = 90) else UsualMiss(aim = 110, power = 70)
        BochasLevel.NORMAL -> if (isBochazo) UsualMiss(aim = 130, power = 60) else UsualMiss(aim = 60, power = 40)
        BochasLevel.HARD -> if (isBochazo) UsualMiss(aim = 105, power = 48) else UsualMiss(aim = 45, power = 30)
    }
}

/** Cuánto sale mal un tiro, contra lo que suele errar ese nivel: 1 es lo de siempre y 3 lo peor. */
internal class BochasSlip(
    val aim: Double,
    val power: Double,
)

internal fun Random.nextSlip() = BochasSlip(aim = nextBell(), power = nextBell())

/** El tiro como sale de la mano. */
internal fun BochasMove.slipping(
    slip: BochasSlip,
    level: BochasLevel,
): BochasMove {
    val usual = level.usualMiss(kind)
    return copy(
        aim = (aim + slip.aim * usual.aim).roundToInt().coerceIn(-BochasMove.MAX_AIM, BochasMove.MAX_AIM),
        power = (power + slip.power * usual.power).roundToInt().coerceIn(0, BochasMove.MAX_POWER),
    )
}

/**
 * El tiro que, sin nada en el medio, frena [short] metros antes de [spot], y con un bochazo, el que pica ahí.
 */
internal fun BochasThrow.towards(
    spot: Spot,
    short: Double = 0.0,
): BochasMove {
    val reach = if (this == BochasThrow.BOCHAZO) FlyingReach else RollingReach
    val slope = (spot.x - BochasCourt.HAND.x) / (spot.y - BochasCourt.HAND.y)
    return BochasMove(
        kind = this,
        aim = (slope / MaxSlope * BochasMove.MAX_AIM).roundToInt().coerceIn(-BochasMove.MAX_AIM, BochasMove.MAX_AIM),
        power = reach.powerFor(BochasCourt.HAND.distanceTo(spot) - short),
    )
}

/**
 * Hasta dónde llega cada fuerza, de a saltos parejos. Se mide una sola vez, tirando en una cancha vacía: así no repite
 * la física del juego. Buscarla de nuevo en cada tiro costaba más que imaginarlo.
 */
private class ReachTable(
    kind: BochasThrow,
) {
    private val reaches =
        List(STEPS + 1) { index ->
            val roll = emptyRoll(BochasMove(kind, aim = 0, power = index * BochasMove.MAX_POWER / STEPS))
            do roll.step() while (if (kind == BochasThrow.BOCHAZO) roll.thrown.height > 0 else !roll.isOver)
            if (roll.thrown.isOut) BochasCourt.LENGTH else roll.thrown.y - BochasCourt.HAND.y
        }

    /** La justa para [distance], entre las dos medidas que la encierran. */
    fun powerFor(distance: Double): Int {
        val steps =
            when (val next = reaches.indexOfFirst { it >= distance }) {
                -1 -> STEPS.toDouble()
                0 -> 0.0
                else -> next - (reaches[next] - distance) / (reaches[next] - reaches[next - 1])
            }
        return (steps * BochasMove.MAX_POWER / STEPS).roundToInt()
    }

    private companion object {
        const val STEPS = 50
    }
}

private val RollingReach = ReachTable(BochasThrow.ARRIME)
private val FlyingReach = ReachTable(BochasThrow.BOCHAZO)

private fun emptyRoll(move: BochasMove) = BochasRoll(BochasHand(BochasPlayer.ONE), BochasPlayer.ONE, move)

private val MaxSlope: Double =
    emptyRoll(BochasMove(BochasThrow.ARRIME, BochasMove.MAX_AIM, power = 0)).thrown.let { it.speedX / it.speedY }

/** De -3 a 3, casi siempre cerca de 0: la campana de siempre, con desvío 1. */
private fun Random.nextBell(): Double = nextDouble(-1.0, 1.0) + nextDouble(-1.0, 1.0) + nextDouble(-1.0, 1.0)
