package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.LocalAccountData

/** El pedido armado, con sus aclaraciones, y lo que quedó de los pedidos de esa cuenta. */
class LocalOrderData(
    private val draft: OrderDraft,
    private val activeOrders: ActiveOrderStore,
    private val pendingOrders: PendingOrderStore,
) : LocalAccountData {
    override fun clear(userId: Long) {
        draft.clear()
        activeOrders.write(userId.toString(), null)
        pendingOrders.write(userId.toString(), null)
    }
}
