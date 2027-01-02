package ar.com.cfbc.cantina.server.order

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.menu.Menu
import ar.com.cfbc.cantina.server.menu.Product
import ar.com.cfbc.cantina.server.menu.isOpenAt
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private object Limit {
    const val LINES = 50
    const val QUANTITY = 99
    const val TEXT = 200
    const val MIN_PHONE_DIGITS = 8
    const val MAX_PHONE_DIGITS = 15
}

private object LaterOrder {
    /** La app ofrece desde 45 minutos después: la diferencia es el tiempo para confirmar. */
    val MinNotice = 30.minutes
    const val SLOT_SECONDS = 15 * 60L
}

/** Las demoras, en minutos, entre las que elige la cantina al aceptar. */
private val AcceptDelays = setOf(15, 20, 30, 45, 60, 90)

private val PhoneCharacters = Regex("[0-9 +()\\-]+")

enum class OrderStatus {
    RECEIVED,
    IN_KITCHEN,
    ON_THE_WAY,
    READY_FOR_PICKUP,
    DELIVERED,
    REJECTED,

    /** Lo canceló el cliente antes de que lo aceptaran, o venció sin que se acreditara el pago. */
    CANCELLED,
    ;

    /** El único estado desde el que la cantina lleva un pedido a este. `null` si no puede. */
    fun previous(pickup: Boolean): OrderStatus? =
        when (this) {
            RECEIVED, CANCELLED -> null
            IN_KITCHEN, REJECTED -> RECEIVED
            ON_THE_WAY -> IN_KITCHEN.takeUnless { pickup }
            READY_FOR_PICKUP -> IN_KITCHEN.takeIf { pickup }
            DELIVERED -> if (pickup) READY_FOR_PICKUP else ON_THE_WAY
        }
}

enum class PaymentMethod { CASH, MERCADO_PAGO }

enum class PaymentStatus {
    PENDING,
    DECLINED,

    /** Pasó la hora límite y falta confirmar con Mercado Pago si se pagó a tiempo. */
    VERIFYING,
    PAID,

    /** El pedido terminó sin que se acreditara el pago. */
    UNPAID,
}

/** Devolución del total de un pago de Mercado Pago. */
enum class RefundStatus {
    IN_PROGRESS,
    CONFIRMED,

    /** Mercado Pago la rechazó: la cantina la tiene que resolver a mano. */
    FAILED,
}

/** @property checkoutUrl dirección para pagar, si hay un cobro abierto. */
data class OnlinePayment(
    val status: PaymentStatus,
    val expiresAt: Instant,
    val checkoutUrl: String?,
)

/**
 * Lo que manda la app: productos, opciones y cantidades. Los precios los pone el servidor (PAY-2).
 *
 * @property requestedFor para qué hora lo quiere. `null` si es lo antes posible.
 */
data class OrderRequest(
    val pickup: Boolean,
    val address: String?,
    val phone: String,
    val paymentMethod: PaymentMethod,
    val tender: Money?,
    val lines: List<OrderLineRequest>,
    val expectedDeliveryFee: Money,
    val deliveryInstructions: String?,
    val requestedFor: Instant?,
)

/**
 * @property options id del grupo → id de la opción elegida. Va una por cada grupo del producto.
 * @property expectedUnitPrice el precio con extras que vio la persona. Sirve para avisar un cambio, nunca para cobrar.
 */
data class OrderLineRequest(
    val productId: String,
    val quantity: Int,
    val options: Map<String, String>,
    val note: String?,
    val expectedUnitPrice: Money,
)

/**
 * @property payment `null` si se paga en efectivo.
 * @property refund `null` si no entró plata por Mercado Pago que haya que devolver.
 * @property requestedFor para qué hora se pidió. `null` si es lo antes posible.
 * @property estimatedAt para cuándo lo prometió la cantina. `null` si no lo aceptó o no dijo la demora.
 */
data class Order(
    val id: Long,
    val status: OrderStatus,
    val pickup: Boolean,
    val address: String?,
    val phone: String,
    val tender: Money?,
    val lines: List<OrderLine>,
    val subtotal: Money,
    val deliveryFee: Money,
    val total: Money,
    val rejectReason: String?,
    val payment: OnlinePayment?,
    val refund: RefundStatus?,
    val customerFirstName: String?,
    val customerLastName: String?,
    val deliveryInstructions: String?,
    val createdAt: Instant,
    val requestedFor: Instant?,
    val estimatedAt: Instant?,
    val statusTimes: Map<OrderStatus, Instant>,
)

/** @property unitPrice precio del producto más los extras de sus opciones. */
data class OrderLine(
    val productId: String,
    val name: String,
    val quantity: Int,
    val unitPrice: Money,
    val options: List<ChosenOption>,
    val note: String?,
)

data class ChosenOption(
    val groupName: String,
    val optionName: String,
    val extra: Money,
)

/** Precio que calcula el servidor con la carta de ese momento. */
data class Quote(
    val lines: List<QuotedLine>,
    val subtotal: Money,
    val deliveryFee: Money,
    val total: Money,
)

data class QuotedLine(
    val line: OrderLine,
    val inStock: Boolean,
)

/** Lo que el servidor contesta cuando no puede crear el pedido. */
enum class OrderProblem {
    INVALID_PHONE,
    MISSING_ADDRESS,
    INVALID_DELIVERY_INSTRUCTIONS,
    INVALID_ITEMS,
    INSUFFICIENT_TENDER,
    SHOP_CLOSED,

    /** La hora pedida ya no llega o no cae en un turno de hoy. */
    TIME_UNAVAILABLE,
    OUT_OF_STOCK,
    PRICE_CHANGED,
    IDEMPOTENCY_KEY_REUSED,
    MERCADO_PAGO_UNAVAILABLE,
}

sealed interface Pricing {
    data class Accepted(
        val quote: Quote,
    ) : Pricing

    /** @property quote el precio nuevo, si cambió un precio o se agotó algo. */
    data class Refused(
        val problem: OrderProblem,
        val quote: Quote? = null,
    ) : Pricing
}

/** Revisa el pedido contra la carta de este momento y le pone precio (PAY-2). */
fun Menu.price(
    request: OrderRequest,
    now: Instant,
): Pricing {
    val formProblem = request.formProblem()
    val quote = if (formProblem == null) quote(request) else null
    return when {
        formProblem != null -> {
            Pricing.Refused(formProblem)
        }

        quote == null -> {
            Pricing.Refused(OrderProblem.INVALID_ITEMS)
        }

        !shop.isOpen -> {
            Pricing.Refused(OrderProblem.SHOP_CLOSED)
        }

        request.requestedFor != null && !acceptsTime(request.requestedFor, now) -> {
            Pricing.Refused(OrderProblem.TIME_UNAVAILABLE)
        }

        quote.lines.any { !it.inStock } -> {
            Pricing.Refused(OrderProblem.OUT_OF_STOCK, quote)
        }

        quote.differsFrom(request) -> {
            Pricing.Refused(OrderProblem.PRICE_CHANGED, quote)
        }

        request.tender != null && request.tender.cents < quote.total.cents -> {
            Pricing.Refused(OrderProblem.INSUFFICIENT_TENDER)
        }

        else -> {
            Pricing.Accepted(quote)
        }
    }
}

/** Sin horarios cargados no se puede pedir para más tarde. */
private fun Menu.acceptsTime(
    time: Instant,
    now: Instant,
): Boolean =
    time.epochSeconds % LaterOrder.SLOT_SECONDS == 0L && time.nanosecondsOfSecond == 0 &&
        time >= now + LaterOrder.MinNotice && shop.shifts.isOpenAt(time, now)

/** Lo que se puede revisar sin mirar la carta. Los textos ya vienen sin espacios en los bordes. */
private fun OrderRequest.formProblem(): OrderProblem? =
    when {
        !isValidPhone(phone) -> {
            OrderProblem.INVALID_PHONE
        }

        !pickup && !isValidAddress(address) -> {
            OrderProblem.MISSING_ADDRESS
        }

        !deliveryInstructions.isValidText() -> {
            OrderProblem.INVALID_DELIVERY_INSTRUCTIONS
        }

        lines.isEmpty() || lines.size > Limit.LINES -> {
            OrderProblem.INVALID_ITEMS
        }

        lines.any { it.quantity !in 1..Limit.QUANTITY || !it.note.fitsTextLimit() } -> {
            OrderProblem.INVALID_ITEMS
        }

        else -> {
            null
        }
    }

internal fun isValidPhone(phone: String): Boolean =
    phone.matches(PhoneCharacters) &&
        phone.count { it.isDigit() } in Limit.MIN_PHONE_DIGITS..Limit.MAX_PHONE_DIGITS

internal fun isValidAddress(address: String?): Boolean = !address.isNullOrEmpty() && address.isValidText()

/** Un texto opcional que entra en la base: Postgres no guarda un NUL. */
internal fun String?.isValidText(): Boolean = fitsTextLimit() && '\u0000' !in orEmpty()

private fun String?.fitsTextLimit() = orEmpty().length <= Limit.TEXT

/** Compara cada precio y el envío: dos cambios pueden compensarse y dejar el mismo total. */
private fun Quote.differsFrom(request: OrderRequest): Boolean =
    deliveryFee != request.expectedDeliveryFee ||
        lines.zip(request.lines).any { (quoted, requested) -> quoted.line.unitPrice != requested.expectedUnitPrice }

/** `null` si pide un producto o una opción que no existe, o le falta elegir en algún grupo. */
private fun Menu.quote(request: OrderRequest): Quote? {
    val products = categories.flatMap { it.products }.associateBy { it.id }
    val lines = request.lines.map { requested -> products[requested.productId]?.quoteLine(requested) ?: return null }
    val subtotal = lines.fold(Money.Zero) { sum, quoted -> sum + quoted.line.unitPrice * quoted.line.quantity }
    val fee = if (request.pickup) Money.Zero else shop.deliveryFee
    return Quote(lines, subtotal, fee, subtotal + fee)
}

private fun Product.quoteLine(requested: OrderLineRequest): QuotedLine? {
    val options =
        optionGroups.mapNotNull { group ->
            group.options
                .find { it.id == requested.options[group.id] }
                ?.let { ChosenOption(group.name, it.name, it.extra) }
        }
    if (requested.options.keys != optionGroups.map { it.id }.toSet() || options.size != optionGroups.size) return null
    val line =
        OrderLine(
            productId = id,
            name = name,
            quantity = requested.quantity,
            unitPrice = options.fold(price) { total, option -> total + option.extra },
            options = options,
            note = requested.note,
        )
    // Uno retirado se informa como agotado: la app ya sabe decir cuál es y sacarlo del pedido.
    return QuotedLine(line, inStock && !isRetired)
}

/** El motivo va solo para rechazar, y ahí es obligatorio. La demora, solo para aceptar, y puede faltar. */
fun isValidChange(
    target: OrderStatus,
    reason: String?,
    delayMinutes: Int?,
): Boolean {
    val isReasonValid =
        if (target == OrderStatus.REJECTED) {
            !reason.isNullOrEmpty() && reason.length <= Limit.TEXT
        } else {
            reason == null
        }
    val isDelayValid = delayMinutes == null || (target == OrderStatus.IN_KITCHEN && delayMinutes in AcceptDelays)
    return isReasonValid && isDelayValid
}
