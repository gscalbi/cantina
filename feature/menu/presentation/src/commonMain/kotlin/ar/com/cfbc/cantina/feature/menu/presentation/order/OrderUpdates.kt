package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private object OrderUpdatesSpec {
    const val POLL_MILLIS = 5_000L
}

private val FinalStatuses = setOf(OrderStatus.DELIVERED, OrderStatus.REJECTED, OrderStatus.CANCELLED)

/**
 * Consulta el pedido en curso cada pocos segundos, hasta que se cancele. Si ya se entregó, o no es de esta cuenta, se
 * deja de ofrecer. Uno rechazado o cancelado ya no cambia de paso.
 */
internal suspend fun ActiveOrder.keepUpdated(orders: OrderRemoteDataSource) {
    orderId.collectLatest { id ->
        if (id == null) return@collectLatest
        while (refresh(id, orders)) delay(OrderUpdatesSpec.POLL_MILLIS)
    }
}

/** Devuelve si vale la pena volver a preguntar. */
private suspend fun ActiveOrder.refresh(
    id: Long,
    orders: OrderRemoteDataSource,
): Boolean =
    when (val result = orders.get(id)) {
        is Result.Success -> {
            val status = result.data.status
            if (status == OrderStatus.DELIVERED) clear(id) else report(result.data)
            status !in FinalStatuses
        }

        is Result.Failure -> {
            val isGone = result.error == DataError.Network.NOT_FOUND
            if (isGone) clear(id)
            !isGone
        }
    }
