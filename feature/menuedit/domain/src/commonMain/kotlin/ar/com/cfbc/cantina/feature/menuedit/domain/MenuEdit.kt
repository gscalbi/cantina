package ar.com.cfbc.cantina.feature.menuedit.domain

import ar.com.cfbc.cantina.core.domain.Money

/** La carta como la ve la cantina. [version] es la de [Shop]. */
data class EditableMenu(
    val isOpen: Boolean,
    val deliveryFee: Money,
    val version: Long,
    val categories: List<EditableCategory>,
)

data class EditableCategory(
    val id: String,
    val name: String,
    val products: List<EditableProduct>,
)

/**
 * [version] es la que la cantina vio: el servidor rechaza un cambio hecho sobre una versión vieja. [optionPrices] tiene
 * los precios finales si los fija la opción elegida, y está vacía si el producto tiene uno solo. [hasExtras] dice si
 * alguna de sus opciones, de cualquier grupo, suma plata.
 */
data class EditableProduct(
    val id: String,
    val name: String,
    val description: String,
    val price: Money,
    val inStock: Boolean,
    val version: Long,
    val optionPrices: List<OptionPrice>,
    val hasExtras: Boolean,
)

data class OptionPrice(
    val optionId: String,
    val name: String,
    val price: Money,
)

/** Lo que cambia. Lo que queda en `null` se deja como estaba. [optionPrices] lleva todas las opciones, por id. */
data class ProductEdit(
    val name: String? = null,
    val description: String? = null,
    val price: Money? = null,
    val inStock: Boolean? = null,
    val optionPrices: Map<String, Money>? = null,
)

/** La cantina abierta o cerrada y su costo de envío, que comparten la versión. */
data class Shop(
    val isOpen: Boolean,
    val deliveryFee: Money,
    val version: Long,
)
