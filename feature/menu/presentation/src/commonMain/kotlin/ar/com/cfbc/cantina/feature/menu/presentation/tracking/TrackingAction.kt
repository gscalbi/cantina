package ar.com.cfbc.cantina.feature.menu.presentation.tracking

sealed interface TrackingAction {
    data object OnCheckoutClick : TrackingAction

    data object OnCashClick : TrackingAction

    data object OnCashBackClick : TrackingAction

    data class OnTenderChange(
        val tender: String,
    ) : TrackingAction

    data object OnConfirmCashClick : TrackingAction

    data object OnOrderAgainClick : TrackingAction

    data object OnCheckoutUnavailable : TrackingAction

    data object OnCelebrationFinished : TrackingAction
}
