package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money

/**
 * Lo que la cantina puede cambiar de un producto. Un campo en `null` no se toca.
 *
 * @property optionPrices id de la opción → precio final, para el grupo que fija el precio. Nunca va junto con [price].
 */
data class ProductEdit(
    val name: String?,
    val description: String?,
    val price: Money?,
    val inStock: Boolean?,
    val optionPrices: Map<String, Money>?,
)

/** Lo que cambia de la cantina. Un campo en `null` no se toca. */
data class ShopEdit(
    val isOpen: Boolean?,
    val deliveryFee: Money?,
)

data class ShopState(
    val isOpen: Boolean,
    val deliveryFee: Money,
    val version: Long,
)

sealed interface ShopChange {
    data class Changed(
        val shop: ShopState,
    ) : ShopChange

    /** Otra edición llegó antes: se devuelve cómo quedó. */
    data class Conflict(
        val current: ShopState,
    ) : ShopChange
}

sealed interface ProductChange {
    data class Changed(
        val product: Product,
    ) : ProductChange

    data class Conflict(
        val current: Product,
    ) : ProductChange

    data object NotFound : ProductChange

    /** Los precios no son exactamente los de las opciones del grupo que fija el precio, o no hay un grupo así. */
    data object InvalidOptions : ProductChange
}
