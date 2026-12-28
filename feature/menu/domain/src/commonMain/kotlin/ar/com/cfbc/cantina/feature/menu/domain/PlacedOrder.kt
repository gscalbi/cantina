package ar.com.cfbc.cantina.feature.menu.domain

import ar.com.cfbc.cantina.core.domain.Money
import kotlin.time.Instant

enum class OrderStatus {
    RECEIVED,
    IN_KITCHEN,
    ON_THE_WAY,
    READY_FOR_PICKUP,
    DELIVERED,
    REJECTED,
    CANCELLED,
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
    val payment: OnlinePayment? = null,
    val refund: RefundStatus? = null,
    val statusTimes: Map<OrderStatus, Instant> = emptyMap(),
    val createdAt: Instant? = null,
) {
    val confirmedStatus: OrderStatus?
        get() =
            when (payment?.status) {
                PaymentStatus.PENDING, PaymentStatus.DECLINED, PaymentStatus.VERIFYING -> {
                    status.takeUnless { it == OrderStatus.RECEIVED }
                }

                else -> {
                    status
                }
            }
}

/** [options] son los nombres de las opciones elegidas. [unitPrice] ya suma sus extras. */
data class PlacedLine(
    val productId: String,
    val name: String,
    val quantity: Int,
    val unitPrice: Money,
    val options: List<String>,
    val note: String?,
    val chosenOptions: Map<String, String> = emptyMap(),
)

enum class PaymentStatus {
    PENDING,
    DECLINED,
    VERIFYING,
    PAID,
    UNPAID,
}

/** Devolución del total de un pago de Mercado Pago. Con [FAILED] la resuelve la cantina a mano. */
enum class RefundStatus {
    IN_PROGRESS,
    CONFIRMED,
    FAILED,
}

data class OnlinePayment(
    val status: PaymentStatus,
    val expiresAt: Instant,
    val checkoutUrl: String?,
)
