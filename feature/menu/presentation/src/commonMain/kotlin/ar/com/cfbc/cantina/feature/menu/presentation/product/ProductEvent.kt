package ar.com.cfbc.cantina.feature.menu.presentation.product

import ar.com.cfbc.cantina.feature.menu.domain.ProductSelection

/** Solo el ViewModel conoce lo que el cliente eligió. */
sealed interface ProductEvent {
    data class Added(
        val selection: ProductSelection,
    ) : ProductEvent
}
