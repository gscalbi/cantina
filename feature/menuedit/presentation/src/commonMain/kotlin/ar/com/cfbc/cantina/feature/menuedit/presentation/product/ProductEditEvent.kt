package ar.com.cfbc.cantina.feature.menuedit.presentation.product

sealed interface ProductEditEvent {
    /** El cambio quedó guardado: la pantalla vuelve a la lista. */
    data object Saved : ProductEditEvent
}
