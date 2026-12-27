package ar.com.cfbc.cantina.feature.auth.presentation.account.name

sealed interface AccountNameEvent {
    data object Saved : AccountNameEvent

    data object SaveFailed : AccountNameEvent
}
