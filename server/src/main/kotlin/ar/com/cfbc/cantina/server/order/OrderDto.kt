package ar.com.cfbc.cantina.server.order

import ar.com.cfbc.cantina.server.Money
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * @property expectedDeliveryFeeCents el envío que vio la persona. Si cambió, o cambió el precio de una línea, no se
 *   crea el pedido.
 * @property tenderCents con cuánto paga en efectivo, para el vuelto. `null` si paga justo o con Mercado Pago.
 * @property requestedFor para qué hora lo quiere. `null` si es lo antes posible: así no entra en el hash, que
 *   queda igual al de los pedidos ya guardados.
 */
@Serializable
data class CreateOrderRequest(
    val pickup: Boolean,
    val address: String? = null,
    val phone: String,
    val tenderCents: Long? = null,
    val lines: List<OrderLineRequestDto>,
    val expectedDeliveryFeeCents: Long,
    val paymentMethod: PaymentMethodDto = PaymentMethodDto.CASH,
    val deliveryInstructions: String? = null,
    val requestedFor: Instant? = null,
)

/**
 * @property options id del grupo → id de la opción elegida.
 * @property expectedUnitPriceCents precio con extras que vio la persona.
 */
@Serializable
data class OrderLineRequestDto(
    val productId: String,
    val quantity: Int,
    val expectedUnitPriceCents: Long,
    val options: Map<String, String> = emptyMap(),
    val note: String? = null,
)

/** @property delayMinutes al aceptar, cuánto va a demorar. `null` si no se dice. */
@Serializable
data class ChangeStatusRequest(
    val status: OrderStatusDto,
    val reason: String? = null,
    val delayMinutes: Int? = null,
)

/** @property estimatedAt la hora prometida que se está viendo: si ya es otra, no se suma dos veces. */
@Serializable
data class PostponeRequest(
    val estimatedAt: Instant,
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

/**
 * @property expiresAt hora límite para pagar.
 * @property checkoutUrl dirección para pagar. Si falta, se pide con `POST /orders/{id}/checkout`.
 */
@Serializable
data class OnlinePaymentDto(
    val status: PaymentStatusDto,
    val expiresAt: Instant,
    val checkoutUrl: String?,
)

/**
 * @property payment el pago con Mercado Pago. `null` si se paga en efectivo.
 * @property refund cómo va la devolución del pago de Mercado Pago. `null` si no hay nada que devolver.
 * @property requestedFor para qué hora se pidió. `null` si es lo antes posible.
 * @property estimatedAt para cuándo lo prometió la cantina. `null` si no lo aceptó o no dijo la demora.
 * @property statusTimes solo incluye los pasos registrados a partir de la migración.
 */
@Serializable
@OptIn(ExperimentalSerializationApi::class)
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
    val payment: OnlinePaymentDto?,
    val refund: RefundStatusDto?,
    val customerFirstName: String? = null,
    val customerLastName: String? = null,
    val deliveryInstructions: String? = null,
    val createdAt: Instant? = null,
    val requestedFor: Instant? = null,
    val estimatedAt: Instant? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val statusTimes: Map<OrderStatusDto, Instant> = emptyMap(),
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

    @SerialName("invalid_delivery_instructions")
    INVALID_DELIVERY_INSTRUCTIONS,

    @SerialName("invalid_items")
    INVALID_ITEMS,

    @SerialName("insufficient_tender")
    INSUFFICIENT_TENDER,

    @SerialName("shop_closed")
    SHOP_CLOSED,

    @SerialName("time_unavailable")
    TIME_UNAVAILABLE,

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
        paymentMethod = PaymentMethod.valueOf(paymentMethod.name),
        tender = tenderCents?.let { Money(it.coerceAtLeast(0)) }.takeIf { paymentMethod == PaymentMethodDto.CASH },
        lines =
            lines.map {
                OrderLineRequest(
                    productId = it.productId,
                    quantity = it.quantity,
                    options = it.options,
                    note = it.note?.trim()?.ifEmpty { null },
                    expectedUnitPrice = Money(it.expectedUnitPriceCents.coerceAtLeast(0)),
                )
            },
        expectedDeliveryFee = Money(expectedDeliveryFeeCents.coerceAtLeast(0)),
        deliveryInstructions = deliveryInstructions?.trim()?.ifEmpty { null }.takeUnless { pickup },
        requestedFor = requestedFor,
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
        payment =
            payment?.let {
                OnlinePaymentDto(PaymentStatusDto.valueOf(it.status.name), it.expiresAt, it.checkoutUrl)
            },
        refund = refund?.let { RefundStatusDto.valueOf(it.name) },
        customerFirstName = customerFirstName,
        customerLastName = customerLastName,
        deliveryInstructions = deliveryInstructions,
        createdAt = createdAt,
        requestedFor = requestedFor,
        estimatedAt = estimatedAt,
        statusTimes = statusTimes.mapKeys { OrderStatusDto.valueOf(it.key.name) },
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
