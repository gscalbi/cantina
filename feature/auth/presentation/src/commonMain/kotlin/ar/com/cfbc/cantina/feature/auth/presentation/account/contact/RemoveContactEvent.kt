package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

sealed interface RemoveContactEvent {
    data object Removed : RemoveContactEvent

    data object SaveFailed : RemoveContactEvent
}
