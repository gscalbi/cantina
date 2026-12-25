package ar.com.cfbc.cantina.feature.menuedit.data

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableCategory
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableMenu
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableProduct
import ar.com.cfbc.cantina.feature.menuedit.domain.ProductEdit
import ar.com.cfbc.cantina.feature.menuedit.domain.Shop
import kotlinx.serialization.Serializable

@Serializable
data class EditableMenuDto(
    val isOpen: Boolean,
    val version: Long,
    val categories: List<EditableCategoryDto>,
)

@Serializable
data class EditableCategoryDto(
    val id: String,
    val name: String,
    val products: List<EditableProductDto>,
)

@Serializable
data class EditableProductDto(
    val id: String,
    val name: String,
    val description: String,
    val priceCents: Long,
    val inStock: Boolean,
    val version: Long,
)

@Serializable
data class ChangeShopRequestDto(
    val isOpen: Boolean,
    val version: Long,
)

@Serializable
data class ShopDto(
    val isOpen: Boolean,
    val version: Long,
)

/** Los campos en `null` no viajan: el servidor deja como están. */
@Serializable
data class ChangeProductRequestDto(
    val version: Long,
    val name: String? = null,
    val description: String? = null,
    val priceCents: Long? = null,
    val inStock: Boolean? = null,
)

fun EditableMenuDto.toEditableMenu() = EditableMenu(isOpen, version, categories.map { it.toEditableCategory() })

fun EditableCategoryDto.toEditableCategory() = EditableCategory(id, name, products.map { it.toEditableProduct() })

fun EditableProductDto.toEditableProduct() = EditableProduct(id, name, description, Money(priceCents), inStock, version)

fun ShopDto.toShop() = Shop(isOpen, version)

fun ProductEdit.toRequest(version: Long) = ChangeProductRequestDto(version, name, description, price?.cents, inStock)
