package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import ar.com.cfbc.cantina.core.domain.AddressPlace
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.presentation.UiText

/**
 * [place] es `null` si es un teléfono, que lleva un nombre libre en [label].
 * [isDefaultLocked]: ya es el predeterminado, o va a ser el único. Para cambiarlo se elige otro.
 */
data class ContactState(
    val kind: ContactKind,
    val place: AddressPlace? = null,
    val label: String = "",
    val value: String = "",
    val instructions: String = "",
    val isDefault: Boolean = false,
    val isDefaultLocked: Boolean = false,
    val canRemove: Boolean = false,
    val valueError: UiText? = null,
    val error: UiText? = null,
    val isSaving: Boolean = false,
)
