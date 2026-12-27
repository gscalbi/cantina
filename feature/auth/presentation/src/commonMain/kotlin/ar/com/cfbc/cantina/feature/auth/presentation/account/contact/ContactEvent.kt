package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

sealed interface ContactEvent {
    data object Saved : ContactEvent

    data object SaveFailed : ContactEvent
}
