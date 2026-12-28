package ar.com.cfbc.cantina.feature.menu.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Error
import ar.com.cfbc.cantina.core.domain.Money

/**
 * Lo que se manda al confirmar. Los precios de [lines] son lo que vio la persona: el servidor los usa solo para avisar
 * un cambio. [idempotencyKey] identifica este intento: repetirlo con el mismo pedido no crea otro (PAY-5).
 */
data class OrderSubmission(
    val idempotencyKey: String,
    val isPickup: Boolean,
    val address: String,
    val phone: String,
    val tender: Money?,
    val lines: List<OrderLine>,
    val expectedDeliveryFee: Money,
    val payOnline: Boolean = false,
    val deliveryInstructions: String? = null,
)

enum class OrderProblem {
    INVALID_PHONE,
    MISSING_ADDRESS,
    INVALID_DELIVERY_INSTRUCTIONS,
    INVALID_ITEMS,
    INSUFFICIENT_TENDER,
    SHOP_CLOSED,
    OUT_OF_STOCK,
    PRICE_CHANGED,
    IDEMPOTENCY_KEY_REUSED,
    MERCADO_PAGO_UNAVAILABLE,
}

/** El precio que calcula el servidor con la carta de ahora. Sus líneas van en el orden del pedido enviado. */
data class OrderQuote(
    val lines: List<QuotedLine>,
    val deliveryFee: Money,
)

data class QuotedLine(
    val unitPrice: Money,
    val inStock: Boolean,
)

sealed interface SubmitOrderError : Error {
    data class Network(
        val error: DataError.Network,
    ) : SubmitOrderError

    /** El servidor entendió el pedido y no lo creó. [quote] viene con un precio cambiado o algo agotado. */
    data class Refused(
        val problem: OrderProblem,
        val quote: OrderQuote?,
    ) : SubmitOrderError
}
