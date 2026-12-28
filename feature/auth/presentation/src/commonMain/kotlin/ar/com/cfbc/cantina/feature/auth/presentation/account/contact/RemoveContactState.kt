package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.auth.domain.ContactKind

data class RemoveContactState(
    val kind: ContactKind,
    val value: String = "",
    val isRemoving: Boolean = false,
    val error: UiText? = null,
)
