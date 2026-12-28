package ar.com.cfbc.cantina.feature.auth.presentation.account.delete

import ar.com.cfbc.cantina.core.presentation.UiText

/** [isBlocked]: hay un pedido en curso o una devolución pendiente. */
data class DeleteAccountState(
    val isDeleting: Boolean = false,
    val isBlocked: Boolean = false,
    val error: UiText? = null,
)
