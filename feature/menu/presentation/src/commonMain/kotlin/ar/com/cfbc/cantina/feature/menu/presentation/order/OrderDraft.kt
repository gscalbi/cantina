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

/**
 * El pedido que arma el invitado. Lo comparten la carta, el detalle y Mi pedido, y se guarda en [store] para que
 * sobreviva al cierre de la app.
 */
class OrderDraft(
    private val store: OrderDraftStore,
) {
    private val _state = MutableStateFlow(store.read()?.decodeOrderDraft() ?: OrderDraftState())
    val state: StateFlow<OrderDraftState> = _state.asStateFlow()

    /** [deliveryFee] es el envío de la carta con la que se eligió el plato. Devuelve la posición de la línea. */
    fun add(
        line: OrderLine,
        deliveryFee: Money,
    ): Int {
        change { it.copy(lines = it.lines + line, deliveryFee = deliveryFee) }
        return _state.value.lines.lastIndex
    }

    /** Reemplaza la línea editada. Si ya no existe, queda como una más. Devuelve su posición. */
    fun replace(
        index: Int,
        line: OrderLine,
        deliveryFee: Money,
    ): Int {
        if (index !in _state.value.lines.indices) return add(line, deliveryFee)
        change { draft ->
            draft.copy(
                lines = draft.lines.mapIndexed { i, old -> if (i == index) line else old },
                deliveryFee = deliveryFee,
            )
        }
        return index
    }

    fun changeQuantity(
        index: Int,
        quantity: Int,
    ) = change { draft ->
        draft.copy(
            lines = draft.lines.mapIndexed { i, line -> if (i == index) line.copy(quantity = quantity) else line },
        )
    }

    fun remove(index: Int) = change { draft -> draft.copy(lines = draft.lines.filterIndexed { i, _ -> i != index }) }

    fun selectPickup(isPickup: Boolean) = change { it.copy(isPickup = isPickup) }

    private fun change(transform: (OrderDraftState) -> OrderDraftState) {
        _state.update(transform)
        store.write(_state.value.takeIf { it.lines.isNotEmpty() }?.encode())
    }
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
