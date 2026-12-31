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
    val slope = (spot.x - BochasCourt.HAND.x) / (spot.y - BochasCourt.HAND.y)
    return BochasMove(
        kind = this,
        aim = (slope / MaxSlope * BochasMove.MAX_AIM).roundToInt().coerceIn(-BochasMove.MAX_AIM, BochasMove.MAX_AIM),
        power = powerFor(BochasCourt.HAND.distanceTo(spot) - short),
    )
}

/** La fuerza justa para esa distancia. La busca tirando en una cancha vacía, para no repetir la física del juego. */
private fun BochasThrow.powerFor(distance: Double): Int {
    var low = 0
    var high = BochasMove.MAX_POWER
    while (low < high) {
        val middle = (low + high) / 2
        if (reach(middle) < distance) low = middle + 1 else high = middle
    }
    return low
}

private fun BochasThrow.reach(power: Int): Double {
    val roll = emptyRoll(BochasMove(this, aim = 0, power))
    do roll.step() while (if (this == BochasThrow.BOCHAZO) roll.thrown.height > 0 else !roll.isOver)
    return if (roll.thrown.isOut) BochasCourt.LENGTH else roll.thrown.y - BochasCourt.HAND.y
}

private fun emptyRoll(move: BochasMove) = BochasRoll(BochasHand(BochasPlayer.ONE), BochasPlayer.ONE, move)

private val MaxSlope: Double =
    emptyRoll(BochasMove(BochasThrow.ARRIME, BochasMove.MAX_AIM, power = 0)).thrown.let { it.speedX / it.speedY }

/** De -3 a 3, casi siempre cerca de 0: la campana de siempre, con desvío 1. */
private fun Random.nextBell(): Double = nextDouble(-1.0, 1.0) + nextDouble(-1.0, 1.0) + nextDouble(-1.0, 1.0)
