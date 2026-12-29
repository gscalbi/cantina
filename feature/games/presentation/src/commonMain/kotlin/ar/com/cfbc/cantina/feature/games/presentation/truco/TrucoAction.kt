package ar.com.cfbc.cantina.feature.games.presentation.truco

import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove

sealed interface TrucoAction {
    data class OnCardClick(
        val card: Card.Numbered,
    ) : TrucoAction

    /** Un canto, una respuesta o irse al mazo. */
    data class OnCallClick(
        val move: TrucoMove,
    ) : TrucoAction

    /** Ya vio cómo terminó el tanto, la mano o el partido. */
    data object OnContinueClick : TrucoAction

    data object OnMenuClick : TrucoAction

    data object OnLeaveClick : TrucoAction

    data object OnSheetDismiss : TrucoAction

    data object OnLeaveConfirm : TrucoAction
}
