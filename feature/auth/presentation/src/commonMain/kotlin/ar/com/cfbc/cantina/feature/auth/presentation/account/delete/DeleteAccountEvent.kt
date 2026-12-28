package ar.com.cfbc.cantina.feature.auth.presentation.account.delete

sealed interface DeleteAccountEvent {
    /** La cuenta y lo que había de ella en el teléfono ya no están. */
    data object Deleted : DeleteAccountEvent
}
