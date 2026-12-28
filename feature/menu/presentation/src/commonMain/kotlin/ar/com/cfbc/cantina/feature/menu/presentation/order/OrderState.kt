package ar.com.cfbc.cantina.feature.menu.presentation.order

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.Garnish

/**
 * [addedLineIndex] es la línea recién agregada: entra con movimiento. Sin [isSignedIn], continuar pide ingresar. Con
 * [isHidingOrder] se puede continuar aunque no haya líneas: al ingresar, su dueño recupera el pedido.
 */
@Stable
data class OrderState(
    val lines: List<OrderLineUi> = emptyList(),
    val addedLineIndex: Int? = null,
    val isPickup: Boolean = false,
    val isSaveFailed: Boolean = false,
    val formattedSubtotal: String = "",
    val formattedFee: String = "",
    val formattedTotal: String = "",
    val itemCount: Int = 0,
    val isSignedIn: Boolean = false,
    val isHidingOrder: Boolean = false,
)

/** [options] son las opciones elegidas, separadas por « · ». */
@Immutable
data class OrderLineUi(
    val productId: String,
    val name: String,
    val dish: DishArt?,
    val garnish: Garnish?,
    val options: String,
    val note: String,
    val quantity: Int,
    val formattedPrice: String,
)
