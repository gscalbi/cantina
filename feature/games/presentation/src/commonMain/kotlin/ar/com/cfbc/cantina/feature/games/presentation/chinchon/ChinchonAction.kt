package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.feature.games.domain.Card

sealed interface ChinchonAction {
    data object OnStockClick : ChinchonAction

    data object OnPileClick : ChinchonAction

    /** Elegir la carta que va a tirar, o soltar la que estaba elegida. */
    data class OnCardClick(
        val card: Card,
    ) : ChinchonAction

    /** Arrastró una carta de la mano hasta el lugar [index]. */
    data class OnCardMove(
        val card: Card,
        val index: Int,
    ) : ChinchonAction

    data object OnSortClick : ChinchonAction

    data object OnThrowClick : ChinchonAction

    data object OnCutClick : ChinchonAction

    /** Ya vio cómo terminó la mano. */
    data object OnContinueClick : ChinchonAction

    data object OnMenuClick : ChinchonAction

    data object OnLeaveClick : ChinchonAction

    data object OnSheetDismiss : ChinchonAction

    data object OnLeaveConfirm : ChinchonAction
}
