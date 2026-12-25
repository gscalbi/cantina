package ar.com.cfbc.cantina.feature.menu.data

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.OrderProblem
import ar.com.cfbc.cantina.feature.menu.domain.OrderQuote
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.domain.OrderSubmission
import ar.com.cfbc.cantina.feature.menu.domain.PlacedLine
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder
import ar.com.cfbc.cantina.feature.menu.domain.QuotedLine
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CreateOrderRequestDto(
    val pickup: Boolean,
    val address: String? = null,
    val phone: String,
    val tenderCents: Long? = null,
    val lines: List<OrderLineRequestDto>,
    val expectedDeliveryFeeCents: Long,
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
}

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
        phone = phone,
        tenderCents = tender?.cents,
        lines = lines.map { it.toRequestDto() },
        expectedDeliveryFeeCents = expectedDeliveryFee.cents,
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
                )
            },
        subtotal = Money(subtotalCents),
        deliveryFee = Money(deliveryFeeCents),
        total = Money(totalCents),
        rejectReason = rejectReason,
    )

fun QuoteDto.toOrderQuote() =
    OrderQuote(
        lines = lines.map { QuotedLine(Money(it.unitPriceCents), it.inStock) },
        deliveryFee = Money(deliveryFeeCents),
    )

fun OrderProblemCode.toOrderProblem() = OrderProblem.valueOf(name)
