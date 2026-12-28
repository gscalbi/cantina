package ar.com.cfbc.cantina.feature.games.domain

/** Cuánto vale una mano para el envido o la flor. */
internal object TrucoTanto {
    private const val PAIR_POINTS = 20
    private const val FIRST_FIGURE = 10

    /** Las que hacen el envido: las dos más altas del mismo palo o, sin par, la más alta. Si da igual, la primera. */
    fun envidoCards(cards: List<Card.Numbered>): List<Card.Numbered> {
        val byValue = cards.sortedByDescending { it.tantoValue }
        val pair = byValue.groupBy { it.suit }.values.find { it.size > 1 }
        return pair?.take(2) ?: byValue.take(1)
    }

    fun envidoScore(cards: List<Card.Numbered>): Int = scoreOf(envidoCards(cards))

    fun isFlor(cards: List<Card.Numbered>): Boolean = cards.distinctBy { it.suit }.size == 1

    fun florScore(cards: List<Card.Numbered>): Int = scoreOf(cards)

    private fun scoreOf(cards: List<Card.Numbered>): Int =
        cards.sumOf { it.tantoValue } + if (cards.size > 1) PAIR_POINTS else 0

    private val Card.Numbered.tantoValue: Int get() = if (number < FIRST_FIGURE) number else 0
}

/** El envido o la contraflor que quiso el rival: se comparan los tantos y, si empatan, gana la mano. */
internal fun TrucoGame.acceptedTanto(): TantoResult {
    val score = if (hand.flor != null) TrucoTanto::florScore else TrucoTanto::envidoScore
    val mano = hand.mano
    val manoScore = score(hand.dealt.getValue(mano))
    val pieScore = score(hand.dealt.getValue(mano.rival))
    val winner = if (pieScore > manoScore) mano.rival else mano
    return TantoResult(
        winner = winner,
        points = acceptedTantoPoints(winner),
        manoScore = manoScore,
        pieScore = pieScore.takeIf { winner != mano },
    )
}

private fun TrucoGame.acceptedTantoPoints(winner: TrucoPlayer): Int {
    val calls = hand.envido?.calls.orEmpty()
    val leaderScore = scores.values.max()
    val isAnyoneInBuenas = leaderScore * 2 >= rules.target
    val pointsToWin = rules.target - scores.getValue(winner)
    return when {
        hand.flor?.call == FlorCall.CONTRAFLOR -> FlorCall.CONTRAFLOR.points
        hand.flor != null -> pointsToWin
        EnvidoCall.FALTA_ENVIDO !in calls -> calls.sumOf { it.points }
        isAnyoneInBuenas -> rules.target - leaderScore
        else -> pointsToWin
    }
}

/** Lo que no quiso [player]: vale lo que ya estaba querido antes del último canto, y al menos 1. */
internal fun TrucoGame.declinedTanto(player: TrucoPlayer): TantoResult {
    val acceptedCalls =
        hand.envido
            ?.calls
            .orEmpty()
            .dropLast(1)
    val points = if (hand.flor != null) FlorCall.DECLINED_POINTS else acceptedCalls.sumOf { it.points }.coerceAtLeast(1)
    return TantoResult(player.rival, points)
}
