package ar.com.cfbc.cantina.feature.games.domain

/** Piensa en la próxima carta sabiendo cuáles ya salieron y cuáles junta el jugador que sigue. */
internal class HardChinchonRival(
    private val view: ChinchonView,
    pileMoves: List<ChinchonPileMove>,
) : ChinchonRival {
    /** Lo último que pasó con cada carta: si la tomaron, la siguen teniendo; si no, está tapada en el pozo. */
    private val lastMoves = pileMoves.associateBy { it.card }.values

    /** Las que todavía pueden salir del mazo. */
    private val unseen = view.unseenCards() - lastMoves.map { it.card }.toSet()

    private val nextPlayer = view.players[(view.players.indexOf(view.player) + 1) % view.players.size]
    private val cardsOfNext = lastMoves.filter { it.isTaken && it.player == nextPlayer }.map { it.card }.toSet()

    /** Con qué chances tiene el siguiente una carta que no se vio. */
    private val chanceOfUnseen = (ChinchonHand.SIZE - cardsOfNext.size).toDouble() / unseen.size

    override fun wants(card: Card.Numbered): Boolean =
        view.pointsTaking(card) < ChinchonOutlook(view.cards).averagePoints(drawing = unseen)

    /**
     * Esperar el −10 casi nunca paga lo que se arriesga: conviene solo si cortar lo deja afuera. Y aun así corta si
     * a los demás los pasa lo que les queda en la mano, porque entonces gana el de menos puntos.
     */
    override fun cutsWith(points: Int): Boolean {
        val rivals = view.players - view.player
        return view.staysInCuttingWith(points) ||
            rivals.all { view.scores.getValue(it) > view.rules.target - CAUGHT_POINTS }
    }

    /** Si ya vio todas las cartas, el mazo se terminó y la mano se cierra al tirar: no hay próxima carta. */
    override fun costOfThrowing(card: Card.Numbered): Double =
        if (unseen.isEmpty()) {
            view.pointsWithout(card).toDouble()
        } else {
            ChinchonOutlook(view.cards - card).averagePoints(drawing = unseen) + chanceToHelpNext(card) * HELP_POINTS
        }

    /** Con qué chances [card] le arma un juego al que sigue. */
    private fun chanceToHelpNext(card: Card.Numbered): Double =
        ChinchonOutlook
            .pairsLinkingWith(card)
            .sumOf { (first, second) -> chanceOfNextHaving(first) * chanceOfNextHaving(second) }
            .coerceAtMost(1.0)

    private fun chanceOfNextHaving(card: Card): Double =
        when (card) {
            in cardsOfNext -> 1.0
            in unseen -> chanceOfUnseen
            else -> 0.0
        }

    private companion object {
        /** Cuántos puntos propios resigna para no armarle un juego al siguiente. */
        const val HELP_POINTS = 2.0

        /** Los puntos que suele anotar quien se queda con las cartas en la mano cuando cortan. */
        const val CAUGHT_POINTS = 20
    }
}
