package ar.com.cfbc.cantina.feature.games.domain

import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Imagina muchas manos del rival, le cree más a las que explican lo que cantó y elige la jugada con más chances de
 * ganar el partido. Entre dos casi iguales, sortea.
 */
internal class HardTrucoRival(
    private val view: TrucoView,
    private val random: Random,
) : TrucoRival {
    private class Option(
        val move: TrucoMove?,
        val value: Double,
    )

    private val player = view.player
    private val rival = player.rival
    private val tricks = view.tricks
    private val tanto = view.tantoOf(view.dealt)
    private val guesses = view.guessRival(random)

    override fun chooseTanto(): TrucoMove? {
        val stake = view.tantoStake
        val raises =
            view.legalMoves
                .mapNotNull { move ->
                    when (move) {
                        is TrucoMove.CallEnvido -> move to stake.copy(envido = stake.envido + move.call)
                        is TrucoMove.CallFlor -> move to stake.copy(flor = move.call)
                        else -> null
                    }
                }.filterNot { (_, raised) -> isReckless(raised) }
                .map { (move, raised) -> Option(move, valueOfRaise(raised)) }
        val others =
            if (view.isTantoPending) {
                listOfNotNull(
                    decline(stake.declinedPoints),
                    Option(TrucoMove.Accept, average { valueOf(stake, it) })
                        .takeIf { TrucoMove.Accept in view.legalMoves },
                )
            } else {
                listOf(Option(null, valueOf(player, points = 0)))
            }
        return if (raises.isEmpty() && !view.isTantoPending) null else pick(raises + others)
    }

    override fun chooseTruco(): TrucoMove? {
        val wins = guesses.associateWith { tricks.canWin(player, view.strengths, it.hand.cards) }

        fun valueOf(
            guess: TrucoGuess,
            points: Int,
        ) = valueOf(if (wins.getValue(guess)) player else rival, points)

        val current = view.truco?.call?.points ?: 1
        val raise =
            view.trucoRaise?.let { move ->
                val required = requiredConfidence(accepted = move.call.points, declined = move.call.points - 1)
                Option(
                    move,
                    average {
                        val accepts = TrucoGuess.chanceToSay(it.trucoConfidence, required + CALLER_RESPECT)
                        accepts * valueOf(it, move.call.points) +
                            (1 - accepts) * valueOf(player, move.call.points - 1)
                    },
                )
            }
        return when {
            view.isTrucoPending -> {
                pick(
                    listOfNotNull(
                        raise,
                        Option(TrucoMove.Accept, average { valueOf(it, current) }),
                        decline(current - 1),
                    ),
                )
            }

            raise != null -> {
                pick(listOf(raise, Option(move = null, average { valueOf(it, current) })))
            }

            else -> {
                null
            }
        }
    }

    override fun chooseCard(): TrucoMove {
        val points = view.truco?.call?.points ?: 1
        val options =
            view.sensibleCards.map { card ->
                val strength = card.trucoStrength
                val next = tricks.play(strength)
                val chance =
                    average { if (next.canWin(player, view.strengths - strength, it.hand.cards)) 1.0 else 0.0 }
                val value = chance * valueOf(player, points) + (1 - chance) * valueOf(rival, points)
                Option(TrucoMove.PlayCard(card), value - strength * STRENGTH_COST)
            }
        return checkNotNull(pick(options))
    }

    /** `null` si con esos [points] el rival gana el partido: no querer sería regalárselo. */
    private fun decline(points: Int): Option? =
        Option(TrucoMove.Decline, valueOf(rival, points)).takeIf { it.value > 0 }

    private fun valueOfRaise(stake: TantoStake): Double {
        val required =
            requiredConfidence(stake.acceptedPoints(rival, view.scores, view.rules), stake.declinedPoints)
        return average {
            val accepts = TrucoGuess.chanceToSay(it.tantoConfidence, required + CALLER_RESPECT)
            accepts * valueOf(stake, it) + (1 - accepts) * valueOf(player, stake.declinedPoints)
        }
    }

    /** Mentir con la falta puede costar el partido entero: solo se canta con un tanto muy bueno o si vale poco. */
    private fun isReckless(stake: TantoStake): Boolean =
        stake.acceptedPoints(rival, view.scores, view.rules) > MAX_BLUFF_POINTS &&
            average { if (winsTanto(it)) 1.0 else 0.0 } < SURE_TANTO

    private fun winsTanto(guess: TrucoGuess): Boolean =
        tanto > guess.hand.tanto || (tanto == guess.hand.tanto && player == view.mano)

    private fun valueOf(
        stake: TantoStake,
        guess: TrucoGuess,
    ): Double {
        val winner = if (winsTanto(guess)) player else rival
        return valueOf(winner, stake.acceptedPoints(winner, view.scores, view.rules))
    }

    /** Las chances de ganar el partido si [winner] suma [points]. */
    private fun valueOf(
        winner: TrucoPlayer,
        points: Int,
    ): Double {
        fun missing(player: TrucoPlayer) =
            view.rules.target - view.scores.getValue(player) - if (player == winner) points else 0
        val own = missing(player)
        val other = missing(rival)
        return when {
            own <= 0 -> 1.0
            other <= 0 -> 0.0
            else -> 1 / (1 + exp((own - other) / sqrt((own + other).toDouble())))
        }
    }

    private fun average(value: (TrucoGuess) -> Double): Double =
        guesses.sumOf { it.weight * value(it) } / guesses.sumOf { it.weight }

    private fun pick(options: List<Option>): TrucoMove? {
        val best = options.maxOf { it.value }
        val weights = options.map { exp((it.value - best) / INDIFFERENCE) }
        var remaining = random.nextDouble() * weights.sum()
        val index = weights.indexOfFirst { weight -> (remaining - weight).also { remaining = it } < 0 }
        return options[index.coerceAtLeast(0)].move
    }

    private companion object {
        /** Quien canta suele tener algo: al rival le hace falta más que el mínimo de la cuenta para querer. */
        const val CALLER_RESPECT = 0.15

        const val MAX_BLUFF_POINTS = 6
        const val SURE_TANTO = 0.95

        /** Con dos cartas que dan lo mismo se guarda la más alta. */
        const val STRENGTH_COST = 0.001

        /** Una diferencia así de chica en las chances de ganar el partido se decide casi a la suerte. */
        const val INDIFFERENCE = 0.002

        /** Hasta dónde hay que estar seguro para que convenga querer. */
        fun requiredConfidence(
            accepted: Int,
            declined: Int,
        ): Double = (accepted - declined) / (2.0 * accepted)
    }
}
