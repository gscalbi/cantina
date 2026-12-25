package ar.com.cfbc.cantina.feature.menu.presentation.menu

import androidx.compose.runtime.Immutable
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.Garnish
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.Category
import ar.com.cfbc.cantina.feature.menu.domain.Product
import ar.com.cfbc.cantina.feature.menu.presentation.isGarnish
import ar.com.cfbc.cantina.feature.menu.presentation.toDishArt
import ar.com.cfbc.cantina.feature.menu.presentation.toGarnish

@Immutable
data class CategoryUi(
    val id: String,
    val name: String,
    val products: List<ProductUi>,
)

/** [garnish] es la guarnición que viene marcada, la que se ve en la carta. */
@Immutable
data class ProductUi(
    val id: String,
    val name: String,
    val description: String,
    val formattedPrice: String,
    val inStock: Boolean,
    val dish: DishArt?,
    val garnish: Garnish?,
)

internal fun Category.toCategoryUi() = CategoryUi(id, name, products.map { it.toProductUi() })

internal fun Product.toProductUi() =
    ProductUi(
        id = id,
        name = name,
        description = description,
        formattedPrice = price.format(),
        inStock = inStock,
        dish = id.toDishArt(),
        garnish =
            optionGroups
                .firstOrNull { it.isGarnish() }
                ?.options
                ?.firstOrNull()
                ?.id
                ?.toGarnish(),
    )
