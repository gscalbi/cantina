package ar.com.cfbc.cantina.feature.menu.data

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menu.domain.Category
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.OptionGroup
import ar.com.cfbc.cantina.feature.menu.domain.Product
import ar.com.cfbc.cantina.feature.menu.domain.ProductOption
import kotlinx.serialization.Serializable

@Serializable
data class MenuDto(
    val isOpen: Boolean,
    val deliveryFeeCents: Long,
    val categories: List<CategoryDto>,
    val acceptsMercadoPago: Boolean = false,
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
    val optionGroups: List<OptionGroupDto>,
)

@Serializable
data class OptionGroupDto(
    val id: String,
    val name: String,
    val options: List<ProductOptionDto>,
    val setsPrice: Boolean = false,
)

@Serializable
data class ProductOptionDto(
    val id: String,
    val name: String,
    val extraCents: Long,
)

fun MenuDto.toMenu() = Menu(isOpen, Money(deliveryFeeCents), categories.map { it.toCategory() }, acceptsMercadoPago)

fun CategoryDto.toCategory() = Category(id, name, products.map { it.toProduct() })

fun ProductDto.toProduct() =
    Product(id, name, description, Money(priceCents), inStock, optionGroups.map { it.toOptionGroup() })

fun OptionGroupDto.toOptionGroup() = OptionGroup(id, name, options.map { it.toProductOption() }, setsPrice)

fun ProductOptionDto.toProductOption() = ProductOption(id, name, Money(extraCents))
