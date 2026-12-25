package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money

/** Lo que la cantina puede cambiar de un producto. Un campo en `null` no se toca. */
data class ProductEdit(
    val name: String?,
    val description: String?,
    val price: Money?,
    val inStock: Boolean?,
)

data class ShopState(
    val isOpen: Boolean,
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
}
