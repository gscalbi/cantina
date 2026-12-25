package ar.com.cfbc.cantina.feature.menu.presentation

import kotlinx.serialization.Serializable

/** NAV-1: rutas tipadas. Se pasan ids, no objetos. */
@Serializable
data object MenuRoute

@Serializable
data class ProductRoute(
    val productId: String,
)

/** Mi pedido. [addedLineIndex] es la línea recién agregada, que entra con movimiento. */
@Serializable
data class OrderRoute(
    val addedLineIndex: Int? = null,
)
