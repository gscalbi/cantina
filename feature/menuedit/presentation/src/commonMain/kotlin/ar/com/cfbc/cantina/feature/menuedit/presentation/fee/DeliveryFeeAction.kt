package ar.com.cfbc.cantina.feature.menuedit.presentation.fee

sealed interface DeliveryFeeAction {
    data class OnFeeChange(
        val fee: String,
    ) : DeliveryFeeAction

    data object OnSaveClick : DeliveryFeeAction

    data object OnRetryClick : DeliveryFeeAction
}
