package ar.com.cfbc.cantina.server.menu

import kotlinx.serialization.Serializable

@Serializable
data class MenuDto(
    val isOpen: Boolean,
    val acceptsMercadoPago: Boolean,
    val version: Long,
    val deliveryFeeCents: Long,
    val categories: List<CategoryDto>,
)

@Serializable
data class CategoryDto(
    val id: String,
    val name: String,
    val products: List<ProductDto>,
)

@Serializable
data class ProductDto(
    val id: String,
    val name: String,
    val description: String,
    val priceCents: Long,
    val inStock: Boolean,
    val version: Long,
    val optionGroups: List<OptionGroupDto>,
)

@Serializable
data class OptionGroupDto(
    val id: String,
    val name: String,
    val setsPrice: Boolean,
    val options: List<ProductOptionDto>,
)

@Serializable
data class ProductOptionDto(
    val id: String,
    val name: String,
    val extraCents: Long,
)

fun Menu.toMenuDto(acceptsMercadoPago: Boolean) =
    MenuDto(
        isOpen = isOpen,
        acceptsMercadoPago = acceptsMercadoPago,
        version = version,
        deliveryFeeCents = deliveryFee.cents,
        categories = categories.map { it.toCategoryDto() },
    )

private fun Category.toCategoryDto() = CategoryDto(id = id, name = name, products = products.map { it.toProductDto() })

fun Product.toProductDto() =
    ProductDto(
        id = id,
        name = name,
        description = description,
        priceCents = price.cents,
        inStock = inStock,
        version = version,
        optionGroups = optionGroups.map { it.toOptionGroupDto() },
    )

private fun OptionGroup.toOptionGroupDto() =
    OptionGroupDto(
        id = id,
        name = name,
        setsPrice = setsPrice,
        options = options.map { ProductOptionDto(it.id, it.name, it.extra.cents) },
    )
