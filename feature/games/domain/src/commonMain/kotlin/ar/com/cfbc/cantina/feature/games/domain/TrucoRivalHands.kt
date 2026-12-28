package ar.com.cfbc.cantina.feature.games.domain

import kotlin.random.Random

private object DrawLimits {
    /** Alcanza para juntar las manos que hacen falta salvo con un tanto rarísimo, sin demorar la jugada. */
    const val MAX_DRAWS = 2_000
}

/** Una mano que puede tener el rival. [cards] son las fuerzas de las que le quedan. */
internal class TrucoRivalHand(
    val cards: List<Int>,
    val tanto: Int,
)

/**
 * Hasta [count] manos al azar entre las que puede tener el rival según las cartas vistas y, si [usesTantoResult], lo
 * que se dijo al comparar los tantos. Vale en el turno de [TrucoView.player].
 */
internal fun TrucoView.guessRivalHands(
    count: Int,
    usesTantoResult: Boolean,
    random: Random,
): List<TrucoRivalHand> {
    val played = plays.filter { it.player == player.rival }.map { it.card }
    val seen = plays.map { it.card } + cards
    val unseen = Deck.FORTY.cards.filterIsInstance<Card.Numbered>() - seen.toSet()

    fun draw() = buildSet { while (size < rivalCardCount) add(unseen.random(random)) }.toList()
    val possible =
        generateSequence(::draw)
            .take(DrawLimits.MAX_DRAWS)
            .filter { canRivalHave(played + it) && (!usesTantoResult || fitsTantoResult(played + it)) }
            .take(count)
            .toList()
    // Si lo que se dijo es tan raro que no salió ninguna, sirve cualquiera.
    return possible.ifEmpty { List(count) { draw() } }.map { left ->
        TrucoRivalHand(left.map { it.trucoStrength }, tantoOf(played + left))
    }
}

internal fun TrucoView.tantoOf(dealt: List<Card.Numbered>): Int =
    if (flor != null) TrucoTanto.florScore(dealt) else TrucoTanto.envidoScore(dealt)

/** Quien tiene flor la canta antes que nada: si el rival ya jugó o contestó algo y no la cantó, no la tiene. */
private fun TrucoView.canRivalHave(dealt: List<Card.Numbered>): Boolean {
    if (!rules.withFlor) return true
    val hasActed = plays.any { it.player == player.rival } || truco != null || envido != null
    return when {
        flor != null -> TrucoTanto.isFlor(dealt) == (flor.by == player.rival || tanto?.points != FlorCall.FLOR.points)
        else -> !hasActed || !TrucoTanto.isFlor(dealt)
    }
}

/** Si el tanto de [dealt] es posible con lo que se dijo al comparar los tantos. */
private fun TrucoView.fitsTantoResult(dealt: List<Card.Numbered>): Boolean {
    val manoScore = tanto?.manoScore ?: return true
    val rivalTanto = tantoOf(dealt)
    return when {
        player != mano -> rivalTanto == manoScore
        tanto.pieScore != null -> rivalTanto == tanto.pieScore
        else -> rivalTanto <= manoScore
    }
}
