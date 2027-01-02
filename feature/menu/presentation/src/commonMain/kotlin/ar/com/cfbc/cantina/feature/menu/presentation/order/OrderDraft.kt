package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.OrderQuote
import ar.com.cfbc.cantina.feature.menu.domain.Product
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.update

/** Lo mismo que deja el selector de cantidad. */
internal object OrderLineSpec {
    const val MAX_QUANTITY = 99
}

/**
 * El pedido que se está armando, con o sin sesión. Lo comparten la carta, el detalle y Mi pedido. [drafts] lo guarda
 * para que sobreviva al cierre de la app y decide de quién es.
 */
class OrderDraft(
    private val drafts: OrderDrafts,
) {
    val value: OrderDraftState get() = drafts.value
    val state: Flow<OrderDraftState> get() = drafts.state
    val isHidingOrder: Boolean get() = drafts.isHidingOrder

    /** [deliveryFee] es el envío de la carta del plato. Devuelve su posición, o `null` si no se pudo guardar. */
    fun add(
        line: OrderLine,
        deliveryFee: Money,
    ): Int? {
        val saved = change { it.copy(lines = it.lines + line, deliveryFee = deliveryFee) }
        return value.lines.lastIndex
            .takeIf { saved }
    }

    /** Reemplaza la línea editada; si ya no existe, queda como una más. `null` si no se pudo guardar. */
    fun replace(
        index: Int,
        line: OrderLine,
        deliveryFee: Money,
    ): Int? {
        if (index !in value.lines.indices) return add(line, deliveryFee)
        val saved =
            change { draft ->
                draft.copy(
                    lines = draft.lines.mapIndexed { i, old -> if (i == index) line else old },
                    deliveryFee = deliveryFee,
                )
            }
        return index.takeIf { saved }
    }

    fun changeQuantity(
        index: Int,
        quantity: Int,
    ) = change { draft ->
        draft.copy(
            lines = draft.lines.mapIndexed { i, line -> if (i == index) line.copy(quantity = quantity) else line },
        )
    }

    /** El «+» de la carta, para un plato sin opciones: suma a su línea sin aclaración o la crea. */
    fun quickAdd(
        product: Product,
        deliveryFee: Money,
    ): Boolean {
        val lines = value.lines
        val index =
            lines.indexOfLast { it.product.id == product.id && it.note.isEmpty() && it.selectedOptions.isEmpty() }
        if (index < 0) return add(OrderLine(product, emptyMap(), "", 1), deliveryFee) != null
        return changeQuantity(index, (lines[index].quantity + 1).coerceAtMost(OrderLineSpec.MAX_QUANTITY))
    }

    /** El «−» de la carta: saca una unidad de la última línea de ese plato. */
    fun quickRemove(productId: String): Boolean {
        val index = value.lines.indexOfLast { it.product.id == productId }
        if (index < 0) return true
        val quantity = value.lines[index].quantity
        return if (quantity > 1) changeQuantity(index, quantity - 1) else remove(index)
    }

    fun remove(index: Int) = change { draft -> draft.copy(lines = draft.lines.filterIndexed { i, _ -> i != index }) }

    fun selectPickup(isPickup: Boolean) = change { it.copy(isPickup = isPickup) }

    /** El pedido ya se envió: se vacía, pero queda elegido si es delivery o retiro. */
    fun clear() = change { it.copy(lines = emptyList()) }

    internal fun reorder(draft: OrderDraftState) = change { draft }

    /**
     * Acepta lo que cambió en la carta: quita lo agotado y toma los precios y el envío del servidor ([quote] trae una
     * línea por cada línea del pedido, en su orden). `false` si no se pudo guardar.
     */
    fun accept(quote: OrderQuote): Boolean =
        change { draft ->
            if (quote.lines.size != draft.lines.size) return@change draft
            draft.copy(
                lines =
                    draft.lines.zip(quote.lines).mapNotNull { (line, quoted) ->
                        line.withUnitPrice(quoted.unitPrice).takeIf { quoted.inStock }
                    },
                // En retiro no hay envío que comparar: se conserva el último que se vio.
                deliveryFee = if (draft.isPickup) draft.deliveryFee else quote.deliveryFee,
            )
        }

    private fun change(transform: (OrderDraftState) -> OrderDraftState): Boolean = drafts.change(transform)
}

/** El «+» del plato [productId] de [menu]. Cerrada, sin stock o con opciones no suma nada. */
internal fun OrderDraft.quickAdd(
    productId: String,
    menu: Menu,
): Boolean {
    val product =
        menu.categories
            .flatMap { it.products }
            .firstOrNull { it.id == productId && it.inStock && it.optionGroups.isEmpty() }
    return !menu.isOpen || product == null || quickAdd(product, menu.deliveryFee)
}

/** El extra de las opciones se mantiene: lo que cambia es el precio base del plato. */
private fun OrderLine.withUnitPrice(unitPrice: Money): OrderLine {
    val extras = product.unitPrice(selectedOptions).cents - product.price.cents
    return copy(product = product.copy(price = Money(unitPrice.cents - extras)))
}

data class OrderDraftState(
    val lines: List<OrderLine> = emptyList(),
    val isPickup: Boolean = false,
    val deliveryFee: Money = Money.Zero,
) {
    val itemCount: Int get() = lines.sumOf { it.quantity }
    val quantities: Map<String, Int>
        get() = lines.groupBy { it.product.id }.mapValues { (_, own) -> own.sumOf { it.quantity } }
    val subtotal: Money get() = lines.fold(Money.Zero) { total, line -> total + line.price }
    val fee: Money get() = if (isPickup) Money.Zero else deliveryFee
}
