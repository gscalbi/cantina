package ar.com.cfbc.cantina.feature.menu.presentation.tracking

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi

/**
 * [order] es lo último que se supo del pedido. [error] es por qué no se pudo cargar la primera vez. [isStale] avisa
 * que la última consulta falló y lo que se ve puede estar atrasado.
 */
@Stable
data class TrackingState(
    val isLoading: Boolean = true,
    val order: TrackedOrderUi? = null,
    val error: UiText? = null,
    val isStale: Boolean = false,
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
)
