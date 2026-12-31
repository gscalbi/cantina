package ar.com.cfbc.cantina.feature.games.domain

import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

private object ProvisionalAim {
    // Cuánto frena el piso y las velocidades de `BochasRoll`.
    const val DRAG = 1.1
    const val SLOWEST = 3.3
    const val SPEEDS = 2.8
    const val BOCHIN_FROM = 9.0
    const val BOCHIN_TO = 13.0
    const val SPREAD = 60
}

/** PROVISORIO: se borra al unir `BochasRival.kt`, que trae esta misma función. Arrima siempre, con algo de azar. */
fun BochasGame.chooseMove(
    level: BochasLevel,
    random: Random,
): BochasMove {
    val target =
        hand.bochin ?: Spot(BochasCourt.HAND.x, random.nextDouble(ProvisionalAim.BOCHIN_FROM, ProvisionalAim.BOCHIN_TO))
    val spread = ProvisionalAim.SPREAD * (BochasLevel.entries.size - level.ordinal)
    val slope = (target.x - BochasCourt.HAND.x) / (target.y - BochasCourt.HAND.y)
    val speed = sqrt(2 * ProvisionalAim.DRAG * BochasCourt.HAND.distanceTo(target))
    val power = (speed - ProvisionalAim.SLOWEST) / ProvisionalAim.SPEEDS * BochasMove.MAX_POWER
    return BochasMove(
        kind = legalThrows.first(),
        aim = (slope / BochasRoll.MAX_SLOPE * BochasMove.MAX_AIM).roundToInt() + random.nextInt(-spread, spread),
        power = power.roundToInt() + random.nextInt(-spread, spread),
    ).let {
        it.copy(
            aim = it.aim.coerceIn(-BochasMove.MAX_AIM, BochasMove.MAX_AIM),
            power = it.power.coerceIn(0, BochasMove.MAX_POWER),
        )
    }
}
