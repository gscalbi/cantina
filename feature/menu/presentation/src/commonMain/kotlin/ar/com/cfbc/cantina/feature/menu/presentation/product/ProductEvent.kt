package ar.com.cfbc.cantina.feature.menu.presentation.product

/** Solo el ViewModel sabe en qué posición del pedido quedó el plato. */
sealed interface ProductEvent {
    data class Added(
        val lineIndex: Int,
    ) : ProductEvent
}
