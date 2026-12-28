package ar.com.cfbc.cantina.feature.games.domain

/** Las bazas de una mano, sin cartas ajenas ni cantos: lo justo para probar rápido cómo puede seguir. */
internal data class TrucoTricks(
    val mano: TrucoPlayer,
    /** Quién ganó cada baza completa; `null` si fue parda. */
    val winners: List<TrucoPlayer?>,
    val turn: TrucoPlayer,
    /** La fuerza de la carta que espera respuesta en la mesa. */
    val lead: Int? = null,
) {
    val winner: TrucoPlayer? = winnerByTricks(winners, mano)

    fun play(strength: Int): TrucoTricks {
        if (lead == null) return copy(turn = turn.rival, lead = strength)
        val trickWinner =
            when {
                strength > lead -> turn
                strength < lead -> turn.rival
                else -> null
            }
        return TrucoTricks(mano, winners + trickWinner, turn = trickWinner ?: mano)
    }

    /** Si [player], con [own], gana la mano aunque el rival le vea las cartas y juegue [other] lo mejor posible. */
    fun canWin(
        player: TrucoPlayer,
        own: List<Int>,
        other: List<Int>,
    ): Boolean =
        when {
            winner != null -> winner == player
            turn == player -> own.any { play(it).canWin(player, own - it, other) }
            else -> other.all { play(it).canWin(player, own, other - it) }
        }

    /** Cuánto confía en ganar la mano quien juega con [own] y no sabe nada de las cartas que le quedan al rival. */
    fun confidence(
        player: TrucoPlayer,
        own: List<Int>,
    ): Double =
        when {
            winner != null -> if (winner == player) 1.0 else 0.0
            lead != null && turn == player -> own.maxOf { play(it).confidence(player, own - it) }
            else -> confidenceWithoutLead(player, (own + listOfNotNull(lead)).map { TrucoStrength.chanceToBeat[it] })
        }

    private fun confidenceWithoutLead(
        player: TrucoPlayer,
        chances: List<Double>,
    ): Double {
        val all = chances.reduce(Double::times)
        val any = 1 - chances.fold(1.0) { none, chance -> none * (1 - chance) }
        return when {
            winners.size == 2 -> all
            winners.isEmpty() -> chances.indices.sumOf { all / chances[it] } - 2 * all
            winners.single() == null -> chances.max()
            winners.single() == player -> any
            else -> all
        }
    }
}

private object TrucoStrength {
    /** Con qué frecuencia cada fuerza le gana a una carta cualquiera; una parda cuenta la mitad. */
    val chanceToBeat: List<Double> =
        run {
            val deck =
                Deck.FORTY.cards
                    .filterIsInstance<Card.Numbered>()
                    .map { it.trucoStrength }
            (0..deck.max()).map { own -> deck.sumOf { (own.compareTo(it) + 1) / 2.0 } / deck.size }
        }
}
