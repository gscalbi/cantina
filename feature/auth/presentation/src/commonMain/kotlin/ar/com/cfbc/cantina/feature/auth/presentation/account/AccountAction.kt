package ar.com.cfbc.cantina.feature.auth.presentation.account

sealed interface AccountAction {
    data object OnRetryClick : AccountAction

    data object OnSignOutClick : AccountAction
}
