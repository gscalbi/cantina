package ar.com.cfbc.cantina.feature.games.domain

/** Todo lo que [player] puede hacer ahora. Vacío si no es su turno. */
fun TrucoGame.legalMoves(player: TrucoPlayer): List<TrucoMove> {
    if (player != turn) return emptyList()
    val answers = listOf(TrucoMove.Accept, TrucoMove.Decline)
    val moves =
        when {
            mustCallFlor(player) -> {
                listOf(TrucoMove.CallFlor(FlorCall.FLOR))
            }

            hand.isTantoPending && hand.flor?.call == FlorCall.FLOR -> {
                listOf(
                    TrucoMove.Decline,
                    TrucoMove.CallFlor(FlorCall.CONTRAFLOR),
                    TrucoMove.CallFlor(FlorCall.CONTRAFLOR_AL_RESTO),
                )
            }

            hand.isTantoPending && hand.flor != null -> {
                answers
            }

            hand.isTantoPending -> {
                answers + envidoCalls(player)
            }

            hand.isTrucoPending -> {
                answers + trucoCalls(player) + envidoCalls(player)
            }

            else -> {
                hand.cardsLeft(player).map(TrucoMove::PlayCard) + trucoCalls(player) + envidoCalls(player)
            }
        }
    return moves + TrucoMove.Fold
}

/** Quien tiene flor la canta antes que nada: antes de jugar, de cantar el truco y de contestarle al rival. */
private fun TrucoGame.mustCallFlor(player: TrucoPlayer): Boolean =
    rules.withFlor &&
        hand.flor == null &&
        hand.tanto == null &&
        !hand.hasPlayed(player) &&
        TrucoTanto.isFlor(hand.dealt.getValue(player))

/** Sube solo quien tiene el quiero, sea para contestar o en su turno. */
private fun TrucoGame.trucoCalls(player: TrucoPlayer): List<TrucoMove> {
    val bid = hand.truco
    val next =
        when {
            bid == null -> TrucoCall.TRUCO
            bid.by == player -> null
            else -> TrucoCall.entries.getOrNull(bid.call.ordinal + 1)
        }
    return listOfNotNull(next).map(TrucoMove::CallTruco)
}

/**
 * Proponerlo vale antes de jugar la carta propia y mientras no se haya querido el truco. Subir el del rival vale
 * también con la carta en la mesa. Se puede cantar envido dos veces; los demás, una.
 */
private fun TrucoGame.envidoCalls(player: TrucoPlayer): List<TrucoMove> {
    val calls = hand.envido?.calls.orEmpty()
    val isTrucoUnanswered = hand.isTrucoPending && hand.truco?.call == TrucoCall.TRUCO
    val canPropose = !hand.hasPlayed(player) && (hand.truco == null || isTrucoUnanswered)
    return when {
        hand.tanto != null -> emptyList()
        calls.isEmpty() -> EnvidoCall.entries.filter { canPropose }
        calls == listOf(EnvidoCall.ENVIDO) -> EnvidoCall.entries
        else -> EnvidoCall.entries.filter { it > calls.last() }
    }.map(TrucoMove::CallEnvido)
}
