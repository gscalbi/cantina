package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLayout
import ar.com.cfbc.cantina.feature.games.domain.Suit

private const val KING = 12

/** Una mano con los juegos adelante, cada uno en orden, y después las sueltas. */
internal fun List<Card>.sortedByMelds(): List<Card> {
    val layout = ChinchonLayout.bestOf(this)
    return layout.melds.flatMap { it.inMeldOrder() } + layout.loose.sortedLoose()
}

/** Por palo y número, para que queden juntas las que pueden armar una escalera. */
internal fun List<Card>.sortedLoose(): List<Card> =
    sortedWith(compareBy({ it is Card.Joker }, { it.suit }, { it.number }))

/** Un juego como se lee: la escalera de menor a mayor, con el comodín en el lugar de la que falta. */
internal fun List<Card>.inMeldOrder(): List<Card> {
    val numbered = sortedWith(compareBy({ it.number }, { it.suit })).filterIsInstance<Card.Numbered>()
    val gap = numbered.zipWithNext().indexOfFirst { (low, high) -> high.number - low.number > 1 }
    val jokerIndex =
        when {
            gap >= 0 -> gap + 1
            numbered.first().number < KING && numbered.last().number == KING -> 0
            else -> numbered.size
        }
    return numbered.take(jokerIndex) + filterIsInstance<Card.Joker>() + numbered.drop(jokerIndex)
}

private val Card.suit: Suit? get() = (this as? Card.Numbered)?.suit

private val Card.number: Int? get() = (this as? Card.Numbered)?.number

internal fun List<Card>.inserting(
    index: Int,
    card: Card,
): List<Card> = take(index) + card + drop(index)

/** La escalera de siete sin comodín, que gana el partido. */
internal fun List<Card>.isWinningChinchon(): Boolean = size == HAND_SIZE && none { it is Card.Joker }
