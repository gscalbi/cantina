package ar.com.cfbc.cantina.feature.menu.presentation.menu

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.OrderScene
import ar.com.cfbc.cantina.core.presentation.UiText

/** [favorites] son los que están en la carta; sin ninguno no hay solapa. */
@Stable
data class MenuState(
    val isLoading: Boolean = true,
    val isOpen: Boolean = true,
    val categories: List<CategoryUi> = emptyList(),
    val selectedCategoryIndex: Int = 0,
    val favoriteIds: Set<String> = emptySet(),
    val favorites: List<ProductUi> = emptyList(),
    val isShowingFavorites: Boolean = false,
    val isPickup: Boolean = false,
    val orderItemCount: Int = 0,
    val formattedOrderSubtotal: String = "",
    val orderQuantities: Map<String, Int> = emptyMap(),
    val error: UiText? = null,
    val isOffline: Boolean = false,
    val isSaveFailed: Boolean = false,
    val activeOrder: ActiveOrderUi? = null,
)

/**
 * El pedido en curso, para volver a seguirlo. [title] dice en qué está y [detail] el número y la hora; sin haber
 * podido consultarlo, [title] es solo el número. Sin [scene] (rechazado, cancelado o sin datos) no hay dibujo animado.
 */
@Immutable
data class ActiveOrderUi(
    val id: Long,
    val title: UiText,
    val detail: UiText? = null,
    val scene: OrderScene? = null,
    val dish: DishArt? = null,
)
