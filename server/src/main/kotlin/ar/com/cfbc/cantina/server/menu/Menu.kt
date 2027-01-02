package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money

/** La carta completa, con los productos retirados: los ve solo la cantina. */
data class Menu(
    val shop: Shop,
    val categories: List<Category>,
) {
    /** Lo que ve el cliente: sin los retirados ni las categorías que quedan vacías. */
    fun visible(): Menu =
        copy(
            categories =
                categories
                    .map { category -> category.copy(products = category.products.filterNot { it.isRetired }) }
                    .filter { it.products.isNotEmpty() },
        )
}

/** @property dishOfTheDayId producto de la carta que hoy va destacado, o `null` si no hay o ya venció. */
data class Shop(
    val isOpen: Boolean,
    val version: Long,
    val deliveryFee: Money,
    val phone: String?,
    val notice: String?,
    val dishOfTheDayId: String?,
    val shifts: List<Shift>,
)

data class Category(
    val id: String,
    val name: String,
    val products: List<Product>,
)

data class Product(
    val id: String,
    val name: String,
    val description: String,
    val price: Money,
    val inStock: Boolean,
    val isRetired: Boolean,
    val version: Long,
    val optionGroups: List<OptionGroup>,
)

/**
 * Elección única: la primera opción es la que viene marcada.
 *
 * @property setsPrice si la cantina edita el precio final de cada opción. Hay como mucho uno por producto.
 */
data class OptionGroup(
    val id: String,
    val name: String,
    val setsPrice: Boolean,
    val options: List<ProductOption>,
)

data class ProductOption(
    val id: String,
    val name: String,
    val extra: Money,
)
