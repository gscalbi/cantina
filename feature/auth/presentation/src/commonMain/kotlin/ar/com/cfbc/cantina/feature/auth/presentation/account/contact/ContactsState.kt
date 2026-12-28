package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.SavedContact
import ar.com.cfbc.cantina.core.presentation.UiText

/** [contacts] es `null` hasta que llegan. */
data class ContactsState(
    val kind: ContactKind,
    val contacts: List<SavedContact>? = null,
    val isLoadFailed: Boolean = false,
    val isSaving: Boolean = false,
    val error: UiText? = null,
)
