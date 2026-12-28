package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder

/** El pedido recién confirmado que todavía no se festejó. Vive solo en memoria: al reabrir la app no se repite. */
class Celebration {
    private var orderId: Long? = null

    fun expect(orderId: Long) {
        this.orderId = orderId
    }

    /**
     * `true` una sola vez, cuando el pedido esperado queda recibido: con Mercado Pago, al acreditarse. Si ya avanzó o
     * se canceló, no se festeja.
     */
    fun consume(order: PlacedOrder): Boolean {
        val status = order.confirmedStatus
        if (status == null || order.id != orderId) return false
        orderId = null
        return status == OrderStatus.RECEIVED
    }
}
