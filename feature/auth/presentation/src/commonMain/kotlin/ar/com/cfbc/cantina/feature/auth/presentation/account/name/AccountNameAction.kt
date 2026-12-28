package ar.com.cfbc.cantina.feature.auth.presentation.account.name

sealed interface AccountNameAction {
    data class OnFirstNameChange(
        val firstName: String,
    ) : AccountNameAction

    data class OnLastNameChange(
        val lastName: String,
    ) : AccountNameAction

    data object OnSaveClick : AccountNameAction
}
