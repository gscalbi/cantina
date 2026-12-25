package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** MVI-10: el pedido que se está siguiendo se guarda en el teléfono para poder volver a él después de cerrar la app. */
interface ActiveOrderStore {
    fun read(): Long?

    /** Devuelve `true` solo cuando el cambio ya quedó guardado en disco. */
    fun write(orderId: Long?): Boolean
}

/**
 * El último pedido confirmado que todavía interesa seguir. La carta lo ofrece y Seguimiento lo suelta al terminar.
 * [status] es lo último que se supo de él en esta sesión: Seguimiento lo actualiza y la carta lo muestra.
 */
class ActiveOrder(
    private val store: ActiveOrderStore,
) {
    private val _orderId = MutableStateFlow(store.read())
    val orderId: StateFlow<Long?> = _orderId.asStateFlow()

    private val _status = MutableStateFlow<OrderStatus?>(null)
    val status: StateFlow<OrderStatus?> = _status.asStateFlow()

    fun set(orderId: Long) = change(orderId)

    fun clear() = change(null)

    fun report(status: OrderStatus) {
        _status.value = status
    }

    private fun change(orderId: Long?) {
        // Si el disco falla, el pedido igual se sigue en esta sesión: lo peor es no ofrecerlo al volver a abrir.
        store.write(orderId)
        _orderId.value = orderId
        _status.value = null
    }
}
