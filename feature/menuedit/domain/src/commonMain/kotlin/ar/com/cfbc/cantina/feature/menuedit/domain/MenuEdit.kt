package ar.com.cfbc.cantina.feature.menuedit.domain

import ar.com.cfbc.cantina.core.domain.Money

/** La carta como la ve la cantina. [version] es la de la cantina abierta o cerrada. */
data class EditableMenu(
    val isOpen: Boolean,
    val version: Long,
    val categories: List<EditableCategory>,
)

data class EditableCategory(
    val id: String,
    val name: String,
    val products: List<EditableProduct>,
)

/** [version] es la que la cantina vio: el servidor rechaza un cambio hecho sobre una versión vieja. */
data class EditableProduct(
    val id: String,
    val name: String,
    val description: String,
    val price: Money,
    val inStock: Boolean,
    val version: Long,
)

/** Lo que cambia. Lo que queda en `null` se deja como estaba. */
data class ProductEdit(
    val name: String? = null,
    val description: String? = null,
    val price: Money? = null,
    val inStock: Boolean? = null,
)

/** Estado de la cantina abierta o cerrada, con su versión. */
data class Shop(
    val isOpen: Boolean,
    val version: Long,
)
