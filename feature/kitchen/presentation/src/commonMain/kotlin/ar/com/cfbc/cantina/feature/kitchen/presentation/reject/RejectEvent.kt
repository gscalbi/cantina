package ar.com.cfbc.cantina.feature.kitchen.presentation.reject

/** Solo el ViewModel sabe que el servidor ya anotó el rechazo. */
sealed interface RejectEvent {
    data object Rejected : RejectEvent

    data object AccessLost : RejectEvent
}
