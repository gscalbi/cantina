package ar.com.cfbc.cantina.feature.menuedit.data

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableCategory
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableMenu
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableProduct
import ar.com.cfbc.cantina.feature.menuedit.domain.OptionPrice
import ar.com.cfbc.cantina.feature.menuedit.domain.ProductEdit
import ar.com.cfbc.cantina.feature.menuedit.domain.Shop
import kotlinx.serialization.Serializable

@Serializable
data class EditableMenuDto(
    val isOpen: Boolean,
    val deliveryFeeCents: Long,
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
    val optionGroups: List<EditableOptionGroupDto>,
)

@Serializable
data class EditableOptionGroupDto(
    val setsPrice: Boolean,
    val options: List<EditableOptionDto>,
)

@Serializable
data class EditableOptionDto(
    val id: String,
    val name: String,
    val extraCents: Long,
)

/** Los campos en `null` no viajan: el servidor deja como están. */
@Serializable
data class ChangeShopRequestDto(
    val version: Long,
    val isOpen: Boolean? = null,
    val deliveryFeeCents: Long? = null,
)

@Serializable
data class ShopDto(
    val isOpen: Boolean,
    val deliveryFeeCents: Long,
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
    val optionPrices: List<OptionPriceDto>? = null,
)

@Serializable
data class OptionPriceDto(
    val optionId: String,
    val priceCents: Long,
)

fun EditableMenuDto.toEditableMenu() =
    EditableMenu(isOpen, Money(deliveryFeeCents), version, categories.map { it.toEditableCategory() })

fun EditableCategoryDto.toEditableCategory() = EditableCategory(id, name, products.map { it.toEditableProduct() })

fun EditableProductDto.toEditableProduct() =
    EditableProduct(
        id = id,
        name = name,
        description = description,
        price = Money(priceCents),
        inStock = inStock,
        version = version,
        optionPrices =
            optionGroups
                .firstOrNull { it.setsPrice }
                ?.options
                .orEmpty()
                .map { OptionPrice(it.id, it.name, Money(priceCents + it.extraCents)) },
        hasExtras = optionGroups.any { group -> group.options.any { it.extraCents > 0 } },
    )

fun ShopDto.toShop() = Shop(isOpen, Money(deliveryFeeCents), version)

fun ProductEdit.toRequest(version: Long) =
    ChangeProductRequestDto(
        version = version,
        name = name,
        description = description,
        priceCents = price?.cents,
        inStock = inStock,
        optionPrices = optionPrices?.map { (optionId, price) -> OptionPriceDto(optionId, price.cents) },
    )
