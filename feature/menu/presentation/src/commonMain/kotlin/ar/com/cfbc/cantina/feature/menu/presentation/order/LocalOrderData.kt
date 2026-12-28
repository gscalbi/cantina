package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.LocalAccountData

/** El pedido armado, con sus aclaraciones, y lo que quedó de los pedidos de esa cuenta. */
class LocalOrderData(
    private val draft: OrderDraft,
    private val activeOrders: ActiveOrderStore,
    private val pendingOrders: PendingOrderStore,
) : LocalAccountData {
    override fun signIn(userId: Long) {
        val current = draft.state.value
        when (current.ownerId) {
            userId -> Unit
            null -> draft.restore(current.copy(ownerId = userId))
            else -> draft.clear()
        }
    }

    override fun signOut(userId: Long) {
        if (draft.state.value.ownerId == userId) draft.clear()
    }

    override fun clear(userId: Long) {
        signOut(userId)
        activeOrders.write(userId.toString(), null)
        pendingOrders.write(userId.toString(), null)
    }
}
