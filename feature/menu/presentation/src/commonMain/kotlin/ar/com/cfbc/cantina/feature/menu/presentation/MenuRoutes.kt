package ar.com.cfbc.cantina.feature.menu.presentation

import kotlinx.serialization.Serializable

/** NAV-1: rutas tipadas. Se pasan ids, no objetos. */
@Serializable
data object MenuRoute

/** Buscar en la carta. */
@Serializable
data object SearchRoute

/** [editLineIndex] es la línea de Mi pedido que se corrige; sin ella el plato se suma. */
@Serializable
data class ProductRoute(
    val productId: String,
    val editLineIndex: Int? = null,
)

/** Mi pedido. [addedLineIndex] es la línea recién agregada, que entra con movimiento. */
@Serializable
data class OrderRoute(
    val addedLineIndex: Int? = null,
)

/** Confirmar el pedido. Se llega con una sesión iniciada. */
@Serializable
data object ConfirmRoute

/** Seguimiento del pedido [orderId], el que devolvió el servidor al confirmar. [isOverGame]: abierto en una partida. */
@Serializable
data class TrackingRoute(
    val orderId: Long,
    val checkingPayment: Boolean = false,
    val isOverGame: Boolean = false,
)
