package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money

data class Menu(
    val isOpen: Boolean,
    val version: Long,
    val deliveryFee: Money,
    val categories: List<Category>,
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
