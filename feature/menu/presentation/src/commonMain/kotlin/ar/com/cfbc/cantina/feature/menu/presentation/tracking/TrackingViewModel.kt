package ar.com.cfbc.cantina.feature.menu.presentation.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.domain.PlacedLine
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi
import ar.com.cfbc.cantina.feature.menu.presentation.toDishArt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

private object TrackingViewModelSpec {
    const val POLL_MILLIS = 5_000L
}

/**
 * Consulta el pedido cada 5 segundos, pero solo mientras la pantalla se ve: el estado se comparte con
 * `WhileSubscribed(0)` y la pantalla lo recolecta con el ciclo de vida, así que al irse a segundo plano la consulta
 * se detiene. Al llegar a un estado final (entregado o rechazado) deja de consultar y suelta el pedido activo.
 */
class TrackingViewModel(
    private val orderId: Long,
    private val orders: OrderRemoteDataSource,
    private val activeOrder: ActiveOrder,
) : ViewModel() {
    private var latest = TrackingState()

    val state: StateFlow<TrackingState> =
        flow {
            while (!latest.isFinished()) {
                val result = orders.get(orderId)
                if (result is Result.Success) activeOrder.report(orderId, result.data.status)
                latest = latest.after(result)
                emit(latest)
                if (latest.isFinished()) activeOrder.clear(orderId) else delay(TrackingViewModelSpec.POLL_MILLIS)
            }
            emit(latest)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 0), TrackingState())
}

private fun TrackingState.isFinished() = order?.let { it.isRejected || it.stage == TrackingStage.LAST } == true

internal object TrackingStage {
    const val LAST = 3
}

private fun TrackingState.after(result: Result<PlacedOrder, DataError.Network>): TrackingState =
    when (result) {
        is Result.Success -> {
            copy(isLoading = false, order = result.data.toTrackedOrderUi(), error = null, isStale = false)
        }

        is Result.Failure -> {
            copy(
                isLoading = false,
                error = result.error.toUiText().takeIf { order == null },
                isStale =
                    order != null,
            )
        }
    }

internal fun PlacedOrder.toTrackedOrderUi() =
    TrackedOrderUi(
        id = id,
        stage =
            when (status) {
                OrderStatus.RECEIVED, OrderStatus.REJECTED -> 0
                OrderStatus.IN_KITCHEN -> 1
                OrderStatus.ON_THE_WAY, OrderStatus.READY_FOR_PICKUP -> 2
                OrderStatus.DELIVERED -> TrackingStage.LAST
            },
        isPickup = isPickup,
        isRejected = status == OrderStatus.REJECTED,
        rejectReason = rejectReason.orEmpty(),
        address = address.orEmpty(),
        lines = lines.map { it.toOrderLineUi() },
        formattedTotal = total.format(),
    )

private fun PlacedLine.toOrderLineUi() =
    OrderLineUi(
        productId = productId,
        name = name,
        dish = productId.toDishArt(),
        garnish = null,
        options = options.joinToString(" · "),
        note = note.orEmpty(),
        quantity = quantity,
        formattedPrice = (unitPrice * quantity).format(),
    )
