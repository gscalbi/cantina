package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.SavedContact

sealed interface ConfirmAction {
    /** Lo que se elige o escribe sobre la dirección y el teléfono. */
    sealed interface OnContactEdit : ConfirmAction

    data class OnDeliveryModeSelect(
        val isPickup: Boolean,
    ) : ConfirmAction

    data class OnAddressChange(
        val address: String,
    ) : OnContactEdit

    data class OnInstructionsChange(
        val instructions: String,
    ) : OnContactEdit

    data class OnPhoneChange(
        val phone: String,
    ) : OnContactEdit

    data class OnTenderChange(
        val tender: String,
    ) : ConfirmAction

    data class OnPaymentSelect(
        val payOnline: Boolean,
    ) : ConfirmAction

    /** «Cambiar»: elegir entre lo guardado. */
    data class OnChangeContactClick(
        val kind: ContactKind,
    ) : ConfirmAction

    data class OnContactSelect(
        val kind: ContactKind,
        val contact: SavedContact,
    ) : OnContactEdit

    data class OnOtherContactClick(
        val kind: ContactKind,
    ) : OnContactEdit

    data object OnContactPickerDismiss : ConfirmAction

    data class OnSaveForNextChange(
        val savesForNext: Boolean,
    ) : OnContactEdit

    data object OnConfirmClick : ConfirmAction

    data object OnAcceptChangesClick : ConfirmAction
}
