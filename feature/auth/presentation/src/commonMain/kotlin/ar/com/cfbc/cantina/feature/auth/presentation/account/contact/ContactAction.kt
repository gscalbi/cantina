package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import ar.com.cfbc.cantina.core.domain.AddressPlace

sealed interface ContactAction {
    data class OnPlaceSelect(
        val place: AddressPlace,
    ) : ContactAction

    data class OnLabelChange(
        val label: String,
    ) : ContactAction

    data class OnValueChange(
        val value: String,
    ) : ContactAction

    data class OnInstructionsChange(
        val instructions: String,
    ) : ContactAction

    data class OnDefaultChange(
        val isDefault: Boolean,
    ) : ContactAction

    data object OnSaveClick : ContactAction
}
