package ar.com.cfbc.cantina.feature.kitchen.domain

import ar.com.cfbc.cantina.core.domain.Money
import kotlin.time.Instant

enum class OrderStatus {
    RECEIVED,
    IN_KITCHEN,
    ON_THE_WAY,
    READY_FOR_PICKUP,
    DELIVERED,
    REJECTED,
}

enum class PaymentStatus { PENDING, DECLINED, VERIFYING, PAID, UNPAID }

/** Un pedido como lo ve la cantina. El total lo calculó el servidor (PAY-2). */
data class KitchenOrder(
    val id: Long,
    val status: OrderStatus,
    val isPickup: Boolean,
    val address: String?,
    val phone: String,
    val tender: Money?,
    val lines: List<KitchenOrderLine>,
    val deliveryFee: Money,
    val total: Money,
    val paymentStatus: PaymentStatus? = null,
    val customerFirstName: String? = null,
    val customerLastName: String? = null,
    val deliveryInstructions: String? = null,
    val createdAt: Instant? = null,
) {
    /** El estado al que sigue avanzando, o `null` si no queda nada por hacer. */
    val nextStatus: OrderStatus?
        get() =
            when (status) {
                OrderStatus.RECEIVED -> {
                    if (paymentStatus == null || paymentStatus == PaymentStatus.PAID) {
                        OrderStatus.IN_KITCHEN
                    } else {
                        null
                    }
                }

                OrderStatus.IN_KITCHEN -> {
                    if (isPickup) OrderStatus.READY_FOR_PICKUP else OrderStatus.ON_THE_WAY
                }

                OrderStatus.ON_THE_WAY, OrderStatus.READY_FOR_PICKUP -> {
                    OrderStatus.DELIVERED
                }

                OrderStatus.DELIVERED, OrderStatus.REJECTED -> {
                    null
                }
            }
}

/** @property options nombre de cada opción elegida, en el orden de la carta. */
data class KitchenOrderLine(
    val name: String,
    val quantity: Int,
    val unitPrice: Money,
    val options: List<String>,
    val note: String?,
)

/** Un pedido cuyo total Mercado Pago no pudo devolver: hay que hacerlo a mano. */
data class FailedRefund(
    val orderId: Long,
    val total: Money,
)

/** @property version la que se vio al leerla: sirve para que dos cambios no se pisen. */
data class Shop(
    val isOpen: Boolean,
    val version: Long,
)
