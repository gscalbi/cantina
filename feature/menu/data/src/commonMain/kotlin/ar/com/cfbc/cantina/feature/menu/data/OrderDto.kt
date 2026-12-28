package ar.com.cfbc.cantina.feature.menu.data

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menu.domain.OnlinePayment
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.OrderProblem
import ar.com.cfbc.cantina.feature.menu.domain.OrderQuote
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.domain.OrderSubmission
import ar.com.cfbc.cantina.feature.menu.domain.PaymentStatus
import ar.com.cfbc.cantina.feature.menu.domain.PlacedLine
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder
import ar.com.cfbc.cantina.feature.menu.domain.QuotedLine
import ar.com.cfbc.cantina.feature.menu.domain.RefundStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class CreateOrderRequestDto(
    val pickup: Boolean,
    val address: String? = null,
    val deliveryInstructions: String? = null,
    val phone: String,
    val tenderCents: Long? = null,
    val lines: List<OrderLineRequestDto>,
    val expectedDeliveryFeeCents: Long,
    val paymentMethod: PaymentMethodDto = PaymentMethodDto.CASH,
)

@Serializable
data class OrderLineRequestDto(
    val productId: String,
    val quantity: Int,
    val expectedUnitPriceCents: Long,
    val options: Map<String, String> = emptyMap(),
    val note: String? = null,
)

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

    @SerialName("cancelled")
    CANCELLED,
}

@Serializable
enum class PaymentMethodDto {
    @SerialName("cash")
    CASH,

    @SerialName("mercado_pago")
    MERCADO_PAGO,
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
enum class RefundStatusDto {
    @SerialName("in_progress")
    IN_PROGRESS,

    @SerialName("confirmed")
    CONFIRMED,

    @SerialName("failed")
    FAILED,
}

@Serializable
data class OnlinePaymentDto(
    val status: PaymentStatusDto,
    val expiresAt: Instant,
    val checkoutUrl: String? = null,
)

@Serializable
internal data class PayInCashRequestDto(
    val tenderCents: Long?,
)

@Serializable
data class OrderDto(
    val id: Long,
    val status: OrderStatusDto,
    val pickup: Boolean,
    val address: String?,
    val phone: String,
    val tenderCents: Long?,
    val lines: List<OrderLineDto>,
    val subtotalCents: Long,
    val deliveryFeeCents: Long,
    val totalCents: Long,
    val rejectReason: String?,
    val payment: OnlinePaymentDto? = null,
    val refund: RefundStatusDto? = null,
    val statusTimes: Map<OrderStatusDto, Instant> = emptyMap(),
    val createdAt: Instant? = null,
)

@Serializable
data class OrderLineDto(
    val productId: String,
    val name: String,
    val quantity: Int,
    val unitPriceCents: Long,
    val options: List<ChosenOptionDto>,
    val note: String?,
)

@Serializable
data class ChosenOptionDto(
    val groupName: String,
    val optionName: String,
    val extraCents: Long,
)

@Serializable
data class OrderProblemDto(
    val problem: OrderProblemCode,
    val quote: QuoteDto? = null,
)

@Serializable
enum class OrderProblemCode {
    @SerialName("invalid_phone")
    INVALID_PHONE,

    @SerialName("missing_address")
    MISSING_ADDRESS,

    @SerialName("invalid_delivery_instructions")
    INVALID_DELIVERY_INSTRUCTIONS,

    @SerialName("invalid_items")
    INVALID_ITEMS,

    @SerialName("insufficient_tender")
    INSUFFICIENT_TENDER,

    @SerialName("shop_closed")
    SHOP_CLOSED,

    @SerialName("out_of_stock")
    OUT_OF_STOCK,

    @SerialName("price_changed")
    PRICE_CHANGED,

    @SerialName("idempotency_key_reused")
    IDEMPOTENCY_KEY_REUSED,

    @SerialName("mercado_pago_unavailable")
    MERCADO_PAGO_UNAVAILABLE,
}

@Serializable
data class QuoteDto(
    val lines: List<QuotedLineDto>,
    val deliveryFeeCents: Long,
)

@Serializable
data class QuotedLineDto(
    val unitPriceCents: Long,
    val inStock: Boolean,
)

fun OrderSubmission.toRequestDto() =
    CreateOrderRequestDto(
        pickup = isPickup,
        address = address.takeUnless { isPickup },
        deliveryInstructions = deliveryInstructions.takeUnless { isPickup },
        phone = phone,
        tenderCents = tender?.cents,
        lines = lines.map { it.toRequestDto() },
        expectedDeliveryFeeCents = expectedDeliveryFee.cents,
        paymentMethod = if (payOnline) PaymentMethodDto.MERCADO_PAGO else PaymentMethodDto.CASH,
    )

private fun OrderLine.toRequestDto() =
    OrderLineRequestDto(
        productId = product.id,
        quantity = quantity,
        expectedUnitPriceCents = product.unitPrice(selectedOptions).cents,
        options = selectedOptions,
        note = note.ifBlank { null },
    )

fun OrderDto.toPlacedOrder() =
    PlacedOrder(
        id = id,
        status = OrderStatus.valueOf(status.name),
        isPickup = pickup,
        address = address,
        phone = phone,
        tender = tenderCents?.let { Money(it) },
        lines =
            lines.map { line ->
                PlacedLine(
                    productId = line.productId,
                    name = line.name,
                    quantity = line.quantity,
                    unitPrice = Money(line.unitPriceCents),
                    options = line.options.map { it.optionName },
                    note = line.note,
                    chosenOptions = line.options.associate { it.groupName to it.optionName },
                )
            },
        subtotal = Money(subtotalCents),
        deliveryFee = Money(deliveryFeeCents),
        total = Money(totalCents),
        rejectReason = rejectReason,
        payment = payment?.let { OnlinePayment(PaymentStatus.valueOf(it.status.name), it.expiresAt, it.checkoutUrl) },
        refund = refund?.let { RefundStatus.valueOf(it.name) },
        statusTimes = statusTimes.mapKeys { OrderStatus.valueOf(it.key.name) },
        createdAt = createdAt,
    )

fun QuoteDto.toOrderQuote() =
    OrderQuote(
        lines = lines.map { QuotedLine(Money(it.unitPriceCents), it.inStock) },
        deliveryFee = Money(deliveryFeeCents),
    )

fun OrderProblemCode.toOrderProblem() = OrderProblem.valueOf(name)
