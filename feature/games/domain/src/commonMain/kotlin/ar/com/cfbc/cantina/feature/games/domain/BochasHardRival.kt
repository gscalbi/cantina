package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/** Prueba varios tiros en la cancha tal como está y se queda con el que mejor sale contando que le va a errar. */
internal class BochasHardRival(
    private val game: BochasGame,
    private val player: BochasPlayer,
    private val bochin: Spot,
    random: Random,
) {
    /** Los mismos para todos los tiros: así no gana uno por suerte. */
    private val slips = List(IMAGINED) { random.nextSlip() }

    /** El tiro sin errarle también cuenta: decide cuando con los desvíos salen todos igual de mal. */
    fun choose(): BochasMove =
        (arrimes().finalists() + bochazos().finalists())
            .maxBy { (move, value) -> value + slips.sumOf { valueAfter(move.slipping(it, BochasLevel.HARD)) } }
            .first

    /**
     * Los que mejor salen sin errarles, con lo que valen: solo a esos les imagina los desvíos. Van aparte arrimes y
     * bochazos, porque hay bochazos que solo sirven si no salen derecho.
     */
    private fun List<BochasMove>.finalists(): List<Pair<BochasMove, Double>> =
        map { it to valueAfter(it) }.sortedByDescending { (_, value) -> value }.take(FINALISTS)

    /** Al bochín y a los costados, más corto y más largo: para rodear lo que hay en el medio o empujarlo. */
    private fun arrimes(): List<BochasMove> =
        SIDES.flatMap { side ->
            SHORTS.map { short -> BochasThrow.ARRIME.towards(bochin.copy(x = bochin.x + side), short) }
        }

    /** A cada una de las que le ganan: de lleno, o picando antes para entrarle rodando. */
    private fun bochazos(): List<BochasMove> =
        game.hand.scoring
            .filter { it.player != player }
            .sortedBy { it.spot.distanceTo(bochin) }
            .flatMap { target ->
                listOf(BochazoHabits.SHORT, BOUNCING_SHORT).map { BochasThrow.BOCHAZO.towards(target.spot, it) }
            }

    private fun valueAfter(move: BochasMove): Double {
        val hand = (game.play(player, move) as Result.Success).data.hand
        val leader = hand.leader ?: return 0.0
        return Race(
            leader = leader,
            points = hand.scoring.size,
            best = hand.closest(leader),
            second = hand.closest(leader.rival),
            left = hand.left.getValue(leader),
            rivalLeft = hand.left.getValue(leader.rival),
        ).value()
    }

    private fun BochasHand.closest(owner: BochasPlayer): Double =
        played.filter { it.player == owner }.minOfOrNull { it.spot.distanceTo(checkNotNull(bochin)) }
            ?: BochasCourt.LENGTH

    /** Lo que falta de la mano, a grandes rasgos: a qué distancia está la mejor de cada uno y cuántas les quedan. */
    private class Race(
        val leader: BochasPlayer,
        val points: Int,
        val best: Double,
        val second: Double,
        val left: Int,
        val rivalLeft: Int,
    )

    /** Tira el que va perdiendo hasta ganar el punto o quedarse sin bochas; después, el otro trata de sumar. */
    private fun Race.value(): Double {
        if (rivalLeft == 0) return worth(leader, points + left * chanceToBeat(second))
        val chance = chanceToBeat(best)
        val beaten =
            Race(
                leader = leader.rival,
                points = 1,
                best = min(best, USUAL_GAP) * CLOSER,
                second = best,
                left = rivalLeft - 1,
                rivalLeft = left,
            )
        val held = Race(leader, points, best, second, left, rivalLeft - 1)
        return chance * beaten.value() + (1 - chance) * held.value()
    }

    /** Con qué chances una bocha queda a menos de [gap] del bochín, o saca a la que está ahí. */
    private fun chanceToBeat(gap: Double): Double =
        HARDEST_CHANCE + (EASIEST_CHANCE - HARDEST_CHANCE) * (1 - exp(-(gap / USUAL_GAP).pow(2)))

    /** Los tantos de más no sirven, y los que ganan el partido valen más. En contra, restan. */
    private fun worth(
        winner: BochasPlayer,
        points: Double,
    ): Double {
        val missing = game.rules.target - game.scores.getValue(winner)
        val value = if (points >= missing) missing + MATCH_BONUS else points
        return if (winner == player) value else -value
    }

    private companion object {
        const val FINALISTS = 2
        const val IMAGINED = 6

        val SIDES = listOf(-0.45, -0.2, 0.0, 0.2, 0.45)
        val SHORTS = listOf(0.4, 0.1, -0.3)
        const val BOUNCING_SHORT = 1.2

        /** A qué distancia del bochín suele quedar un arrime. */
        const val USUAL_GAP = 0.6
        const val HARDEST_CHANCE = 0.3
        const val EASIEST_CHANCE = 0.95

        /** Cuánto más cerca que la anterior, o que un arrime cualquiera, suele quedar la que gana el punto. */
        const val CLOSER = 0.7

        const val MATCH_BONUS = 3.0
    }
}
