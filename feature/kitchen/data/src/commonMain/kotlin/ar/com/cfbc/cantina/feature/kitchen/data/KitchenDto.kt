package ar.com.cfbc.cantina.feature.kitchen.data

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.kitchen.domain.FailedRefund
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenOrder
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenOrderLine
import ar.com.cfbc.cantina.feature.kitchen.domain.OrderStatus
import ar.com.cfbc.cantina.feature.kitchen.domain.PaymentStatus
import ar.com.cfbc.cantina.feature.kitchen.domain.Shop
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
enum class OrderStatusDto {
    @SerialName("received")
    RECEIVED,

    @SerialName("in_kitchen")
    IN_KITCHEN,

    @SerialName("on_the_way")
    ON_THE_WAY,

    @SerialName("ready_for_pickup")
    READY_FOR_PICKUP,

    @SerialName("delivered")
    DELIVERED,

    @SerialName("rejected")
    REJECTED,
}

@Serializable
enum class PaymentStatusDto {
    @SerialName("pending")
    PENDING,

    @SerialName("declined")
    DECLINED,

    @SerialName("verifying")
    VERIFYING,

    @SerialName("paid")
    PAID,

    @SerialName("unpaid")
    UNPAID,
}

@Serializable
data class OnlinePaymentDto(
    val status: PaymentStatusDto,
)

@Serializable
data class KitchenOrderDto(
    val id: Long,
    val status: OrderStatusDto,
    val pickup: Boolean,
    val address: String? = null,
    val phone: String,
    val tenderCents: Long? = null,
    val lines: List<KitchenOrderLineDto>,
    val deliveryFeeCents: Long,
    val totalCents: Long,
    val payment: OnlinePaymentDto? = null,
    val customerFirstName: String? = null,
    val customerLastName: String? = null,
    val deliveryInstructions: String? = null,
    val createdAt: Instant? = null,
)

/** Solo lo que se lee de las devoluciones: ahí también vienen pedidos cancelados, que la comanda no conoce. */
@Serializable
data class RefundOrderDto(
    val id: Long,
    val totalCents: Long,
    val refund: String? = null,
)

@Serializable
data class KitchenOrderLineDto(
    val name: String,
    val quantity: Int,
    val unitPriceCents: Long,
    val options: List<ChosenOptionDto> = emptyList(),
    val note: String? = null,
)

@Serializable
data class ChosenOptionDto(
    val optionName: String,
)

@Serializable
data class ChangeStatusRequestDto(
    val status: OrderStatusDto,
    val reason: String? = null,
)

/** La carta trae el estado de la cantina: `GET /menu` es público y alcanza para leer abierta o cerrada. */
@Serializable
data class ShopDto(
    val isOpen: Boolean,
    val version: Long,
)

@Serializable
data class ChangeShopRequestDto(
    val isOpen: Boolean,
    val version: Long,
)

fun KitchenOrderDto.toKitchenOrder() =
    KitchenOrder(
        id = id,
        status = OrderStatus.valueOf(status.name),
        isPickup = pickup,
        address = address,
        phone = phone,
        tender = tenderCents?.let(::Money),
        lines = lines.map { it.toKitchenOrderLine() },
        deliveryFee = Money(deliveryFeeCents),
        total = Money(totalCents),
        paymentStatus = payment?.status?.let { PaymentStatus.valueOf(it.name) },
        customerFirstName = customerFirstName,
        customerLastName = customerLastName,
        deliveryInstructions = deliveryInstructions,
        createdAt = createdAt,
    )

fun List<RefundOrderDto>.toFailedRefunds() =
    filter { it.refund == "failed" }.map { FailedRefund(orderId = it.id, total = Money(it.totalCents)) }

private fun KitchenOrderLineDto.toKitchenOrderLine() =
    KitchenOrderLine(
        name = name,
        quantity = quantity,
        unitPrice = Money(unitPriceCents),
        options = options.map { it.optionName },
        note = note,
    )

fun OrderStatus.toDto() = OrderStatusDto.valueOf(name)

fun ShopDto.toShop() = Shop(isOpen = isOpen, version = version)
