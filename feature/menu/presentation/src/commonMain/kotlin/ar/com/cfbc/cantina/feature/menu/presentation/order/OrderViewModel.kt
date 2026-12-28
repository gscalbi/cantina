package ar.com.cfbc.cantina.feature.menu.presentation.order

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.presentation.OrderRoute
import ar.com.cfbc.cantina.feature.menu.presentation.isGarnish
import ar.com.cfbc.cantina.feature.menu.presentation.toDishArt
import ar.com.cfbc.cantina.feature.menu.presentation.toGarnish
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private object OrderViewModelSpec {
    const val STOP_TIMEOUT_MILLIS = 5_000L
}

class OrderViewModel(
    private val orderDraft: OrderDraft,
    private val sessionStorage: SessionStorage,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val addedLineIndex = savedStateHandle.toRoute<OrderRoute>().addedLineIndex

    private val isSaveFailed = MutableStateFlow(false)

    val state: StateFlow<OrderState> =
        combine(orderDraft.state, isSaveFailed, sessionStorage.session) { draft, failed, session ->
            draft.toOrderState(failed, isSignedIn = session != null)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(OrderViewModelSpec.STOP_TIMEOUT_MILLIS),
            orderDraft.value.toOrderState(isSaveFailed.value, sessionStorage.session.value != null),
        )

    fun onAction(action: OrderAction) {
        val lines = orderDraft.value.lines
        val saved =
            when (action) {
                is OrderAction.OnDecreaseClick -> {
                    lines.getOrNull(action.index)?.let {
                        orderDraft.changeQuantity(action.index, (it.quantity - 1).coerceAtLeast(1))
                    }
                }

                is OrderAction.OnIncreaseClick -> {
                    lines.getOrNull(action.index)?.let {
                        orderDraft.changeQuantity(
                            action.index,
                            (it.quantity + 1).coerceAtMost(OrderLineSpec.MAX_QUANTITY),
                        )
                    }
                }

                is OrderAction.OnRemoveClick -> {
                    orderDraft.remove(action.index)
                }

                is OrderAction.OnDeliveryModeSelect -> {
                    orderDraft.selectPickup(action.isPickup)
                }
            }
        // `null`: el toque no cambiaba nada (la línea ya no existe).
        if (saved != null) isSaveFailed.value = !saved
    }

    private fun OrderDraftState.toOrderState(
        isSaveFailed: Boolean,
        isSignedIn: Boolean,
    ) = OrderState(
        lines = lines.map { it.toOrderLineUi() },
        addedLineIndex = addedLineIndex,
        isPickup = isPickup,
        isSaveFailed = isSaveFailed,
        formattedSubtotal = subtotal.format(),
        formattedFee = fee.format(),
        formattedTotal = (subtotal + fee).format(),
        itemCount = itemCount,
        isSignedIn = isSignedIn,
        isHidingOrder = orderDraft.isHidingOrder,
    )
}

internal fun OrderLine.toOrderLineUi(): OrderLineUi {
    val chosen =
        product.optionGroups.mapNotNull { group ->
            group.options.firstOrNull {
                it.id ==
                    selectedOptions[group.id]
            }
        }
    return OrderLineUi(
        productId = product.id,
        name = product.name,
        dish = product.id.toDishArt(),
        garnish =
            product.optionGroups
                .firstOrNull { it.isGarnish() }
                ?.let { selectedOptions[it.id] }
                ?.toGarnish(),
        options = chosen.joinToString(" · ") { it.name },
        note = note,
        quantity = quantity,
        formattedPrice = price.format(),
    )
}
