package ar.com.cfbc.cantina.feature.menu.presentation.tracking

sealed interface TrackingEvent {
    data class CheckoutReady(
        val url: String,
    ) : TrackingEvent

    data object DraftRestored : TrackingEvent
}
