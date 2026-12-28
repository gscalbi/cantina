package ar.com.cfbc.cantina.feature.games.domain

import kotlin.random.Random

/** Una mano posible del rival y cuánto explica lo que cantó, no quiso o calló: ese es su [weight]. */
internal class TrucoGuess(
    val hand: TrucoRivalHand,
    /** Con qué chances de ganar el tanto y la mano se siente el rival, que no ve nuestras cartas. */
    val tantoConfidence: Double,
    val trucoConfidence: Double,
    val weight: Double,
) {
    companion object {
        const val HANDS = 150

        // Con qué confianza suele cantar, subir y querer un rival cualquiera.
        const val CALL_TANTO = 0.6
        const val RAISE_TANTO = 0.8
        const val ACCEPT_TANTO = 0.45
        const val CALL_TRUCO = 0.7
        const val ACCEPT_TRUCO = 0.4

        /** Entre poco seguro y muy seguro de cantar. */
        private const val DOUBT = 0.3

        /** Las veces que alguien canta sin nada o no quiere con todo. */
        private const val SURPRISE = 0.03

        private const val EVEN = 0.5

        /** Con qué chances canta o quiere alguien con esa [confidence]; nunca es seguro, porque se puede mentir. */
        fun chanceToSay(
            confidence: Double,
            required: Double,
        ): Double = (EVEN + (confidence - required) / DOUBT).coerceIn(SURPRISE, 1 - SURPRISE)
    }
}

internal fun TrucoView.guessRival(random: Random): List<TrucoGuess> {
    val hands = guessRivalHands(TrucoGuess.HANDS, usesTantoResult = true, random)
    val tantos = hands.map { it.tanto }
    val tantoConfidences = tantos.distinct().associateWith { own -> tantos.count { it < own }.toDouble() / tantos.size }
    return hands.map { hand ->
        val tantoConfidence = tantoConfidences.getValue(hand.tanto)
        val trucoConfidence = tricks.confidence(player.rival, hand.cards)
        TrucoGuess(hand, tantoConfidence, trucoConfidence, tantoWeight(tantoConfidence) * trucoWeight(trucoConfidence))
    }
}

private fun TrucoView.tantoWeight(confidence: Double): Double {
    val calls = envido?.calls.orEmpty()
    val lastOfRival = if (envido?.by == player.rival) calls.lastIndex else calls.lastIndex - 1
    val rivalCallCount = (lastOfRival downTo 0 step 2).count()
    val hasDeclined = tanto?.winner == player && tanto.manoScore == null
    return when {
        flor != null -> {
            1.0
        }

        rivalCallCount > 1 -> {
            TrucoGuess.chanceToSay(confidence, TrucoGuess.RAISE_TANTO)
        }

        rivalCallCount == 1 -> {
            TrucoGuess.chanceToSay(confidence, TrucoGuess.CALL_TANTO)
        }

        envido != null && hasDeclined -> {
            1 - TrucoGuess.chanceToSay(confidence, TrucoGuess.ACCEPT_TANTO)
        }

        envido == null && plays.any { it.player == player.rival } -> {
            1 - TrucoGuess.chanceToSay(confidence, TrucoGuess.CALL_TANTO)
        }

        else -> {
            1.0
        }
    }
}

private fun TrucoView.trucoWeight(confidence: Double): Double {
    val required = if (truco?.by == player.rival) TrucoGuess.CALL_TRUCO else TrucoGuess.ACCEPT_TRUCO
    return if (truco == null) 1.0 else TrucoGuess.chanceToSay(confidence, required)
}
