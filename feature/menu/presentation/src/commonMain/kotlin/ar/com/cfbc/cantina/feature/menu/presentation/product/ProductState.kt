package ar.com.cfbc.cantina.feature.menu.presentation.product

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.Garnish
import ar.com.cfbc.cantina.core.presentation.UiText

/**
 * [isEditing]: se corrige un plato de Mi pedido. [dish] se conoce por el id desde el primer cuadro: el plato viaja
 * de la carta antes de que llegue el detalle.
 */
@Stable
data class ProductState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val isOffline: Boolean = false,
    val dish: DishArt? = null,
    val garnish: Garnish? = null,
    val name: String = "",
    val description: String = "",
    val groups: List<OptionGroupUi> = emptyList(),
    val note: String = "",
    val quantity: Int = 1,
    val isEditing: Boolean = false,
    val isSaveFailed: Boolean = false,
    val formattedTotal: String = "",
    val availability: ProductAvailability = ProductAvailability.Available,
)

enum class ProductAvailability {
    Available,
    Closed,
    OutOfStock,
}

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
    val formattedExtra: String?,
    val isSelected: Boolean,
)
