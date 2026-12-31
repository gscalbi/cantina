package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result
import kotlin.random.Random

/** Cuántos tiros cortos prueba, y cuántas veces imagina el que quiere hacer. */
private object LeadChecks {
    const val HARMLESS = 8
    const val RISKS = 10
}

/** Va ganando la mano y al rival no le quedan bochas: lo que tiene ya es suyo, si no lo desarma. */
private val BochasGame.isLeadSafe: Boolean
    get() = turn?.let { hand.leader == it && hand.left.getValue(it.rival) == 0 } ?: false

/** Con lo que hay en la cancha ya gana el partido. */
internal val BochasGame.hasWonTheMatch: Boolean
    get() = isLeadSafe && scores.getValue(checkNotNull(turn)) + hand.scoring.size >= rules.target

/** Si tirando [move] puede terminar con menos tantos de los que ya son suyos. */
internal fun BochasGame.risksPoints(
    move: BochasMove,
    level: BochasLevel,
    random: Random,
): Boolean =
    isLeadSafe &&
        List(LeadChecks.RISKS) { move.slipping(random.nextSlip(), level) }.any { pointsAfter(it) < hand.scoring.size }

/** Lo más corto posible, hacia donde no toca nada que importe. No hace falta errarle: así se tira a propósito. */
internal fun BochasGame.harmlessMove(random: Random): BochasMove =
    List(LeadChecks.HARMLESS) {
        BochasMove(BochasThrow.ARRIME, aim = random.nextInt(-BochasMove.MAX_AIM, BochasMove.MAX_AIM + 1), power = 0)
    }.maxBy(::pointsAfter)

/** Los tantos que le quedan en la mano a quien tira [move]; 0 si pierde el punto o si se anula. */
private fun BochasGame.pointsAfter(move: BochasMove): Int {
    val player = checkNotNull(turn)
    val after = (play(player, move) as Result.Success).data.hand
    return if (after.leader == player) after.scoring.size else 0
}
