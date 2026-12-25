package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftState
import ar.com.cfbc.cantina.feature.menu.presentation.order.toOrderLineUi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private object ConfirmViewModelSpec {
    const val STOP_TIMEOUT_MILLIS = 5_000L
}

/** Muestra el pedido armado tal como quedó en el teléfono. */
class ConfirmViewModel(
    orderDraft: OrderDraft,
) : ViewModel() {
    val state: StateFlow<ConfirmState> =
        orderDraft.state
            .map { it.toConfirmState() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(ConfirmViewModelSpec.STOP_TIMEOUT_MILLIS),
                orderDraft.state.value.toConfirmState(),
            )
}

private fun OrderDraftState.toConfirmState() =
    ConfirmState(
        lines = lines.map { it.toOrderLineUi() },
        isPickup = isPickup,
        formattedSubtotal = subtotal.format(),
        formattedFee = fee.format(),
        formattedTotal = (subtotal + fee).format(),
    )
