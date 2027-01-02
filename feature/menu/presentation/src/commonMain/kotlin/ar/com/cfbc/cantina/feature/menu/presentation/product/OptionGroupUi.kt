package ar.com.cfbc.cantina.feature.menu.presentation.product

import androidx.compose.runtime.Immutable
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.OptionGroup
import ar.com.cfbc.cantina.feature.menu.domain.ProductOption
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_extra

@Immutable
data class OptionGroupUi(
    val id: String,
    val name: String,
    val options: List<OptionUi>,
)

@Immutable
data class OptionUi(
    val id: String,
    val name: String,
    val price: UiText?,
    val isSelected: Boolean,
)

internal fun OptionGroup.toOptionGroupUi(
    productPrice: Money,
    selectedOptionId: String?,
) = OptionGroupUi(
    id = id,
    name = name,
    options =
        options.map { option ->
            OptionUi(
                id = option.id,
                name = option.name,
                price = priceOf(option, productPrice),
                isSelected = option.id == selectedOptionId,
            )
        },
)

/** El precio completo si el grupo lo fija; si no, lo que suma la opción, o nada si no suma. */
private fun OptionGroup.priceOf(
    option: ProductOption,
    productPrice: Money,
): UiText? =
    when {
        setsPrice -> UiText.DynamicString((productPrice + option.extra).format())
        option.extra.cents > 0 -> UiText.Resource(Res.string.product_extra, listOf(option.extra.format()))
        else -> null
    }
