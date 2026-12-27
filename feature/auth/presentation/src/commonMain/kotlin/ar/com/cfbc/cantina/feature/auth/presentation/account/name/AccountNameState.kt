package ar.com.cfbc.cantina.feature.auth.presentation.account.name

import ar.com.cfbc.cantina.core.presentation.UiText

data class AccountNameState(
    val firstName: String = "",
    val lastName: String = "",
    val firstNameError: UiText? = null,
    val lastNameError: UiText? = null,
    val error: UiText? = null,
    val isSaving: Boolean = false,
)
