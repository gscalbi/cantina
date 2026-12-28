package ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.kitchen.presentation.FailedRefundUi
import ar.com.cfbc.cantina.feature.kitchen.presentation.KitchenTab
import ar.com.cfbc.cantina.feature.kitchen.presentation.TicketUi

/**
 * [isShopKnown]: ya se leyó si la cantina está abierta. Hasta entonces el interruptor no se toca.
 * [focusOrderId] es el pedido del aviso que se tocó. [areNotificationsMuted] muestra el recordatorio.
 */
@Stable
data class KitchenState(
    val isLoading: Boolean = true,
    val orders: List<TicketUi> = emptyList(),
    val selectedTab: KitchenTab = KitchenTab.NEW,
    val isOpen: Boolean = true,
    val isShopKnown: Boolean = false,
    val isShopFailed: Boolean = false,
    val busyOrderId: Long? = null,
    val error: UiText? = null,
    val isOffline: Boolean = false,
    val failedRefunds: List<FailedRefundUi> = emptyList(),
    val focusOrderId: Long? = null,
    val areNotificationsMuted: Boolean = false,
    val expandedOrderId: Long? = null,
) {
    fun ordersIn(tab: KitchenTab) = orders.filter { it.tab == tab }
}
