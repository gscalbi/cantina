package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.presentation.UiText

data class RemoveContactState(
    val kind: ContactKind,
    val value: String = "",
    val isRemoving: Boolean = false,
    val error: UiText? = null,
)
