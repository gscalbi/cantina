package ar.com.cfbc.cantina.feature.games.presentation.truco

import ar.com.cfbc.cantina.core.designsystem.CallStyle
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall
import ar.com.cfbc.cantina.feature.games.domain.FlorCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoView
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_accept
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_answer_contraflor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_answer_contraflor_resto
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_answer_envido_first
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_answer_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_answer_flor_first
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_answer_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_decline
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_decline_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_fold
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_turn_card
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_turn_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_turn_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_turn_retruco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_turn_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_turn_vale_cuatro
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_waiting
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_waiting_answer
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_your_envido
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import org.jetbrains.compose.resources.StringResource

private val FoldButton = call(Res.string.truco_fold, TrucoMove.Fold, CallStyle.Outline)
private val AcceptButton = call(Res.string.truco_accept, TrucoMove.Accept, CallStyle.Primary)
private val DeclineButton = call(Res.string.truco_decline, TrucoMove.Decline, CallStyle.Outline)

private fun call(
    text: StringResource,
    move: TrucoMove,
    style: CallStyle = CallStyle.Soft,
) = TrucoButtonUi(text, TrucoAction.OnCallClick(move), style)

internal fun text(
    id: StringResource,
    vararg args: Any,
) = UiText.Resource(id, args.toList())

/** Le toca a quien usa la app: solo lo que vale ahora. */
internal fun TrucoView.myTurnPanel(rival: RivalUi): TrucoPanelUi =
    TrucoPanelUi(text = myTurnText(rival), rivalPlayed = rivalPlayed(rival), rows = myTurnRows())

private fun TrucoView.myTurnText(rival: RivalUi): UiText {
    val truco = truco
    val florScore = florScore
    return when {
        florScore != null && tanto == null -> {
            text(florText(), florScore, rival.nameInside)
        }

        envido != null && tanto == null -> {
            text(Res.string.truco_your_envido, envidoScore)
        }

        truco?.accepted == false -> {
            if (canCallEnvido) {
                text(Res.string.truco_answer_envido_first, envidoScore)
            } else {
                text(Res.string.truco_answer_truco, truco.call.points)
            }
        }

        truco != null -> {
            text(truco.call.acceptedText, truco.call.points)
        }

        canCallEnvido -> {
            text(Res.string.truco_turn_envido, envidoScore)
        }

        else -> {
            text(Res.string.truco_turn_card)
        }
    }
}

private fun TrucoView.florText(): StringResource =
    when (flor?.call) {
        null -> if (truco == null) Res.string.truco_turn_flor else Res.string.truco_answer_flor_first
        FlorCall.FLOR -> Res.string.truco_answer_flor
        FlorCall.CONTRAFLOR -> Res.string.truco_answer_contraflor
        FlorCall.CONTRAFLOR_AL_RESTO -> Res.string.truco_answer_contraflor_resto
    }

private val TrucoCall.acceptedText: StringResource
    get() =
        when (this) {
            TrucoCall.TRUCO -> Res.string.truco_turn_truco
            TrucoCall.RETRUCO -> Res.string.truco_turn_retruco
            TrucoCall.VALE_CUATRO -> Res.string.truco_turn_vale_cuatro
        }

private val TrucoView.canCallEnvido: Boolean get() = legalMoves.any { it is TrucoMove.CallEnvido }

private fun TrucoView.myTurnRows(): List<List<TrucoButtonUi>> {
    val flors = legalMoves.filterIsInstance<TrucoMove.CallFlor>()
    val envidos = legalMoves.filterIsInstance<TrucoMove.CallEnvido>().map { call(it.call.buttonText, it) }
    val raise = legalMoves.filterIsInstance<TrucoMove.CallTruco>().firstOrNull()
    val raiseButton = raise?.let { call(it.call.buttonText, it) }
    val rows =
        when {
            flors.isNotEmpty() && TrucoMove.Decline in legalMoves -> {
                val (contraflor, resto) = flors.map { call(it.call.buttonText, it) }
                listOf(
                    listOf(DeclineButton.copy(text = Res.string.truco_decline_flor)),
                    listOf(contraflor.copy(style = CallStyle.Primary), resto),
                )
            }

            flors.isNotEmpty() -> {
                listOf(flors.map { call(it.call.buttonText, it, CallStyle.Primary) }, listOf(FoldButton))
            }

            TrucoMove.Accept !in legalMoves -> {
                listOf(freeRow(raiseButton), envidos)
            }

            raise?.call == TrucoCall.RETRUCO -> {
                listOf(listOfNotNull(AcceptButton, raiseButton, DeclineButton), envidos)
            }

            else -> {
                listOf(listOf(AcceptButton, DeclineButton), listOfNotNull(raiseButton), envidos)
            }
        }
    return rows.filter { it.isNotEmpty() }
}

private fun freeRow(raise: TrucoButtonUi?) = listOfNotNull(raise?.copy(style = CallStyle.Primary), FoldButton)

internal fun TrucoView.waitingPanel(rival: RivalUi): TrucoPanelUi =
    when {
        turn == null -> TrucoPanelUi(rivalPlayed = rivalPlayed(rival))
        pendingCall()?.player == Me -> TrucoPanelUi(text = text(Res.string.truco_waiting_answer, rival.nameInside))
        else -> disabledPanel(rival)
    }

/** Mientras juega el rival siguen a la vista, apagados, los botones que se podrán usar después. */
private fun TrucoView.disabledPanel(rival: RivalUi): TrucoPanelUi {
    val truco = truco
    val raise =
        when {
            florScore != null && tanto == null -> null
            truco == null -> TrucoCall.TRUCO
            truco.by == Me -> null
            else -> TrucoCall.entries.getOrNull(truco.call.ordinal + 1)
        }
    val hasPlayed = plays.any { it.player == Me }
    val envidos = EnvidoCall.entries.takeIf { !hasPlayed && truco == null && tanto == null && florScore == null }
    return TrucoPanelUi(
        text = if (turn == Rival) text(Res.string.truco_waiting, rival.nameInside) else null,
        rivalPlayed = rivalPlayed(rival),
        rows =
            listOfNotNull(
                freeRow(raise?.let { call(it.buttonText, TrucoMove.CallTruco(it)) }),
                envidos?.map { call(it.buttonText, TrucoMove.CallEnvido(it)) },
            ),
        isEnabled = false,
    )
}

private fun TrucoView.rivalPlayed(rival: RivalUi): UiText? =
    plays.lastOrNull()?.takeIf { it.player == Rival }?.let { (_, card) ->
        text(card.suit.rivalPlayedText, card.number, rival.name)
    }
