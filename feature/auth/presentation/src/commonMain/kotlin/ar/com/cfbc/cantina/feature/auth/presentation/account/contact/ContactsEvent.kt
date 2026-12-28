package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

sealed interface ContactsEvent {
    data object SaveFailed : ContactsEvent
}
