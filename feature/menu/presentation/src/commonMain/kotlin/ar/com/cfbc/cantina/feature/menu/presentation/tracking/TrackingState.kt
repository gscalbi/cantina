package ar.com.cfbc.cantina.feature.menu.presentation.tracking

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.domain.PaymentStatus
import ar.com.cfbc.cantina.feature.menu.domain.RefundStatus
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi

/**
 * [order] es lo último que se supo del pedido. [error] es por qué no se pudo cargar la primera vez. [isStale] avisa
 * que la última consulta falló y lo que se ve puede estar atrasado. [contactsNotice] avisa que el pedido salió sin que
 * sus datos quedaran guardados para la próxima.
 */
@Stable
data class TrackingState(
    val isLoading: Boolean = true,
    val order: TrackedOrderUi? = null,
    val error: UiText? = null,
    val isStale: Boolean = false,
    val cash: CashPaymentUi? = null,
    val isChangingPayment: Boolean = false,
    val paymentError: UiText? = null,
    val isCelebrating: Boolean = false,
    val contactsNotice: UiText? = null,
)

/**
 * [stage] es el paso del pedido, de 0 (recibido) a 3 (entregado). Un pedido rechazado muestra [rejectReason] y no
 * avanza por los pasos.
 */
@Stable
data class TrackedOrderUi(
    val id: Long,
    val stage: Int,
    val isPickup: Boolean,
    val isRejected: Boolean,
    val rejectReason: String,
    val address: String,
    val lines: List<OrderLineUi>,
    val formattedTotal: String,
    val formattedFee: String = "",
    val payment: PaymentUi? = null,
    val isExpired: Boolean = false,
    val refund: RefundStatus? = null,
    val stepTimes: List<String?> = emptyList(),
    val orderedAt: String? = null,
) {
    val needsPaymentScreen: Boolean get() = isExpired || (payment != null && payment.status != PaymentStatus.PAID)

    /** El pedido en curso dibuja su propio aviso sin conexión; el rechazado y la pantalla de pago usan este. */
    val needsStaleNote: Boolean get() = isRejected || needsPaymentScreen

    val canChoosePayment: Boolean get() = !isRejected && !isExpired && payment?.canPay == true

    private val isCalledOff: Boolean get() = isRejected || isExpired

    /** Una devolución con problema todavía se muestra en curso: la cantina la resuelve a mano. */
    val isRefundPending: Boolean get() = isCalledOff && refund != null && refund != RefundStatus.CONFIRMED

    /** El pago entró con el pedido ya vencido o rechazado: si estaba pagado, se rechazó después de acreditarse. */
    val isLateRefund: Boolean get() = isRefundPending && payment?.status != PaymentStatus.PAID

    /** Con Mercado Pago, uno vencido o rechazado puede recibir el pago tarde o esperar su devolución. */
    val mayStillChange: Boolean get() = isCalledOff && (isRefundPending || (refund == null && payment != null))
}

data class PaymentUi(
    val status: PaymentStatus,
    val deadline: String,
) {
    val canPay: Boolean get() = status == PaymentStatus.PENDING || status == PaymentStatus.DECLINED
}

data class CashPaymentUi(
    val tender: String,
    val hint: UiText?,
    val error: UiText? = null,
)
