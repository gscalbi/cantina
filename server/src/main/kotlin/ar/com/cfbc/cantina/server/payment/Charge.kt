package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.order.Order
import kotlin.time.Duration

private const val CURRENCY = "ARS"

internal enum class ChargeState { OPEN, DECLINED, CLOSED, APPROVED, REFUND_DUE }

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
    val checkoutUrl: String?,
)

internal data class CreatedCharge(
    val providerOrderId: String,
    val checkoutUrl: String,
)

internal data class ChargeToCheck(
    val id: Long,
    val providerOrderId: String,
)

internal enum class ChargeOutcome {
    PENDING,
    DECLINED,
    ACCREDITED,

    /** Cancelado, vencido o ya devuelto: Mercado Pago no tiene plata de este cobro. */
    VOID,
}

/** Lo que Mercado Pago contesta cuando se le consulta un cobro. */
internal data class ProviderCharge(
    val outcome: ChargeOutcome,
    val isCancelable: Boolean,
    val reference: String?,
    val currency: String?,
    val total: Long?,
    val accredited: Long,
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
