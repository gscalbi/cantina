package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Lo mismo que deja el selector de cantidad. */
internal object OrderLineSpec {
    const val MAX_QUANTITY = 99
}

/** El pedido que arma el invitado. Lo comparten la carta, el detalle y Mi pedido mientras la app está abierta. */
class OrderDraft {
    private val _state = MutableStateFlow(OrderDraftState())
    val state: StateFlow<OrderDraftState> = _state.asStateFlow()

    /** [deliveryFee] es el envío de la carta con la que se eligió el plato. Devuelve la posición de la línea. */
    fun add(
        line: OrderLine,
        deliveryFee: Money,
    ): Int {
        _state.update { it.copy(lines = it.lines + line, deliveryFee = deliveryFee) }
        return _state.value.lines.lastIndex
    }

    fun changeQuantity(
        index: Int,
        quantity: Int,
    ) = _state.update { draft ->
        draft.copy(
            lines =
                draft.lines.mapIndexed { i, line ->
                    if (i ==
                        index
                    ) {
                        line.copy(quantity = quantity)
                    } else {
                        line
                    }
                },
        )
    }

    fun remove(index: Int) =
        _state.update { draft -> draft.copy(lines = draft.lines.filterIndexed { i, _ -> i != index }) }

    fun selectPickup(isPickup: Boolean) = _state.update { it.copy(isPickup = isPickup) }
}

data class OrderDraftState(
    val lines: List<OrderLine> = emptyList(),
    val isPickup: Boolean = false,
    val deliveryFee: Money = Money.Zero,
) {
    val itemCount: Int get() = lines.sumOf { it.quantity }
    val subtotal: Money get() = lines.fold(Money.Zero) { total, line -> total + line.price }
    val fee: Money get() = if (isPickup) Money.Zero else deliveryFee
}
