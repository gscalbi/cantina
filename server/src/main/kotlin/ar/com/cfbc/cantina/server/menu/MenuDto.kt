package ar.com.cfbc.cantina.server.menu

import kotlinx.serialization.Serializable

@Serializable
data class MenuDto(
    val isOpen: Boolean,
    val acceptsMercadoPago: Boolean,
    val version: Long,
    val deliveryFeeCents: Long,
    val categories: List<CategoryDto>,
    val phone: String?,
    val notice: String?,
    val dishOfTheDayId: String?,
    val shifts: List<ShiftDto>,
)

/**
 * @property weekday de 1 (lunes) a 7 (domingo), el día en que abre.
 * @property opensAt hora de Argentina, `HH:mm`.
 * @property closesAt `HH:mm`. Si es anterior a [opensAt], cierra al día siguiente.
 */
@Serializable
data class ShiftDto(
    val weekday: Int,
    val opensAt: String,
    val closesAt: String,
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
    val isRetired: Boolean,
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
        isOpen = shop.isOpen,
        acceptsMercadoPago = acceptsMercadoPago,
        version = shop.version,
        deliveryFeeCents = shop.deliveryFee.cents,
        categories = categories.map { it.toCategoryDto() },
        phone = shop.phone,
        notice = shop.notice,
        dishOfTheDayId = shop.dishOfTheDayId,
        shifts = shop.shifts.map { it.toShiftDto() },
    )

/** `LocalTime` sin segundos se escribe `HH:mm`. */
fun Shift.toShiftDto() = ShiftDto(weekday.value, opensAt.toString(), closesAt.toString())

private fun Category.toCategoryDto() = CategoryDto(id = id, name = name, products = products.map { it.toProductDto() })

fun Product.toProductDto() =
    ProductDto(
        id = id,
        name = name,
        description = description,
        priceCents = price.cents,
        inStock = inStock,
        isRetired = isRetired,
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
