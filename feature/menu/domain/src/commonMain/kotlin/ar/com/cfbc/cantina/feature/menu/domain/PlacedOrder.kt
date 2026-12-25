package ar.com.cfbc.cantina.feature.menu.domain

import ar.com.cfbc.cantina.core.domain.Money

enum class OrderStatus {
    RECEIVED,
    IN_KITCHEN,
    ON_THE_WAY,
    READY_FOR_PICKUP,
    DELIVERED,
    REJECTED,
}

/** Un pedido tal como lo guardó el servidor: los precios y el total son suyos (PAY-2). */
data class PlacedOrder(
    val id: Long,
    val status: OrderStatus,
    val isPickup: Boolean,
    val address: String?,
    val phone: String,
    val tender: Money?,
    val lines: List<PlacedLine>,
    val subtotal: Money,
    val deliveryFee: Money,
    val total: Money,
    val rejectReason: String?,
)

/** [options] son los nombres de las opciones elegidas. [unitPrice] ya suma sus extras. */
data class PlacedLine(
    val productId: String,
    val name: String,
    val quantity: Int,
    val unitPrice: Money,
    val options: List<String>,
    val note: String?,
)
