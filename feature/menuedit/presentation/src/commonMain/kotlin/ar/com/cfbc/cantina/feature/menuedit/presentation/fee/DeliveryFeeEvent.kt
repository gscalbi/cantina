package ar.com.cfbc.cantina.feature.menuedit.presentation.fee

sealed interface DeliveryFeeEvent {
    /** El cambio quedó guardado: la pantalla vuelve a la lista. */
    data object Saved : DeliveryFeeEvent
}
