package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.LocalAccountData

/** El pedido armado, con sus aclaraciones, y lo que quedó de los pedidos de esa cuenta. */
class LocalOrderData(
    private val drafts: OrderDrafts,
    private val activeOrders: ActiveOrderStore,
    private val pendingOrders: PendingOrderStore,
) : LocalAccountData {
    override fun signIn(userId: Long) = drafts.signIn(userId)

    override fun signOut(userId: Long) = drafts.discard(userId)

    override fun clear(userId: Long) {
        drafts.discard(userId)
        activeOrders.write(userId.toString(), null)
        pendingOrders.write(userId.toString(), null)
    }
}
