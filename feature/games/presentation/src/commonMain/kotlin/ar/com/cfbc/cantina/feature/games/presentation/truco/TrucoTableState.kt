package ar.com.cfbc.cantina.feature.games.presentation.truco

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoView

/** Las pausas de la mesa. Las de `design/app/NOTAS.md`, más el tiempo para leer un canto. */
internal object TrucoPace {
    /** La pantalla termina de aparecer antes de repartir. */
    const val BEFORE_DEAL = 350L
    const val DEAL = 1_000L
    const val AFTER_CARD = 600L
    const val AFTER_TRICK = 700L
    const val AFTER_HAND = 900L
    const val SPEECH = 1_600L
    const val GATHER = 560L

    /** Un toque apurado, pensado para lo que había antes, no juega lo que acaba de aparecer. */
    const val HASTY_TAP = 500L
}

internal fun Said.toUiText() = UiText.Resource(text)

/** Recién repartida: nadie jugó ni cantó. */
internal val TrucoView.isUntouched: Boolean
    get() = plays.isEmpty() && truco == null && envido == null && flor == null && handResult == null

/** La mesa con las cartas y los puntos de [view]. */
internal fun TrucoState.playing(view: TrucoView): TrucoState =
    copy(
        myScore = view.scores.getValue(Me),
        rivalScore = view.scores.getValue(Rival),
        cards =
            TrucoCardsUi(
                mine = view.cards,
                rivalCount = view.rivalCardCount,
                tricks = view.tricksUi(),
                isPlayable = view.legalMoves.any { it is TrucoMove.PlayCard },
            ),
        stage = TrucoStage.PLAYING,
    )

/** Los globos: el canto que espera respuesta y lo último que se dijo. */
internal fun TrucoState.saying(
    pendingCall: Said?,
    lastSaid: Said?,
): TrucoState {
    val said = listOfNotNull(pendingCall, lastSaid)
    return copy(
        rivalSays = said.find { it.player == Rival }?.toUiText(),
        iSay = said.find { it.player == Me }?.toUiText(),
    )
}

internal fun TrucoState.handOver(view: TrucoView): TrucoState {
    val played = view.plays.map { it.card }
    val shown = if (view.tanto?.winner == Rival) view.tantoCards - played.toSet() else emptyList()
    val table = playing(view)
    return table.copy(
        cards = table.cards.copy(rivalShown = shown),
        rivalSays = null,
        iSay = null,
        panel = view.handOverPanel(rival),
        stage = TrucoStage.HAND_OVER,
    )
}

private fun TrucoView.tricksUi(): List<TrucoTrickUi> =
    plays.chunked(2).mapIndexed { index, trick ->
        TrucoTrickUi(
            rival = trick.find { it.player == Rival }?.card,
            mine = trick.find { it.player == Me }?.card,
            winner = trickWinners.getOrNull(index),
        )
    }
