package ar.com.cfbc.cantina.feature.menu.presentation.menu

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText

@Stable
data class MenuState(
    val isLoading: Boolean = true,
    val isOpen: Boolean = true,
    val categories: List<CategoryUi> = emptyList(),
    val selectedCategoryIndex: Int = 0,
    val isPickup: Boolean = false,
    val orderItemCount: Int = 0,
    val formattedOrderSubtotal: String = "",
    val error: UiText? = null,
    val isOffline: Boolean = false,
    val isSaveFailed: Boolean = false,
    val isSignedIn: Boolean = false,
    val activeOrder: ActiveOrderUi? = null,
    val isStaff: Boolean = false,
)

/** El pedido en curso, para volver a seguirlo. [label] ya dice el número y, si se supo, en qué paso está. */
@Immutable
data class ActiveOrderUi(
    val id: Long,
    val label: UiText,
)
