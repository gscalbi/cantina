package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import ar.com.cfbc.cantina.feature.auth.domain.SavedContact

sealed interface ContactsAction {
    data object OnRetryClick : ContactsAction

    data class OnDefaultClick(
        val contact: SavedContact,
    ) : ContactsAction
}
