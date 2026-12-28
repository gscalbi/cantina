package ar.com.cfbc.cantina.feature.games.domain

/** Todo lo que [player] puede hacer ahora. Vacío si no es su turno. */
fun ChinchonGame.legalMoves(player: ChinchonPlayer): List<ChinchonMove> =
    when {
        player != turn -> emptyList()
        hand.hasDrawn(player) -> throwingMoves(hand.cards.getValue(player))
        else -> listOf(ChinchonMove.DrawFromStock, ChinchonMove.DrawFromPile)
    }

private fun ChinchonGame.throwingMoves(cards: List<Card>): List<ChinchonMove> {
    val cardsToCutWith = cardsToCutWith(cards)
    val cardsToThrow = cards.filterIsInstance<Card.Numbered>().filter { it != hand.takenFromPile }
    return cardsToThrow.map(ChinchonMove::Discard) + cardsToThrow.filter { it in cardsToCutWith }.map(ChinchonMove::Cut)
}

/** Las que, al tirarlas, dejan hasta 5 puntos sueltos. Con siete cartas eso ya obliga a tener un juego. */
private fun cardsToCutWith(cards: List<Card>): Set<Card> =
    ChinchonLayout
        .allOf(cards)
        .flatMap { layout -> layout.loose.filter { layout.points - it.chinchonPoints <= ChinchonRules.MAX_CUT_POINTS } }
        .toSet()
