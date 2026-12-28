package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

sealed interface RemoveContactAction {
    data object OnRemoveClick : RemoveContactAction
}
