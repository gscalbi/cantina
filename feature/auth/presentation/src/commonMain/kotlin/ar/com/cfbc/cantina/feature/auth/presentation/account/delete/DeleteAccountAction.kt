package ar.com.cfbc.cantina.feature.auth.presentation.account.delete

sealed interface DeleteAccountAction {
    data object OnDeleteClick : DeleteAccountAction
}
