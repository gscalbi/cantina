package ar.com.cfbc.cantina.feature.menu.presentation.confirm

sealed interface ConfirmAction {
    data class OnDeliveryModeSelect(
        val isPickup: Boolean,
    ) : ConfirmAction

    data class OnAddressChange(
        val address: String,
    ) : ConfirmAction

    data class OnPhoneChange(
        val phone: String,
    ) : ConfirmAction

    data class OnTenderChange(
        val tender: String,
    ) : ConfirmAction

    data class OnPaymentSelect(
        val payOnline: Boolean,
    ) : ConfirmAction

    data object OnConfirmClick : ConfirmAction

    data object OnAcceptChangesClick : ConfirmAction
}
