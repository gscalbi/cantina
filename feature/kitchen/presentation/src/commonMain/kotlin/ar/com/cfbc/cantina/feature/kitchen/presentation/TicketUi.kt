package ar.com.cfbc.cantina.feature.kitchen.presentation

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.kitchen.domain.FailedRefund
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenOrder
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenOrderLine
import ar.com.cfbc.cantina.feature.kitchen.domain.OrderStatus
import ar.com.cfbc.cantina.feature.kitchen.domain.PaymentStatus
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_accept
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_collect_and_deliver
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_line_quantity
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_mark_delivered
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_offline_text
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_order_title
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_paid_online
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_ready_pickup
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_send_delivery
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_tender
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_tender_exact
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_waiting_payment
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_where_delivery
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_where_pickup

/** Las tres solapas de la cantina: lo que hay que aceptar, lo que se cocina y lo que espera para salir. */
enum class KitchenTab { NEW, IN_KITCHEN, READY }

@Stable
data class TicketLineUi(
    val quantity: UiText,
    val name: String,
    val details: String,
    val formattedPrice: String,
)

/** MVI-8: una comanda lista para dibujar. [callUri] es el enlace `tel:` del teléfono del cliente. */
@Stable
data class TicketUi(
    val id: Long,
    val title: UiText,
    val where: UiText,
    val phone: String,
    val callUri: String,
    val lines: List<TicketLineUi>,
    val formattedDeliveryFee: String?,
    val formattedTotal: String,
    val tender: UiText,
    val tab: KitchenTab,
    val advanceLabel: UiText,
    val waitingPayment: Boolean = false,
    val onlinePayment: Boolean = false,
)

data class FailedRefundUi(
    val orderId: Long,
    val formattedTotal: String,
)

internal fun FailedRefund.toFailedRefundUi() = FailedRefundUi(orderId = orderId, formattedTotal = total.format())

/** `null` si el pedido ya no está a cargo de la cantina: entregado o rechazado. */
internal fun KitchenOrder.toTicketUi(): TicketUi? {
    val tab =
        when (status) {
            OrderStatus.RECEIVED -> KitchenTab.NEW
            OrderStatus.IN_KITCHEN -> KitchenTab.IN_KITCHEN
            OrderStatus.ON_THE_WAY, OrderStatus.READY_FOR_PICKUP -> KitchenTab.READY
            OrderStatus.DELIVERED, OrderStatus.REJECTED -> return null
        }
    val waitingPayment = paymentStatus != null && paymentStatus != PaymentStatus.PAID
    return TicketUi(
        id = id,
        title = UiText.Resource(Res.string.kitchen_order_title, listOf(id)),
        where =
            if (isPickup) {
                UiText.Resource(Res.string.kitchen_where_pickup)
            } else {
                UiText.Resource(Res.string.kitchen_where_delivery, listOf(address.orEmpty()))
            },
        phone = phone,
        callUri = "tel:" + phone.filter { it.isDigit() || it == '+' },
        lines = lines.map { it.toTicketLineUi() },
        formattedDeliveryFee = deliveryFee.format().takeUnless { isPickup },
        formattedTotal = total.format(),
        tender =
            if (paymentStatus != null) {
                UiText.Resource(
                    if (waitingPayment) Res.string.kitchen_waiting_payment else Res.string.kitchen_paid_online,
                )
            } else {
                tender?.let { UiText.Resource(Res.string.kitchen_tender, listOf(it.format(), change(it).format())) }
                    ?: UiText.Resource(Res.string.kitchen_tender_exact)
            },
        tab = tab,
        advanceLabel = UiText.Resource(advanceLabelRes()),
        waitingPayment = waitingPayment,
        onlinePayment = paymentStatus != null,
    )
}

/** El vuelto sale del total que calculó el servidor, no de lo que mostraba la app del cliente. */
private fun KitchenOrder.change(tender: Money) = Money(tender.cents - total.cents)

private fun KitchenOrder.advanceLabelRes() =
    when (status) {
        OrderStatus.RECEIVED -> Res.string.kitchen_accept
        OrderStatus.IN_KITCHEN -> if (isPickup) Res.string.kitchen_ready_pickup else Res.string.kitchen_send_delivery
        else -> if (paymentStatus == null) Res.string.kitchen_collect_and_deliver else Res.string.kitchen_mark_delivered
    }

private fun KitchenOrderLine.toTicketLineUi() =
    TicketLineUi(
        quantity = UiText.Resource(Res.string.kitchen_line_quantity, listOf(quantity)),
        name = name,
        details = (options + listOfNotNull(note)).joinToString(" · "),
        formattedPrice = (unitPrice * quantity).format(),
    )

/** ERR-5: la falta de conexión usa el texto de la pantalla; el resto, el de los errores compartidos. */
internal fun DataError.Network.toKitchenErrorText(): UiText =
    if (this == DataError.Network.NO_INTERNET) UiText.Resource(Res.string.kitchen_offline_text) else toUiText()
