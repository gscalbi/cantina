package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money

/**
 * Lo que la cantina puede cambiar de un producto. Un campo en `null` no se toca.
 *
 * @property optionPrices id de la opción → precio final, para el grupo que fija el precio. Nunca va junto con [price].
 */
data class ProductEdit(
    val name: String? = null,
    val description: String? = null,
    val price: Money? = null,
    val inStock: Boolean? = null,
    val isRetired: Boolean? = null,
    val optionPrices: Map<String, Money>? = null,
)

data class NewProduct(
    val categoryId: String,
    val name: String,
    val description: String,
    val price: Money,
)

/**
 * Lo que cambia de la cantina. Un campo en `null` no se toca, y un texto vacío borra lo que había.
 *
 * @property shifts la semana completa: reemplaza a la anterior.
 */
data class ShopEdit(
    val isOpen: Boolean? = null,
    val deliveryFee: Money? = null,
    val phone: String? = null,
    val notice: String? = null,
    val dishOfTheDayId: String? = null,
    val shifts: List<Shift>? = null,
)

sealed interface ShopChange {
    data class Changed(
        val shop: Shop,
    ) : ShopChange

    /** Otra edición llegó antes: se devuelve cómo quedó. */
    data class Conflict(
        val current: Shop,
    ) : ShopChange

    /** El plato del día no está en la carta. */
    data object InvalidDish : ShopChange
}

sealed interface ProductCreation {
    /** @property menu la carta completa, con el producto al final de su categoría. */
    data class Created(
        val menu: Menu,
    ) : ProductCreation

    /** La cantina cambió desde la versión que vio quien lo agrega, quizás porque este mismo envío ya había llegado. */
    data class Conflict(
        val current: Menu,
    ) : ProductCreation

    data object UnknownCategory : ProductCreation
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
