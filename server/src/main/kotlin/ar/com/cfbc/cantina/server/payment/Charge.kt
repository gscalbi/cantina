package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.order.Order
import kotlin.time.Duration
import kotlin.time.Instant

private const val CURRENCY = "ARS"

internal enum class ChargeState {
    OPEN,
    DECLINED,
    CLOSED,
    APPROVED,
    UNSETTLED,
    REFUND_DUE,
    REFUNDED,

    /** Mercado Pago rechazó la devolución: se resuelve a mano. */
    REFUND_FAILED,
    ;

    /** La plata no pagó el pedido y no vuelve a contar como pago, haya terminado o no la devolución. */
    val isRefund get() = this == REFUND_DUE || this == REFUNDED || this == REFUND_FAILED
}

/**
 * Un cobro ya guardado que hay que crear en Mercado Pago, o que ya tiene dirección para pagar.
 *
 * @property validity se calcula con lo guardado, así un reintento manda el mismo cuerpo con la misma clave.
 */
internal data class Charge(
    val id: Long,
    val orderId: Long,
    val reference: String,
    val total: Money,
    val validity: Duration,
    val providerOrderId: String?,
    val checkoutUrl: String?,
    val createdAt: Instant,
)

/** @property providerOrderId `null` si no se sabe si Mercado Pago lo creó: se busca por [reference]. */
internal data class ChargeToCheck(
    val id: Long,
    val providerOrderId: String?,
    val reference: String,
    val createdAt: Instant,
)

internal fun Charge.toChargeToCheck() = ChargeToCheck(id, providerOrderId, reference, createdAt)

/** @property attempts cuántas veces se intentó, con la que está por empezar. */
internal data class RefundToCheck(
    val chargeId: Long,
    val providerOrderId: String,
    val state: ChargeState,
    val attempts: Int,
)

internal enum class ChargeOutcome {
    PENDING,
    DECLINED,
    ACCREDITED,

    /** Cancelado, vencido o ya devuelto: Mercado Pago no tiene plata de este cobro. */
    VOID,
}

/**
 * Lo que Mercado Pago contesta cuando se le consulta un cobro.
 *
 * @property updatedAt último cambio del cobro: alcanza para saber que se acreditó antes, nunca que fue después.
 * @property accreditedAt la hora de acreditación, que se consulta aparte. `null` si Mercado Pago no la informó.
 */
internal data class ProviderCharge(
    val outcome: ChargeOutcome,
    val isCancelable: Boolean,
    val reference: String?,
    val currency: String?,
    val total: Long?,
    val accredited: Long,
    val updatedAt: Instant?,
    val accreditedAt: Instant? = null,
    val isRefunded: Boolean = false,
) {
    fun pays(
        reference: String,
        total: Money,
    ) = outcome == ChargeOutcome.ACCREDITED &&
        this.reference == reference &&
        currency == CURRENCY &&
        this.total == total.cents &&
        accredited == total.cents
}

internal sealed interface PaymentChange {
    data class Changed(
        val order: Order,
    ) : PaymentChange

    /** El pedido ya no espera un pago. */
    data class Conflict(
        val current: Order,
    ) : PaymentChange

    data object InsufficientTender : PaymentChange

    data object NotFound : PaymentChange

    /** Mercado Pago no contestó. Se puede repetir. */
    data object Unavailable : PaymentChange
}
