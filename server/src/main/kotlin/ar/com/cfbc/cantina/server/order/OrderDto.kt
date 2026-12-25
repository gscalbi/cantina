package ar.com.cfbc.cantina.server.order

import ar.com.cfbc.cantina.server.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * @property expectedTotalCents el total que vio la persona. Si el del servidor es otro, no se crea el pedido.
 * @property tenderCents con cuánto paga en efectivo, para el vuelto. `null` si paga justo.
 */
@Serializable
data class CreateOrderRequest(
    val pickup: Boolean,
    val address: String? = null,
    val phone: String,
    val tenderCents: Long? = null,
    val lines: List<OrderLineRequestDto>,
    val expectedTotalCents: Long,
)

/** @property options id del grupo → id de la opción elegida. */
@Serializable
data class OrderLineRequestDto(
    val productId: String,
    val quantity: Int,
    val options: Map<String, String> = emptyMap(),
    val note: String? = null,
)

@Serializable
data class ChangeStatusRequest(
    val status: OrderStatusDto,
    val reason: String? = null,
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

/** @property unitPriceCents precio del producto con los extras de sus opciones. */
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

/** Por qué no se creó el pedido. Con precio cambiado o algo agotado trae el precio nuevo para mostrarlo. */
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
    val subtotalCents: Long,
    val deliveryFeeCents: Long,
    val totalCents: Long,
)

@Serializable
data class QuotedLineDto(
    val productId: String,
    val name: String,
    val quantity: Int,
    val unitPriceCents: Long,
    val inStock: Boolean,
)

/** Saca los espacios de los bordes. Un texto vacío es lo mismo que no mandarlo. */
fun CreateOrderRequest.toOrderRequest() =
    OrderRequest(
        pickup = pickup,
        address = address?.trim()?.ifEmpty { null }.takeUnless { pickup },
        phone = phone.trim(),
        tender = tenderCents?.let { Money(it.coerceAtLeast(0)) },
        lines =
            lines.map {
                OrderLineRequest(it.productId, it.quantity, it.options, it.note?.trim()?.ifEmpty { null })
            },
        expectedTotal = Money(expectedTotalCents.coerceAtLeast(0)),
    )

fun OrderStatusDto.toOrderStatus() = OrderStatus.valueOf(name)

fun Order.toOrderDto() =
    OrderDto(
        id = id,
        status = OrderStatusDto.valueOf(status.name),
        pickup = pickup,
        address = address,
        phone = phone,
        tenderCents = tender?.cents,
        lines =
            lines.map { line ->
                OrderLineDto(
                    productId = line.productId,
                    name = line.name,
                    quantity = line.quantity,
                    unitPriceCents = line.unitPrice.cents,
                    options = line.options.map { ChosenOptionDto(it.groupName, it.optionName, it.extra.cents) },
                    note = line.note,
                )
            },
        subtotalCents = subtotal.cents,
        deliveryFeeCents = deliveryFee.cents,
        totalCents = total.cents,
        rejectReason = rejectReason,
    )

fun OrderProblem.toOrderProblemDto(quote: Quote? = null) =
    OrderProblemDto(
        problem = OrderProblemCode.valueOf(name),
        quote =
            quote?.let {
                QuoteDto(
                    lines =
                        it.lines.map { quoted ->
                            QuotedLineDto(
                                productId = quoted.line.productId,
                                name = quoted.line.name,
                                quantity = quoted.line.quantity,
                                unitPriceCents = quoted.line.unitPrice.cents,
                                inStock = quoted.inStock,
                            )
                        },
                    subtotalCents = it.subtotal.cents,
                    deliveryFeeCents = it.deliveryFee.cents,
                    totalCents = it.total.cents,
                )
            },
    )
