package ar.com.cfbc.cantina.feature.kitchen.presentation

import kotlinx.serialization.Serializable

/**
 * NAV-1: los pedidos de la cantina. Solo se llega con una cuenta de cantina: el servidor lo vuelve a validar.
 * [focusOrderId] es el pedido a mostrar cuando se llega tocando su aviso.
 */
@Serializable
data class KitchenRoute(
    val focusOrderId: Long? = null,
)

/** Rechazar un pedido nuevo: se pasa el id, no el pedido. */
@Serializable
data class RejectRoute(
    val orderId: Long,
)
