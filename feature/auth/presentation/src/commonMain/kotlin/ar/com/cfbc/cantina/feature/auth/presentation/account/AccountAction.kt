package ar.com.cfbc.cantina.feature.auth.presentation.account

sealed interface AccountAction {
    data object OnRetryClick : AccountAction

    data object OnSignOutClick : AccountAction

    data object OnSignOutConfirm : AccountAction

    data object OnSignOutDismiss : AccountAction
}
