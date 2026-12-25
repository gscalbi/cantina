package ar.com.cfbc.cantina.feature.kitchen.presentation.reject

sealed interface RejectAction {
    data class OnReasonSelect(
        val reason: RejectReason,
    ) : RejectAction

    data class OnOtherTextChange(
        val text: String,
    ) : RejectAction

    data object OnConfirmClick : RejectAction
}
