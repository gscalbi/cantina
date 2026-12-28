package ar.com.cfbc.cantina.feature.games.domain

private val bravas =
    listOf(
        Card.Numbered(7, Suit.COINS),
        Card.Numbered(7, Suit.SWORDS),
        Card.Numbered(1, Suit.CLUBS),
        Card.Numbered(1, Suit.SWORDS),
    )
private val numbersByStrength = listOf(4, 5, 6, 7, 10, 11, 12, 1, 2, 3)

/** Cuanto más alto, más mata. Dos cartas con el mismo valor empardan. */
internal val Card.Numbered.trucoStrength: Int
    get() = if (this in bravas) numbersByStrength.size + bravas.indexOf(this) else numbersByStrength.indexOf(number)
