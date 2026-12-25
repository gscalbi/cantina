package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi

@Stable
data class ConfirmState(
    val lines: List<OrderLineUi> = emptyList(),
    val isPickup: Boolean = false,
    val formattedSubtotal: String = "",
    val formattedFee: String = "",
    val formattedTotal: String = "",
)
