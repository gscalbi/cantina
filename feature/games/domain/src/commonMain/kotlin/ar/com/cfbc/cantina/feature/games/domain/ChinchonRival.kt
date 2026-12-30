package ar.com.cfbc.cantina.feature.games.domain

enum class ChinchonLevel {
    /** Junta lo evidente: tira la suelta más alta y del pozo solo toma para completar tres iguales. */
    EASY,

    /** Prefiere las cartas que todavía pueden ligar y toma del pozo todo lo que le arma un juego. */
    NORMAL,

    /** Además se acuerda de lo que pasó por el pozo, no le da cartas al siguiente y sabe cuándo conviene cortar. */
    HARD,
}

/**
 * Qué hace la máquina en el turno de [ChinchonView.player]. Sabe lo mismo que ese jugador: su vista y [pileMoves], lo
 * que todos vieron pasar por el pozo (está en [ChinchonHand.pileMoves]). Con lo mismo a la vista hace siempre lo mismo.
 */
fun ChinchonView.chooseMove(
    level: ChinchonLevel,
    pileMoves: List<ChinchonPileMove>,
): ChinchonMove {
    require(legalMoves.isNotEmpty()) { "No es el turno de $player" }
    val rival =
        when (level) {
            ChinchonLevel.EASY -> EasyChinchonRival(this)
            ChinchonLevel.NORMAL -> NormalChinchonRival(this)
            ChinchonLevel.HARD -> HardChinchonRival(this, pileMoves)
        }
    if (ChinchonMove.DrawFromPile !in legalMoves) return chooseThrow(rival)
    // El comodín solo puede estar en el pozo al empezar la mano, y le sirve a cualquiera.
    val takes = pileTop is Card.Joker || (pileTop is Card.Numbered && rival.wants(pileTop))
    return if (takes) ChinchonMove.DrawFromPile else ChinchonMove.DrawFromStock
}

private fun ChinchonView.chooseThrow(rival: ChinchonRival): ChinchonMove {
    val cut =
        legalMoves
            .filterIsInstance<ChinchonMove.Cut>()
            .minByOrNull { pointsWithout(it.card) }
            ?.takeIf { rival.cutsWith(pointsWithout(it.card)) }
    return cut ?: legalMoves.filterIsInstance<ChinchonMove.Discard>().minBy { rival.costOfThrowing(it.card) }
}

internal interface ChinchonRival {
    /** Si toma [card] del pozo. */
    fun wants(card: Card.Numbered): Boolean

    /** Si corta quedándose con esos [points] sueltos. */
    fun cutsWith(points: Int): Boolean

    /** Tira la que menos cuesta. */
    fun costOfThrowing(card: Card.Numbered): Double
}

/** Solo mira sus cartas, como están ahora. */
private class EasyChinchonRival(
    private val view: ChinchonView,
) : ChinchonRival {
    override fun wants(card: Card.Numbered): Boolean =
        view.cards.count { it is Card.Numbered && it.number == card.number } >= 2 && view.improvesTaking(card)

    override fun cutsWith(points: Int): Boolean = points <= PatientCut.MAX_POINTS && view.staysInCuttingWith(points)

    override fun costOfThrowing(card: Card.Numbered): Double = view.pointsWithout(card).toDouble()
}

/** Piensa en la próxima carta, pero sin acordarse de las que ya pasaron. */
private class NormalChinchonRival(
    private val view: ChinchonView,
) : ChinchonRival {
    private val unseen = view.unseenCards()

    override fun wants(card: Card.Numbered): Boolean =
        ChinchonLayout.bestOf(view.cards + card).points < ChinchonLayout.bestOf(view.cards).points ||
            cutsWith(view.pointsTaking(card))

    override fun cutsWith(points: Int): Boolean = points <= PatientCut.MAX_POINTS && view.staysInCuttingWith(points)

    override fun costOfThrowing(card: Card.Numbered): Double =
        ChinchonOutlook(view.cards - card).averagePoints(drawing = unseen)
}

/** Hasta cuánto suelto cortan Fácil y Normal. Podrían con 5, pero se tientan con el −10 y les cortan antes. */
private object PatientCut {
    const val MAX_POINTS = 1
}

/** Las que [ChinchonView.player] no tiene a la vista. */
internal fun ChinchonView.unseenCards(): List<Card> = rules.deck.cards - cards.toSet() - setOfNotNull(pileTop)

/** Los puntos sueltos que le quedan si tira [card]. */
internal fun ChinchonView.pointsWithout(card: Card): Int = ChinchonLayout.bestOf(cards - card).points

/** Los puntos sueltos que le quedan si toma [card] del pozo: en ese turno no la puede tirar, así que tira otra. */
internal fun ChinchonView.pointsTaking(card: Card.Numbered): Int =
    cards.filterIsInstance<Card.Numbered>().minOf { ChinchonLayout.bestOf(cards + card - it).points }

private fun ChinchonView.improvesTaking(card: Card.Numbered): Boolean =
    pointsTaking(card) < ChinchonLayout.bestOf(cards).points

/** Si sigue en el partido después de cortar con esos [points]: con todo ligado, resta. */
internal fun ChinchonView.staysInCuttingWith(points: Int): Boolean =
    points == 0 || scores.getValue(player) + points <= rules.target

/** Los puntos sueltos que se esperan para el turno que viene, robando cualquiera de [drawing]. */
internal fun ChinchonOutlook.averagePoints(drawing: List<Card>): Double = drawing.map(::pointsAfterDrawing).average()
