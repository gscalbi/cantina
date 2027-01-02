package ar.com.cfbc.cantina.feature.menu.domain

import ar.com.cfbc.cantina.core.domain.Money

data class Menu(
    val isOpen: Boolean,
    val deliveryFee: Money,
    val categories: List<Category>,
    val acceptsMercadoPago: Boolean = false,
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
    val optionGroups: List<OptionGroup>,
) {
    /** Precio de una unidad con las opciones elegidas (grupo → opción). Es solo para mostrar. */
    fun unitPrice(selectedOptions: Map<String, String>): Money =
        optionGroups.fold(price) { total, group ->
            total + (group.options.firstOrNull { it.id == selectedOptions[group.id] }?.extra ?: Money.Zero)
        }
}

/**
 * Elección única: la primera opción es la que viene marcada. Con [setsPrice] cada opción tiene su precio final, como el
 * tamaño; si no, suma un extra.
 */
data class OptionGroup(
    val id: String,
    val name: String,
    val options: List<ProductOption>,
    val setsPrice: Boolean = false,
)

data class ProductOption(
    val id: String,
    val name: String,
    val extra: Money,
)
