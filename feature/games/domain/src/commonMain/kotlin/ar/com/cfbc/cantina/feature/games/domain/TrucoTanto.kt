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

/** Lo que está en juego en el tanto: todo lo cantado del envido, en orden, o el último canto de la flor. */
internal data class TantoStake(
    val envido: List<EnvidoCall>,
    val flor: FlorCall?,
) {
    /** Lo que vale no querer el último canto: lo que ya estaba querido antes, y al menos 1. */
    val declinedPoints: Int
        get() = if (flor != null) FlorCall.DECLINED_POINTS else envido.dropLast(1).sumOf { it.points }.coerceAtLeast(1)

    /** Lo que suma [winner] si se quiere. */
    fun acceptedPoints(
        winner: TrucoPlayer,
        scores: Map<TrucoPlayer, Int>,
        rules: TrucoRules,
    ): Int {
        val leaderScore = scores.values.max()
        val isAnyoneInBuenas = leaderScore * 2 > rules.target
        val pointsToWin = rules.target - scores.getValue(winner)
        return when {
            flor == FlorCall.CONTRAFLOR -> FlorCall.CONTRAFLOR.points
            flor != null -> pointsToWin
            EnvidoCall.FALTA_ENVIDO !in envido -> envido.sumOf { it.points }
            isAnyoneInBuenas -> rules.target - leaderScore
            else -> pointsToWin
        }
    }
}

private val TrucoHand.tantoStake: TantoStake get() = TantoStake(envido?.calls.orEmpty(), flor?.call)

/** El envido o la contraflor que quiso el rival: se comparan los tantos y, si empatan, gana la mano. */
internal fun TrucoGame.acceptedTanto(): TantoResult {
    val score = if (hand.flor != null) TrucoTanto::florScore else TrucoTanto::envidoScore
    val mano = hand.mano
    val manoScore = score(hand.dealt.getValue(mano))
    val pieScore = score(hand.dealt.getValue(mano.rival))
    val winner = if (pieScore > manoScore) mano.rival else mano
    return TantoResult(
        winner = winner,
        points = hand.tantoStake.acceptedPoints(winner, scores, rules),
        manoScore = manoScore,
        pieScore = pieScore.takeIf { winner != mano },
    )
}

/** Lo que no quiso [player]. */
internal fun TrucoGame.declinedTanto(player: TrucoPlayer): TantoResult =
    TantoResult(player.rival, hand.tantoStake.declinedPoints)
